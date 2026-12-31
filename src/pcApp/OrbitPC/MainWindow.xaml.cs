using System.ComponentModel;
using System.Diagnostics;
using System.IO;
using System.Runtime.InteropServices;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Interop;
using System.Windows.Media;
using System.Windows.Media.Animation;
using System.Windows.Threading;
using OrbitPC.Ble;
using OrbitPC.Audio;
using OrbitPC.Config;
using OrbitPC.Controls;
using OrbitPC.Input;
using OrbitPC.Lan;
using OrbitPC.Windows;
using Brush = System.Windows.Media.Brush;
using LinkState = OrbitPC.Ble.LinkState;

namespace OrbitPC;

public partial class MainWindow : Window
{
    private static System.Windows.Media.Color ParseColor(string hex) =>
        (System.Windows.Media.Color)System.Windows.Media.ColorConverter.ConvertFromString(hex);

    private static readonly Brush GoodBrush =
        new SolidColorBrush(ParseColor(BeaconTokens.SuccessHex));
    private static readonly Brush ErrorBrush =
        new SolidColorBrush(ParseColor(BeaconTokens.DangerHex));
    private static readonly Brush WarnBrush =
        new SolidColorBrush(ParseColor(BeaconTokens.WarningHex));

    private Brush _goodSoftBrush =
        new SolidColorBrush(System.Windows.Media.Color.FromRgb(0x13, 0x2E, 0x1D));
    private Brush _mutedBrush =
        new SolidColorBrush(ParseColor(BeaconTokens.Dark.TextSecondary));
    private Brush _errorSoftBrush =
        new SolidColorBrush(System.Windows.Media.Color.FromRgb(0x3A, 0x16, 0x1A));
    private Brush _surfaceVariantBrush =
        new SolidColorBrush(ParseColor(BeaconTokens.Dark.SurfaceMuted));
    private Brush _pillIdleBrush =
        new SolidColorBrush(ParseColor(BeaconTokens.Dark.SurfaceMuted));
    private Brush _pillIdleBorderBrush =
        new SolidColorBrush(ParseColor(BeaconTokens.Dark.Hairline));

    // Kova Pearl & Ice (Dark) / Pearl & Gold (Light) runtime accent brushes
    private Brush _accentBrush =
        new SolidColorBrush(ParseColor(BeaconTokens.Dark.Accent));
    private Brush _accentSoftBrush =
        new SolidColorBrush(ParseColor(BeaconTokens.Dark.AccentSoft));
    private bool _isDarkTheme = true;
    private int? _lastBattery;

    private readonly ConfigStore _store;
    private readonly OrbitConfig _config;
    private readonly BleClient _ble = new();
    private readonly PairingService _pairing = new();
    private readonly InputController _input = new();
    private readonly WindowController _window = new();
    private readonly PcAppRegistry _apps = new();
    private readonly CommandRouter _router;
    private readonly TextTransferService _textTransfer;
    private readonly LanStore _lanStore;
    private readonly LanServer _lan;
    private readonly PhoneDesktopServer _phoneServer;
    private readonly PcMediaWatcher _media = new();
    private readonly string _controllerId;
    private readonly DispatcherTimer _noticeTimer = new() { Interval = TimeSpan.FromSeconds(4) };
    private int _appsSession = 1;
    private bool _busy;
    private bool _started;
    private double _padX = 0.5;
    private double _padY = 0.5;
    private bool _touchSeen;
    private LinkState _lastStatus = LinkState.NotPaired;
    private string? _activeActionId;
    private bool _watchActionBusy;
    private bool _watchMuted;
    private bool _findPhoneOn;
    private bool _lanWasConnected;
    private string _pcName;

    public MainWindow(ConfigStore store, OrbitConfig config)
    {
        _store = store;
        _config = config;
        _pcName = DeviceNameRules.Display(_config.PcName, Environment.MachineName);
        InitializeComponent();

        _router = new CommandRouter(
            playPause: () => _input.MediaKey(PcCommands.MediaPlayPause),
            next: () => _input.MediaKey(PcCommands.MediaNext),
            previous: () => _input.MediaKey(PcCommands.MediaPrev),
            closeAll: _window.CloseAll,
            minimizeAll: _window.MinimizeAll,
            lockPc: _window.Lock,
            getApps: () => _ = SendPcAppsAsync(),
            openApp: id => _apps.Launch(id),
            findPc: BringToFrontForWatch);

        _textTransfer = new TextTransferService(
            classifyFocus: UiaFocus.ClassifyFocused,
            typeText: _input.TypeText,
            copyText: CopyToClipboard,
            status: OnTextStatus);

        var lanRoot = Path.Combine(
            Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
            "Kova");
        _controllerId = LoadControllerId(Path.Combine(lanRoot, "controller.id"));
        _lanStore = new LanStore(Path.Combine(lanRoot, "lan.json"));
        _lan = new LanServer(
            _lanStore,
            onCommand: command => Dispatcher.BeginInvoke(new Action(() =>
            {
                if (command.StartsWith("theme:", StringComparison.OrdinalIgnoreCase))
                {
                    ApplyWatchTheme(command["theme:".Length..]);
                    return;
                }
                if (!_router.Handle(command)) Log.Write($"Unknown LAN command: {command}");
            })),
            onText: text => Dispatcher.BeginInvoke(new Action(() => _textTransfer.Deliver(text))),
            onAppsRequested: () => _ = SendPcAppsAsync());
        _lan.UpdatePcName(_pcName);
        _lan.StatusChanged += status =>
            Dispatcher.BeginInvoke(new Action(() => UpdateLanStatus(status)));
        _lan.WatchActionAckReceived += ack => Dispatcher.BeginInvoke(new Action(() =>
        {
            if (ack.Id == _activeActionId) return;
            ApplyWatchActionAck(ack, late: true);
        }));
        _lan.FileReceived += file => Dispatcher.BeginInvoke(new Action(() =>
        {
            SetFileRelayState($"Saved {file.Meta.Name} from the watch.", GoodBrush);
            Notice($"Saved {file.Meta.Name} to Downloads.");
        }));
        _phoneServer = new PhoneDesktopServer(
            _pcName,
            onPointer: (nx, ny, act) =>
            {
                _input.MoveAbsolute((int)Math.Round(nx * 65535), (int)Math.Round(ny * 65535));
                if (act == 0) return;
                _ = Task.Run(async () =>
                {
                    await Task.Delay(8).ConfigureAwait(false);
                    switch (act)
                    {
                        case 1: _input.Click(false); break;
                        case 2: _input.Click(true, bypassGuard: true); break;
                        case 3: _input.MouseButton(false, true); break;
                        case 4: _input.MouseButton(false, false); break;
                        case 5:
                            _input.Click(false);
                            await Task.Delay(95).ConfigureAwait(false);
                            _input.Click(false);
                            break;
                    }
                });
            },
            onRelMove: (dx, dy) => _input.MoveRelative(dx, dy),
            onScroll: dy => _input.Wheel(dy),
            onText: text => Dispatcher.BeginInvoke(new Action(() => _textTransfer.Deliver(text))),
            onAction: act => Dispatcher.BeginInvoke(new Action(() => HandlePhoneRemoteAction(act))),
            onFileSaved: (name, _) => Dispatcher.BeginInvoke(new Action(() =>
            {
                PcSounds.Play(PcSounds.Cue.Connected);
                Notice($"Received {name} from Phone -> Downloads.");
            })));
        _phoneServer.PhoneConnectionChanged += (connected, ip) =>
            Dispatcher.BeginInvoke(new Action(() =>
            {
                SuperDeviceStage?.UpdatePhoneState(connected || _lan.Status.Connected, connected ? $"Wi-Fi · {ip}" : null);
                if (connected)
                {
                    PcSounds.Play(PcSounds.Cue.Connected);
                    Notice($"Phone connected over Wi-Fi ({ip}).");
                }
            }));
        _media.Changed += info =>
            Dispatcher.BeginInvoke(new Action(() => PublishNowPlaying(info)));

        AutostartCheck.IsChecked = Autostart.IsEnabled();
        PcSounds.Enabled = _config.PcSounds;
        PcSoundCheck.IsChecked = _config.PcSounds;
        _input.RightClickGuard = _config.RightClickGuard;
        RightClickGuardCheck.IsChecked = _config.RightClickGuard;
        UpdateHeaderSoundPill();
        SuperDeviceStage.SetPcName(_pcName);
        SuperDeviceStage.SatelliteActivated += OnSuperDeviceSatelliteActivated;
        UpdateSensitivityPills(_config.Paired ? _config.Sensitivity : -1);

        // Global SFX hook on every interactive control + responsive window adaptation
        AddHandler(System.Windows.Controls.Primitives.ButtonBase.ClickEvent,
            new RoutedEventHandler(OnAnyControlClick), handledEventsToo: true);
        SizeChanged += OnWindowSizeChanged;
        PcNameBox.Text = _pcName;
        HeroPcText.Text = $"This PC · {_pcName}";
        SuperDeviceStage.SetPcName(_pcName);
        SensitivityText.Text = SensitivityName(_config.Sensitivity);
        UpdateSensitivityPills(_config.Sensitivity);
        WatchNameText.Text = _config.WatchName ?? "No watch paired";
        WatchNameText.ToolTip = _config.WatchName;
        LastSeenText.Text = _config.Paired ? "Waiting for the watch." : "Pair your watch to begin.";

        _ble.StateChanged += state =>
        {
            if (state == LinkState.Connected)
            {
                _ = SendPcAppsAsync();
                _ = SendNowPlayingBleAsync();
            }
            else
            {
                _input.ReleaseButtons();
                _textTransfer.CancelCurrent();
            }
            Dispatcher.BeginInvoke(new Action(() => UpdateStatus(state)));
        };
        _ble.MouseReceived += (dx, dy) =>
        {
            _input.MoveRelative(dx, dy);
            Dispatcher.BeginInvoke(new Action(() => PulseTouchpad(dx, dy)));
        };
        _ble.ClickReceived += right => _input.Click(right);
        _ble.AbsoluteMouseReceived += (x, y) => _input.MoveAbsolute(x, y);
        _ble.MouseButtonReceived += (right, down) => _input.MouseButton(right, down);
        _ble.WheelReceived += delta => _input.Wheel(delta);
        _ble.TextChunkReceived += chunk =>
            Dispatcher.BeginInvoke(new Action(() => _textTransfer.OnTextChunk(chunk)));
        _ble.CommandReceived += command => Dispatcher.BeginInvoke(new Action(() =>
        {
            if (command.StartsWith("theme:", StringComparison.OrdinalIgnoreCase))
            {
                ApplyWatchTheme(command["theme:".Length..]);
                return;
            }
            if (!_router.Handle(command)) Log.Write($"Unknown PC command: {command}");
        }));
        _ble.Heartbeat += (sensitivity, battery, charging) =>
            Dispatcher.BeginInvoke(new Action(() => OnHeartbeat(sensitivity, battery, charging)));
        _ble.WatchNameLearned += name =>
            Dispatcher.BeginInvoke(new Action(() => OnWatchNameLearned(name)));
        _ble.PairRejected += () =>
            Dispatcher.BeginInvoke(new Action(() => _ = HandlePairRejectedAsync()));
        _pairing.CodeReceived += code => Dispatcher.BeginInvoke(new Action(() =>
        {
            PairCodeText.Text = $"{code:000000}";
            PairCodePanel.Visibility = Visibility.Visible;
            PairNoticeText.Text = "Confirm this code on your watch.";
        }));
        _router.CloseAllCompleted += count => Notice($"Closed {count} window(s).");

        _noticeTimer.Tick += (_, _) =>
        {
            _noticeTimer.Stop();
            NoticeText.Visibility = Visibility.Collapsed;
        };

        Loaded += MainWindow_Loaded;
        SourceInitialized += (_, _) => EnableImmersiveDarkTitleBar();
        UpdatePairingVisibility();
        UpdateStatus(_ble.State);
    }

    [DllImport("dwmapi.dll", PreserveSig = true)]
    private static extern int DwmSetWindowAttribute(IntPtr hwnd, int attr, ref int attrValue, int attrSize);

    [DllImport("user32.dll")]
    private static extern IntPtr MonitorFromWindow(IntPtr hwnd, uint dwFlags);

    [DllImport("user32.dll", CharSet = CharSet.Auto)]
    private static extern bool GetMonitorInfo(IntPtr hMonitor, ref MONITORINFO lpmi);

    [StructLayout(LayoutKind.Sequential)]
    private struct POINT { public int X; public int Y; }

    [StructLayout(LayoutKind.Sequential)]
    private struct MINMAXINFO
    {
        public POINT ptReserved;
        public POINT ptMaxSize;
        public POINT ptMaxPosition;
        public POINT ptMinTrackSize;
        public POINT ptMaxTrackSize;
    }

    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Auto)]
    private struct MONITORINFO
    {
        public int cbSize;
        public RECT rcMonitor;
        public RECT rcWork;
        public uint dwFlags;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct RECT { public int Left, Top, Right, Bottom; }

    private void EnableImmersiveDarkTitleBar()
    {
        try
        {
            var hwnd = new WindowInteropHelper(this).Handle;
            if (hwnd == IntPtr.Zero) return;
            var useDark = 1;
            DwmSetWindowAttribute(hwnd, 20, ref useDark, sizeof(int));
            HwndSource.FromHwnd(hwnd)?.AddHook(WindowProc);
        }
        catch
        {
            // Older Windows builds silently fall back to standard border chrome.
        }
    }

    private IntPtr WindowProc(IntPtr hwnd, int msg, IntPtr wParam, IntPtr lParam, ref bool handled)
    {
        const int WM_GETMINMAXINFO = 0x0024;
        if (msg == WM_GETMINMAXINFO && lParam != IntPtr.Zero)
        {
            var mmi = Marshal.PtrToStructure<MINMAXINFO>(lParam);
            var monitor = MonitorFromWindow(hwnd, 0x00000002 /* MONITOR_DEFAULTTONEAREST */);
            if (monitor != IntPtr.Zero)
            {
                var info = new MONITORINFO { cbSize = Marshal.SizeOf<MONITORINFO>() };
                if (GetMonitorInfo(monitor, ref info))
                {
                    mmi.ptMaxPosition.X = Math.Abs(info.rcWork.Left - info.rcMonitor.Left);
                    mmi.ptMaxPosition.Y = Math.Abs(info.rcWork.Top - info.rcMonitor.Top);
                    mmi.ptMaxSize.X = Math.Abs(info.rcWork.Right - info.rcWork.Left);
                    mmi.ptMaxSize.Y = Math.Abs(info.rcWork.Bottom - info.rcWork.Top);
                    Marshal.StructureToPtr(mmi, lParam, true);
                    handled = true;
                }
            }
        }
        return IntPtr.Zero;
    }

    private void HeaderTheme_Click(object sender, RoutedEventArgs e)
    {
        _isDarkTheme = !_isDarkTheme;
        ApplyBeaconTheme(_isDarkTheme);
        Notice(_isDarkTheme
            ? $"Switched to {BeaconTokens.Dark.Name} (Dark)."
            : $"Switched to {BeaconTokens.Light.Name} (Light).");
    }

    private void ApplyBeaconTheme(bool isDark)
    {
        var bgPrimary = ParseColor(isDark ? BeaconTokens.Dark.BgPrimary : BeaconTokens.Light.BgPrimary);
        var bgElevated = ParseColor(isDark ? BeaconTokens.Dark.BgElevated : BeaconTokens.Light.BgElevated);
        var surface = ParseColor(isDark ? BeaconTokens.Dark.Surface : BeaconTokens.Light.Surface);
        var surfaceMuted = ParseColor(isDark ? BeaconTokens.Dark.SurfaceMuted : BeaconTokens.Light.SurfaceMuted);
        var primary = ParseColor(isDark ? BeaconTokens.Dark.Primary : BeaconTokens.Light.Primary);
        var primaryInk = ParseColor(isDark ? BeaconTokens.Dark.PrimaryInk : BeaconTokens.Light.PrimaryInk);
        var accent = ParseColor(isDark ? BeaconTokens.Dark.Accent : BeaconTokens.Light.Accent);
        var accentGlow = ParseColor(isDark ? BeaconTokens.Dark.AccentGlow : BeaconTokens.Light.AccentGlow);
        var accentSoft = ParseColor(isDark ? BeaconTokens.Dark.AccentSoft : BeaconTokens.Light.AccentSoft);
        var accentInk = ParseColor(isDark ? BeaconTokens.Dark.AccentInk : BeaconTokens.Light.AccentInk);
        var textPrimary = ParseColor(isDark ? BeaconTokens.Dark.TextPrimary : BeaconTokens.Light.TextPrimary);
        var textSecondary = ParseColor(isDark ? BeaconTokens.Dark.TextSecondary : BeaconTokens.Light.TextSecondary);
        var hairline = ParseColor(isDark ? BeaconTokens.Dark.Hairline : BeaconTokens.Light.Hairline);
        var specularRim = ParseColor(isDark ? BeaconTokens.Dark.SpecularRim : BeaconTokens.Light.SpecularRim);

        var accentPressed = isDark
            ? System.Windows.Media.Color.FromRgb(0x38, 0xBD, 0xF8)
            : System.Windows.Media.Color.FromRgb(0x9A, 0x74, 0x30);
        var chromeColor = System.Windows.Media.Color.FromArgb(0xE0, bgElevated.R, bgElevated.G, bgElevated.B);
        var controlHover = isDark
            ? System.Windows.Media.Color.FromRgb(0x1D, 0x24, 0x30)
            : System.Windows.Media.Color.FromRgb(0xE4, 0xDE, 0xD2);
        var controlPressed = isDark
            ? System.Windows.Media.Color.FromRgb(0x13, 0x18, 0x22)
            : System.Windows.Media.Color.FromRgb(0xDA, 0xD3, 0xC5);
        var scrollThumb = isDark
            ? System.Windows.Media.Color.FromRgb(0x26, 0x30, 0x42)
            : System.Windows.Media.Color.FromRgb(0xC8, 0xC1, 0xB4);
        var scrollHover = isDark
            ? System.Windows.Media.Color.FromRgb(0x3A, 0x49, 0x63)
            : System.Windows.Media.Color.FromRgb(0xA8, 0x9F, 0x91);

        var dict = System.Windows.Application.Current.Resources;
        dict["BackgroundColor"] = bgPrimary;
        dict["ElevatedColor"] = bgElevated;
        dict["SurfaceColor"] = surface;
        dict["SurfaceVariantColor"] = surfaceMuted;
        dict["TextColor"] = textPrimary;
        dict["MutedColor"] = textSecondary;
        dict["PrimaryColor"] = primary;
        dict["PrimaryInkColor"] = primaryInk;
        dict["AccentColor"] = accent;
        dict["AccentHoverColor"] = accentGlow;
        dict["AccentPressedColor"] = accentPressed;
        dict["AccentSoftColor"] = accentSoft;
        dict["AccentInkColor"] = accentInk;
        dict["WindowsColor"] = accent;
        dict["LineColor"] = hairline;
        dict["SpecularRimColor"] = specularRim;

        dict["BackgroundBrush"] = new SolidColorBrush(bgPrimary);
        dict["ElevatedBrush"] = new SolidColorBrush(bgElevated);
        dict["SurfaceBrush"] = new SolidColorBrush(surface);
        dict["SurfaceVariantBrush"] = new SolidColorBrush(surfaceMuted);
        dict["TextBrush"] = new SolidColorBrush(textPrimary);
        dict["MutedBrush"] = new SolidColorBrush(textSecondary);
        dict["PrimaryBrush"] = new SolidColorBrush(primary);
        dict["PrimaryInkBrush"] = new SolidColorBrush(primaryInk);
        dict["WindowsBrush"] = new SolidColorBrush(accent);
        dict["AccentBrush"] = new SolidColorBrush(accent);
        dict["AccentHoverBrush"] = new SolidColorBrush(accentGlow);
        dict["AccentPressedBrush"] = new SolidColorBrush(accentPressed);
        dict["AccentInkBrush"] = new SolidColorBrush(accentInk);
        dict["AccentSoftBrush"] = new SolidColorBrush(accentSoft);
        dict["AccentBorderBrush"] = new SolidColorBrush(System.Windows.Media.Color.FromArgb(0x55, accent.R, accent.G, accent.B));
        dict["SelectedItemBrush"] = new SolidColorBrush(accentSoft);
        dict["SelectedItemBorderBrush"] = new SolidColorBrush(accent);
        dict["LineBrush"] = new SolidColorBrush(hairline);
        dict["GlassRimBrush"] = new SolidColorBrush(isDark ? specularRim : hairline);
        dict["GlassChromeBrush"] = new SolidColorBrush(chromeColor);
        dict["ControlHoverBrush"] = new SolidColorBrush(controlHover);
        dict["ControlPressedBrush"] = new SolidColorBrush(controlPressed);
        dict["SwitchThumbIdleBrush"] = new SolidColorBrush(textSecondary);
        dict["ScrollThumbBrush"] = new SolidColorBrush(scrollThumb);
        dict["ScrollThumbHoverBrush"] = new SolidColorBrush(scrollHover);

        dict["WindowBackgroundBrush"] = new LinearGradientBrush(
            new GradientStopCollection
            {
                new GradientStop(bgElevated, 0),
                new GradientStop(bgPrimary, 0.45),
                new GradientStop(bgPrimary, 1),
            },
            new System.Windows.Point(0, 0),
            new System.Windows.Point(0, 1));

        dict["HeroGlowBrush"] = new LinearGradientBrush(
            new GradientStopCollection
            {
                new GradientStop(accentSoft, 0),
                new GradientStop(surface, 0.6),
                new GradientStop(bgElevated, 1),
            },
            new System.Windows.Point(0, 0),
            new System.Windows.Point(1, 1));

        _accentBrush = new SolidColorBrush(accent);
        _accentSoftBrush = new SolidColorBrush(accentSoft);
        _mutedBrush = new SolidColorBrush(textSecondary);
        _surfaceVariantBrush = new SolidColorBrush(surfaceMuted);
        _pillIdleBrush = new SolidColorBrush(surfaceMuted);
        _pillIdleBorderBrush = new SolidColorBrush(hairline);
        _goodSoftBrush = new SolidColorBrush(isDark
            ? System.Windows.Media.Color.FromRgb(0x13, 0x2E, 0x1D)
            : System.Windows.Media.Color.FromRgb(0xE6, 0xF7, 0xEC));
        _errorSoftBrush = new SolidColorBrush(isDark
            ? System.Windows.Media.Color.FromRgb(0x3A, 0x16, 0x1A)
            : System.Windows.Media.Color.FromRgb(0xFD, 0xEB, 0xEA));

        SuperDeviceStage?.SetTheme(isDark);

        if (HeaderThemeText is not null)
            HeaderThemeText.Text = isDark ? BeaconTokens.Dark.Name : BeaconTokens.Light.Name;
        if (ThemeCardTitleText is not null)
            ThemeCardTitleText.Text = $"{BeaconTokens.AppName} · {(isDark ? BeaconTokens.Dark.Name : BeaconTokens.Light.Name)}";
        if (ThemeHexText is not null)
            ThemeHexText.Text = isDark ? BeaconTokens.Dark.Accent : BeaconTokens.Light.Accent;
        if (SettingsThemeButton is not null)
            SettingsThemeButton.Content = isDark ? "Switch to Light" : "Switch to Dark";

        UpdateStatus(_ble.State);
        UpdateSensitivityPills(_config.Paired ? _config.Sensitivity : -1);
    }

    private void ApplyWatchTheme(string themeName)
    {
        var (primary, hover, soft) = themeName.Trim().ToUpperInvariant() switch
        {
            "AMBER" or "COBALT" => (
                System.Windows.Media.Color.FromRgb(0x3B, 0x82, 0xF6),
                System.Windows.Media.Color.FromRgb(0x60, 0xA5, 0xFA),
                System.Windows.Media.Color.FromRgb(0x10, 0x20, 0x42)),
            "TEAL" or "EMERALD" => (
                System.Windows.Media.Color.FromRgb(0x10, 0xB9, 0x81),
                System.Windows.Media.Color.FromRgb(0x34, 0xD3, 0x99),
                System.Windows.Media.Color.FromRgb(0x0C, 0x26, 0x1D)),
            "PINK" or "ROSE" => (
                System.Windows.Media.Color.FromRgb(0xFB, 0x71, 0x85),
                System.Windows.Media.Color.FromRgb(0xFD, 0xA4, 0xAF),
                System.Windows.Media.Color.FromRgb(0x2D, 0x12, 0x1B)),
            _ => (
                System.Windows.Media.Color.FromRgb(0x63, 0x66, 0xF1),
                System.Windows.Media.Color.FromRgb(0x81, 0x8C, 0xF8),
                System.Windows.Media.Color.FromRgb(0x1A, 0x1D, 0x3B)),
        };

        Resources["AccentBrush"] = new SolidColorBrush(primary);
        Resources["AccentHoverBrush"] = new SolidColorBrush(hover);
        Resources["AccentSoftBrush"] = new SolidColorBrush(soft);
        Resources["SelectedItemBorderBrush"] = new SolidColorBrush(primary);
        Resources["AccentBorderBrush"] = new SolidColorBrush(
            System.Windows.Media.Color.FromArgb(0x55, primary.R, primary.G, primary.B));
    }

    public event Action? HiddenToTray;

    public async Task StopBleAsync()
    {
        try
        {
            _textTransfer.CancelCurrent();
            _input.ReleaseButtons();
            await _ble.StopAsync();
        }
        catch (Exception ex)
        {
            Log.Write($"BLE stop failed: {ex.Message}");
        }
    }

    public void ShowPairing()
    {
        Show();
        WindowState = WindowState.Normal;
        Activate();
        ShowConnectTab();
        Dispatcher.BeginInvoke(new Action(() =>
        {
            if (_config.Paired)
            {
                PairedSummaryCard.BringIntoView();
                PairScanButton.Focus();
                return;
            }
            PairingCard.BringIntoView();
            PairScanButton.Focus();
        }), DispatcherPriority.Loaded);
    }

    private void ShowConnectTab()
    {
        if (ConnectTab is null) return;
        ConnectTab.IsChecked = true;
        if (ControlTabPanel is null) return;
        ControlTabPanel.Visibility = Visibility.Collapsed;
        SettingsTabPanel.Visibility = Visibility.Collapsed;
        ConnectTabPanel.Visibility = Visibility.Visible;
    }

    private void OpenConnect_Click(object sender, RoutedEventArgs e) => ShowConnectTab();

    private void Tab_Checked(object sender, RoutedEventArgs e)
    {
        if (ControlTabPanel is null || ConnectTabPanel is null || SettingsTabPanel is null) return;
        var tag = (sender as FrameworkElement)?.Tag as string;
        ControlTabPanel.Visibility = tag == "control" ? Visibility.Visible : Visibility.Collapsed;
        ConnectTabPanel.Visibility = tag == "connect" ? Visibility.Visible : Visibility.Collapsed;
        SettingsTabPanel.Visibility = tag == "settings" ? Visibility.Visible : Visibility.Collapsed;
        if (HeaderSubtitleTag is not null)
        {
            HeaderSubtitleTag.Text = tag switch
            {
                "connect" => "Devices",
                "settings" => "Settings",
                _ => "Control Center",
            };
        }

        var (content, transform) = tag switch
        {
            "connect" => (ConnectTabContent, ConnectRevealTransform),
            "settings" => (SettingsTabContent, SettingsRevealTransform),
            _ => (ControlTabContent, ControlRevealTransform),
        };
        RevealTabContent(content, transform);
    }

    private static void RevealTabContent(UIElement content, TranslateTransform transform)
    {
        if (!SystemParameters.ClientAreaAnimation)
        {
            content.Opacity = 1;
            transform.Y = 0;
            return;
        }

        var ease = new CubicEase { EasingMode = EasingMode.EaseOut };
        var fade = new DoubleAnimation(0.0, 1.0, TimeSpan.FromMilliseconds(220)) { EasingFunction = ease };
        var slide = new DoubleAnimation(12.0, 0.0, TimeSpan.FromMilliseconds(220)) { EasingFunction = ease };
        content.BeginAnimation(OpacityProperty, fade);
        transform.BeginAnimation(TranslateTransform.YProperty, slide);
    }

    private void PulseTouchpad(double dx, double dy)
    {
        var width = TouchPad.ActualWidth;
        var height = TouchPad.ActualHeight;
        if (width <= 16 || height <= 16) return;
        _padX = (_padX + (dx * 1.7 / width)) % 1.0;
        if (_padX < 0) _padX += 1.0;
        _padY = (_padY + (dy * 1.7 / height)) % 1.0;
        if (_padY < 0) _padY += 1.0;
        PlaceTouchDot();
        TouchDot.Opacity = 1;
        if (!_touchSeen)
        {
            _touchSeen = true;
            TouchActivityText.Text = "Live watch input";
        }
    }

    private void PlaceTouchDot()
    {
        if (TouchPad is null || TouchDot is null) return;
        var width = TouchPad.ActualWidth;
        var height = TouchPad.ActualHeight;
        if (width <= 16 || height <= 16) return;
        Canvas.SetLeft(TouchDot, Math.Clamp((_padX * width) - (TouchDot.Width / 2), 2, width - TouchDot.Width - 2));
        Canvas.SetTop(TouchDot, Math.Clamp((_padY * height) - (TouchDot.Height / 2), 2, height - TouchDot.Height - 2));
    }

    private async void MainWindow_Loaded(object sender, RoutedEventArgs e) =>
        await BeginStartupAsync();

    /// <summary>
    /// Starts BLE and the LAN server. Called from <see cref="MainWindow_Loaded"/> when the
    /// window is shown, and directly from <c>App</c> when Kova starts straight to the tray.
    /// A tray-only start never raises Loaded, so autostart used to sit in the tray with no
    /// Bluetooth and no LAN listener until someone opened the window — meaning the watch
    /// could not reach the PC after a reboot even though Kova was "running".
    /// </summary>
    public async Task BeginStartupAsync()
    {
        if (_started) return;
        _started = true;
        try
        {
            await _ble.StartAsync(_config.TokenHex, _config.WatchName, _pcName);
        }
        catch (Exception ex)
        {
            Log.Write($"BLE start failed: {ex.Message}");
            Notice("Bluetooth failed to start.");
        }

        _lan.Start();
        _phoneServer.Start();
        SuperDeviceStage?.UpdatePhoneState(_lan.Status.Connected || _phoneServer.HasPhoneConnected, null);
        UpdateLanStatus(_lan.Status);
        _media.Start();
        PublishNowPlaying(_media.Current);
        PlaceTouchDot();
    }

    protected override void OnClosing(CancelEventArgs e)
    {
        if (!App.IsQuitting)
        {
            e.Cancel = true;
            HideToTray();
        }
        else
        {
            _media.Dispose();
            _phoneServer.Dispose();
            _lan.Dispose();
        }

        base.OnClosing(e);
    }

    private void UpdateStatus(LinkState state)
    {
        PlayStatusCue(state);

        var (text, foreground, background) = state switch
        {
            LinkState.Connected => ("Connected", GoodBrush, _goodSoftBrush),
            LinkState.Connecting => ("Connecting", _accentBrush, _accentSoftBrush),
            LinkState.Disconnected => ("Disconnected", ErrorBrush, _errorSoftBrush),
            _ => ("Not paired", _mutedBrush, _surfaceVariantBrush),
        };

        StatusPill.Background = background;
        StatusPill.BorderBrush = foreground;
        StatusText.Foreground = foreground;
        StatusText.Text = text;
        StatusDot.Fill = foreground;
        ConnectionStateText.Foreground = state == LinkState.NotPaired ? _mutedBrush : foreground;
        ConnectionStateText.Text = state switch
        {
            LinkState.Connected => "Connected and ready for input.",
            LinkState.Connecting => "Connecting to your watch…",
            LinkState.Disconnected => "Connection lost. Waiting for the watch.",
            _ => "Pair your watch to begin.",
        };

        var connected = state == LinkState.Connected;
        PrevButton.IsEnabled = connected;
        PlayButton.IsEnabled = connected;
        NextButton.IsEnabled = connected;
        CloseAllButton.IsEnabled = connected;
        MinimizeAllButton.IsEnabled = connected;
        LockButton.IsEnabled = connected;
        UpdateEcosystemButtons();

        if (!connected)
        {
            _touchSeen = false;
            _padX = 0.5;
            _padY = 0.5;
            if (TouchActivityText is not null)
            {
                TouchActivityText.Text = "Waiting for watch input";
                TouchDot.Opacity = 0.35;
                PlaceTouchDot();
            }
        }
        else if (!_touchSeen && TouchActivityText is not null)
        {
            TouchActivityText.Text = "Ready for input";
        }

        WatchNameText.Text = _config.WatchName ?? "No watch paired";
        if (state == LinkState.Connected) LastSeenText.Text = "Last seen just now";
        else if (_config.Paired) LastSeenText.Text = "Waiting for the watch.";
        else LastSeenText.Text = "Pair your watch to begin.";

        if (_config.Paired)
        {
            SensitivityText.Text = SensitivityName(_config.Sensitivity);
            UpdateSensitivityPills(_config.Sensitivity);
        }
        else
        {
            _lastBattery = null;
            SensitivityText.Text = "—";
            UpdateSensitivityPills(-1);
            ResetBattery();
        }

        SuperDeviceStage?.UpdateWatchState(state, _config.WatchName, _lastBattery);
    }

    private void OnHeartbeat(int sensitivity, int battery, bool charging)
    {
        var level = Math.Clamp(battery, 0, 100);
        _lastBattery = level;
        BatteryText.Text = $"{level}%";
        BatteryStateText.Text = charging ? "Charging" : "";
        BatteryStateText.Visibility = charging ? Visibility.Visible : Visibility.Collapsed;
        BatteryFill.Width = Math.Round(120.0 * level / 100.0);
        BatteryFill.Background = level <= 15 ? ErrorBrush : level <= 30 ? WarnBrush : GoodBrush;
        SensitivityText.Text = SensitivityName(sensitivity);
        UpdateSensitivityPills(sensitivity);
        LastSeenText.Text = $"Last seen {DateTime.Now:HH:mm:ss}";
        SuperDeviceStage?.UpdateWatchState(_ble.State, _config.WatchName, level);

        if (_config.Sensitivity != sensitivity)
        {
            _config.Sensitivity = sensitivity;
            _store.Save(_config);
        }
    }

    private void UpdateSensitivityPills(int level)
    {
        SetPill(SensSlowPill, SensSlowText, level == 0);
        SetPill(SensNormalPill, SensNormalText, level == 1);
        SetPill(SensFastPill, SensFastText, level == 2);
    }

    private void SetPill(Border pill, TextBlock label, bool active)
    {
        pill.Background = active ? _accentSoftBrush : _pillIdleBrush;
        pill.BorderBrush = active ? _accentBrush : _pillIdleBorderBrush;
        label.Foreground = active ? _accentBrush : _mutedBrush;
        label.FontWeight = active ? FontWeights.SemiBold : FontWeights.Normal;
    }

    private void StatusPill_Click(object sender, MouseButtonEventArgs e)
    {
        PcSounds.Play(PcSounds.Cue.Nav);
        var open = DiagnosticsDrawer.Visibility != Visibility.Visible;
        DiagnosticsDrawer.Visibility = open ? Visibility.Visible : Visibility.Collapsed;
        if (open) RefreshDiagnostics();
    }

    private void RefreshDiagnostics_Click(object sender, RoutedEventArgs e) => RefreshDiagnostics();

    private void CloseDiagnostics_Click(object sender, RoutedEventArgs e) =>
        DiagnosticsDrawer.Visibility = Visibility.Collapsed;

    private void RefreshDiagnostics()
    {
        var mtu = _ble.LastMtu > 0 ? _ble.LastMtu.ToString() : "—";
        var lanState = _lanWasConnected ? "Connected" : "Listening (41751)";
        DiagnosticsSummaryText.Text = $"BLE: {_ble.State} · MTU: {mtu} · LAN: {lanState}";
        try
        {
            var logPath = Path.Combine(
                Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                "Kova",
                "kova.log");
            if (File.Exists(logPath))
            {
                var lines = File.ReadAllLines(logPath);
                var tail = lines.Skip(Math.Max(0, lines.Length - 6));
                DiagnosticsLogText.Text = string.Join(Environment.NewLine, tail);
            }
        }
        catch
        {
            DiagnosticsLogText.Text = "Unable to read kova.log.";
        }
    }

    private void WindowClose_Click(object sender, RoutedEventArgs e) => Close();

    private void WindowMin_Click(object sender, RoutedEventArgs e) => WindowState = WindowState.Minimized;

    private void WindowMax_Click(object sender, RoutedEventArgs e) =>
        WindowState = WindowState == WindowState.Maximized ? WindowState.Normal : WindowState.Maximized;

    private void CompactNav_Home(object sender, RoutedEventArgs e) => ControlTab.IsChecked = true;
    private void CompactNav_Devices(object sender, RoutedEventArgs e) => ConnectTab.IsChecked = true;
    private void CompactNav_Settings(object sender, RoutedEventArgs e) => SettingsTab.IsChecked = true;

    private void OnWindowSizeChanged(object sender, SizeChangedEventArgs e)
    {
        var compactSidebar = e.NewSize.Width < 700;
        SidebarCol.Width = compactSidebar ? new GridLength(0) : new GridLength(216);
        SidebarPanel.Visibility = compactSidebar ? Visibility.Collapsed : Visibility.Visible;
        CompactHeaderNav.Visibility = compactSidebar ? Visibility.Visible : Visibility.Collapsed;
        HeaderSubtitleTag.Visibility = compactSidebar ? Visibility.Collapsed : Visibility.Visible;

        HeaderBrandBadge.Visibility = e.NewSize.Width < 620 ? Visibility.Collapsed : Visibility.Visible;
        HeaderSoundButton.Visibility = e.NewSize.Width < 520 ? Visibility.Collapsed : Visibility.Visible;

        var stack = e.NewSize.Width < 820;
        Grid.SetColumn(SuperDeviceStage, 0);
        Grid.SetColumnSpan(SuperDeviceStage, stack ? 12 : 8);
        Grid.SetRow(SuperDeviceStage, 0);
        SuperDeviceStage.Margin = stack ? new Thickness(0, 0, 0, 12) : new Thickness(0, 0, 7, 0);

        Grid.SetColumn(HeroCard, stack ? 0 : 8);
        Grid.SetColumnSpan(HeroCard, stack ? 12 : 4);
        Grid.SetRow(HeroCard, stack ? 1 : 0);
        HeroCard.Margin = stack ? new Thickness(0) : new Thickness(7, 0, 0, 0);

        ControlRightCol.Width = stack ? new GridLength(0) : new GridLength(1, GridUnitType.Star);
        Grid.SetColumn(ControlRightPanel, stack ? 0 : 1);
        Grid.SetRow(ControlRightPanel, stack ? 1 : 0);
        ControlLeftPanel.Margin = stack ? new Thickness(0, 0, 0, 12) : new Thickness(0, 0, 7, 0);
        ControlRightPanel.Margin = stack ? new Thickness(0) : new Thickness(7, 0, 0, 0);
    }

    private void HandlePhoneRemoteAction(string act)
    {
        switch (act)
        {
            case "close_window": _window.CloseForeground(); break;
            case "minimize_window": _window.MinimizeForeground(); break;
            case "maximize_window": _window.ToggleMaximizeForeground(); break;
            case "minimize_all": _window.MinimizeAll(); break;
            case "close_all": _window.CloseAll(); break;
            case "mute": _input.VolumeMute(); break;
            case "vol_up": _input.VolumeUp(); break;
            case "vol_down": _input.VolumeDown(); break;
            case "play_pause": _input.MediaKey(PcCommands.MediaPlayPause); break;
            case "next": _input.MediaKey(PcCommands.MediaNext); break;
            case "prev": _input.MediaKey(PcCommands.MediaPrev); break;
            case "alt_tab": _input.AltTab(); break;
            case "enter": _input.EnterKey(); break;
            case "backspace": _input.BackspaceKey(); break;
            case "esc": _input.EscapeKey(); break;
            case "click": _input.Click(right: false, bypassGuard: true); break;
            case "right_click": _input.Click(right: true, bypassGuard: true); break;
            case "lock": _window.Lock(); break;
        }
    }

    private void OnSuperDeviceSatelliteActivated(SuperDeviceKind kind)
    {
        switch (kind)
        {
            case SuperDeviceKind.Watch:
                if (_config.Paired)
                {
                    ReconnectWatch_Click(this, new RoutedEventArgs());
                }
                else
                {
                    ShowPairing();
                }
                break;
            case SuperDeviceKind.Phone:
                Notice(_phoneServer.HasPhoneConnected
                    ? "Phone Wi-Fi remote screen is active."
                    : "Open Kova on your Phone (same Wi-Fi) and tap PC to mirror & control.");
                FilesRelayCard?.BringIntoView();
                break;
            case SuperDeviceKind.Tv:
                Notice("TV & Windows media bridge ready.");
                break;
        }
    }

    private void OnAnyControlClick(object sender, RoutedEventArgs e)
    {
        if (!PcSounds.Enabled) return;
        if (e.OriginalSource is not DependencyObject d) return;

        var ctrl = FindAncestor<System.Windows.Controls.Primitives.ButtonBase>(d);
        if (ctrl is null) return;

        if (ctrl == PcSoundCheck || ctrl == HeaderSoundButton) return; // handled explicitly

        if (ctrl is System.Windows.Controls.RadioButton rb && rb.GroupName == "Deck")
        {
            PcSounds.Play(PcSounds.Cue.Nav);
            return;
        }

        if (ctrl is System.Windows.Controls.CheckBox cb)
        {
            PcSounds.Play(cb.IsChecked == true ? PcSounds.Cue.ToggleOn : PcSounds.Cue.ToggleOff);
            return;
        }

        if (ctrl.Name.Contains("Ring", StringComparison.OrdinalIgnoreCase) ||
            ctrl.Name.Contains("Find", StringComparison.OrdinalIgnoreCase))
        {
            PcSounds.Play(PcSounds.Cue.Ping);
            return;
        }

        if (ctrl.Name.Contains("Close", StringComparison.OrdinalIgnoreCase) ||
            ctrl.Name.Contains("Unpair", StringComparison.OrdinalIgnoreCase) ||
            ctrl.Name.Contains("Cancel", StringComparison.OrdinalIgnoreCase))
        {
            PcSounds.Play(PcSounds.Cue.Cancel);
            return;
        }

        PcSounds.Play(PcSounds.Cue.Tap);
    }

    private static T? FindAncestor<T>(DependencyObject current) where T : DependencyObject
    {
        while (current is not null)
        {
            if (current is T match) return match;
            current = VisualTreeHelper.GetParent(current);
        }
        return null;
    }

    private async void ReconnectWatch_Click(object sender, RoutedEventArgs e)
    {
        if (!_config.Paired)
        {
            ShowPairing();
            return;
        }
        ReconnectWatchButton.IsEnabled = false;
        LastSeenText.Text = "Reconnecting to watch...";
        try
        {
            await _ble.ReconnectNowAsync();
        }
        catch (Exception ex)
        {
            Notice(ex.Message);
        }
        finally
        {
            ReconnectWatchButton.IsEnabled = true;
        }
    }

    private void RightClickGuard_Changed(object sender, RoutedEventArgs e)
    {
        var enabled = RightClickGuardCheck.IsChecked == true;
        _input.RightClickGuard = enabled;
        if (_config.RightClickGuard == enabled) return;
        _config.RightClickGuard = enabled;
        _store.Save(_config);
        Notice(enabled ? "Random right-click guard enabled." : "Right-click guard disabled.");
    }

    private void HeaderSound_Click(object sender, RoutedEventArgs e)
    {
        var next = !PcSounds.Enabled;
        PcSounds.Enabled = next;
        PcSoundCheck.IsChecked = next;
        _config.PcSounds = next;
        _store.Save(_config);
        UpdateHeaderSoundPill();
        if (next) PcSounds.Play(PcSounds.Cue.ToggleOn);
    }

    private void UpdateHeaderSoundPill()
    {
        if (HeaderSoundText is not null)
        {
            HeaderSoundText.Text = PcSounds.Enabled ? "Sound on" : "Muted";
        }
    }

    private void ResetBattery()
    {
        BatteryText.Text = "—";
        BatteryStateText.Text = "";
        BatteryStateText.Visibility = Visibility.Collapsed;
        BatteryFill.Width = 0;
    }

    private async Task HandlePairRejectedAsync()
    {
        try
        {
            _config.TokenHex = null;
            _config.WatchName = null;
            _store.Save(_config);
            await _ble.ForgetAsync();
            UpdatePairingVisibility();
            UpdateStatus(LinkState.NotPaired);
            ResetBattery();
            PairCodePanel.Visibility = Visibility.Collapsed;
            Notice("The watch forgot this PC. Pair again.");
        }
        catch (Exception ex)
        {
            Log.Write($"Pair rejection handling failed: {ex.Message}");
        }
    }

    private async void PairScan_Click(object sender, RoutedEventArgs e)
    {
        if (_busy) return;
        _busy = true;
        UpdatePairButtons();
        PairCodePanel.Visibility = Visibility.Collapsed;
        PairNoticeText.Text = "Scanning for watches…";
        WatchEmptyText.Text = "Scanning for nearby watches…";
        WatchEmptyText.Visibility = Visibility.Visible;

        try
        {
            await _ble.StopAsync();
            var watches = await _pairing.ScanAsync(TimeSpan.FromSeconds(8));
            WatchList.ItemsSource = watches;
            WatchList.SelectedIndex = watches.Count > 0 ? 0 : -1;
            WatchEmptyText.Text = "No watches found yet. Put the watch on its charger and try a scan.";
            WatchEmptyText.Visibility = watches.Count > 0 ? Visibility.Collapsed : Visibility.Visible;
            PairNoticeText.Text = watches.Count > 0
                ? "Select your watch, then pair."
                : "No Kova watch found. Open Kova on the watch and tap Pair Windows.";
        }
        catch (Exception ex)
        {
            Log.Write($"Pair scan failed: {ex.GetType().Name}: {ex.Message} (0x{ex.HResult:X8})");
            PairNoticeText.Text = "Scan failed. Check Bluetooth and try again.";
            WatchEmptyText.Text = "Scan failed. Check Bluetooth and try again.";
            WatchEmptyText.Visibility = Visibility.Visible;
        }
        finally
        {
            _busy = false;
            UpdatePairButtons();
        }
    }

    private async void PairSelected_Click(object sender, RoutedEventArgs e)
    {
        if (_busy || WatchList.SelectedItem is not WatchDevice device) return;

        _busy = true;
        UpdatePairButtons();
        PairCodePanel.Visibility = Visibility.Collapsed;
        PairNoticeText.Text = "Pairing…";
        await _ble.StopAsync();

        try
        {
            var result = await _pairing.PairAsync(device, Environment.MachineName);
            if (!result.Success || string.IsNullOrWhiteSpace(result.TokenHex))
            {
                PairNoticeText.Text = result.Message;
                return;
            }

            _config.TokenHex = result.TokenHex;
            _config.WatchName = result.WatchName ?? device.Name;
            _store.Save(_config);
            PairCodePanel.Visibility = Visibility.Collapsed;
            UpdatePairingVisibility();
            UpdateStatus(LinkState.Connecting);
            Notice($"Paired with {_config.WatchName}.");
            await _ble.StartAsync(_config.TokenHex, _config.WatchName, _pcName);
        }
        catch (Exception ex)
        {
            Log.Write($"Pairing failed: {ex.Message}");
            PairNoticeText.Text = "Pairing failed. Try again.";
        }
        finally
        {
            _busy = false;
            UpdatePairButtons();
        }
    }

    private void WatchList_SelectionChanged(object sender, SelectionChangedEventArgs e)
    {
        if (PairSelectedButton is not null) UpdatePairButtons();
    }

    private void UpdatePairButtons()
    {
        PairScanButton.IsEnabled = !_busy;
        PairSelectedButton.IsEnabled = !_busy && !_config.Paired && WatchList.SelectedItem is WatchDevice;
        ForgetButton.IsEnabled = !_busy && _config.Paired;
    }

    private void UpdatePairingVisibility()
    {
        var paired = _config.Paired;
        PairingCard.Visibility = paired ? Visibility.Collapsed : Visibility.Visible;
        QuickPairStrip.Visibility = paired ? Visibility.Collapsed : Visibility.Visible;
        PairedSummaryCard.Visibility = paired ? Visibility.Visible : Visibility.Collapsed;
        if (paired) PairCodePanel.Visibility = Visibility.Collapsed;
        PairedWatchText.Text = _config.WatchName ?? "Saved watch";
        UpdatePairButtons();
    }

    private void RevealPairing_Click(object sender, RoutedEventArgs e)
    {
        PairingCard.Visibility = Visibility.Visible;
        PairingCard.BringIntoView();
        PairScanButton.Focus();
        PairNoticeText.Text = "Forget the current watch in Settings first, then scan for the new one.";
    }

    private async void Forget_Click(object sender, RoutedEventArgs e)
    {
        if (_busy) return;
        _busy = true;
        UpdatePairButtons();

        try
        {
            if (_ble.State == LinkState.Connected)
            {
                try
                {
                    await _ble.WriteAsync(BleProtocol.Unpair());
                }
                catch (Exception ex)
                {
                    Log.Write($"Unpair write failed: {ex.Message}");
                }
            }

            _config.TokenHex = null;
            _config.WatchName = null;
            _store.Save(_config);
            await _ble.ForgetAsync();
            UpdateStatus(LinkState.NotPaired);
            UpdatePairingVisibility();
            ResetBattery();
            PairCodePanel.Visibility = Visibility.Collapsed;
            LastSeenText.Text = "Pair your watch to begin.";
            PairNoticeText.Text = "Watch forgotten. Pair again.";
            Notice("Watch forgotten.");
        }
        finally
        {
            _busy = false;
            UpdatePairButtons();
        }
    }

    private void OnWatchNameLearned(string name)
    {
        var normalized = DeviceNameRules.Normalize(name);
        if (normalized is null) return;
        if (string.Equals(normalized, _config.WatchName, StringComparison.Ordinal)) return;
        _config.WatchName = normalized;
        _store.Save(_config);
        WatchNameText.Text = normalized;
        WatchNameText.ToolTip = normalized;
        PairedWatchText.Text = normalized;
        Notice($"Watch name updated to {normalized}.");
    }

    private void PcName_Save(object sender, RoutedEventArgs e)
    {
        var normalized = DeviceNameRules.Normalize(PcNameBox.Text);
        if (normalized is null)
        {
            PcNameBox.Text = _pcName;
            Notice("Enter a PC name up to 24 characters.");
            return;
        }
        _pcName = DeviceNameRules.Display(normalized, Environment.MachineName);
        PcNameBox.Text = _pcName;
        HeroPcText.Text = $"This PC · {_pcName}";
        SuperDeviceStage.SetPcName(_pcName);
        _config.PcName = _pcName;
        _store.Save(_config);
        _lan.UpdatePcName(_pcName);
        SuperDeviceStage?.SetPcName(_pcName);
        Notice($"PC name saved as {_pcName}.");
    }

    private void Prev_Click(object sender, RoutedEventArgs e) => _router.Handle(PcCommands.MediaPrev);

    private void Play_Click(object sender, RoutedEventArgs e) => _router.Handle(PcCommands.MediaPlayPause);

    private void Next_Click(object sender, RoutedEventArgs e) => _router.Handle(PcCommands.MediaNext);

    private void CloseAll_Click(object sender, RoutedEventArgs e) => _router.Handle(PcCommands.CloseAll);

    private void MinimizeAll_Click(object sender, RoutedEventArgs e) => _router.Handle(PcCommands.MinimizeAll);

    private void Lock_Click(object sender, RoutedEventArgs e) => _router.Handle(PcCommands.Lock);

    private void Autostart_Changed(object sender, RoutedEventArgs e)
    {
        if (!IsLoaded) return;
        var enabled = AutostartCheck.IsChecked == true;
        Autostart.SetEnabled(enabled);
        Notice(enabled ? "Kova starts with Windows." : "Autostart turned off.");
    }

    private void PcSound_Changed(object sender, RoutedEventArgs e)
    {
        if (!IsLoaded) return;
        var enabled = PcSoundCheck.IsChecked == true;
        PcSounds.Enabled = enabled;
        UpdateHeaderSoundPill();
        if (_config.PcSounds == enabled) return;
        _config.PcSounds = enabled;
        _store.Save(_config);
        // Confirm the switch with the cue itself, so the volume is checkable on the spot.
        if (enabled) PcSounds.Play(PcSounds.Cue.Connected);
    }

    /// <summary>
    /// Sounds only on a real transition: <see cref="UpdateStatus"/> also redraws on
    /// battery ticks, and replaying the cue on every redraw would turn feedback into noise.
    /// </summary>
    private void PlayStatusCue(LinkState state)
    {
        if (state == _lastStatus) return;
        var previous = _lastStatus;
        _lastStatus = state;

        switch (state)
        {
            case LinkState.Connecting:
                PcSounds.Play(PcSounds.Cue.Connecting);
                break;
            case LinkState.Connected:
                PcSounds.Play(PcSounds.Cue.Connected);
                break;
            case LinkState.Disconnected when previous != LinkState.NotPaired:
                PcSounds.Play(PcSounds.Cue.Disconnected);
                break;
        }
    }

    private void OnTextStatus(int code)
    {
        Dispatcher.BeginInvoke(new Action(() =>
        {
            var (text, brush) = code switch
            {
                TextStatus.Inserted => ("Inserted into the focused field.", GoodBrush),
                TextStatus.Copied => ("No editable field — text copied to the clipboard.", GoodBrush),
                TextStatus.PasswordField => ("Password fields are not filled from the watch.", WarnBrush),
                TextStatus.TooLong => ("Text too long to transfer.", WarnBrush),
                TextStatus.Error => ("Text transfer failed.", ErrorBrush),
                _ => ("Ready for text from the watch.", _mutedBrush),
            };

            TextStateText.Text = text;
            TextStateText.Foreground = brush;
        }));

        _ = SendTextStatusAsync(code);
    }

    /// <summary>Sends the outcome to the watch for its short status toast.</summary>
    private async Task SendTextStatusAsync(int code)
    {
        try
        {
            _lan.SendTextStatus(code);
        }
        catch (Exception ex)
        {
            Log.Write($"LAN text status failed: {ex.Message}");
        }

        try
        {
            if (_ble.State != LinkState.Connected) return;
            await _ble.WriteAsync(BleProtocol.TextStatusPacket(code));
        }
        catch
        {
            // Cosmetic only; never surface a status-write failure to the user.
        }
    }

    private async Task SendPcAppsAsync()
    {
        try
        {
            var lanConnected = _lan.Status.Connected;
            if (_ble.State != LinkState.Connected && !lanConnected) return;
            var apps = await Task.Run(() => _apps.Refresh());
            var json = _apps.ToCompactJson(apps);
            if (lanConnected) _lan.SendAppsJson(json);
            if (_ble.State != LinkState.Connected) return;
            var session = Interlocked.Increment(ref _appsSession) & 0xFFFF;
            var chunks = BleProtocol.PcAppsChunks(session, json, _ble.LastMtu);
            foreach (var chunk in chunks)
            {
                if (_ble.State != LinkState.Connected) return;
                await _ble.WriteAsync(chunk);
            }
        }
        catch (Exception ex)
        {
            Log.Write($"Send PC apps failed: {ex.Message}");
        }
    }

    private void LanPair_Click(object sender, RoutedEventArgs e)
    {
        if (_lan.Status.Pairing)
        {
            _lan.CancelPairing();
            Notice("Wi-Fi pairing cancelled.");
        }
        else
        {
            _lan.BeginPairing();
            Notice("Wi-Fi pairing enabled. Pair Windows from the watch now.");
        }
        UpdateLanStatus(_lan.Status);
    }

    private void UpdateLanStatus(LanStatus status)
    {
        if (status.Pairing && status.PairingCode is { Length: > 0 } code)
        {
            LanStatusText.Text = $"Confirm {code} on your watch.";
        }
        else if (status.Connected)
        {
            LanStatusText.Text = $"Connected to {status.WatchName ?? "your watch"} over Wi-Fi.";
        }
        else if (status.Paired)
        {
            LanStatusText.Text = $"Paired with {status.WatchName ?? "your watch"} — waiting for Wi-Fi.";
        }
        else if (status.Error is { Length: > 0 } error)
        {
            LanStatusText.Text = error;
        }
        else
        {
            LanStatusText.Text = "Not paired over Wi-Fi.";
        }

        LanPairButton.Content = status.Pairing ? "Cancel pairing" : "Allow watch pairing";

        var wasConnected = _lanWasConnected;
        _lanWasConnected = status.Connected;
        SuperDeviceStage?.UpdatePhoneState(status.Connected || _phoneServer.HasPhoneConnected,
            _phoneServer.HasPhoneConnected ? "Wi-Fi Mirror live" : null);
        UpdateEcosystemButtons();
        if (status.Connected && !wasConnected) PublishNowPlaying(_media.Current);
    }

    private static string LoadControllerId(string path)
    {
        try
        {
            if (File.Exists(path))
            {
                var existing = File.ReadAllText(path).Trim();
                if (existing.Length is >= 8 and <= 64 &&
                    existing.All(ch => char.IsLetterOrDigit(ch) || ch is '-' or '_'))
                {
                    return existing;
                }
            }
            var id = "pc-" + Guid.NewGuid().ToString("N");
            File.WriteAllText(path, id);
            return id;
        }
        catch (Exception ex)
        {
            Log.Write($"Controller id unavailable: {ex.Message}");
            return "pc-" + Environment.MachineName.ToLowerInvariant();
        }
    }

    /// <summary>
    /// Watch actions, file sends and phone relays all need the encrypted LAN
    /// session, so they stay disabled until the watch is connected over Wi-Fi.
    /// </summary>
    private void UpdateEcosystemButtons()
    {
        var lan = _lan.Status.Connected;
        var actionEnabled = lan && !_watchActionBusy;
        foreach (var button in new[]
                 {
                     WatchRingButton, WatchMuteButton, WatchStatusButton, WatchMusicButton,
                     WatchTimerButton, WatchMediaButton, WatchNextButton, WatchSendTextButton,
                     WatchCleanRamButton, WatchStopRingButton,
                 })
        {
            if (button is not null) button.IsEnabled = actionEnabled;
        }
        foreach (var button in new[]
                 {
                     SendFileButton, SendMusicButton, RelayFindPhoneButton, RelayLockPhoneButton,
                     RelayMediaButton, RelayDndOnButton, RelayDndOffButton,
                 })
        {
            if (button is not null) button.IsEnabled = lan;
        }
        if (WatchMuteButton is not null)
        {
            WatchMuteButton.Content = _watchMuted ? "Unmute watch" : "Mute watch";
        }
        if (RelayFindPhoneButton is not null)
        {
            RelayFindPhoneButton.Content = _findPhoneOn ? "Stop finding phone" : "Find phone";
        }
    }

    /// <summary>FIND_PC from the watch brings Kova back into view instead of only beeping.</summary>
    private void BringToFrontForWatch()
    {
        try
        {
            Show();
            if (WindowState == WindowState.Minimized) WindowState = WindowState.Normal;
            Activate();
            Topmost = true;
            Topmost = false;
            Focus();
            Notice("Here I am.");
        }
        catch (Exception ex)
        {
            Log.Write($"Find PC failed: {ex.Message}");
        }
    }

    private void PublishNowPlaying(PcNowPlayingInfo? info)
    {
        if (PcNowPlayingText is not null)
        {
            PcNowPlayingText.Text = info is null
                ? "PC media: nothing playing."
                : $"PC media: {info.Title}" +
                  (string.IsNullOrWhiteSpace(info.Artist) ? "" : $" - {info.Artist}") +
                  (info.Playing ? "" : " (paused)");
        }

        SuperDeviceStage?.UpdateTvState(!string.IsNullOrWhiteSpace(info?.Title));
        var json = new LanNowPlaying(info?.Title, info?.Artist, info?.Playing == true, info?.PackageName).ToJson();
        try
        {
            if (_lan.Status.Connected) _lan.SendPcNowPlaying(json);
        }
        catch (Exception ex)
        {
            Log.Write($"Send now playing failed: {ex.Message}");
        }

        _ = SendNowPlayingBleAsync();
    }

    private async Task SendNowPlayingBleAsync()
    {
        if (_ble.State != LinkState.Connected) return;
        try
        {
            var info = _media.Current;
            var packet = BleProtocol.NowPlayingPacket(
                info?.Title,
                info?.Artist,
                info?.Playing == true,
                _ble.LastMtu);
            await _ble.WriteAsync(packet);
        }
        catch (Exception ex)
        {
            Log.Write($"Send now playing over Bluetooth failed: {ex.Message}");
        }
    }

    private async void WatchAction_Click(object sender, RoutedEventArgs e)
    {
        if (sender is not FrameworkElement { Tag: string tag }) return;
        var parts = tag.Split(':', 2);
        var action = parts[0];
        var payload = parts.Length > 1 ? parts[1] : null;
        int? value = null;
        if (action == LanWatchActions.SetTimer && int.TryParse(payload, out var seconds))
        {
            value = seconds;
            payload = null;
        }
        await SendWatchActionAsync(action, value, payload);
    }

    private async void WatchSendText_Click(object sender, RoutedEventArgs e)
    {
        var text = WatchTextInput.Text?.Trim() ?? "";
        if (text.Length == 0)
        {
            SetWatchActionState("Type a note for the watch first.", WarnBrush);
            return;
        }
        if (await SendWatchActionAsync(LanWatchActions.SendText, payload: text))
        {
            WatchTextInput.Text = "";
        }
    }

    private async Task<bool> SendWatchActionAsync(string action, int? value = null, string? payload = null)
    {
        var error = LanWatchActions.Validate(action, value, payload);
        if (error is not null)
        {
            SetWatchActionState(error, ErrorBrush);
            return false;
        }
        if (!_lan.Status.Connected)
        {
            SetWatchActionState("Connect the watch over Wi-Fi first.", WarnBrush);
            return false;
        }

        var request = new LanWatchActionRequest(
            LanIds.New("act-"),
            _controllerId,
            Environment.MachineName,
            action,
            value,
            payload);
        _activeActionId = request.Id;
        _watchActionBusy = true;
        UpdateEcosystemButtons();
        SetWatchActionState($"Sending {ActionName(action)} request...", _mutedBrush);
        try
        {
            var ack = await _lan.SendWatchActionAsync(request);
            if (ack is null)
            {
                SetWatchActionState("The watch did not answer. Check Wi-Fi and try again.", ErrorBrush);
                return false;
            }
            ApplyWatchActionAck(ack, late: false);
            return ack.Ok;
        }
        catch (Exception ex)
        {
            Log.Write($"Watch action failed: {ex.Message}");
            SetWatchActionState("Could not reach the watch.", ErrorBrush);
            return false;
        }
        finally
        {
            if (_activeActionId == request.Id) _activeActionId = null;
            _watchActionBusy = false;
            UpdateEcosystemButtons();
        }
    }

    private void ApplyWatchActionAck(LanWatchActionAck ack, bool late)
    {
        if (ack.PendingApproval)
        {
            SetWatchActionState(
                "Waiting for approval on the watch. Open Settings, Controller access, and approve this PC.",
                WarnBrush);
            return;
        }

        var text = ack.Ok
            ? ack.Message ?? "Done"
            : ack.Message ?? "The watch refused that action.";
        if (ack.Action == LanWatchActions.GetStatus && ack.Data is { Length: > 0 } data)
        {
            text = FormatWatchStatus(data) ?? text;
        }
        SetWatchActionState(late ? $"Approved - {text}" : text, ack.Ok ? GoodBrush : ErrorBrush);

        if ((ack.Action == LanWatchActions.WatchMute || ack.Action == LanWatchActions.MuteCues) && ack.Ok && ack.Message is { Length: > 0 } message)
        {
            _watchMuted = message.Contains("muted", StringComparison.OrdinalIgnoreCase);
            UpdateEcosystemButtons();
        }
    }

    private void SetWatchActionState(string text, Brush brush)
    {
        if (WatchActionStateText is null) return;
        WatchActionStateText.Text = text;
        WatchActionStateText.Foreground = brush;
    }

    private static string ActionName(string action) => action switch
    {
        LanWatchActions.Ring => "ring",
        LanWatchActions.SendText => "text",
        LanWatchActions.SetTimer => "timer",
        LanWatchActions.OpenScreen => "screen",
        LanWatchActions.MuteCues => "cues",
        LanWatchActions.WatchMute => "mute",
        LanWatchActions.MediaControl => "media",
        LanWatchActions.CleanRam => "RAM clean",
        _ => "watch",
    };

    private static string? FormatWatchStatus(string raw)
    {
        try
        {
            using var doc = System.Text.Json.JsonDocument.Parse(raw);
            var root = doc.RootElement;
            var parts = new List<string>();
            if (root.TryGetProperty("battery", out var batteryEl) && batteryEl.TryGetInt32(out var battery))
            {
                var charging = root.TryGetProperty("charging", out var chargingEl) &&
                    chargingEl.ValueKind == System.Text.Json.JsonValueKind.True;
                parts.Add($"{Math.Clamp(battery, 0, 100)}%{(charging ? " charging" : "")}");
            }
            if (root.TryGetProperty("phoneConnected", out var phoneEl))
            {
                parts.Add(phoneEl.ValueKind == System.Text.Json.JsonValueKind.True
                    ? "phone connected"
                    : "phone offline");
            }
            if (root.TryGetProperty("soundEnabled", out var soundEl))
            {
                parts.Add(soundEl.ValueKind == System.Text.Json.JsonValueKind.True
                    ? "cues on"
                    : "cues muted");
            }
            if (root.TryGetProperty("ringing", out var ringingEl) &&
                ringingEl.ValueKind == System.Text.Json.JsonValueKind.True)
            {
                parts.Add("ringing");
            }
            if (root.TryGetProperty("timerLabel", out var timerEl) &&
                timerEl.ValueKind == System.Text.Json.JsonValueKind.String)
            {
                var label = timerEl.GetString();
                if (!string.IsNullOrWhiteSpace(label)) parts.Add($"timer {label}");
            }
            if (root.TryGetProperty("grantedControllers", out var grantsEl) &&
                grantsEl.TryGetInt32(out var grants))
            {
                parts.Add($"{grants} controller{(grants == 1 ? "" : "s")}");
            }
            if (root.TryGetProperty("ramFreeMb", out var ramEl) && ramEl.TryGetInt64(out var ramMb))
            {
                parts.Add($"{ramMb} MB free RAM");
            }
            return parts.Count == 0 ? null : "Watch " + string.Join(" - ", parts);
        }
        catch
        {
            return null;
        }
    }

    private async void SendFileToWatch_Click(object sender, RoutedEventArgs e) =>
        await PickAndSendFileAsync(musicOnly: false);

    private async void SendMusicToWatch_Click(object sender, RoutedEventArgs e) =>
        await PickAndSendFileAsync(musicOnly: true);

    private async Task PickAndSendFileAsync(bool musicOnly)
    {
        if (!_lan.Status.Connected)
        {
            SetFileRelayState("Connect the watch over Wi-Fi first.", WarnBrush);
            return;
        }

        var dialog = new Microsoft.Win32.OpenFileDialog
        {
            Title = musicOnly ? "Send music to the watch" : "Send a file to the watch",
            CheckFileExists = true,
            Multiselect = false,
            Filter = musicOnly
                ? "Audio|*.mp3;*.m4a;*.aac;*.ogg;*.oga;*.wav;*.flac;*.opus|All files|*.*"
                : "All files|*.*",
        };
        if (dialog.ShowDialog(this) != true) return;

        var path = dialog.FileName;
        var name = Path.GetFileName(path);
        long size;
        try
        {
            size = new FileInfo(path).Length;
        }
        catch
        {
            SetFileRelayState("That file could not be read.", ErrorBrush);
            return;
        }
        if (size <= 0 || size > LanFileRules.MaxFileBytes)
        {
            SetFileRelayState("Files must be between 1 byte and 100 MB.", WarnBrush);
            return;
        }

        SetFileRelayState($"Sending {name}...", _mutedBrush);
        try
        {
            var ack = await _lan.SendFileAsync(path);
            if (ack is null)
            {
                SetFileRelayState("The watch is not connected over Wi-Fi.", ErrorBrush);
            }
            else if (ack.Ok)
            {
                SetFileRelayState($"{name} is saved on the watch.", GoodBrush);
                Notice($"Sent {name} to the watch.");
            }
            else
            {
                SetFileRelayState(ack.Message ?? $"Could not send {name}.", ErrorBrush);
            }
        }
        catch (Exception ex)
        {
            Log.Write($"File send failed: {ex.Message}");
            SetFileRelayState("Could not send that file.", ErrorBrush);
        }
    }

    private void SetFileRelayState(string text, Brush brush)
    {
        if (FileRelayStateText is null) return;
        FileRelayStateText.Text = text;
        FileRelayStateText.Foreground = brush;
    }

    private void Relay_Click(object sender, RoutedEventArgs e)
    {
        if (sender is not FrameworkElement { Tag: string tag }) return;
        if (!_lan.Status.Connected)
        {
            SetFileRelayState("Connect the watch over Wi-Fi first.", WarnBrush);
            return;
        }

        var command = tag;
        if (command == "FIND_PHONE")
        {
            command = _findPhoneOn ? "FIND_PHONE_STOP" : "FIND_PHONE_START";
        }
        if (!LanRelayCommands.ToPhone.Contains(command))
        {
            SetFileRelayState("That phone command is not allowed.", ErrorBrush);
            return;
        }

        var sent = _lan.SendRelayToPhone(new LanRelayRequest(LanIds.New("rly-"), "pc", command));
        if (sent)
        {
            if (command.StartsWith("FIND_PHONE", StringComparison.Ordinal))
            {
                _findPhoneOn = command == "FIND_PHONE_START";
                UpdateEcosystemButtons();
            }
            SetFileRelayState($"{RelayName(command)} sent to the phone.", GoodBrush);
        }
        else
        {
            SetFileRelayState("Could not send that to the phone.", ErrorBrush);
        }
    }

    private static string RelayName(string command) => command switch
    {
        "FIND_PHONE_START" => "Find phone",
        "FIND_PHONE_STOP" => "Stop finding phone",
        "LOCK_PHONE" => "Lock phone",
        "MEDIA_PLAY_PAUSE" => "Phone play/pause",
        "DND_ON" => "Phone DND on",
        "DND_OFF" => "Phone DND off",
        _ => "Phone command",
    };

    private void CopyToClipboard(string text)
    {
        if (Dispatcher.CheckAccess()) System.Windows.Clipboard.SetText(text);
        else Dispatcher.Invoke(new Action(() => System.Windows.Clipboard.SetText(text)));
    }

    private void OpenLog_Click(object sender, RoutedEventArgs e)
    {
        try
        {
            var directory = Path.GetDirectoryName(Log.Path);
            if (!string.IsNullOrEmpty(directory)) Process.Start("explorer.exe", $"\"{directory}\"");
        }
        catch (Exception ex)
        {
            Log.Write($"Open log folder failed: {ex.Message}");
            Notice("Could not open the log folder.");
        }
    }

    private void MinimizeWindow_Click(object sender, RoutedEventArgs e) => WindowState = WindowState.Minimized;

    private void CloseWindow_Click(object sender, RoutedEventArgs e) => HideToTray();

    private void HideToTray()
    {
        Hide();
        HiddenToTray?.Invoke();
    }

    private void DragArea_MouseLeftButtonDown(object sender, MouseButtonEventArgs e)
    {
        if (e.ButtonState == MouseButtonState.Pressed) DragMove();
    }

    private void Notice(string message)
    {
        NoticeText.Text = message;
        NoticeText.Visibility = Visibility.Visible;
        _noticeTimer.Stop();
        _noticeTimer.Start();
    }

    private static string SensitivityName(int level) => level switch
    {
        0 => "Slow",
        2 => "Fast",
        _ => "Normal",
    };
}
