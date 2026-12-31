package com.pieceofsheit.watchremote.wear

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.rotary.onPreRotaryScrollEvent
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.Text
import com.pieceofsheit.watchremote.shared.DiscoveredTv
import com.pieceofsheit.watchremote.shared.OrbitCue
import com.pieceofsheit.watchremote.shared.OrbitMotion
import com.pieceofsheit.watchremote.shared.OrbitSoundEngine
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private sealed interface DialHit {
    data object None : DialHit
    data object Center : DialHit
    data class Arc(val target: HubTarget) : DialHit
}

private data class DialSegmentSpec(
    val target: HubTarget,
    val label: String,
    val centerAngleDeg: Float,
    val glyph: DeviceGlyph,
    val link: LinkState?,
    val dimmed: Boolean,
)

@Composable
fun HubScreen(
    pc: BleState,
    phone: DeviceState,
    tv: TvClientState = TvClientState(),
    transport: PhoneTransport? = null,
    pendingCount: Int = 0,
    onWindows: () -> Unit,
    onAndroid: () -> Unit,
    onTv: () -> Unit = {},
    onPairTv: (DiscoveredTv) -> Unit = {},
    onApprovePairTv: () -> Unit = {},
    onCancelPairTv: () -> Unit = {},
    onSettings: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val reduceMotion = remember(context) { OrbitMotion.isReduced(context) }

    val dialTargets = remember {
        listOf(HubTarget.Windows, HubTarget.Android, HubTarget.Tv, HubTarget.Settings)
    }
    var focusedIndex by rememberSaveable { mutableIntStateOf(0) }
    val focusedTarget = dialTargets[focusedIndex.coerceIn(0, dialTargets.lastIndex)]
    var pressedHit by remember { mutableStateOf<DialHit>(DialHit.None) }
    var dismissedTvIds by rememberSaveable { mutableStateOf(arrayListOf<String>()) }

    val focusRequester = remember { FocusRequester() }
    val rotary = remember { RotaryClicks(detentPixels = 120f, cooldownMs = 0L) }

    val hasTv = tv.paired || tv.availableTvs.isNotEmpty()
    val tvLink = if (tv.paired) tv.link else LinkState.NotPaired
    val activeLinks = listOf(pc.link, phone.link, tvLink).count { it == LinkState.Connected }
    val live = activeLinks > 0
    val connecting = !live && (
        pc.link == LinkState.Connecting ||
            phone.link == LinkState.Connecting ||
            (tv.paired && tv.link == LinkState.Connecting)
        )

    LaunchedEffect(tv.availableTvs, tv.paired) {
        if (tv.paired || tv.availableTvs.isEmpty()) dismissedTvIds = arrayListOf()
    }
    val foundTv = if (!tv.paired) {
        tv.availableTvs.firstOrNull { it.id !in dismissedTvIds }
    } else {
        null
    }
    val overlayOpen = tv.pairing is PairingUi.Confirm || foundTv != null

    LaunchedEffect(overlayOpen) {
        if (!overlayOpen) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    fun activate(target: HubTarget) {
        val action = when (target) {
            HubTarget.Windows -> onWindows
            HubTarget.Android -> onAndroid
            HubTarget.Tv -> onTv
            HubTarget.Settings -> onSettings
            HubTarget.None -> null
        }
        if (action != null) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            OrbitSoundEngine.play(context, OrbitCue.TAP, 0.25f)
            action()
        }
    }

    fun handleRotary(verticalScrollPixels: Float): Boolean {
        if (overlayOpen) return false
        val steps = rotary.onScroll(verticalScrollPixels)
        if (steps != 0) {
            val stepDir = if (steps > 0) 1 else -1
            focusedIndex = (focusedIndex + stepDir + dialTargets.size) % dialTargets.size
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            OrbitSoundEngine.play(context, OrbitCue.TAP, 0.18f)
        }
        return true
    }

    val segments = listOf(
        DialSegmentSpec(
            target = HubTarget.Windows,
            label = "PC",
            centerAngleDeg = -135f,
            glyph = DeviceGlyph.Monitor,
            link = pc.link,
            dimmed = false,
        ),
        DialSegmentSpec(
            target = HubTarget.Android,
            label = "Phone",
            centerAngleDeg = -45f,
            glyph = DeviceGlyph.Phone,
            link = phone.link,
            dimmed = false,
        ),
        DialSegmentSpec(
            target = HubTarget.Tv,
            label = "TV",
            centerAngleDeg = 45f,
            glyph = DeviceGlyph.Tv,
            link = tvLink,
            dimmed = !hasTv,
        ),
        DialSegmentSpec(
            target = HubTarget.Settings,
            label = "Settings",
            centerAngleDeg = 135f,
            glyph = DeviceGlyph.Settings,
            link = null,
            dimmed = false,
        ),
    )

    val activeAccent = orbitAccentColor()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OrbitColor.Background)
            .onPreRotaryScrollEvent { event -> handleRotary(event.verticalScrollPixels) }
            .onRotaryScrollEvent { event -> handleRotary(event.verticalScrollPixels) }
            .then(
                if (!overlayOpen) {
                    Modifier
                        .focusRequester(focusRequester)
                        .focusable()
                } else {
                    Modifier
                },
            )
            .pointerInput(overlayOpen, focusedTarget) {
                if (overlayOpen) return@pointerInput
                detectTapGestures(
                    onPress = { offset ->
                        val hit = dialHitTest(
                            x = offset.x,
                            y = offset.y,
                            width = size.width.toFloat(),
                            height = size.height.toFloat(),
                        )
                        pressedHit = hit
                        if (hit != DialHit.None) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        tryAwaitRelease()
                        pressedHit = DialHit.None
                    },
                    onTap = { offset ->
                        when (
                            val hit = dialHitTest(
                                x = offset.x,
                                y = offset.y,
                                width = size.width.toFloat(),
                                height = size.height.toFloat(),
                            )
                        ) {
                            is DialHit.Arc -> {
                                val idx = dialTargets.indexOf(hit.target)
                                if (idx >= 0) focusedIndex = idx
                                activate(hit.target)
                            }
                            DialHit.Center -> activate(focusedTarget)
                            DialHit.None -> Unit
                        }
                    },
                )
            }
            .semantics {
                contentDescription = buildString {
                    append("Kova. PC ${pc.pcName ?: "not paired"}, ${statusLabel(pc.link)}. ")
                    append("Phone ${phone.name ?: "not paired"}, ${statusLabel(phone.link)}. ")
                    append("TV ${tv.tvName ?: "not paired"}, ${statusLabel(tvLink)}. ")
                    append("Settings.")
                }
                customActions = listOf(
                    CustomAccessibilityAction("PC") { onWindows(); true },
                    CustomAccessibilityAction("Phone") { onAndroid(); true },
                    CustomAccessibilityAction("TV") { onTv(); true },
                    CustomAccessibilityAction("Settings") { onSettings(); true },
                )
            },
    ) {
        DialBackdropCanvas(
            segments = segments,
            focusedTarget = focusedTarget,
            pressedHit = pressedHit,
            accent = activeAccent,
            live = live,
            connecting = connecting,
            reduceMotion = reduceMotion,
        )

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val minDimPx = min(constraints.maxWidth, constraints.maxHeight).toFloat()
            val arcRadiusPx = minDimPx * 0.372f
            val coreDiameter = minOf(maxWidth, maxHeight) * 0.41f

            segments.forEach { seg ->
                val rad = seg.centerAngleDeg * PI / 180.0
                val offsetX = (cos(rad) * arcRadiusPx).roundToInt()
                val offsetY = (sin(rad) * arcRadiusPx).roundToInt()
                val isFocused = focusedTarget == seg.target
                val isPressed = pressedHit == DialHit.Arc(seg.target)

                DialSegmentContent(
                    spec = seg,
                    focused = isFocused,
                    pressed = isPressed,
                    accent = activeAccent,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset { IntOffset(offsetX, offsetY) },
                )
            }

            KovaCoreOrb(
                activeLinks = activeLinks,
                live = live,
                connecting = connecting,
                focusedTarget = focusedTarget,
                pressed = pressedHit == DialHit.Center,
                accent = activeAccent,
                transport = transport,
                pendingCount = pendingCount,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(coreDiameter),
            )
        }

        val pairing = tv.pairing
        if (pairing is PairingUi.Confirm) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(OrbitColor.Background.copy(alpha = 0.78f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                contentAlignment = Alignment.Center,
            ) {
                OrbitCard(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .widthIn(max = 190.dp),
                    accent = activeAccent,
                ) {
                    Text(
                        text = "Confirm TV code",
                        fontSize = 11.sp,
                        color = OrbitColor.Muted,
                    )
                    Text(
                        text = pairing.code,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = activeAccent,
                    )
                    Text(
                        text = pairing.name,
                        fontSize = 11.sp,
                        color = OrbitColor.Text,
                    )
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 42.dp)
                        .widthIn(max = 190.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OrbitActionChip(
                        label = "Cancel",
                        danger = true,
                        onClick = onCancelPairTv,
                        modifier = Modifier.weight(1f),
                    )
                    OrbitActionChip(
                        label = "Approve",
                        selected = true,
                        accent = activeAccent,
                        onClick = onApprovePairTv,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        } else if (foundTv != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(OrbitColor.Background.copy(alpha = 0.78f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                contentAlignment = Alignment.Center,
            ) {
                OrbitCard(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .widthIn(max = 190.dp),
                    accent = activeAccent,
                ) {
                    Text(
                        text = "TV found",
                        fontSize = 11.sp,
                        color = OrbitColor.Muted,
                    )
                    Text(
                        text = foundTv.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = OrbitColor.Text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Pair this TV?",
                        fontSize = 11.sp,
                        color = OrbitColor.Muted,
                    )
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 42.dp)
                        .widthIn(max = 190.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OrbitActionChip(
                        label = "Later",
                        onClick = {
                            dismissedTvIds = ArrayList(dismissedTvIds).apply { add(foundTv.id) }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    OrbitActionChip(
                        label = "Pair",
                        selected = true,
                        accent = activeAccent,
                        onClick = { onPairTv(foundTv) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

private fun dialHitTest(x: Float, y: Float, width: Float, height: Float): DialHit {
    if (width <= 0f || height <= 0f) return DialHit.None
    val cx = width / 2f
    val cy = height / 2f
    val dx = x - cx
    val dy = y - cy
    val dist = hypot(dx, dy)
    val minDim = min(width, height)
    if (dist <= minDim * 0.21f) return DialHit.Center
    if (dist > minDim * 0.495f) return DialHit.None
    return when {
        dx < 0f && dy < 0f -> DialHit.Arc(HubTarget.Windows)
        dx >= 0f && dy < 0f -> DialHit.Arc(HubTarget.Android)
        dx >= 0f && dy >= 0f -> DialHit.Arc(HubTarget.Tv)
        else -> DialHit.Arc(HubTarget.Settings)
    }
}

@Composable
private fun DialBackdropCanvas(
    segments: List<DialSegmentSpec>,
    focusedTarget: HubTarget,
    pressedHit: DialHit,
    accent: Color,
    live: Boolean,
    connecting: Boolean,
    reduceMotion: Boolean,
) {
    val haloAlpha = if ((live || connecting) && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "core-halo")
        val pulse by transition.animateFloat(
            initialValue = 0.14f,
            targetValue = 0.34f,
            animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Reverse),
            label = "halo-alpha",
        )
        pulse
    } else if (live) {
        0.22f
    } else {
        0.10f
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val minDim = size.minDimension
        val center = Offset(size.width / 2f, size.height / 2f)
        val trackRadius = minDim * 0.372f
        val arcStroke = minDim * 0.165f
        val rimRadius = trackRadius + arcStroke * 0.48f

        // Subtle breathing Electric Indigo halo behind the Kova Core orb
        val haloColor = if (connecting && !live) OrbitColor.Warn else accent
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    haloColor.copy(alpha = haloAlpha),
                    OrbitColor.Glow.copy(alpha = haloAlpha * 0.35f),
                    Color.Transparent,
                ),
                center = center,
                radius = minDim * 0.31f,
            ),
            radius = minDim * 0.31f,
            center = center,
        )

        // Inner orbital guide ring
        drawCircle(
            color = OrbitColor.Border,
            radius = minDim * 0.25f,
            center = center,
            style = Stroke(width = 1.dp.toPx()),
        )

        val arcTopLeft = Offset(center.x - trackRadius, center.y - trackRadius)
        val arcSize = Size(trackRadius * 2f, trackRadius * 2f)
        val rimTopLeft = Offset(center.x - rimRadius, center.y - rimRadius)
        val rimSize = Size(rimRadius * 2f, rimRadius * 2f)

        segments.forEach { seg ->
            val isFocused = focusedTarget == seg.target
            val isPressed = pressedHit == DialHit.Arc(seg.target)
            val startAngle = seg.centerAngleDeg - 28f
            val sweepAngle = 56f

            val fillColor = when {
                isPressed -> accent.copy(alpha = 0.28f)
                isFocused -> OrbitColor.AccentSoft.copy(alpha = 0.95f)
                else -> OrbitColor.SurfaceVariant.copy(alpha = if (seg.dimmed) 0.52f else 0.88f)
            }

            // Outer bezel-hugging pill arc
            drawArc(
                color = fillColor,
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = arcStroke, cap = StrokeCap.Round),
            )

            // Focused Electric Indigo aura rim
            if (isFocused) {
                drawArc(
                    color = accent.copy(alpha = 0.72f),
                    startAngle = startAngle,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = arcStroke, cap = StrokeCap.Round),
                )
                // Re-fill inner body so the stroke acts as a crisp rim highlight
                drawArc(
                    color = OrbitColor.AccentSoft.copy(alpha = 0.96f),
                    startAngle = startAngle,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = arcStroke - 3.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // Live connection status rim indicator along the outer bezel
            val statusRimColor = when {
                seg.link == LinkState.Connected -> OrbitColor.Good
                seg.link == LinkState.Connecting -> OrbitColor.Warn
                isFocused -> OrbitColor.Glow
                else -> OrbitColor.Border
            }
            val statusAlpha = when {
                seg.link == LinkState.Connected -> 0.95f
                seg.link == LinkState.Connecting -> 0.90f
                isFocused -> 0.85f
                else -> 0.35f
            }
            drawArc(
                color = statusRimColor.copy(alpha = statusAlpha),
                startAngle = seg.centerAngleDeg - 18f,
                sweepAngle = 36f,
                useCenter = false,
                topLeft = rimTopLeft,
                size = rimSize,
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
private fun DialSegmentContent(
    spec: DialSegmentSpec,
    focused: Boolean,
    pressed: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else if (focused) 1.04f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
        label = "dial-seg-scale",
    )
    val iconTint = when {
        spec.link == LinkState.Connected -> OrbitColor.Good
        focused -> OrbitColor.Text
        else -> accent
    }
    Column(
        modifier = modifier
            .alpha(if (spec.dimmed && !focused) 0.48f else 1f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        DeviceGlyphCanvas(glyph = spec.glyph, accent = iconTint)
        Spacer(Modifier.size(2.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (spec.link != null) {
                val dotColor = when (spec.link) {
                    LinkState.Connected -> OrbitColor.Good
                    LinkState.Connecting -> OrbitColor.Warn
                    LinkState.Disconnected, LinkState.NotPaired ->
                        if (focused) accent else OrbitColor.TextMuted
                }
                Box(
                    modifier = Modifier
                        .size(4.5.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
            }
            Text(
                text = spec.label,
                color = if (focused) OrbitColor.Text else OrbitColor.Muted,
                fontSize = 9.5.sp,
                fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun KovaCoreOrb(
    activeLinks: Int,
    live: Boolean,
    connecting: Boolean,
    focusedTarget: HubTarget,
    pressed: Boolean,
    accent: Color,
    transport: PhoneTransport?,
    pendingCount: Int,
    modifier: Modifier = Modifier,
) {
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
        label = "core-press",
    )
    val rimColor = when {
        live -> OrbitColor.Good.copy(alpha = 0.72f)
        connecting -> OrbitColor.Warn.copy(alpha = 0.72f)
        else -> accent.copy(alpha = 0.65f)
    }
    val statusText = when {
        activeLinks > 0 -> "$activeLinks linked"
        connecting -> "Linking"
        transport != null -> transport.label
        else -> "Ready"
    }
    val statusColor = when {
        live -> OrbitColor.Good
        connecting -> OrbitColor.Warn
        else -> OrbitColor.Muted
    }
    val focusedLabel = when (focusedTarget) {
        HubTarget.Windows -> "PC"
        HubTarget.Android -> "Phone"
        HubTarget.Tv -> "TV"
        HubTarget.Settings -> "Settings"
        HubTarget.None -> "Ready"
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        OrbitColor.SurfaceVariant,
                        OrbitColor.Surface,
                    ),
                ),
            )
            .border(1.4.dp, rimColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 6.dp),
        ) {
            Text(
                text = "Kova",
                color = OrbitColor.Text,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            Spacer(Modifier.size(1.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(statusColor),
                )
                Text(
                    text = if (pendingCount > 0) "$pendingCount queued" else statusText,
                    color = if (pendingCount > 0) OrbitColor.Warn else statusColor,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.size(2.dp))
            Text(
                text = "Open $focusedLabel",
                color = OrbitColor.Glow,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

private enum class DeviceGlyph { Monitor, Phone, Tv, Settings }

@Composable
private fun DeviceGlyphCanvas(glyph: DeviceGlyph, accent: Color) {
    val width = when (glyph) {
        DeviceGlyph.Monitor -> 18.dp
        DeviceGlyph.Phone -> 12.dp
        DeviceGlyph.Tv -> 19.dp
        DeviceGlyph.Settings -> 15.dp
    }
    val height = when (glyph) {
        DeviceGlyph.Monitor -> 15.dp
        DeviceGlyph.Phone -> 17.dp
        DeviceGlyph.Tv -> 13.dp
        DeviceGlyph.Settings -> 15.dp
    }
    Canvas(Modifier.size(width, height)) {
        val stroke = 1.35.dp.toPx()
        when (glyph) {
            DeviceGlyph.Monitor -> {
                val screenHeight = size.height * 0.68f
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(0f, 0f),
                    size = Size(size.width, screenHeight),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                    style = Stroke(width = stroke),
                )
                drawLine(
                    color = accent,
                    start = Offset(size.width / 2f, screenHeight),
                    end = Offset(size.width / 2f, size.height * 0.86f),
                    strokeWidth = stroke,
                )
                drawLine(
                    color = accent,
                    start = Offset(size.width * 0.28f, size.height * 0.94f),
                    end = Offset(size.width * 0.72f, size.height * 0.94f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Square,
                )
            }
            DeviceGlyph.Phone -> {
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(0f, 0f),
                    size = Size(size.width, size.height),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                    style = Stroke(width = stroke),
                )
                drawLine(
                    color = accent,
                    start = Offset(size.width * 0.36f, size.height * 0.14f),
                    end = Offset(size.width * 0.64f, size.height * 0.14f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Square,
                )
                drawCircle(
                    color = accent,
                    radius = 1.dp.toPx(),
                    center = Offset(size.width / 2f, size.height * 0.88f),
                )
            }
            DeviceGlyph.Tv -> {
                val screenH = size.height * 0.78f
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(0f, 0f),
                    size = Size(size.width, screenH),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                    style = Stroke(width = stroke),
                )
                drawLine(
                    color = accent,
                    start = Offset(size.width * 0.22f, size.height * 0.95f),
                    end = Offset(size.width * 0.78f, size.height * 0.95f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
            DeviceGlyph.Settings -> {
                val c = Offset(size.width / 2f, size.height / 2f)
                val inner = size.minDimension * 0.24f
                val outer = size.minDimension * 0.40f
                drawCircle(color = accent, radius = inner, center = c, style = Stroke(width = stroke))
                for (i in 0 until 8) {
                    val rad = i * PI / 4.0
                    val dir = Offset(cos(rad).toFloat(), sin(rad).toFloat())
                    drawLine(
                        color = accent,
                        start = c + dir * (inner + 0.8.dp.toPx()),
                        end = c + dir * outer,
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }
                drawCircle(color = accent, radius = 1.dp.toPx(), center = c)
            }
        }
    }
}

private fun statusLabel(link: LinkState): String = link.statusLabel()
