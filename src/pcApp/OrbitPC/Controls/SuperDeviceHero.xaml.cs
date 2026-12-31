using System;
using System.Collections.Generic;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Media;
using System.Windows.Media.Animation;
using OrbitPC.Audio;
using OrbitPC.Ble;
using Brush = System.Windows.Media.Brush;
using Color = System.Windows.Media.Color;
using Pen = System.Windows.Media.Pen;
using Point = System.Windows.Point;
using UserControl = System.Windows.Controls.UserControl;
using LinkState = OrbitPC.Ble.LinkState;

namespace OrbitPC.Controls;

public enum SuperDeviceKind
{
    Watch,
    Phone,
    Tv,
}

public partial class SuperDeviceHero : UserControl
{
    private static Color ParseColor(string hex) =>
        (Color)System.Windows.Media.ColorConverter.ConvertFromString(hex);

    private static Color WithAlpha(Color c, byte alpha) =>
        Color.FromArgb(alpha, c.R, c.G, c.B);

    private static readonly Brush GoodDotBrush = new SolidColorBrush(ParseColor(BeaconTokens.SuccessHex));
    private static readonly Brush ErrorDotBrush = new SolidColorBrush(ParseColor(BeaconTokens.DangerHex));

    private Brush _accentDotBrush = new SolidColorBrush(ParseColor(BeaconTokens.Dark.Accent));
    private Brush _mutedDotBrush = new SolidColorBrush(ParseColor(BeaconTokens.Dark.TextSecondary));
    private Brush _activeBorderBrush = new SolidColorBrush(WithAlpha(ParseColor(BeaconTokens.Dark.Accent), 0x99));
    private Brush _idleBorderBrush = new SolidColorBrush(ParseColor(BeaconTokens.Dark.SpecularRim));
    private bool _watchConnected;
    private LinkState _watchState = LinkState.NotPaired;
    private bool _phoneConnected;
    private bool _tvHasMedia;
    private bool _tvDiscovered;

    private readonly Dictionary<SuperDeviceKind, Point> _customOffsets = new();
    private Border? _dragBubble;
    private Point _dragStartMouse;
    private Point _dragStartCenter;
    private bool _isDragging;

    public event Action<SuperDeviceKind>? SatelliteActivated;

    public SuperDeviceHero()
    {
        InitializeComponent();
        SizeChanged += (_, _) => LayoutNodes();
        Loaded += (_, _) => LayoutNodes();
    }

    public void SetPcName(string pcName)
    {
        CorePcNameText.Text = string.IsNullOrWhiteSpace(pcName) ? "Windows" : pcName;
    }

    public void SetTheme(bool isDark)
    {
        var bgPrimary = ParseColor(isDark ? BeaconTokens.Dark.BgPrimary : BeaconTokens.Light.BgPrimary);
        var surface = ParseColor(isDark ? BeaconTokens.Dark.Surface : BeaconTokens.Light.Surface);
        var surfaceMuted = ParseColor(isDark ? BeaconTokens.Dark.SurfaceMuted : BeaconTokens.Light.SurfaceMuted);
        var accent = ParseColor(isDark ? BeaconTokens.Dark.Accent : BeaconTokens.Light.Accent);
        var accentSoft = ParseColor(isDark ? BeaconTokens.Dark.AccentSoft : BeaconTokens.Light.AccentSoft);
        var muted = ParseColor(isDark ? BeaconTokens.Dark.TextSecondary : BeaconTokens.Light.TextSecondary);
        var rim = ParseColor(isDark ? BeaconTokens.Dark.SpecularRim : BeaconTokens.Light.Hairline);

        HeroBgStop0.Color = accentSoft;
        HeroBgStop1.Color = surface;
        HeroBgStop2.Color = bgPrimary;

        var orbBg = new SolidColorBrush(WithAlpha(surface, 0xE6));
        var bubbleBg = new SolidColorBrush(WithAlpha(surface, 0xE8));
        var accentBrush = new SolidColorBrush(accent);
        var accentSoftBrush = new SolidColorBrush(accentSoft);
        var surfaceMutedBrush = new SolidColorBrush(surfaceMuted);

        CoreOrb.Background = orbBg;
        CoreOrb.BorderBrush = accentBrush;
        CoreShadow.Color = accent;
        CoreIconGlyph.Foreground = accentBrush;

        WatchBubble.Background = bubbleBg;
        PhoneBubble.Background = bubbleBg;
        TvBubble.Background = bubbleBg;

        WatchIconBg.Background = accentSoftBrush;
        PhoneIconBg.Background = surfaceMutedBrush;
        TvIconBg.Background = surfaceMutedBrush;

        WatchIconGlyph.Foreground = accentBrush;
        PhoneIconGlyph.Foreground = accentBrush;
        TvIconGlyph.Foreground = accentBrush;

        _accentDotBrush = accentBrush;
        _mutedDotBrush = new SolidColorBrush(muted);
        _activeBorderBrush = new SolidColorBrush(WithAlpha(accent, 0x99));
        _idleBorderBrush = new SolidColorBrush(rim);

        WatchDot.Fill = _watchState switch
        {
            LinkState.Connected => GoodDotBrush,
            LinkState.Connecting => _accentDotBrush,
            LinkState.Disconnected => ErrorDotBrush,
            _ => _mutedDotBrush,
        };
        WatchBubble.BorderBrush = _watchConnected ? _activeBorderBrush : _idleBorderBrush;
        PhoneDot.Fill = _phoneConnected ? GoodDotBrush : _accentDotBrush;
        PhoneBubble.BorderBrush = _phoneConnected ? _activeBorderBrush : _idleBorderBrush;
        TvDot.Fill = _tvHasMedia ? _accentDotBrush : _mutedDotBrush;
        TvBubble.BorderBrush = _tvHasMedia ? _activeBorderBrush : _idleBorderBrush;

        DiscoveryBanner.Background = new SolidColorBrush(WithAlpha(accentSoft, 0xEC));
        DiscoveryBanner.BorderBrush = accentBrush;
        DiscoveryDot.Fill = accentBrush;

        OrbitalCanvas.SetTheme(isDark);
        UpdateLinks();
    }

    public void ShowDiscovery(SuperDeviceKind kind, string deviceName)
    {
        if (kind == SuperDeviceKind.Tv)
        {
            _tvDiscovered = true;
            TvBubble.Visibility = Visibility.Visible;
        }
        DiscoveryBannerText.Text = $"{deviceName} appeared — drag to This PC";
        DiscoveryBanner.Visibility = Visibility.Visible;
        LayoutNodes();
    }

    public void HideDiscovery()
    {
        DiscoveryBanner.Visibility = Visibility.Collapsed;
    }

    private void DismissDiscovery_Click(object sender, RoutedEventArgs e)
    {
        DiscoveryBanner.Visibility = Visibility.Collapsed;
    }

    public void UpdateWatchState(LinkState state, string? watchName, int? batteryPercent)
    {
        _watchState = state;
        _watchConnected = state == LinkState.Connected;
        WatchDot.Fill = state switch
        {
            LinkState.Connected => GoodDotBrush,
            LinkState.Connecting => _accentDotBrush,
            LinkState.Disconnected => ErrorDotBrush,
            _ => _mutedDotBrush,
        };
        WatchBubble.BorderBrush = _watchConnected ? _activeBorderBrush : _idleBorderBrush;

        if (state == LinkState.Connected)
        {
            WatchSubText.Text = batteryPercent is int pct ? $"Linked · {pct}%" : "Linked";
        }
        else if (state == LinkState.Connecting)
        {
            WatchSubText.Text = "Connecting…";
        }
        else if (!string.IsNullOrWhiteSpace(watchName))
        {
            WatchSubText.Text = "Tap to link";
        }
        else
        {
            WatchSubText.Text = "Not paired";
        }
        UpdateLinks();
    }

    public void UpdatePhoneState(bool lanConnected, string? detail = null)
    {
        _phoneConnected = lanConnected;
        PhoneDot.Fill = lanConnected ? GoodDotBrush : _accentDotBrush;
        PhoneBubble.BorderBrush = lanConnected ? _activeBorderBrush : _idleBorderBrush;
        PhoneSubText.Text = detail ?? (lanConnected ? "Wi-Fi live" : "Wi-Fi · 41743");
        UpdateLinks();
    }

    public void UpdateTvState(bool hasMedia, bool discovered = false)
    {
        _tvHasMedia = hasMedia;
        if (discovered) _tvDiscovered = true;
        TvBubble.Visibility = (_tvHasMedia || _tvDiscovered) ? Visibility.Visible : Visibility.Collapsed;
        TvDot.Fill = hasMedia ? _accentDotBrush : _mutedDotBrush;
        TvBubble.BorderBrush = hasMedia ? _activeBorderBrush : _idleBorderBrush;
        TvSubText.Text = hasMedia ? "Media active" : "TV ready";
        LayoutNodes();
    }

    private void LayoutNodes()
    {
        var w = OrbitLayer.ActualWidth;
        var h = OrbitLayer.ActualHeight;
        if (w < 60 || h < 60) return;

        var cx = w * 0.5;
        var cy = h * 0.53;
        var coreCenter = new Point(cx, cy);

        Canvas.SetLeft(CoreOrb, cx - CoreOrb.Width * 0.5);
        Canvas.SetTop(CoreOrb, cy - CoreOrb.Height * 0.5);

        if (_dragBubble != WatchBubble)
        {
            var target = _customOffsets.TryGetValue(SuperDeviceKind.Watch, out var off)
                ? new Point(cx + off.X, cy + off.Y)
                : SatelliteHomeCenter(SuperDeviceKind.Watch, w, h);
            PlaceSatellite(WatchBubble, target);
        }
        if (_dragBubble != PhoneBubble)
        {
            var target = _customOffsets.TryGetValue(SuperDeviceKind.Phone, out var off)
                ? new Point(cx + off.X, cy + off.Y)
                : SatelliteHomeCenter(SuperDeviceKind.Phone, w, h);
            PlaceSatellite(PhoneBubble, target);
        }
        if (_dragBubble != TvBubble && TvBubble.Visibility == Visibility.Visible)
        {
            var target = _customOffsets.TryGetValue(SuperDeviceKind.Tv, out var off)
                ? new Point(cx + off.X, cy + off.Y)
                : SatelliteHomeCenter(SuperDeviceKind.Tv, w, h);
            PlaceSatellite(TvBubble, target);
        }
        UpdateLinks();
    }

    private void UpdateLinks()
    {
        var w = OrbitLayer.ActualWidth;
        var h = OrbitLayer.ActualHeight;
        if (w < 60 || h < 60) return;
        var coreCenter = new Point(w * 0.5, h * 0.53);
        var links = new List<(Point Target, bool Connected)>();
        if (WatchBubble.Visibility == Visibility.Visible)
            links.Add((GetBubbleCenter(WatchBubble), _watchConnected));
        if (PhoneBubble.Visibility == Visibility.Visible)
            links.Add((GetBubbleCenter(PhoneBubble), _phoneConnected));
        if (TvBubble.Visibility == Visibility.Visible)
            links.Add((GetBubbleCenter(TvBubble), _tvHasMedia));
        OrbitalCanvas.SetLinks(coreCenter, links);
    }

    private static Point SatelliteHomeCenter(SuperDeviceKind kind, double w, double h)
    {
        var cx = w * 0.5;
        var cy = h * 0.53;
        var rx = Math.Clamp(w * 0.31, 112, 185);
        var ry = Math.Clamp(h * 0.30, 68, 96);

        return kind switch
        {
            SuperDeviceKind.Watch => new Point(cx - rx, cy - ry * 0.25),
            SuperDeviceKind.Phone => new Point(cx + rx, cy - ry * 0.32),
            SuperDeviceKind.Tv => new Point(cx + rx * 0.72, cy + ry * 0.92),
            _ => new Point(cx, cy),
        };
    }

    private static void PlaceSatellite(Border bubble, Point center)
    {
        var bw = bubble.ActualWidth > 0 ? bubble.ActualWidth : 112;
        var bh = bubble.ActualHeight > 0 ? bubble.ActualHeight : 44;
        var left = Math.Clamp(center.X - bw * 0.5, 8, Math.Max(8, ((Canvas)bubble.Parent).ActualWidth - bw - 8));
        var top = Math.Clamp(center.Y - bh * 0.5, 8, Math.Max(8, ((Canvas)bubble.Parent).ActualHeight - bh - 8));
        Canvas.SetLeft(bubble, left);
        Canvas.SetTop(bubble, top);
    }

    private static Point GetBubbleCenter(Border bubble)
    {
        var bw = bubble.ActualWidth > 0 ? bubble.ActualWidth : 112;
        var bh = bubble.ActualHeight > 0 ? bubble.ActualHeight : 44;
        return new Point(Canvas.GetLeft(bubble) + bw * 0.5, Canvas.GetTop(bubble) + bh * 0.5);
    }

    private void StageGrid_MouseMove(object sender, System.Windows.Input.MouseEventArgs e)
    {
        var w = StageGrid.ActualWidth;
        var h = StageGrid.ActualHeight;
        if (w <= 0 || h <= 0) return;
        var p = e.GetPosition(StageGrid);
        var nx = ((p.X / w) - 0.5) * 2.0;
        var ny = ((p.Y / h) - 0.5) * 2.0;
        OrbitalCanvas.SetTilt(nx, ny);
    }

    private void StageGrid_MouseLeave(object sender, System.Windows.Input.MouseEventArgs e)
    {
        OrbitalCanvas.SetTilt(0, 0);
    }

    private void Satellite_MouseDown(object sender, MouseButtonEventArgs e)
    {
        if (sender is not Border bubble) return;
        _dragBubble = bubble;
        _dragStartMouse = e.GetPosition(OrbitLayer);
        _dragStartCenter = GetBubbleCenter(bubble);
        _isDragging = false;
        bubble.CaptureMouse();
        e.Handled = true;
    }

    private void Satellite_MouseMove(object sender, System.Windows.Input.MouseEventArgs e)
    {
        if (_dragBubble is null || sender != _dragBubble) return;
        var current = e.GetPosition(OrbitLayer);
        var delta = current - _dragStartMouse;

        if (!_isDragging && delta.Length > 6)
        {
            _isDragging = true;
            PcSounds.Play(PcSounds.Cue.Tap);
        }

        if (!_isDragging) return;

        var target = new Point(_dragStartCenter.X + delta.X, _dragStartCenter.Y + delta.Y);
        PlaceSatellite(_dragBubble, target);

        var coreCenter = new Point(OrbitLayer.ActualWidth * 0.5, OrbitLayer.ActualHeight * 0.53);
        var dist = (target - coreCenter).Length;
        var inSnapZone = dist < 82;

        OrbitalCanvas.SetDragBeam(coreCenter, target, inSnapZone);
        AnimateCoreScale(inSnapZone ? 1.07 : 1.0);
        UpdateLinks();
    }

    private void Satellite_MouseUp(object sender, MouseButtonEventArgs e)
    {
        if (_dragBubble is null || sender != _dragBubble) return;
        var bubble = _dragBubble;
        bubble.ReleaseMouseCapture();

        var center = GetBubbleCenter(bubble);
        var coreCenter = new Point(OrbitLayer.ActualWidth * 0.5, OrbitLayer.ActualHeight * 0.53);
        var dist = (center - coreCenter).Length;
        var wasDragged = _isDragging;
        var droppedOnCore = wasDragged && dist < 86;
        var shouldActivate = !wasDragged || droppedOnCore;

        _dragBubble = null;
        _isDragging = false;
        OrbitalCanvas.ClearDragBeam();
        AnimateCoreScale(1.0);

        if (TryParseKind(bubble.Tag as string, out var kind))
        {
            if (wasDragged && !droppedOnCore)
            {
                // Persist user-chosen position anywhere on the Super Device canvas
                _customOffsets[kind] = new Point(center.X - coreCenter.X, center.Y - coreCenter.Y);
            }
            else if (shouldActivate)
            {
                var returnCenter = _customOffsets.TryGetValue(kind, out var off)
                    ? new Point(coreCenter.X + off.X, coreCenter.Y + off.Y)
                    : SatelliteHomeCenter(kind, OrbitLayer.ActualWidth, OrbitLayer.ActualHeight);
                OrbitalCanvas.TriggerSnapPulse(coreCenter, returnCenter);
                PcSounds.Play(PcSounds.Cue.Sparkle);
                DiscoveryBanner.Visibility = Visibility.Collapsed;
                SatelliteActivated?.Invoke(kind);
            }
        }

        LayoutNodes();
        e.Handled = true;
    }

    private void AnimateCoreScale(double target)
    {
        if (!SystemParameters.ClientAreaAnimation)
        {
            CoreScale.ScaleX = target;
            CoreScale.ScaleY = target;
            return;
        }
        var anim = new DoubleAnimation(target, TimeSpan.FromMilliseconds(140))
        {
            EasingFunction = new CubicEase { EasingMode = EasingMode.EaseOut },
        };
        CoreScale.BeginAnimation(ScaleTransform.ScaleXProperty, anim);
        CoreScale.BeginAnimation(ScaleTransform.ScaleYProperty, anim);
    }

    private static bool TryParseKind(string? tag, out SuperDeviceKind kind)
    {
        switch (tag)
        {
            case "Watch":
                kind = SuperDeviceKind.Watch;
                return true;
            case "Phone":
                kind = SuperDeviceKind.Phone;
                return true;
            case "Tv":
                kind = SuperDeviceKind.Tv;
                return true;
            default:
                kind = SuperDeviceKind.Watch;
                return false;
        }
    }
}

/// <summary>
/// Lightweight 3D-projected orbital wireframe, particle sphere, and magnetic snap beam renderer.
/// Subscribes to CompositionTarget.Rendering only while visible and when system animations are enabled.
/// </summary>
public sealed class OrbitalField : FrameworkElement
{
    private readonly record struct Vec3(double X, double Y, double Z);

    private readonly List<Vec3> _particles = new();
    private double _angleY;
    private double _tiltX;
    private double _tiltY;
    private double _targetTiltX;
    private double _targetTiltY;
    private bool _subscribed;
    private DateTime _lastTick = DateTime.UtcNow;

    private bool _hasDragBeam;
    private Point _dragFrom;
    private Point _dragTo;
    private bool _dragSnapped;

    private double _pulseProgress;
    private Point _pulseFrom;
    private Point _pulseTo;

    private Point _linksCenter;
    private readonly List<(Point Target, bool Connected)> _links = new();

    private Color _accentColor = (Color)System.Windows.Media.ColorConverter.ConvertFromString(BeaconTokens.Dark.Accent);
    private Color _glowColor = (Color)System.Windows.Media.ColorConverter.ConvertFromString(BeaconTokens.Dark.AccentGlow);
    private Pen _ringPen = CreateFrozenPen(Color.FromArgb(0x28, 0x7D, 0xD3, 0xFC), 1.0);
    private Pen _wirePenBack = CreateFrozenPen(Color.FromArgb(0x18, 0x7D, 0xD3, 0xFC), 0.9);
    private Pen _wirePenFront = CreateFrozenPen(Color.FromArgb(0x40, 0xBA, 0xE6, 0xFD), 1.1);
    private Pen _beamGlowPen = CreateFrozenPen(Color.FromArgb(0x55, 0x7D, 0xD3, 0xFC), 7.0);
    private Pen _beamCorePen = CreateFrozenPen(Color.FromArgb(0xDD, 0xBA, 0xE6, 0xFD), 2.0);
    private Pen _standbyLinkPen = CreateFrozenPen(Color.FromArgb(0x48, 0x7D, 0xD3, 0xFC), 1.3);
    private Pen _activeLinkGlowPen = CreateFrozenPen(Color.FromArgb(0x38, 0x30, 0xD1, 0x58), 6.0);
    private Pen _activeLinkCorePen = CreateFrozenPen(Color.FromArgb(0xCC, 0x30, 0xD1, 0x58), 1.8);
    private Brush _pulseDotBrush = CreateFrozenBrush((Color)System.Windows.Media.ColorConverter.ConvertFromString(BeaconTokens.Dark.Primary));

    public void SetLinks(Point center, IReadOnlyList<(Point Target, bool Connected)> links)
    {
        _linksCenter = center;
        _links.Clear();
        _links.AddRange(links);
        InvalidateVisual();
    }

    public void SetTheme(bool isDark)
    {
        _accentColor = (Color)System.Windows.Media.ColorConverter.ConvertFromString(
            isDark ? BeaconTokens.Dark.Accent : BeaconTokens.Light.Accent);
        _glowColor = (Color)System.Windows.Media.ColorConverter.ConvertFromString(
            isDark ? BeaconTokens.Dark.AccentGlow : BeaconTokens.Light.AccentGlow);
        var primary = (Color)System.Windows.Media.ColorConverter.ConvertFromString(
            isDark ? BeaconTokens.Dark.Primary : BeaconTokens.Light.Primary);

        _ringPen = CreateFrozenPen(Color.FromArgb(0x28, _accentColor.R, _accentColor.G, _accentColor.B), 1.0);
        _wirePenBack = CreateFrozenPen(Color.FromArgb(0x18, _accentColor.R, _accentColor.G, _accentColor.B), 0.9);
        _wirePenFront = CreateFrozenPen(Color.FromArgb(0x45, _glowColor.R, _glowColor.G, _glowColor.B), 1.1);
        _beamGlowPen = CreateFrozenPen(Color.FromArgb(0x55, _accentColor.R, _accentColor.G, _accentColor.B), 7.0);
        _beamCorePen = CreateFrozenPen(Color.FromArgb(0xDD, _glowColor.R, _glowColor.G, _glowColor.B), 2.0);
        _standbyLinkPen = CreateFrozenPen(Color.FromArgb(0x48, _accentColor.R, _accentColor.G, _accentColor.B), 1.3);
        var good = (Color)System.Windows.Media.ColorConverter.ConvertFromString(BeaconTokens.SuccessHex);
        _activeLinkGlowPen = CreateFrozenPen(Color.FromArgb(0x38, good.R, good.G, good.B), 6.0);
        _activeLinkCorePen = CreateFrozenPen(Color.FromArgb(0xCC, good.R, good.G, good.B), 1.8);
        _pulseDotBrush = CreateFrozenBrush(primary);
        InvalidateVisual();
    }

    public OrbitalField()
    {
        // Fibonacci sphere distribution for 42 crisp 3D orbital particles
        const int count = 42;
        var golden = Math.PI * (3.0 - Math.Sqrt(5.0));
        for (var i = 0; i < count; i++)
        {
            var y = 1.0 - (i / (double)(count - 1)) * 2.0;
            var r = Math.Sqrt(Math.Max(0.0, 1.0 - y * y));
            var theta = golden * i;
            _particles.Add(new Vec3(Math.Cos(theta) * r, y, Math.Sin(theta) * r));
        }

        IsVisibleChanged += (_, _) => UpdateSubscription();
        Loaded += (_, _) => UpdateSubscription();
        Unloaded += (_, _) => StopSubscription();
    }

    public void SetTilt(double nx, double ny)
    {
        _targetTiltX = Math.Clamp(ny, -1.0, 1.0) * 0.24;
        _targetTiltY = Math.Clamp(nx, -1.0, 1.0) * 0.28;
        if (!SystemParameters.ClientAreaAnimation)
        {
            _tiltX = _targetTiltX;
            _tiltY = _targetTiltY;
            InvalidateVisual();
        }
    }

    public void SetDragBeam(Point from, Point to, bool snapped)
    {
        _hasDragBeam = true;
        _dragFrom = from;
        _dragTo = to;
        _dragSnapped = snapped;
        InvalidateVisual();
    }

    public void ClearDragBeam()
    {
        _hasDragBeam = false;
        InvalidateVisual();
    }

    public void TriggerSnapPulse(Point from, Point to)
    {
        _pulseFrom = from;
        _pulseTo = to;
        _pulseProgress = 1.0;
        InvalidateVisual();
    }

    private void UpdateSubscription()
    {
        var shouldRun = IsVisible && IsLoaded && SystemParameters.ClientAreaAnimation;
        if (shouldRun && !_subscribed)
        {
            _lastTick = DateTime.UtcNow;
            CompositionTarget.Rendering += OnRendering;
            _subscribed = true;
        }
        else if (!shouldRun && _subscribed)
        {
            StopSubscription();
        }
    }

    private void StopSubscription()
    {
        if (!_subscribed) return;
        CompositionTarget.Rendering -= OnRendering;
        _subscribed = false;
    }

    private void OnRendering(object? sender, EventArgs e)
    {
        var now = DateTime.UtcNow;
        var dt = Math.Clamp((now - _lastTick).TotalSeconds, 0.001, 0.05);
        _lastTick = now;

        _angleY += dt * 0.42;
        _tiltX += (_targetTiltX - _tiltX) * Math.Min(1.0, dt * 7.0);
        _tiltY += (_targetTiltY - _tiltY) * Math.Min(1.0, dt * 7.0);

        if (_pulseProgress > 0)
        {
            _pulseProgress = Math.Max(0, _pulseProgress - dt * 2.1);
        }

        InvalidateVisual();
    }

    protected override void OnRender(DrawingContext dc)
    {
        base.OnRender(dc);
        var w = ActualWidth;
        var h = ActualHeight;
        if (w < 40 || h < 40) return;

        var cx = w * 0.5;
        var cy = h * 0.53;
        var sphereR = Math.Clamp(Math.Min(w, h) * 0.36, 64, 118);

        // Outer orbital guide ellipses
        dc.DrawEllipse(null, _ringPen, new Point(cx, cy), sphereR * 1.48, sphereR * 0.96);
        dc.DrawEllipse(null, _ringPen, new Point(cx, cy), sphereR * 1.12, sphereR * 0.74);

        var rotY = _angleY + _tiltY;
        var rotX = 0.28 + _tiltX;

        // 3D wireframe latitude & longitude rings
        DrawProjectedRing(dc, cx, cy, sphereR, rotX, rotY, isLatitude: true, offsetAngle: 0.0, _wirePenBack, _wirePenFront);
        DrawProjectedRing(dc, cx, cy, sphereR, rotX, rotY, isLatitude: true, offsetAngle: 0.55, _wirePenBack, _wirePenFront);
        DrawProjectedRing(dc, cx, cy, sphereR, rotX, rotY, isLatitude: true, offsetAngle: -0.55, _wirePenBack, _wirePenFront);
        DrawProjectedRing(dc, cx, cy, sphereR, rotX, rotY, isLatitude: false, offsetAngle: 0.0, _wirePenBack, _wirePenFront);
        DrawProjectedRing(dc, cx, cy, sphereR, rotX, rotY, isLatitude: false, offsetAngle: Math.PI * 0.5, _wirePenBack, _wirePenFront);

        // 3D orbiting particles
        foreach (var p in _particles)
        {
            var proj = Project(p, rotX, rotY, cx, cy, sphereR);
            var depth = (proj.z + 1.0) * 0.5; // 0 (back) -> 1 (front)
            var alpha = (byte)(38 + depth * 175);
            var radius = 1.1 + depth * 1.6;
            var brush = new SolidColorBrush(Color.FromArgb(alpha, _glowColor.R, _glowColor.G, _glowColor.B));
            dc.DrawEllipse(brush, null, new Point(proj.x, proj.y), radius, radius);
        }

        // Persistent connection lines from This PC to every visible device
        foreach (var link in _links)
        {
            if (link.Connected)
            {
                dc.DrawLine(_activeLinkGlowPen, _linksCenter, link.Target);
                dc.DrawLine(_activeLinkCorePen, _linksCenter, link.Target);
            }
            else
            {
                dc.DrawLine(_standbyLinkPen, _linksCenter, link.Target);
            }
        }

        // Magnetic snap beam (while dragging or pulsing)
        if (_hasDragBeam)
        {
            dc.DrawLine(_beamGlowPen, _dragFrom, _dragTo);
            dc.DrawLine(_beamCorePen, _dragFrom, _dragTo);
            if (_dragSnapped)
            {
                dc.DrawEllipse(null, _beamCorePen, _dragFrom, 54, 54);
            }
        }

        if (_pulseProgress > 0)
        {
            var alpha = (byte)(_pulseProgress * 220);
            var glowPen = new Pen(new SolidColorBrush(Color.FromArgb((byte)(alpha * 0.45), _accentColor.R, _accentColor.G, _accentColor.B)), 8.0);
            var corePen = new Pen(new SolidColorBrush(Color.FromArgb(alpha, _glowColor.R, _glowColor.G, _glowColor.B)), 2.2);
            dc.DrawLine(glowPen, _pulseFrom, _pulseTo);
            dc.DrawLine(corePen, _pulseFrom, _pulseTo);

            var t = 1.0 - _pulseProgress;
            var px = _pulseTo.X + (_pulseFrom.X - _pulseTo.X) * t;
            var py = _pulseTo.Y + (_pulseFrom.Y - _pulseTo.Y) * t;
            dc.DrawEllipse(_pulseDotBrush, null, new Point(px, py), 4.0, 4.0);
        }
    }

    private static void DrawProjectedRing(
        DrawingContext dc,
        double cx,
        double cy,
        double r,
        double rotX,
        double rotY,
        bool isLatitude,
        double offsetAngle,
        Pen wirePenBack,
        Pen wirePenFront)
    {
        const int segments = 32;
        Point? prev = null;
        for (var i = 0; i <= segments; i++)
        {
            var a = (i / (double)segments) * Math.PI * 2.0;
            Vec3 v;
            if (isLatitude)
            {
                var ringR = Math.Cos(offsetAngle);
                var y = Math.Sin(offsetAngle);
                v = new Vec3(Math.Cos(a) * ringR, y, Math.Sin(a) * ringR);
            }
            else
            {
                var x = Math.Cos(a) * Math.Cos(offsetAngle);
                var z = Math.Cos(a) * Math.Sin(offsetAngle);
                var y = Math.Sin(a);
                v = new Vec3(x, y, z);
            }

            var proj = Project(v, rotX, rotY, cx, cy, r);
            var cur = new Point(proj.x, proj.y);
            if (prev is Point p0)
            {
                dc.DrawLine(proj.z > 0 ? wirePenFront : wirePenBack, p0, cur);
            }
            prev = cur;
        }
    }

    private static (double x, double y, double z) Project(Vec3 v, double rotX, double rotY, double cx, double cy, double r)
    {
        var cosY = Math.Cos(rotY);
        var sinY = Math.Sin(rotY);
        var x1 = v.X * cosY - v.Z * sinY;
        var z1 = v.X * sinY + v.Z * cosY;

        var cosX = Math.Cos(rotX);
        var sinX = Math.Sin(rotX);
        var y2 = v.Y * cosX - z1 * sinX;
        var z2 = v.Y * sinX + z1 * cosX;

        var perspective = 2.8 / (2.8 - z2 * 0.65);
        return (cx + x1 * r * perspective, cy + y2 * r * perspective, z2);
    }

    private static Pen CreateFrozenPen(Color color, double thickness)
    {
        var brush = new SolidColorBrush(color);
        brush.Freeze();
        var pen = new Pen(brush, thickness);
        pen.Freeze();
        return pen;
    }

    private static Brush CreateFrozenBrush(Color color)
    {
        var brush = new SolidColorBrush(color);
        brush.Freeze();
        return brush;
    }
}
