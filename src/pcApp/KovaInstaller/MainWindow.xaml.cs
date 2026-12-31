using System;
using System.Diagnostics;
using System.IO;
using System.IO.Compression;
using System.Reflection;
using System.Runtime.InteropServices;
using System.Threading.Tasks;
using System.Windows;
using System.Windows.Input;
using System.Windows.Media;
using System.Windows.Media.Animation;
using System.Windows.Shapes;
using Microsoft.Win32;
using WpfColor = System.Windows.Media.Color;
using WpfColorConverter = System.Windows.Media.ColorConverter;

namespace KovaInstaller;

public partial class MainWindow : Window
{
    private enum Stage { Ready, Installing, Done }
    private Stage _stage = Stage.Ready;
    private string? _installedExe;

    private static readonly SolidColorBrush IceBrush = new((WpfColor)WpfColorConverter.ConvertFromString("#7DD3FC"));
    private static readonly SolidColorBrush GoodBrush = new((WpfColor)WpfColorConverter.ConvertFromString("#30D158"));
    private static readonly SolidColorBrush TextBrush = new((WpfColor)WpfColorConverter.ConvertFromString("#F1F5F9"));

    public MainWindow()
    {
        InitializeComponent();
        Loaded += (_, _) => StartAmbientAnimations();
    }

    private void StartAmbientAnimations()
    {
        var fadeIn = new DoubleAnimation(0, 1, TimeSpan.FromMilliseconds(260))
        {
            EasingFunction = new CubicEase { EasingMode = EasingMode.EaseOut },
        };
        var slideIn = new DoubleAnimation(12, 0, TimeSpan.FromMilliseconds(280))
        {
            EasingFunction = new CubicEase { EasingMode = EasingMode.EaseOut },
        };
        RootShell.BeginAnimation(OpacityProperty, fadeIn);
        RootSlide.BeginAnimation(TranslateTransform.YProperty, slideIn);

        var rotate = new DoubleAnimation(0, 360, TimeSpan.FromSeconds(10))
        {
            RepeatBehavior = RepeatBehavior.Forever,
        };
        SweepRotate.BeginAnimation(RotateTransform.AngleProperty, rotate);

        var pulse = new DoubleAnimation(0.95, 1.18, TimeSpan.FromSeconds(1.8))
        {
            AutoReverse = true,
            RepeatBehavior = RepeatBehavior.Forever,
            EasingFunction = new SineEase { EasingMode = EasingMode.EaseInOut },
        };
        PulseScale.BeginAnimation(ScaleTransform.ScaleXProperty, pulse);
        PulseScale.BeginAnimation(ScaleTransform.ScaleYProperty, pulse);
    }

    private void Window_MouseDown(object sender, MouseButtonEventArgs e)
    {
        if (e.ChangedButton == MouseButton.Left)
            DragMove();
    }

    private void Minimize_Click(object sender, RoutedEventArgs e) => WindowState = WindowState.Minimized;

    private void Close_Click(object sender, RoutedEventArgs e) => Close();

    private async void Action_Click(object sender, RoutedEventArgs e)
    {
        if (_stage == Stage.Ready)
        {
            await RunInstallAsync();
        }
        else if (_stage == Stage.Done && !string.IsNullOrEmpty(_installedExe) && File.Exists(_installedExe))
        {
            Process.Start(new ProcessStartInfo(_installedExe) { UseShellExecute = true });
            Close();
        }
    }

    private void SetProgress(double ratio, string status)
    {
        var pct = (int)Math.Round(ratio * 100);
        StatusText.Text = status;
        PercentText.Text = $"{pct}%";
        var totalWidth = ProgressCard.ActualWidth > 40 ? ProgressCard.ActualWidth - 34 : 450;
        var targetW = Math.Max(0, totalWidth * Math.Clamp(ratio, 0, 1));
        var anim = new DoubleAnimation(targetW, TimeSpan.FromMilliseconds(220))
        {
            EasingFunction = new CubicEase { EasingMode = EasingMode.EaseOut },
        };
        ProgressFill.BeginAnimation(WidthProperty, anim);
    }

    private static void MarkStep(Ellipse dot, System.Windows.Controls.TextBlock text, bool active, bool done)
    {
        if (done)
        {
            dot.Fill = GoodBrush;
            text.Foreground = TextBrush;
        }
        else if (active)
        {
            dot.Fill = IceBrush;
            text.Foreground = TextBrush;
        }
    }

    private async Task RunInstallAsync()
    {
        _stage = Stage.Installing;
        ActionButton.IsEnabled = false;
        ActionButton.Content = "Installing…";
        OptionsCard.Visibility = Visibility.Collapsed;
        ProgressCard.Visibility = Visibility.Visible;

        var createDesktop = DesktopShortcutCheck.IsChecked == true;
        var enableAutostart = AutostartCheck.IsChecked == true;

        try
        {
            MarkStep(Step1Dot, Step1Text, active: true, done: false);
            SetProgress(0.14, "Preparing environment…");
            await Task.Run(() =>
            {
                foreach (var name in new[] { "Kova", "Orbit", "Beacon" })
                {
                    foreach (var p in Process.GetProcessesByName(name))
                    {
                        try { p.Kill(); p.WaitForExit(1500); } catch { }
                    }
                }
            });
            MarkStep(Step1Dot, Step1Text, active: false, done: true);

            var installDir = System.IO.Path.Combine(
                Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                "Programs", "Kova");
            Directory.CreateDirectory(installDir);

            var exePath = System.IO.Path.Combine(installDir, "Kova.exe");
            var icoPath = System.IO.Path.Combine(installDir, "kova.ico");
            var uninstallPath = System.IO.Path.Combine(installDir, "uninstall.ps1");

            MarkStep(Step2Dot, Step2Text, active: true, done: false);
            SetProgress(0.42, "Unpacking Kova…");
            await Task.Run(() =>
            {
                var asm = Assembly.GetExecutingAssembly();
                using (var gzStream = asm.GetManifestResourceStream("Kova.exe.gz")
                    ?? throw new InvalidOperationException("Embedded Kova payload missing."))
                using (var gzip = new GZipStream(gzStream, CompressionMode.Decompress))
                using (var fs = File.Create(exePath))
                {
                    gzip.CopyTo(fs);
                }

                using var icoStream = asm.GetManifestResourceStream("kova.ico");
                if (icoStream != null)
                {
                    using var icoFs = File.Create(icoPath);
                    icoStream.CopyTo(icoFs);
                }
            });
            MarkStep(Step2Dot, Step2Text, active: false, done: true);

            MarkStep(Step3Dot, Step3Text, active: true, done: false);
            SetProgress(0.76, "Wiring shortcuts & startup…");
            await Task.Run(() =>
            {
                var startMenu = System.IO.Path.Combine(
                    Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData),
                    "Microsoft", "Windows", "Start Menu", "Programs");
                CreateShortcut(System.IO.Path.Combine(startMenu, "Kova.lnk"), exePath, installDir, icoPath);

                if (createDesktop)
                {
                    var desktop = Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory);
                    CreateShortcut(System.IO.Path.Combine(desktop, "Kova.lnk"), exePath, installDir, icoPath);
                }

                if (enableAutostart)
                {
                    using var runKey = Registry.CurrentUser.CreateSubKey(@"Software\Microsoft\Windows\CurrentVersion\Run");
                    runKey?.SetValue("Kova", $"\"{exePath}\" --tray");
                }
            });
            MarkStep(Step3Dot, Step3Text, active: false, done: true);

            MarkStep(Step4Dot, Step4Text, active: true, done: false);
            SetProgress(0.92, "Registering Windows app…");
            await Task.Run(() =>
            {
                WriteUninstaller(uninstallPath, installDir);
                using var uninstKey = Registry.CurrentUser.CreateSubKey(@"Software\Microsoft\Windows\CurrentVersion\Uninstall\Kova");
                uninstKey?.SetValue("DisplayName", "Kova");
                uninstKey?.SetValue("Publisher", "notdropkun");
                uninstKey?.SetValue("DisplayVersion", "1.0");
                uninstKey?.SetValue("DisplayIcon", icoPath);
                uninstKey?.SetValue("InstallLocation", installDir);
                uninstKey?.SetValue("UninstallString", $"powershell.exe -NoProfile -ExecutionPolicy Bypass -File \"{uninstallPath}\"");
                uninstKey?.SetValue("NoModify", 1, RegistryValueKind.DWord);
                uninstKey?.SetValue("NoRepair", 1, RegistryValueKind.DWord);
            });
            MarkStep(Step4Dot, Step4Text, active: false, done: true);

            SetProgress(1.0, "Installed & ready.");
            ProgressFill.Background = GoodBrush;
            PercentText.Foreground = GoodBrush;
            CoreDot.Fill = GoodBrush;
            SweepArc.Stroke = GoodBrush;

            _installedExe = exePath;
            _stage = Stage.Done;
            HeadlineText.Text = "You're all set.";
            SubheadText.Text = "Kova is installed. Launch it now, then open Kova on your Phone or Watch on the same Wi-Fi.";
            ActionButton.Background = IceBrush;
            ActionButton.Content = "Launch Kova";
            ActionButton.IsEnabled = true;
            SecondaryButton.Visibility = Visibility.Visible;
        }
        catch (Exception ex)
        {
            _stage = Stage.Ready;
            StatusText.Text = $"Install failed: {ex.Message}";
            ActionButton.Content = "Retry Install";
            ActionButton.IsEnabled = true;
        }
    }

    private static void WriteUninstaller(string path, string installDir)
    {
        var script = $@"$ErrorActionPreference = 'SilentlyContinue'
Get-Process | Where-Object {{ $_.ProcessName -match '^(Kova|Orbit|Beacon)$' }} | Stop-Process -Force
Start-Sleep -Milliseconds 400
Remove-Item (Join-Path $env:APPDATA 'Microsoft\Windows\Start Menu\Programs\Kova.lnk') -Force
Remove-Item (Join-Path ([Environment]::GetFolderPath('Desktop')) 'Kova.lnk') -Force
Remove-Item 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\Kova' -Recurse -Force
Remove-Item 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\Beacon' -Recurse -Force -ErrorAction SilentlyContinue
Remove-Item 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Run' -Name 'Kova' -ErrorAction SilentlyContinue
Remove-Item 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Run' -Name 'OrbitPC' -ErrorAction SilentlyContinue
Remove-Item 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Run' -Name 'Orbit' -ErrorAction SilentlyContinue
Remove-Item 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Run' -Name 'Beacon' -ErrorAction SilentlyContinue
Start-Process cmd.exe -ArgumentList '/c timeout /t 2 /nobreak >nul & rmdir /s /q ""{installDir}""' -WindowStyle Hidden
";
        File.WriteAllText(path, script);
    }

    private static void CreateShortcut(string shortcutPath, string targetPath, string workingDir, string iconPath)
    {
        var shellType = Type.GetTypeFromProgID("WScript.Shell");
        if (shellType == null) return;
        dynamic shell = Activator.CreateInstance(shellType)!;
        dynamic shortcut = shell.CreateShortcut(shortcutPath);
        shortcut.TargetPath = targetPath;
        shortcut.WorkingDirectory = workingDir;
        if (File.Exists(iconPath)) shortcut.IconLocation = iconPath;
        shortcut.Description = "Kova by notdropkun";
        shortcut.Save();
        Marshal.FinalReleaseComObject(shortcut);
        Marshal.FinalReleaseComObject(shell);
    }
}
