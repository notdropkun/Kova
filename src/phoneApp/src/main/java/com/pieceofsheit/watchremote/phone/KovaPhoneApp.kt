package com.pieceofsheit.watchremote.phone

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pieceofsheit.watchremote.shared.BeaconGeneratedTokens
import com.pieceofsheit.watchremote.shared.BeaconSurfaceMode
import com.pieceofsheit.watchremote.shared.OrbitAccent
import com.pieceofsheit.watchremote.shared.OrbitCue
import com.pieceofsheit.watchremote.shared.OrbitMotion
import com.pieceofsheit.watchremote.shared.OrbitSoundEngine
import com.pieceofsheit.watchremote.shared.OrbitThemeStore
import com.pieceofsheit.watchremote.shared.Routine
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

object PhoneThemeState {
    val accent = MutableStateFlow(OrbitAccent.BLUE)
    val surfaceMode = MutableStateFlow(BeaconSurfaceMode.DARK)
}

private data class BeaconPhonePalette(
    val isDark: Boolean,
    val modeName: String,
    val bg: Color,
    val bgElevated: Color,
    val surface: Color,
    val surfaceMuted: Color,
    val primary: Color,
    val primaryInk: Color,
    val accent: Color,
    val accentGlow: Color,
    val accentSoft: Color,
    val accentInk: Color,
    val text: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val hairline: Color,
    val specularRim: Color,
    val good: Color,
    val warn: Color,
    val error: Color,
)

private fun beaconPaletteFor(mode: BeaconSurfaceMode): BeaconPhonePalette = when (mode) {
    BeaconSurfaceMode.DARK -> BeaconPhonePalette(
        isDark = true,
        modeName = BeaconGeneratedTokens.Dark.NAME,
        bg = Color(BeaconGeneratedTokens.Dark.BG_PRIMARY),
        bgElevated = Color(BeaconGeneratedTokens.Dark.BG_ELEVATED),
        surface = Color(BeaconGeneratedTokens.Dark.SURFACE),
        surfaceMuted = Color(BeaconGeneratedTokens.Dark.SURFACE_MUTED),
        primary = Color(BeaconGeneratedTokens.Dark.PRIMARY),
        primaryInk = Color(BeaconGeneratedTokens.Dark.PRIMARY_INK),
        accent = Color(BeaconGeneratedTokens.Dark.ACCENT),
        accentGlow = Color(BeaconGeneratedTokens.Dark.ACCENT_GLOW),
        accentSoft = Color(BeaconGeneratedTokens.Dark.ACCENT_SOFT),
        accentInk = Color(BeaconGeneratedTokens.Dark.ACCENT_INK),
        text = Color(BeaconGeneratedTokens.Dark.TEXT_PRIMARY),
        textSecondary = Color(BeaconGeneratedTokens.Dark.TEXT_SECONDARY),
        textMuted = Color(BeaconGeneratedTokens.Dark.TEXT_MUTED),
        hairline = Color(BeaconGeneratedTokens.Dark.HAIRLINE),
        specularRim = Color(BeaconGeneratedTokens.Dark.SPECULAR_RIM),
        good = Color(BeaconGeneratedTokens.SUCCESS),
        warn = Color(BeaconGeneratedTokens.WARNING),
        error = Color(BeaconGeneratedTokens.DANGER),
    )
    BeaconSurfaceMode.LIGHT -> BeaconPhonePalette(
        isDark = false,
        modeName = BeaconGeneratedTokens.Light.NAME,
        bg = Color(BeaconGeneratedTokens.Light.BG_PRIMARY),
        bgElevated = Color(BeaconGeneratedTokens.Light.BG_ELEVATED),
        surface = Color(BeaconGeneratedTokens.Light.SURFACE),
        surfaceMuted = Color(BeaconGeneratedTokens.Light.SURFACE_MUTED),
        primary = Color(BeaconGeneratedTokens.Light.PRIMARY),
        primaryInk = Color(BeaconGeneratedTokens.Light.PRIMARY_INK),
        accent = Color(BeaconGeneratedTokens.Light.ACCENT),
        accentGlow = Color(BeaconGeneratedTokens.Light.ACCENT_GLOW),
        accentSoft = Color(BeaconGeneratedTokens.Light.ACCENT_SOFT),
        accentInk = Color(BeaconGeneratedTokens.Light.ACCENT_INK),
        text = Color(BeaconGeneratedTokens.Light.TEXT_PRIMARY),
        textSecondary = Color(BeaconGeneratedTokens.Light.TEXT_SECONDARY),
        textMuted = Color(BeaconGeneratedTokens.Light.TEXT_MUTED),
        hairline = Color(BeaconGeneratedTokens.Light.HAIRLINE),
        specularRim = Color(BeaconGeneratedTokens.Light.SPECULAR_RIM),
        good = Color(BeaconGeneratedTokens.SUCCESS),
        warn = Color(BeaconGeneratedTokens.WARNING),
        error = Color(BeaconGeneratedTokens.DANGER),
    )
}

private val LocalBeaconPalette = staticCompositionLocalOf {
    beaconPaletteFor(BeaconSurfaceMode.DARK)
}

enum class KovaTab(val label: String) {
    Hub("Hub"),
    PcMirror("PC Screen"),
    Watch("Watch"),
    Settings("Settings"),
}

enum class HubDevice {
    PC,
    WATCH,
    TV,
}

data class PermissionSnapshot(
    val notificationsGranted: Boolean,
    val cameraGranted: Boolean,
    val notificationAccess: Boolean,
    val accessibilityEnabled: Boolean,
    val dndGranted: Boolean,
    val batteryUnrestricted: Boolean,
) {
    val allCoreGranted: Boolean
        get() = notificationsGranted && notificationAccess && accessibilityEnabled
}

data class PhoneDashboardState(
    val watchConnected: Boolean = false,
    val watchName: String? = null,
    val watchBattery: Int? = null,
    val phoneBattery: Int = 100,
    val autoStartEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val routines: List<Routine> = emptyList(),
    val permissions: PermissionSnapshot = PermissionSnapshot(
        notificationsGranted = false,
        cameraGranted = false,
        notificationAccess = false,
        accessibilityEnabled = false,
        dndGranted = false,
        batteryUnrestricted = false,
    ),
    val sentCount: Int = 0,
    val receivedCount: Int = 0,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KovaPhoneApp(
    state: PhoneDashboardState,
    showOnboardingInitially: Boolean,
    onDismissOnboarding: () -> Unit,
    onRequestRuntimePermissions: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenDnd: () -> Unit,
    onOpenBattery: () -> Unit,
    onToggleAutoStart: (Boolean) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onPickFileForWatch: () -> Unit,
    onPickFileForPc: () -> Unit,
    onRingWatch: () -> Unit,
    onRunRoutine: (Routine) -> Unit,
    onRefreshWatch: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current
    val desktopState by WifiDesktopClient.state.collectAsStateWithLifecycle()
    val desktopFrame by WifiDesktopClient.frame.collectAsStateWithLifecycle()
    val surfaceMode by PhoneThemeState.surfaceMode.collectAsStateWithLifecycle()
    val palette = remember(surfaceMode) { beaconPaletteFor(surfaceMode) }

    var showOnboarding by rememberSaveable { mutableStateOf(showOnboardingInitially) }
    var currentTab by rememberSaveable { mutableStateOf(KovaTab.Hub) }
    var guidedDevice by remember { mutableStateOf<HubDevice?>(null) }

    LaunchedEffect(Unit) {
        PhoneThemeState.surfaceMode.value = OrbitThemeStore.loadMode(context)
        WifiDesktopClient.discoverOnce()
    }

    if (!view.isInEditMode) {
        SideEffect {
            val window = (context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            val isLight = surfaceMode == BeaconSurfaceMode.LIGHT
            controller.isAppearanceLightStatusBars = isLight
            controller.isAppearanceLightNavigationBars = isLight
        }
    }

    val onSelectSurfaceMode: (BeaconSurfaceMode) -> Unit = { mode ->
        if (surfaceMode != mode) {
            OrbitSoundEngine.play(context, OrbitCue.TAP, 0.25f)
            OrbitThemeStore.saveMode(context, mode)
            PhoneThemeState.surfaceMode.value = mode
        }
    }

    val colorScheme = remember(palette) {
        if (palette.isDark) {
            darkColorScheme(
                primary = palette.accent,
                onPrimary = palette.accentInk,
                background = palette.bg,
                surface = palette.surface,
                onBackground = palette.text,
                onSurface = palette.text,
            )
        } else {
            lightColorScheme(
                primary = palette.accent,
                onPrimary = palette.accentInk,
                background = palette.bg,
                surface = palette.surface,
                onBackground = palette.text,
                onSurface = palette.text,
            )
        }
    }

    CompositionLocalProvider(LocalBeaconPalette provides palette) {
        MaterialTheme(colorScheme = colorScheme) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.bg)
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                if (showOnboarding) {
                    OnboardingScreen(
                        permissions = state.permissions,
                        onRequestRuntime = {
                            OrbitSoundEngine.play(context, OrbitCue.TAP, 0.35f)
                            onRequestRuntimePermissions()
                        },
                        onOpenNotificationAccess = onOpenNotificationAccess,
                        onOpenAccessibility = onOpenAccessibility,
                        onOpenDnd = onOpenDnd,
                        onOpenBattery = onOpenBattery,
                        onContinue = {
                            OrbitSoundEngine.play(context, OrbitCue.CONNECTED, 0.4f)
                            showOnboarding = false
                            onDismissOnboarding()
                        },
                    )
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Top brand header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(
                                    text = BeaconGeneratedTokens.APP_NAME,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.text,
                                    letterSpacing = (-0.5).sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = when {
                                        desktopState.link == DesktopLinkState.Connected ->
                                            "PC Wi-Fi live · ${desktopState.pcName ?: desktopState.discovered.firstOrNull()?.name ?: desktopState.connectedHost}"
                                        state.watchConnected ->
                                            "Watch linked${state.watchBattery?.let { " · $it%" } ?: ""}"
                                        else -> "Ready to link devices"
                                    },
                                    fontSize = 12.sp,
                                    color = if (desktopState.link == DesktopLinkState.Connected || state.watchConnected)
                                        palette.good else palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SurfaceModeHeaderPill(
                                    mode = surfaceMode,
                                    onToggle = {
                                        val next = if (surfaceMode == BeaconSurfaceMode.DARK) {
                                            BeaconSurfaceMode.LIGHT
                                        } else {
                                            BeaconSurfaceMode.DARK
                                        }
                                        onSelectSurfaceMode(next)
                                    },
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(palette.bgElevated)
                                        .border(1.dp, palette.hairline, RoundedCornerShape(10.dp))
                                        .clickable {
                                            OrbitSoundEngine.play(context, OrbitCue.TAP, 0.3f)
                                            WifiDesktopClient.discoverOnce()
                                            onRefreshWatch()
                                        }
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Scan Wi-Fi",
                                        tint = palette.accent,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = "Scan",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = palette.text,
                                    )
                                }
                            }
                        }

                        // Active Tab Content
                        Box(modifier = Modifier.weight(1f)) {
                            AnimatedContent(
                                targetState = currentTab,
                                transitionSpec = {
                                    fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                                },
                                label = "tab",
                            ) { tab ->
                                when (tab) {
                                    KovaTab.Hub -> HubTab(
                                        state = state,
                                        desktopState = desktopState,
                                        onActivateDevice = { dev ->
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            OrbitSoundEngine.play(context, OrbitCue.CONNECTED, 0.4f)
                                            when (dev) {
                                                HubDevice.PC -> {
                                                    val firstPc = desktopState.discovered.firstOrNull()
                                                    if (desktopState.link == DesktopLinkState.Connected) {
                                                        currentTab = KovaTab.PcMirror
                                                    } else if (firstPc != null) {
                                                        WifiDesktopClient.connect(firstPc.host, firstPc.port, firstPc.name)
                                                        currentTab = KovaTab.PcMirror
                                                    } else {
                                                        guidedDevice = HubDevice.PC
                                                    }
                                                }
                                                HubDevice.WATCH -> {
                                                    if (state.watchConnected) currentTab = KovaTab.Watch
                                                    else guidedDevice = HubDevice.WATCH
                                                }
                                                HubDevice.TV -> guidedDevice = HubDevice.TV
                                            }
                                        },
                                        onOpenPcMirror = { currentTab = KovaTab.PcMirror },
                                        onPickFileForPc = onPickFileForPc,
                                        onPickFileForWatch = onPickFileForWatch,
                                        onOpenPermissions = { showOnboarding = true },
                                    )
                                    KovaTab.PcMirror -> PcMirrorTab(
                                        desktopState = desktopState,
                                        frame = desktopFrame,
                                        onPickFileForPc = onPickFileForPc,
                                    )
                                    KovaTab.Watch -> WatchTab(
                                        state = state,
                                        onRingWatch = onRingWatch,
                                        onPickFileForWatch = onPickFileForWatch,
                                        onRunRoutine = onRunRoutine,
                                    )
                                    KovaTab.Settings -> SettingsTab(
                                        state = state,
                                        surfaceMode = surfaceMode,
                                        onSelectSurfaceMode = onSelectSurfaceMode,
                                        onToggleAutoStart = onToggleAutoStart,
                                        onToggleSound = onToggleSound,
                                        onOpenPermissions = { showOnboarding = true },
                                    )
                                }
                            }
                        }

                        // Bottom Glass Navigation Bar
                        KovaBottomNav(
                            current = currentTab,
                            onSelect = { tab ->
                                if (currentTab != tab) {
                                    OrbitSoundEngine.play(context, OrbitCue.TAP, 0.25f)
                                    currentTab = tab
                                }
                            },
                        )
                    }
                }

                if (guidedDevice != null) {
                    GuidedConnectSheet(
                        device = guidedDevice!!,
                        desktopState = desktopState,
                        watchConnected = state.watchConnected,
                        onConnectPc = { pc ->
                            WifiDesktopClient.connect(pc.host, pc.port, pc.name)
                            guidedDevice = null
                            currentTab = KovaTab.PcMirror
                        },
                        onManualConnectPc = { ip ->
                            WifiDesktopClient.connect(ip, WifiDesktopClient.STREAM_PORT, ip)
                            guidedDevice = null
                            currentTab = KovaTab.PcMirror
                        },
                        onScanWifi = { WifiDesktopClient.discoverOnce() },
                        onDismiss = { guidedDevice = null },
                    )
                }
            }
        }
    }
}

@Composable
private fun SurfaceModeHeaderPill(
    mode: BeaconSurfaceMode,
    onToggle: () -> Unit,
) {
    val palette = LocalBeaconPalette.current
    val isDark = mode == BeaconSurfaceMode.DARK
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.bgElevated)
            .border(1.dp, palette.hairline, RoundedCornerShape(10.dp))
            .clickable { onToggle() }
            .padding(horizontal = 10.dp, vertical = 7.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(palette.accent),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = if (isDark) "Dark" else "Light",
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = palette.text,
        )
    }
}

@Composable
private fun OnboardingScreen(
    permissions: PermissionSnapshot,
    onRequestRuntime: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenDnd: () -> Unit,
    onOpenBattery: () -> Unit,
    onContinue: () -> Unit,
) {
    val palette = LocalBeaconPalette.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "Welcome to ${BeaconGeneratedTokens.APP_NAME}",
                fontSize = 28.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.text,
                letterSpacing = (-0.6).sp,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Grant access once right here so Watch sync, Wi-Fi PC mirror, and media controls work smoothly from day one.",
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = palette.textSecondary,
            )
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = onRequestRuntime,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(BeaconGeneratedTokens.RADIUS_BUTTON_DP.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.accentInk,
                ),
            ) {
                Text("Allow Notifications & Torch", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
        }

        item {
            PermissionRowCard(
                title = "Notifications & Background Status",
                subtitle = "Keeps ${BeaconGeneratedTokens.APP_NAME} link active reliably",
                granted = permissions.notificationsGranted,
                onClick = onRequestRuntime,
            )
        }
        item {
            PermissionRowCard(
                title = "Media Notification Access",
                subtitle = "Syncs now playing & volume across Watch and PC",
                granted = permissions.notificationAccess,
                onClick = onOpenNotificationAccess,
            )
        }
        item {
            PermissionRowCard(
                title = "Accessibility Control",
                subtitle = "Runs Watch routines and quick lock actions",
                granted = permissions.accessibilityEnabled,
                onClick = onOpenAccessibility,
            )
        }
        item {
            PermissionRowCard(
                title = "Do Not Disturb Access",
                subtitle = "Lets Watch silence phone ringtone in class",
                granted = permissions.dndGranted,
                onClick = onOpenDnd,
            )
        }
        item {
            PermissionRowCard(
                title = "Unrestricted Battery",
                subtitle = "Prevents Android from sleeping ${BeaconGeneratedTokens.APP_NAME} in background",
                granted = permissions.batteryUnrestricted,
                onClick = onOpenBattery,
            )
        }

        item {
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onContinue,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (permissions.allCoreGranted) palette.accent else palette.surfaceMuted,
                    contentColor = if (permissions.allCoreGranted) palette.accentInk else palette.text,
                ),
            ) {
                Text(
                    text = if (permissions.allCoreGranted) {
                        "Enter ${BeaconGeneratedTokens.APP_NAME} Hub"
                    } else {
                        "Continue to ${BeaconGeneratedTokens.APP_NAME} Hub"
                    },
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                )
            }
        }
    }
}

@Composable
private fun PermissionRowCard(
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalBeaconPalette.current
    GlassCard(onClick = if (!granted) onClick else null) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, fontSize = 12.5.sp, color = palette.textSecondary)
            }
            if (granted) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.good.copy(alpha = 0.15f))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = palette.good, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Granted", fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = palette.good)
                }
            } else {
                Text(
                    text = "Enable",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.accentSoft)
                        .border(1.dp, palette.hairline, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun HubTab(
    state: PhoneDashboardState,
    desktopState: DesktopUiState,
    onActivateDevice: (HubDevice) -> Unit,
    onOpenPcMirror: () -> Unit,
    onPickFileForPc: () -> Unit,
    onPickFileForWatch: () -> Unit,
    onOpenPermissions: () -> Unit,
) {
    val palette = LocalBeaconPalette.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SuperDeviceRadialCard(
                pcDiscovered = desktopState.discovered.firstOrNull(),
                pcConnected = desktopState.link == DesktopLinkState.Connected,
                pcName = desktopState.pcName ?: desktopState.discovered.firstOrNull()?.name,
                watchConnected = state.watchConnected,
                watchName = state.watchName,
                onActivateDevice = onActivateDevice,
            )
        }

        if (!state.permissions.allCoreGranted) {
            item {
                GlassCard(onClick = onOpenPermissions) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text("Finish permissions setup", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
                            Text("Tap to grant remaining background access", fontSize = 12.sp, color = palette.warn)
                        }
                        Text("Fix", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = palette.accent)
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickTile(
                    title = "PC Screen",
                    subtitle = if (desktopState.link == DesktopLinkState.Connected) "Live on Wi-Fi" else "Mirror & control",
                    accent = desktopState.link == DesktopLinkState.Connected,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenPcMirror,
                )
                QuickTile(
                    title = "Beam to PC",
                    subtitle = "Send files over Wi-Fi",
                    accent = false,
                    modifier = Modifier.weight(1f),
                    onClick = onPickFileForPc,
                )
            }
        }

        item {
            GlassCard {
                Text("How to connect your devices", fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
                Spacer(Modifier.height(10.dp))
                GuideStepRow("1", "PC over Wi-Fi", "Open ${BeaconGeneratedTokens.APP_NAME} on Windows on the same Wi-Fi. Drag PC to This Phone above to view & control your desktop.")
                Spacer(Modifier.height(8.dp))
                GuideStepRow("2", "Galaxy Watch", "Open ${BeaconGeneratedTokens.APP_NAME} on Watch -> tap Windows or Phone -> pair once. Use the bezel to switch devices.")
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onPickFileForWatch,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(BeaconGeneratedTokens.RADIUS_BUTTON_DP.dp),
                    border = BorderStroke(1.dp, palette.hairline),
                ) {
                    Text("Beam file to Watch (${state.sentCount} sent)", color = palette.text)
                }
            }
        }
    }
}

@Composable
private fun GuideStepRow(num: String, title: String, desc: String) {
    val palette = LocalBeaconPalette.current
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(palette.accentSoft),
            contentAlignment = Alignment.Center,
        ) {
            Text(num, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = palette.accent)
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
            Text(desc, fontSize = 12.sp, lineHeight = 17.sp, color = palette.textSecondary)
        }
    }
}

@Composable
private fun SuperDeviceRadialCard(
    pcDiscovered: DiscoveredDesktop?,
    pcConnected: Boolean,
    pcName: String?,
    watchConnected: Boolean,
    watchName: String?,
    onActivateDevice: (HubDevice) -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalBeaconPalette.current
    val reduced = remember { OrbitMotion.isReduced(context) }
    val inf = rememberInfiniteTransition(label = "hub")
    val pulse by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse",
    )

    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var draggingDevice by remember { mutableStateOf<HubDevice?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }

    GlassCard {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text("Super Device", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
                    Text("Drag a device into This Phone to connect", fontSize = 12.sp, color = palette.textSecondary)
                }
                Text(
                    text = if (pcDiscovered != null || pcConnected) "Wi-Fi Ready" else "Scanning",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (pcConnected || pcDiscovered != null) palette.good else palette.accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (pcConnected || pcDiscovered != null) palette.good.copy(alpha = 0.15f) else palette.accentSoft,
                        )
                        .border(1.dp, palette.hairline, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            if (pcDiscovered != null && !pcConnected) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.accentSoft)
                        .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(palette.accent),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${shortDeviceLabel(pcDiscovered.name, "Windows PC")} appeared — drag it into This Phone to connect",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .clip(RoundedCornerShape(BeaconGeneratedTokens.RADIUS_CARD_DP.dp))
                    .background(
                        Brush.radialGradient(
                            colors = listOf(palette.accentSoft, palette.bgElevated, palette.bg),
                        ),
                    )
                    .border(1.dp, palette.hairline, RoundedCornerShape(BeaconGeneratedTokens.RADIUS_CARD_DP.dp))
                    .onSizeChanged { boxSize = it },
            ) {
                val w = boxSize.width.toFloat().coerceAtLeast(1f)
                val h = boxSize.height.toFloat().coerceAtLeast(1f)
                val center = Offset(w * 0.5f, h * 0.52f)
                val pcHome = Offset(w * 0.22f, h * 0.28f)
                val watchHome = Offset(w * 0.78f, h * 0.28f)

                val pcPos = if (draggingDevice == HubDevice.PC) pcHome + dragOffset else pcHome
                val watchPos = if (draggingDevice == HubDevice.WATCH) watchHome + dragOffset else watchHome

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val orbitR = size.minDimension * 0.34f
                    drawCircle(
                        color = palette.accent.copy(alpha = 0.22f),
                        radius = orbitR,
                        center = center,
                        style = Stroke(1.5f),
                    )
                    if (!reduced) {
                        drawCircle(
                            color = palette.accentGlow.copy(alpha = (1f - pulse) * 0.32f),
                            radius = orbitR * (0.55f + pulse * 0.55f),
                            center = center,
                            style = Stroke(2f),
                        )
                    }

                    // Link beams
                    val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
                    drawLine(
                        color = if (pcConnected) palette.good else if (pcDiscovered != null) palette.accent else palette.hairline,
                        start = center,
                        end = pcPos,
                        strokeWidth = if (pcConnected) 3.5f else 2f,
                        pathEffect = if (pcConnected) null else dash,
                    )
                    drawLine(
                        color = if (watchConnected) palette.good else palette.hairline,
                        start = center,
                        end = watchPos,
                        strokeWidth = if (watchConnected) 3.5f else 2f,
                        pathEffect = if (watchConnected) null else dash,
                    )
                }

                // Center Phone Orb
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .graphicsLayer {
                            translationX = center.x - 42.dp.toPx()
                            translationY = center.y - 42.dp.toPx()
                        }
                        .clip(CircleShape)
                        .background(palette.surface)
                        .border(1.5.dp, palette.accent, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("This Phone", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
                        Text(stateLabel(pcConnected, watchConnected), fontSize = 10.sp, color = palette.textSecondary)
                    }
                }

                // Satellite Bubbles (PC + Watch; TV appears only when discoverable/paired)
                SatelliteBubble(
                    label = shortDeviceLabel(pcName, "Windows PC"),
                    sub = when {
                        pcConnected -> "Wi-Fi live"
                        pcDiscovered != null -> "Pairable · Wi-Fi"
                        else -> "Tap for guide"
                    },
                    device = HubDevice.PC,
                    live = pcConnected,
                    ready = pcDiscovered != null,
                    position = pcPos,
                    onTap = { onActivateDevice(HubDevice.PC) },
                    onDrag = { delta ->
                        draggingDevice = HubDevice.PC
                        dragOffset += delta
                    },
                    onDragEnd = {
                        val dropped = hypot(pcPos.x - center.x, pcPos.y - center.y) < 130f
                        draggingDevice = null
                        dragOffset = Offset.Zero
                        if (dropped) onActivateDevice(HubDevice.PC)
                    },
                )

                SatelliteBubble(
                    label = shortDeviceLabel(watchName, "Galaxy Watch"),
                    sub = if (watchConnected) "Connected" else "Tap to pair",
                    device = HubDevice.WATCH,
                    live = watchConnected,
                    ready = false,
                    position = watchPos,
                    onTap = { onActivateDevice(HubDevice.WATCH) },
                    onDrag = { delta ->
                        draggingDevice = HubDevice.WATCH
                        dragOffset += delta
                    },
                    onDragEnd = {
                        val dropped = hypot(watchPos.x - center.x, watchPos.y - center.y) < 130f
                        draggingDevice = null
                        dragOffset = Offset.Zero
                        if (dropped) onActivateDevice(HubDevice.WATCH)
                    },
                )
            }
        }
    }
}

private fun stateLabel(pcConnected: Boolean, watchConnected: Boolean): String {
    val count = (if (pcConnected) 1 else 0) + (if (watchConnected) 1 else 0)
    return if (count == 0) "Core" else "$count linked"
}

@Composable
private fun DeviceGlyphIcon(device: HubDevice, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(18.dp)) {
        val stroke = Stroke(width = 1.6.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
        when (device) {
            HubDevice.PC -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(2f, 3f),
                    size = androidx.compose.ui.geometry.Size(size.width - 4f, size.height * 0.62f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f, 3f),
                    style = stroke,
                )
                drawLine(tint, Offset(size.width * 0.3f, size.height * 0.85f), Offset(size.width * 0.7f, size.height * 0.85f), 1.6.dp.toPx())
            }
            HubDevice.WATCH -> {
                drawCircle(color = tint, radius = size.minDimension * 0.34f, style = stroke)
                drawLine(tint, Offset(size.width * 0.5f, size.height * 0.05f), Offset(size.width * 0.5f, size.height * 0.16f), 1.6.dp.toPx())
                drawLine(tint, Offset(size.width * 0.5f, size.height * 0.84f), Offset(size.width * 0.5f, size.height * 0.95f), 1.6.dp.toPx())
            }
            HubDevice.TV -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(1.5f, 4f),
                    size = androidx.compose.ui.geometry.Size(size.width - 3f, size.height * 0.58f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f, 3f),
                    style = stroke,
                )
            }
        }
    }
}

private fun shortDeviceLabel(raw: String?, fallback: String): String {
    val s = raw?.trim().orEmpty()
    if (s.isEmpty()) return fallback
    if (s.contains("Watch", ignoreCase = true) && s.length > 14) return "Galaxy Watch"
    return if (s.length > 14) s.take(13) + "…" else s
}

@Composable
private fun SatelliteBubble(
    label: String,
    sub: String,
    device: HubDevice,
    live: Boolean,
    ready: Boolean,
    position: Offset,
    onTap: () -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
) {
    val palette = LocalBeaconPalette.current
    Row(
        modifier = Modifier
            .widthIn(min = 96.dp, max = 140.dp)
            .graphicsLayer {
                translationX = (position.x - 62.dp.toPx()).coerceAtLeast(8f)
                translationY = (position.y - 24.dp.toPx()).coerceAtLeast(8f)
            }
            .clip(RoundedCornerShape(16.dp))
            .background(palette.surface.copy(alpha = 0.94f))
            .border(
                1.dp,
                when {
                    live -> palette.good
                    ready -> palette.accent
                    else -> palette.hairline
                },
                RoundedCornerShape(16.dp),
            )
            .pointerInput(label) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var dragged = false
                    var lastPos = down.position
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull() ?: break
                        if (!ch.pressed) {
                            if (!dragged) onTap() else onDragEnd()
                            break
                        }
                        val delta = ch.position - lastPos
                        lastPos = ch.position
                        if (!dragged && hypot(ch.position.x - down.position.x, ch.position.y - down.position.y) > 10f) {
                            dragged = true
                        }
                        if (dragged) {
                            ch.consume()
                            onDrag(delta)
                        }
                    }
                }
            }
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DeviceGlyphIcon(
            device = device,
            tint = if (live) palette.good else palette.accent,
        )
        Spacer(Modifier.width(7.dp))
        Column {
            Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, fontSize = 9.5.sp, color = if (live) palette.good else palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PcMirrorTab(
    desktopState: DesktopUiState,
    frame: Bitmap?,
    onPickFileForPc: () -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalBeaconPalette.current
    var manualIp by rememberSaveable { mutableStateOf(desktopState.connectedHost ?: "") }
    var showTypeDialog by remember { mutableStateOf(false) }
    var draftText by remember { mutableStateOf("") }
    var mirrorSize by remember { mutableStateOf(IntSize.Zero) }
    var isFullscreen by remember { mutableStateOf(false) }
    var fsMirrorSize by remember { mutableStateOf(IntSize.Zero) }
    var showFsKeyboard by remember { mutableStateOf(false) }
    var fsDraftText by remember { mutableStateOf("") }
    val fsFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            if (desktopState.link != DesktopLinkState.Connected) {
                GlassCard {
                    Text("Connect to PC (Wi-Fi Only)", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = desktopState.statusNote ?: "Open ${BeaconGeneratedTokens.APP_NAME} on your laptop on the same Wi-Fi.",
                        fontSize = 12.5.sp,
                        color = palette.textSecondary,
                    )
                    Spacer(Modifier.height(10.dp))

                    desktopState.discovered.forEach { pc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(BeaconGeneratedTokens.RADIUS_BUTTON_DP.dp))
                                .background(palette.accentSoft)
                                .border(1.dp, palette.hairline, RoundedCornerShape(BeaconGeneratedTokens.RADIUS_BUTTON_DP.dp))
                                .clickable {
                                    OrbitSoundEngine.play(context, OrbitCue.TAP, 0.35f)
                                    WifiDesktopClient.connect(pc.host, pc.port, pc.name)
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(pc.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${pc.host}:${pc.port} · ${pc.width}x${pc.height}", fontSize = 11.5.sp, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text("Connect", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.accent)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = manualIp,
                            onValueChange = { manualIp = it },
                            placeholder = { Text("PC Wi-Fi IP (e.g. 192.168.1.45)", fontSize = 12.5.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.accent,
                                unfocusedBorderColor = palette.hairline,
                                focusedTextColor = palette.text,
                                unfocusedTextColor = palette.text,
                                focusedPlaceholderColor = palette.textMuted,
                                unfocusedPlaceholderColor = palette.textMuted,
                                cursorColor = palette.accent,
                            ),
                        )
                        Button(
                            onClick = { WifiDesktopClient.connect(manualIp) },
                            shape = RoundedCornerShape(BeaconGeneratedTokens.RADIUS_BUTTON_DP.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.accentInk,
                            ),
                        ) {
                            Text("Go")
                        }
                    }
                }
            } else {
                // Live interactive PC Screen Mirror
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(desktopState.pcName ?: "Windows PC", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Tap: click · Hold: right-click · Drag: move", fontSize = 11.5.sp, color = palette.textSecondary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { isFullscreen = true }) {
                                Text("Fullscreen", color = palette.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            TextButton(onClick = { WifiDesktopClient.disconnect() }) {
                                Text("Disconnect", color = palette.error, fontSize = 12.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))

                    val haptics = LocalHapticFeedback.current
                    val latestMirrorSize by rememberUpdatedState(mirrorSize)
                    val ratio = (desktopState.screenWidth.toFloat() / desktopState.screenHeight.coerceAtLeast(1)).coerceIn(0.8f, 2.4f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(ratio)
                            .clip(RoundedCornerShape(BeaconGeneratedTokens.RADIUS_BUTTON_DP.dp))
                            .background(Color.Black)
                            .border(1.dp, palette.hairline, RoundedCornerShape(BeaconGeneratedTokens.RADIUS_BUTTON_DP.dp))
                            .onSizeChanged { mirrorSize = it }
                            .pointerInput(desktopState.connectedHost) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    var moved = false
                                    var longPressed = false
                                    while (true) {
                                        val ev = withTimeoutOrNull(if (!moved && !longPressed) 380L else 60_000L) {
                                            awaitPointerEvent()
                                        }
                                        val sz = latestMirrorSize
                                        val w = sz.width.coerceAtLeast(1)
                                        val h = sz.height.coerceAtLeast(1)
                                        if (ev == null) {
                                            if (!moved && !longPressed) {
                                                longPressed = true
                                                val nx = (down.position.x / w).coerceIn(0f, 1f)
                                                val ny = (down.position.y / h).coerceIn(0f, 1f)
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                WifiDesktopClient.sendPointer(nx, ny, 2)
                                            }
                                            continue
                                        }
                                        val ch = ev.changes.firstOrNull() ?: break
                                        if (!ch.pressed) {
                                            if (!moved && !longPressed) {
                                                val nx = (ch.position.x / w).coerceIn(0f, 1f)
                                                val ny = (ch.position.y / h).coerceIn(0f, 1f)
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                WifiDesktopClient.sendPointer(nx, ny, 1)
                                            }
                                            break
                                        }
                                        if (hypot(ch.position.x - down.position.x, ch.position.y - down.position.y) > viewConfiguration.touchSlop) {
                                            moved = true
                                        }
                                        if (moved && !longPressed) {
                                            ch.consume()
                                            val nx = (ch.position.x / w).coerceIn(0f, 1f)
                                            val ny = (ch.position.y / h).coerceIn(0f, 1f)
                                            WifiDesktopClient.sendPointer(nx, ny, 0)
                                        }
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (frame != null) {
                            Image(
                                bitmap = frame.asImageBitmap(),
                                contentDescription = "PC Screen",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.FillBounds,
                            )
                        } else {
                            Text("Waiting for PC screen stream…", color = palette.textSecondary, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        // Wi-Fi Desktop Quick Controls (Close, Minimize, Mute, Media, Type, File)
        item {
            GlassCard {
                Text("Desktop & Window Controls (Wi-Fi)", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
                Spacer(Modifier.height(10.dp))
                val actions = listOf(
                    "Close App" to "close_window",
                    "Minimize" to "minimize_window",
                    "Max / Restore" to "maximize_window",
                    "Mute PC" to "mute",
                    "Vol -" to "vol_down",
                    "Vol +" to "vol_up",
                    "Play / Pause" to "play_pause",
                    "Alt + Tab" to "alt_tab",
                    "Minimize All" to "minimize_all",
                    "Lock PC" to "lock",
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(actions) { (label, cmd) ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(BeaconGeneratedTokens.RADIUS_BUTTON_DP.dp))
                                .background(palette.surfaceMuted)
                                .border(1.dp, palette.hairline, RoundedCornerShape(BeaconGeneratedTokens.RADIUS_BUTTON_DP.dp))
                                .clickable {
                                    OrbitSoundEngine.play(context, OrbitCue.TAP, 0.35f)
                                    WifiDesktopClient.sendAction(cmd)
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = palette.text)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { showTypeDialog = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(BeaconGeneratedTokens.RADIUS_BUTTON_DP.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.accentInk,
                        ),
                    ) {
                        Text("Type on PC", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = onPickFileForPc,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(BeaconGeneratedTokens.RADIUS_BUTTON_DP.dp),
                        border = BorderStroke(1.dp, palette.hairline),
                    ) {
                        Text("Send File (Wi-Fi)", color = palette.text, fontSize = 13.sp)
                    }
                }
            }
        }
    }

    if (showTypeDialog) {
        AlertDialog(
            onDismissRequest = { showTypeDialog = false },
            containerColor = palette.surface,
            title = { Text("Type to PC over Wi-Fi", color = palette.text) },
            text = {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { draftText = it },
                    placeholder = { Text("Text to insert on PC") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.hairline,
                        focusedTextColor = palette.text,
                        unfocusedTextColor = palette.text,
                        focusedPlaceholderColor = palette.textMuted,
                        unfocusedPlaceholderColor = palette.textMuted,
                        cursorColor = palette.accent,
                    ),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        WifiDesktopClient.sendText(draftText)
                        draftText = ""
                        showTypeDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.accentInk,
                    ),
                ) { Text("Send") }
            },
            dismissButton = {
                TextButton(onClick = { showTypeDialog = false }) { Text("Cancel", color = palette.textSecondary) }
            },
        )
    }

    if (isFullscreen && desktopState.link == DesktopLinkState.Connected) {
        val haptics = LocalHapticFeedback.current
        val latestFsSize by rememberUpdatedState(fsMirrorSize)
        val ratio = (desktopState.screenWidth.toFloat() / desktopState.screenHeight.coerceAtLeast(1)).coerceIn(0.8f, 2.4f)
        Dialog(
            onDismissRequest = {
                showFsKeyboard = false
                isFullscreen = false
            },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(ratio)
                        .align(Alignment.Center)
                        .onSizeChanged { fsMirrorSize = it }
                        .pointerInput(desktopState.connectedHost, "fullscreen") {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                var moved = false
                                var longPressed = false
                                while (true) {
                                    val ev = withTimeoutOrNull(if (!moved && !longPressed) 380L else 60_000L) {
                                        awaitPointerEvent()
                                    }
                                    val sz = latestFsSize
                                    val w = sz.width.coerceAtLeast(1)
                                    val h = sz.height.coerceAtLeast(1)
                                    if (ev == null) {
                                        if (!moved && !longPressed) {
                                            longPressed = true
                                            val nx = (down.position.x / w).coerceIn(0f, 1f)
                                            val ny = (down.position.y / h).coerceIn(0f, 1f)
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            WifiDesktopClient.sendPointer(nx, ny, 2)
                                        }
                                        continue
                                    }
                                    val ch = ev.changes.firstOrNull() ?: break
                                    if (!ch.pressed) {
                                        if (!moved && !longPressed) {
                                            val nx = (ch.position.x / w).coerceIn(0f, 1f)
                                            val ny = (ch.position.y / h).coerceIn(0f, 1f)
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            WifiDesktopClient.sendPointer(nx, ny, 1)
                                        }
                                        break
                                    }
                                    if (hypot(ch.position.x - down.position.x, ch.position.y - down.position.y) > viewConfiguration.touchSlop) {
                                        moved = true
                                    }
                                    if (moved && !longPressed) {
                                        ch.consume()
                                        val nx = (ch.position.x / w).coerceIn(0f, 1f)
                                        val ny = (ch.position.y / h).coerceIn(0f, 1f)
                                        WifiDesktopClient.sendPointer(nx, ny, 0)
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (frame != null) {
                        Image(
                            bitmap = frame.asImageBitmap(),
                            contentDescription = "PC Screen Fullscreen",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.FillBounds,
                        )
                    } else {
                        Text("Waiting for PC screen stream…", color = palette.textSecondary, fontSize = 13.sp)
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (showFsKeyboard) {
                        LaunchedEffect(Unit) {
                            fsFocusRequester.requestFocus()
                            keyboardController?.show()
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.surface.copy(alpha = 0.94f))
                                .border(1.dp, palette.hairline, RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                if (fsDraftText.isEmpty()) {
                                    Text("Type to laptop…", color = palette.textMuted, fontSize = 13.sp)
                                }
                                BasicTextField(
                                    value = fsDraftText,
                                    onValueChange = { next ->
                                        if (next.contains('\n')) {
                                            val cleaned = next.replace("\r", "").replace("\n", "")
                                            if (cleaned.isNotEmpty()) WifiDesktopClient.sendText(cleaned)
                                            WifiDesktopClient.sendAction("enter")
                                            fsDraftText = ""
                                        } else {
                                            fsDraftText = next
                                        }
                                    },
                                    singleLine = true,
                                    textStyle = TextStyle(color = palette.text, fontSize = 13.sp),
                                    cursorBrush = SolidColor(palette.accent),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                    keyboardActions = KeyboardActions(
                                        onSend = {
                                            if (fsDraftText.isNotEmpty()) {
                                                WifiDesktopClient.sendText(fsDraftText)
                                                fsDraftText = ""
                                            }
                                            WifiDesktopClient.sendAction("enter")
                                        },
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(fsFocusRequester),
                                )
                            }
                            TextButton(
                                onClick = {
                                    if (fsDraftText.isNotEmpty()) {
                                        WifiDesktopClient.sendText(fsDraftText)
                                        fsDraftText = ""
                                    } else {
                                        WifiDesktopClient.sendAction("enter")
                                    }
                                },
                            ) {
                                Text("Send", color = palette.accent, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.surface.copy(alpha = 0.92f))
                            .border(1.dp, palette.hairline, RoundedCornerShape(16.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.surfaceMuted)
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    WifiDesktopClient.sendAction("click")
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Left Click", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.surfaceMuted)
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    WifiDesktopClient.sendAction("right_click")
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Right Click", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (showFsKeyboard) palette.accent else palette.accentSoft)
                                .clickable {
                                    showFsKeyboard = !showFsKeyboard
                                    if (!showFsKeyboard) keyboardController?.hide()
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "Keyboard",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (showFsKeyboard) palette.accentInk else palette.accent,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.error.copy(alpha = 0.16f))
                                .clickable {
                                    showFsKeyboard = false
                                    keyboardController?.hide()
                                    isFullscreen = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Exit", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchTab(
    state: PhoneDashboardState,
    onRingWatch: () -> Unit,
    onPickFileForWatch: () -> Unit,
    onRunRoutine: (Routine) -> Unit,
) {
    val palette = LocalBeaconPalette.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            GlassCard {
                Text(
                    text = state.watchName ?: "Galaxy Watch",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (state.watchConnected) "Connected${state.watchBattery?.let { " · Battery $it%" } ?: ""}"
                    else "Open ${BeaconGeneratedTokens.APP_NAME} on Watch to connect",
                    fontSize = 13.sp,
                    color = if (state.watchConnected) palette.good else palette.textSecondary,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onRingWatch,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(BeaconGeneratedTokens.RADIUS_BUTTON_DP.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.accentInk,
                        ),
                    ) { Text("Ring Watch") }
                    OutlinedButton(
                        onClick = onPickFileForWatch,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(BeaconGeneratedTokens.RADIUS_BUTTON_DP.dp),
                        border = BorderStroke(1.dp, palette.hairline),
                    ) { Text("Send File", color = palette.text) }
                }
            }
        }

        item {
            Text("Synced Routines (${state.routines.size})", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = palette.textSecondary)
        }

        if (state.routines.isEmpty()) {
            item {
                GlassCard {
                    Text("No routines recorded yet", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = palette.text)
                    Text("Record tap routines from Accessibility or Watch to run them anytime.", fontSize = 12.5.sp, color = palette.textSecondary)
                }
            }
        } else {
            items(state.routines) { routine ->
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(routine.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${routine.steps.size} step(s)", fontSize = 12.sp, color = palette.textSecondary)
                        }
                        Button(
                            onClick = { onRunRoutine(routine) },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.accentInk,
                            ),
                        ) { Text("Run") }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTab(
    state: PhoneDashboardState,
    surfaceMode: BeaconSurfaceMode,
    onSelectSurfaceMode: (BeaconSurfaceMode) -> Unit,
    onToggleAutoStart: (Boolean) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onOpenPermissions: () -> Unit,
) {
    val palette = LocalBeaconPalette.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            GlassCard {
                Text("Appearance", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${palette.modeName} · ${if (surfaceMode == BeaconSurfaceMode.DARK) "Dark" else "Light"} surface",
                    fontSize = 12.sp,
                    color = palette.textSecondary,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.bgElevated)
                        .border(1.dp, palette.hairline, RoundedCornerShape(10.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    BeaconSurfaceMode.entries.forEach { mode ->
                        val selected = mode == surfaceMode
                        val label = when (mode) {
                            BeaconSurfaceMode.DARK -> "${BeaconGeneratedTokens.Dark.NAME} · Dark"
                            BeaconSurfaceMode.LIGHT -> "${BeaconGeneratedTokens.Light.NAME} · Light"
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) palette.accentSoft else Color.Transparent)
                                .let { mod ->
                                    if (selected) mod.border(1.dp, palette.accent, RoundedCornerShape(10.dp)) else mod
                                }
                                .clickable { onSelectSurfaceMode(mode) }
                                .padding(vertical = 8.dp, horizontal = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) palette.text else palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text("Sound FX", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
                        Text("Tactile tones on taps & device links", fontSize = 12.sp, color = palette.textSecondary)
                    }
                    Switch(
                        checked = state.soundEnabled,
                        onCheckedChange = onToggleSound,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.accentInk,
                            checkedTrackColor = palette.accent,
                            uncheckedThumbColor = palette.textSecondary,
                            uncheckedTrackColor = palette.surfaceMuted,
                            uncheckedBorderColor = palette.hairline,
                        ),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text("Keep Background Service Active", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
                        Text("Auto-start on boot for instant Watch & PC relay", fontSize = 12.sp, color = palette.textSecondary)
                    }
                    Switch(
                        checked = state.autoStartEnabled,
                        onCheckedChange = onToggleAutoStart,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.accentInk,
                            checkedTrackColor = palette.accent,
                            uncheckedThumbColor = palette.textSecondary,
                            uncheckedTrackColor = palette.surfaceMuted,
                            uncheckedBorderColor = palette.hairline,
                        ),
                    )
                }
            }
        }

        item {
            GlassCard(onClick = onOpenPermissions) {
                Text("Permissions & Setup", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
                Text("Review Notifications, Accessibility, DND, and Battery", fontSize = 12.sp, color = palette.textSecondary)
            }
        }

        item {
            GlassCard {
                Text("${BeaconGeneratedTokens.APP_NAME} · ${BeaconGeneratedTokens.VERSION_LABEL}", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
                Spacer(Modifier.height(4.dp))
                Text("Built by ${BeaconGeneratedTokens.DEVELOPER}", fontSize = 13.sp, color = palette.accent, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(4.dp))
                Text("Phone <-> PC Wi-Fi remote screen, Watch Air Mouse, and File Beam.", fontSize = 12.sp, color = palette.textSecondary)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GuidedConnectSheet(
    device: HubDevice,
    desktopState: DesktopUiState,
    watchConnected: Boolean,
    onConnectPc: (DiscoveredDesktop) -> Unit,
    onManualConnectPc: (String) -> Unit,
    onScanWifi: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalBeaconPalette.current
    var ip by remember { mutableStateOf("") }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = when (device) {
                    HubDevice.PC -> "Connect to Windows PC (Wi-Fi)"
                    HubDevice.WATCH -> "Pair Galaxy Watch"
                    HubDevice.TV -> "Connect to Android TV"
                },
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.text,
            )
            when (device) {
                HubDevice.PC -> {
                    Text(
                        "1. Open ${BeaconGeneratedTokens.APP_NAME} on your Windows PC on the same Wi-Fi.\n2. Tap a discovered PC below or enter its local IP.",
                        fontSize = 13.sp,
                        color = palette.textSecondary,
                    )
                    desktopState.discovered.forEach { pc ->
                        Button(
                            onClick = { onConnectPc(pc) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(BeaconGeneratedTokens.RADIUS_BUTTON_DP.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.accentInk,
                            ),
                        ) { Text("Connect to ${pc.name} (${pc.host})", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = ip,
                            onValueChange = { ip = it },
                            placeholder = { Text("Enter PC IP") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.accent,
                                unfocusedBorderColor = palette.hairline,
                                focusedTextColor = palette.text,
                                unfocusedTextColor = palette.text,
                                focusedPlaceholderColor = palette.textMuted,
                                unfocusedPlaceholderColor = palette.textMuted,
                                cursorColor = palette.accent,
                            ),
                        )
                        Button(
                            onClick = { if (ip.isNotBlank()) onManualConnectPc(ip) },
                            shape = RoundedCornerShape(BeaconGeneratedTokens.RADIUS_BUTTON_DP.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.accentInk,
                            ),
                        ) { Text("Connect") }
                    }
                    OutlinedButton(
                        onClick = onScanWifi,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(BeaconGeneratedTokens.RADIUS_BUTTON_DP.dp),
                        border = BorderStroke(1.dp, palette.hairline),
                    ) {
                        Text("Rescan Wi-Fi", color = palette.text)
                    }
                }
                HubDevice.WATCH -> {
                    Text(
                        if (watchConnected) "Your Watch is already connected via Wear OS."
                        else "1. Install & open ${BeaconGeneratedTokens.APP_NAME} on your Galaxy Watch.\n2. Keep Bluetooth on between Phone and Watch.\n3. Tap Windows -> Pair on Watch to link your PC too.",
                        fontSize = 13.sp,
                        color = palette.textSecondary,
                    )
                }
                HubDevice.TV -> {
                    Text(
                        "1. Open ${BeaconGeneratedTokens.APP_NAME} TV on your Android TV on the same Wi-Fi.\n2. Pair from your Watch under the TV tab.",
                        fontSize = 13.sp,
                        color = palette.textSecondary,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val palette = LocalBeaconPalette.current
    val mod = modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(BeaconGeneratedTokens.RADIUS_CARD_DP.dp))
        .background(palette.surface)
        .border(1.dp, palette.hairline, RoundedCornerShape(BeaconGeneratedTokens.RADIUS_CARD_DP.dp))
        .let { if (onClick != null) it.clickable { onClick() } else it }
        .padding(BeaconGeneratedTokens.SPACE_LG_DP.dp)
    Column(modifier = mod) {
        content()
    }
}

@Composable
private fun QuickTile(
    title: String,
    subtitle: String,
    accent: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalBeaconPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (accent) palette.accentSoft else palette.surface)
            .border(1.dp, if (accent) palette.accent else palette.hairline, RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(14.dp),
    ) {
        Text(title, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, fontSize = 12.sp, color = if (accent) palette.accent else palette.textSecondary)
    }
}

@Composable
private fun KovaBottomNav(
    current: KovaTab,
    onSelect: (KovaTab) -> Unit,
) {
    val palette = LocalBeaconPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.bgElevated)
            .border(1.dp, palette.hairline)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        KovaTab.entries.forEach { tab ->
            val selected = tab == current
            val icon = when (tab) {
                KovaTab.Hub -> Icons.Rounded.Home
                KovaTab.PcMirror -> Icons.Rounded.PlayArrow
                KovaTab.Watch -> Icons.Rounded.Notifications
                KovaTab.Settings -> Icons.Rounded.Settings
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(BeaconGeneratedTokens.RADIUS_BUTTON_DP.dp))
                    .background(if (selected) palette.accentSoft else Color.Transparent)
                    .clickable { onSelect(tab) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = tab.label,
                    tint = if (selected) palette.accent else palette.textSecondary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = tab.label,
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) palette.text else palette.textSecondary,
                )
            }
        }
    }
}
