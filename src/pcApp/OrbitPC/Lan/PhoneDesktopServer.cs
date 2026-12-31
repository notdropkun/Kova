using System.Drawing;
using System.Drawing.Drawing2D;
using System.Drawing.Imaging;
using System.IO;
using System.Net;
using System.Net.Sockets;
using System.Text;
using System.Text.Json;
using System.Windows.Forms;

namespace OrbitPC.Lan;

/// <summary>
/// Wi-Fi-only LAN remote screen mirror and desktop command server for Kova Phone.
/// Auto-discovers on UDP 41742 and streams adaptive JPEG frames + accepts low-latency
/// touch, mouse, keyboard, window-control, media, and file drop packets over TCP 41743.
/// </summary>
public sealed class PhoneDesktopServer : IDisposable
{
    public const int DiscoveryPort = 41742;
    public const int StreamPort = 41743;

    private const byte MsgFrame = 0x01;
    private const byte MsgHello = 0x02;

    private const byte CmdPointer = 0x10;
    private const byte CmdRelMove = 0x11;
    private const byte CmdScroll = 0x12;
    private const byte CmdText = 0x13;
    private const byte CmdAction = 0x14;
    private const byte CmdFile = 0x15;

    private readonly Action<double, double, byte> _onPointer;
    private readonly Action<int, int> _onRelMove;
    private readonly Action<int> _onScroll;
    private readonly Action<string> _onText;
    private readonly Action<string> _onAction;
    private readonly Action<string, string> _onFileSaved;

    private CancellationTokenSource? _cts;
    private UdpClient? _udp;
    private TcpListener? _tcp;
    private string _pcName;
    private int _connectedClients;

    public event Action<bool, string?>? PhoneConnectionChanged;

    public bool HasPhoneConnected => Volatile.Read(ref _connectedClients) > 0;

    public PhoneDesktopServer(
        string pcName,
        Action<double, double, byte> onPointer,
        Action<int, int> onRelMove,
        Action<int> onScroll,
        Action<string> onText,
        Action<string> onAction,
        Action<string, string> onFileSaved)
    {
        _pcName = pcName;
        _onPointer = onPointer;
        _onRelMove = onRelMove;
        _onScroll = onScroll;
        _onText = onText;
        _onAction = onAction;
        _onFileSaved = onFileSaved;
    }

    public void UpdatePcName(string pcName) => _pcName = pcName;

    public void Start()
    {
        if (_cts is not null) return;
        _cts = new CancellationTokenSource();
        var ct = _cts.Token;
        _ = Task.Run(() => RunDiscoveryAsync(ct), ct);
        _ = Task.Run(() => RunTcpAsync(ct), ct);
    }

    public void Stop()
    {
        _cts?.Cancel();
        _cts?.Dispose();
        _cts = null;
        try { _udp?.Close(); } catch { }
        try { _tcp?.Stop(); } catch { }
        _udp = null;
        _tcp = null;
    }

    public void Dispose() => Stop();

    private static bool IsPrivateOrLoopback(IPAddress ip)
    {
        if (IPAddress.IsLoopback(ip)) return true;
        if (ip.IsIPv4MappedToIPv6) ip = ip.MapToIPv4();
        if (ip.AddressFamily != AddressFamily.InterNetwork) return false;
        var b = ip.GetAddressBytes();
        return b[0] == 10
            || (b[0] == 172 && b[1] >= 16 && b[1] <= 31)
            || (b[0] == 192 && b[1] == 168)
            || (b[0] == 169 && b[1] == 254);
    }

    private async Task RunDiscoveryAsync(CancellationToken ct)
    {
        try
        {
            _udp = new UdpClient(DiscoveryPort) { EnableBroadcast = true };
            while (!ct.IsCancellationRequested)
            {
                var res = await _udp.ReceiveAsync(ct).ConfigureAwait(false);
                if (!IsPrivateOrLoopback(res.RemoteEndPoint.Address)) continue;
                var msg = Encoding.UTF8.GetString(res.Buffer).Trim();
                if (!msg.StartsWith("KOVA_DISCOVER", StringComparison.Ordinal)) continue;

                var bounds = Screen.PrimaryScreen?.Bounds ?? new Rectangle(0, 0, 1920, 1080);
                var json = JsonSerializer.Serialize(new
                {
                    app = "kova",
                    name = _pcName,
                    port = StreamPort,
                    width = bounds.Width,
                    height = bounds.Height,
                });
                var bytes = Encoding.UTF8.GetBytes(json);
                await _udp.SendAsync(bytes, bytes.Length, res.RemoteEndPoint).ConfigureAwait(false);
            }
        }
        catch (OperationCanceledException) { }
        catch (Exception ex)
        {
            Log.Write($"Phone discovery loop stopped: {ex.Message}");
        }
    }

    private async Task RunTcpAsync(CancellationToken ct)
    {
        try
        {
            _tcp = new TcpListener(IPAddress.Any, StreamPort);
            _tcp.Start();
            Log.Write($"Phone Wi-Fi remote server listening on TCP {StreamPort} / UDP {DiscoveryPort}.");
            while (!ct.IsCancellationRequested)
            {
                var client = await _tcp.AcceptTcpClientAsync(ct).ConfigureAwait(false);
                if (client.Client.RemoteEndPoint is IPEndPoint ep && !IsPrivateOrLoopback(ep.Address))
                {
                    client.Close();
                    continue;
                }
                _ = Task.Run(() => HandleClientAsync(client, ct), ct);
            }
        }
        catch (OperationCanceledException) { }
        catch (Exception ex)
        {
            Log.Write($"Phone TCP server stopped: {ex.Message}");
        }
    }

    private async Task HandleClientAsync(TcpClient client, CancellationToken ct)
    {
        var remoteIp = (client.Client.RemoteEndPoint as IPEndPoint)?.Address.ToString();
        Interlocked.Increment(ref _connectedClients);
        PhoneConnectionChanged?.Invoke(true, remoteIp);
        Log.Write($"Phone connected over Wi-Fi from {remoteIp}.");

        using var linkedCts = CancellationTokenSource.CreateLinkedTokenSource(ct);
        var lct = linkedCts.Token;
        try
        {
            client.NoDelay = true;
            using var stream = client.GetStream();
            var writeLock = new SemaphoreSlim(1, 1);

            var bounds = Screen.PrimaryScreen?.Bounds ?? new Rectangle(0, 0, 1920, 1080);
            var hello = Encoding.UTF8.GetBytes(JsonSerializer.Serialize(new
            {
                app = "kova",
                name = _pcName,
                width = bounds.Width,
                height = bounds.Height,
            }));
            await WritePacketAsync(stream, writeLock, MsgHello, hello, lct).ConfigureAwait(false);

            var streamTask = Task.Run(() => StreamScreenAsync(stream, writeLock, lct), lct);
            await ReadCommandsAsync(stream, lct).ConfigureAwait(false);
            linkedCts.Cancel();
            try { await streamTask.ConfigureAwait(false); } catch { }
        }
        catch (OperationCanceledException) { }
        catch (Exception ex)
        {
            Log.Write($"Phone Wi-Fi session ended: {ex.Message}");
        }
        finally
        {
            client.Close();
            var remaining = Interlocked.Decrement(ref _connectedClients);
            PhoneConnectionChanged?.Invoke(remaining > 0, remaining > 0 ? remoteIp : null);
        }
    }

    private async Task StreamScreenAsync(NetworkStream stream, SemaphoreSlim writeLock, CancellationToken ct)
    {
        var jpegCodec = ImageCodecInfo.GetImageEncoders()
            .FirstOrDefault(c => c.FormatID == ImageFormat.Jpeg.Guid);
        using var encoderParams = new EncoderParameters(1);
        encoderParams.Param[0] = new EncoderParameter(System.Drawing.Imaging.Encoder.Quality, 62L);

        while (!ct.IsCancellationRequested)
        {
            var start = Environment.TickCount64;
            try
            {
                var bounds = Screen.PrimaryScreen?.Bounds ?? new Rectangle(0, 0, 1920, 1080);
                var targetW = Math.Min(1280, Math.Max(320, bounds.Width));
                var targetH = Math.Max(180, (int)Math.Round(bounds.Height * (targetW / (double)bounds.Width)));

                using var raw = new Bitmap(bounds.Width, bounds.Height, PixelFormat.Format24bppRgb);
                using (var g = Graphics.FromImage(raw))
                {
                    g.CopyFromScreen(bounds.Left, bounds.Top, 0, 0, bounds.Size, CopyPixelOperation.SourceCopy);
                }

                using var scaled = new Bitmap(targetW, targetH, PixelFormat.Format24bppRgb);
                using (var g2 = Graphics.FromImage(scaled))
                {
                    g2.InterpolationMode = InterpolationMode.Bilinear;
                    g2.DrawImage(raw, 0, 0, targetW, targetH);
                }

                using var ms = new MemoryStream(64 * 1024);
                ms.WriteByte((byte)(targetW >> 8));
                ms.WriteByte((byte)(targetW & 0xFF));
                ms.WriteByte((byte)(targetH >> 8));
                ms.WriteByte((byte)(targetH & 0xFF));
                if (jpegCodec is not null)
                    scaled.Save(ms, jpegCodec, encoderParams);
                else
                    scaled.Save(ms, ImageFormat.Jpeg);

                await WritePacketAsync(stream, writeLock, MsgFrame, ms.ToArray(), ct).ConfigureAwait(false);
            }
            catch (OperationCanceledException) { break; }
            catch (IOException) { break; }
            catch (Exception ex)
            {
                Log.Write($"Screen capture frame error: {ex.Message}");
            }

            var elapsed = (int)(Environment.TickCount64 - start);
            var wait = Math.Max(8, 45 - elapsed); // ~22 FPS smooth cap
            await Task.Delay(wait, ct).ConfigureAwait(false);
        }
    }

    private async Task ReadCommandsAsync(NetworkStream stream, CancellationToken ct)
    {
        var header = new byte[5];
        while (!ct.IsCancellationRequested)
        {
            if (!await ReadExactAsync(stream, header, ct).ConfigureAwait(false)) break;
            var type = header[0];
            var len = (header[1] << 24) | (header[2] << 16) | (header[3] << 8) | header[4];
            if (len < 0 || len > 32 * 1024 * 1024) break;
            var payload = len == 0 ? Array.Empty<byte>() : new byte[len];
            if (len > 0 && !await ReadExactAsync(stream, payload, ct).ConfigureAwait(false)) break;

            switch (type)
            {
                case CmdPointer when payload.Length >= 9:
                {
                    var nx = BitConverter.ToInt32(payload, 0) / 10000.0;
                    var ny = BitConverter.ToInt32(payload, 4) / 10000.0;
                    var action = payload[8];
                    _onPointer(Math.Clamp(nx, 0, 1), Math.Clamp(ny, 0, 1), action);
                    break;
                }
                case CmdRelMove when payload.Length >= 4:
                {
                    var dx = (short)((payload[0] << 8) | payload[1]);
                    var dy = (short)((payload[2] << 8) | payload[3]);
                    _onRelMove(dx, dy);
                    break;
                }
                case CmdScroll when payload.Length >= 2:
                {
                    var dy = (short)((payload[0] << 8) | payload[1]);
                    _onScroll(dy);
                    break;
                }
                case CmdText:
                {
                    var text = Encoding.UTF8.GetString(payload);
                    if (!string.IsNullOrEmpty(text)) _onText(text);
                    break;
                }
                case CmdAction:
                {
                    var act = Encoding.UTF8.GetString(payload);
                    if (!string.IsNullOrEmpty(act)) _onAction(act);
                    break;
                }
                case CmdFile when payload.Length >= 3:
                {
                    var nameLen = (payload[0] << 8) | payload[1];
                    if (nameLen > 0 && 2 + nameLen <= payload.Length)
                    {
                        var rawName = Encoding.UTF8.GetString(payload, 2, nameLen);
                        var safeName = Path.GetFileName(rawName);
                        if (string.IsNullOrWhiteSpace(safeName)) safeName = "kova-file.bin";
                        var dir = Path.Combine(
                            Environment.GetFolderPath(Environment.SpecialFolder.UserProfile),
                            "Downloads", "Kova");
                        Directory.CreateDirectory(dir);
                        var outPath = UniquePath(dir, safeName);
                        var fileBytes = payload.AsSpan(2 + nameLen).ToArray();
                        await File.WriteAllBytesAsync(outPath, fileBytes, ct).ConfigureAwait(false);
                        _onFileSaved(Path.GetFileName(outPath), outPath);
                    }
                    break;
                }
            }
        }
    }

    private static string UniquePath(string dir, string name)
    {
        var candidate = Path.Combine(dir, name);
        if (!File.Exists(candidate)) return candidate;
        var stem = Path.GetFileNameWithoutExtension(name);
        var ext = Path.GetExtension(name);
        for (var i = 2; i < 999; i++)
        {
            var next = Path.Combine(dir, $"{stem} ({i}){ext}");
            if (!File.Exists(next)) return next;
        }
        return Path.Combine(dir, $"{stem}-{DateTimeOffset.UtcNow.ToUnixTimeSeconds()}{ext}");
    }

    private static async Task WritePacketAsync(
        NetworkStream stream,
        SemaphoreSlim writeLock,
        byte type,
        byte[] payload,
        CancellationToken ct)
    {
        var header = new byte[5];
        header[0] = type;
        var len = payload.Length;
        header[1] = (byte)(len >> 24);
        header[2] = (byte)(len >> 16);
        header[3] = (byte)(len >> 8);
        header[4] = (byte)len;

        await writeLock.WaitAsync(ct).ConfigureAwait(false);
        try
        {
            await stream.WriteAsync(header, ct).ConfigureAwait(false);
            if (len > 0) await stream.WriteAsync(payload, ct).ConfigureAwait(false);
        }
        finally
        {
            writeLock.Release();
        }
    }

    private static async Task<bool> ReadExactAsync(NetworkStream stream, byte[] buf, CancellationToken ct)
    {
        var read = 0;
        while (read < buf.Length)
        {
            var n = await stream.ReadAsync(buf.AsMemory(read, buf.Length - read), ct).ConfigureAwait(false);
            if (n == 0) return false;
            read += n;
        }
        return true;
    }
}
