using System;
using System.Collections.Generic;
using System.IO;
using System.Media;
using System.Reflection;

namespace OrbitPC.Audio;

/// <summary>
/// Tactile synthesized &amp; mastered audio cues for Kova PC.
/// Plays asynchronously from in-memory WAV buffers with zero disk I/O after first load.
/// </summary>
public static class PcSounds
{
    public enum Cue
    {
        Connecting,
        Connected,
        Disconnected,
        Tap,
        Nav,
        Confirm,
        ToggleOn,
        ToggleOff,
        Sparkle,
        Ping,
        Cancel,
    }

    private const int SampleRate = 44100;
    private static readonly Dictionary<Cue, SoundPlayer> Players = new();
    private static readonly object Gate = new();

    public static bool Enabled { get; set; } = true;

    public static void Play(Cue cue)
    {
        if (!Enabled) return;

        try
        {
            PlayerFor(cue)?.Play();
        }
        catch
        {
            // A machine with no audio output device must never break the app.
        }
    }

    private static SoundPlayer? PlayerFor(Cue cue)
    {
        lock (Gate)
        {
            if (Players.TryGetValue(cue, out var existing)) return existing;

            var resourceName = cue switch
            {
                Cue.Connecting => "orbit_connecting.wav",
                Cue.Connected => "orbit_connected.wav",
                Cue.Disconnected => "orbit_disconnected.wav",
                _ => null,
            };

            MemoryStream? buffer = null;
            if (resourceName is not null)
            {
                using var stream = Assembly.GetExecutingAssembly().GetManifestResourceStream(resourceName);
                if (stream is not null)
                {
                    buffer = new MemoryStream();
                    stream.CopyTo(buffer);
                    buffer.Position = 0;
                }
            }

            buffer ??= BuildSynthWav(cue);

            var player = new SoundPlayer(buffer);
            try
            {
                player.Load();
            }
            catch
            {
                return null;
            }

            Players[cue] = player;
            return player;
        }
    }

    private static MemoryStream BuildSynthWav(Cue cue)
    {
        var samples = cue switch
        {
            Cue.Tap => RenderSweep(2100, 900.0, 440.0, 0.36, 3.0),
            Cue.Nav => RenderTwoTone(3400, 420.0, 680.0, 0.28),
            Cue.Confirm => RenderStep(6800, 587.33, 880.0, 0.34),
            Cue.ToggleOn => RenderSweep(4400, 523.25, 783.99, 0.32, 2.0),
            Cue.ToggleOff => RenderSweep(4000, 493.88, 293.66, 0.30, 2.0),
            Cue.Sparkle => RenderArp(8600, 783.99, 987.77, 1318.51, 0.28),
            Cue.Ping => RenderPing(13200, 1046.5, 0.34),
            Cue.Cancel => RenderSweep(5200, 260.0, 120.0, 0.36, 3.0),
            Cue.Connecting => RenderSweep(5000, 440.0, 660.0, 0.30, 2.0),
            Cue.Connected => RenderArp(11000, 523.25, 659.25, 783.99, 0.34),
            _ => RenderSweep(5200, 360.0, 180.0, 0.32, 2.5),
        };

        var ms = new MemoryStream(44 + samples.Length * 2);
        using (var bw = new BinaryWriter(ms, System.Text.Encoding.ASCII, leaveOpen: true))
        {
            bw.Write(new[] { 'R', 'I', 'F', 'F' });
            bw.Write(36 + samples.Length * 2);
            bw.Write(new[] { 'W', 'A', 'V', 'E', 'f', 'm', 't', ' ' });
            bw.Write(16);
            bw.Write((short)1);
            bw.Write((short)1);
            bw.Write(SampleRate);
            bw.Write(SampleRate * 2);
            bw.Write((short)2);
            bw.Write((short)16);
            bw.Write(new[] { 'd', 'a', 't', 'a' });
            bw.Write(samples.Length * 2);
            foreach (var s in samples) bw.Write(s);
        }
        ms.Position = 0;
        return ms;
    }

    private static short[] RenderSweep(int n, double f0, double f1, double gain, double curve)
    {
        var buf = new short[n];
        double phase = 0;
        for (var i = 0; i < n; i++)
        {
            var t = (double)i / n;
            var freq = f0 + (f1 - f0) * t;
            phase += freq / SampleRate;
            var env = Envelope(i, n, 45, curve);
            buf[i] = ClampSample(Math.Sin(phase * 2.0 * Math.PI) * env * gain);
        }
        return buf;
    }

    private static short[] RenderTwoTone(int n, double f0, double f1, double gain)
    {
        var buf = new short[n];
        double p1 = 0, p2 = 0;
        for (var i = 0; i < n; i++)
        {
            var t = (double)i / n;
            var f = f0 + (f1 - f0) * t;
            p1 += f / SampleRate;
            p2 += (f * 1.5) / SampleRate;
            var env = Envelope(i, n, 180, 2.0);
            var s = Math.Sin(p1 * 2.0 * Math.PI) * 0.72 + Math.Sin(p2 * 2.0 * Math.PI) * 0.28;
            buf[i] = ClampSample(s * env * gain);
        }
        return buf;
    }

    private static short[] RenderStep(int n, double fa, double fb, double gain)
    {
        var buf = new short[n];
        double p1 = 0, p2 = 0;
        var split = n / 3;
        for (var i = 0; i < n; i++)
        {
            var f = i < split ? fa : fb;
            p1 += f / SampleRate;
            p2 += (f * 2.0) / SampleRate;
            var li = i < split ? i : i - split;
            var ln = i < split ? split : n - split;
            var env = Envelope(li, ln, 70, 2.0);
            var s = Math.Sin(p1 * 2.0 * Math.PI) * 0.8 + Math.Sin(p2 * 2.0 * Math.PI) * 0.2;
            buf[i] = ClampSample(s * env * gain);
        }
        return buf;
    }

    private static short[] RenderArp(int n, double f1, double f2, double f3, double gain)
    {
        var buf = new short[n];
        double p1 = 0, p2 = 0;
        var s1 = n / 4;
        var s2 = n / 2;
        for (var i = 0; i < n; i++)
        {
            var f = i < s1 ? f1 : (i < s2 ? f2 : f3);
            p1 += f / SampleRate;
            p2 += (f * 2.0) / SampleRate;
            var env = Envelope(i, n, 90, 2.0);
            var s = Math.Sin(p1 * 2.0 * Math.PI) * 0.74 + Math.Sin(p2 * 2.0 * Math.PI) * 0.26;
            buf[i] = ClampSample(s * env * gain);
        }
        return buf;
    }

    private static short[] RenderPing(int n, double f, double gain)
    {
        var buf = new short[n];
        double p1 = 0, p2 = 0;
        for (var i = 0; i < n; i++)
        {
            p1 += f / SampleRate;
            p2 += (f * 2.0) / SampleRate;
            var env = Envelope(i, n, 60, 2.2);
            var s = Math.Sin(p1 * 2.0 * Math.PI) * 0.8 + Math.Sin(p2 * 2.0 * Math.PI) * 0.2;
            buf[i] = ClampSample(s * env * gain);
        }
        return buf;
    }

    private static double Envelope(int i, int n, int attack, double curve)
    {
        if (i < attack && attack > 0) return (double)i / attack;
        if (n <= attack) return 1.0;
        var d = 1.0 - (double)(i - attack) / (n - attack);
        if (d < 0.0) d = 0.0;
        return Math.Pow(d, curve);
    }

    private static short ClampSample(double v)
    {
        if (v > 0.95) v = 0.95;
        if (v < -0.95) v = -0.95;
        return (short)(v * 30000.0);
    }
}
