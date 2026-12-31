package com.pieceofsheit.watchremote.phone

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import androidx.core.graphics.ColorUtils
import com.pieceofsheit.watchremote.shared.OrbitCue
import com.pieceofsheit.watchremote.shared.OrbitMotion
import com.pieceofsheit.watchremote.shared.OrbitPaletteTokens
import com.pieceofsheit.watchremote.shared.OrbitSoundEngine
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Huawei Super-Device inspired radial hub for Kova.
 *
 * Shows This Phone at the center with Watch, PC, and TV satellites orbiting around it.
 * Users can tap any satellite to inspect/control it, or drag a satellite toward the
 * central Phone core to magnetically snap & link it.
 */
class AetherSuperDeviceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    enum class DeviceRole { PHONE, WATCH, PC, TV }

    data class SatelliteState(
        val role: DeviceRole,
        val label: String,
        val subtitle: String,
        val connected: Boolean,
        val paired: Boolean,
    )

    var onDeviceSelected: ((DeviceRole) -> Unit)? = null
    var onDeviceLinked: ((DeviceRole) -> Unit)? = null

    private var phoneSubtitle = "This Phone"
    private val satellites = mutableListOf(
        SatelliteState(DeviceRole.WATCH, "Watch", "Checking", connected = false, paired = false),
        SatelliteState(DeviceRole.PC, "PC", "Idle", connected = false, paired = false),
        SatelliteState(DeviceRole.TV, "TV", "Idle", connected = false, paired = false),
    )

    private val density = resources.displayMetrics.density
    private fun dpF(value: Float): Float = value * density

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()

    // Geometry
    private var cx = 0f
    private var cy = 0f
    private var orbitRadius = 0f
    private val coreRadius = dpF(36f)
    private val satRadius = dpF(27f)
    private val satAnglesDeg = floatArrayOf(-145f, -35f, 90f)
    private val satHome = Array(3) { PointF() }
    private val satPos = Array(3) { PointF() }

    // Drag & spring state
    private var draggedIndex = -1
    private var downX = 0f
    private var downY = 0f
    private var hasDragged = false
    private var wasInSnapZone = false
    private var springAnimator: ValueAnimator? = null

    // Continuous orbital wave animation
    private var wavePhase = 0f
    private var waveAnimator: ValueAnimator? = null

    // Colors
    private val accent = OrbitPaletteTokens.ACCENT_PRIMARY.toInt()
    private val accentGlow = OrbitPaletteTokens.ACCENT_GLOW.toInt()
    private val accentSoft = OrbitPaletteTokens.ACCENT_SOFT.toInt()
    private val surface = OrbitPaletteTokens.SURFACE.toInt()
    private val surfaceElevated = OrbitPaletteTokens.BG_ELEVATED.toInt()
    private val hairline = OrbitPaletteTokens.HAIRLINE.toInt()
    private val specularRim = OrbitPaletteTokens.SPECULAR_RIM.toInt()
    private val textPrimary = OrbitPaletteTokens.TEXT_PRIMARY.toInt()
    private val textSecondary = OrbitPaletteTokens.TEXT_SECONDARY.toInt()
    private val goodColor = OrbitPaletteTokens.SUCCESS.toInt()
    private val warnColor = OrbitPaletteTokens.WARNING.toInt()
    private val idleColor = OrbitPaletteTokens.TEXT_MUTED.toInt()

    // Paints
    private val bgGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dpF(1.2f)
    }
    private val dashedLinkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dpF(1.4f)
        color = hairline
        pathEffect = DashPathEffect(floatArrayOf(dpF(5f), dpF(5f)), 0f)
    }
    private val solidLinkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dpF(2.2f)
        strokeCap = Paint.Cap.ROUND
    }
    private val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val orbFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val orbRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dpF(1.2f)
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dpF(1.8f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textPrimary
        textSize = dpF(12.5f)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textSecondary
        textSize = dpF(10.5f)
        textAlign = Paint.Align.CENTER
    }
    private val beamPath = Path()
    private val iconRect = RectF()

    init {
        setLayerType(LAYER_TYPE_HARDWARE, null)
        isClickable = true
        contentDescription = "Kova Super-Device Hub. Tap or drag Watch, PC, or TV toward This Phone."
    }

    fun setDevices(
        watch: SatelliteState,
        pc: SatelliteState,
        tv: SatelliteState,
        phoneLabel: String = "This Phone",
    ) {
        satellites[0] = watch
        satellites[1] = pc
        satellites[2] = tv
        phoneSubtitle = phoneLabel
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredW = dpF(320f).toInt()
        val desiredH = dpF(276f).toInt()
        val w = resolveSize(desiredW, widthMeasureSpec)
        val h = resolveSize(desiredH, heightMeasureSpec)
        setMeasuredDimension(w, h)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        cx = w / 2f
        cy = h / 2f - dpF(6f)
        orbitRadius = min(w, h) * 0.34f

        bgGlowPaint.shader = RadialGradient(
            cx,
            cy,
            orbitRadius * 1.45f,
            intArrayOf(
                ColorUtils.setAlphaComponent(accent, 52),
                ColorUtils.setAlphaComponent(accentSoft, 28),
                Color.TRANSPARENT,
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )

        for (i in 0 until 3) {
            val rad = Math.toRadians(satAnglesDeg[i].toDouble())
            val hx = cx + (orbitRadius * cos(rad)).toFloat()
            val hy = cy + (orbitRadius * sin(rad)).toFloat()
            satHome[i].set(hx, hy)
            if (draggedIndex != i) {
                satPos[i].set(hx, hy)
            }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startWaveAnimation()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        waveAnimator?.cancel()
        waveAnimator = null
        springAnimator?.cancel()
        springAnimator = null
    }

    private fun startWaveAnimation() {
        waveAnimator?.cancel()
        if (OrbitMotion.isReduced(context)) {
            wavePhase = 0.35f
            invalidate()
            return
        }
        waveAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 3400L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                wavePhase = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return

        // 1. Ambient Electric Indigo orbital field
        canvas.drawCircle(cx, cy, orbitRadius * 1.45f, bgGlowPaint)

        // 2. Animated orbital wave rings
        val reduced = OrbitMotion.isReduced(context)
        for (i in 0 until 3) {
            val phase = if (reduced) (0.3f + i * 0.25f) else ((wavePhase + i / 3f) % 1f)
            val r = coreRadius + phase * (orbitRadius * 1.15f - coreRadius)
            val alpha = ((1f - phase) * 85f).toInt().coerceIn(8, 85)
            ringPaint.color = ColorUtils.setAlphaComponent(accentGlow, alpha)
            canvas.drawCircle(cx, cy, r, ringPaint)
        }

        // Static orbit track
        ringPaint.color = hairline
        canvas.drawCircle(cx, cy, orbitRadius, ringPaint)

        // 3. Connection links & magnetic drag beam
        for (i in 0 until 3) {
            val sat = satellites[i]
            val p = satPos[i]
            if (draggedIndex == i) {
                drawMagneticBeam(canvas, p.x, p.y)
            } else if (sat.connected) {
                solidLinkPaint.shader = LinearGradient(
                    cx,
                    cy,
                    p.x,
                    p.y,
                    ColorUtils.setAlphaComponent(accentGlow, 175),
                    ColorUtils.setAlphaComponent(goodColor, 150),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawLine(cx, cy, p.x, p.y, solidLinkPaint)
                solidLinkPaint.shader = null
            } else {
                canvas.drawLine(cx, cy, p.x, p.y, dashedLinkPaint)
            }
        }

        // 4. Central "This Phone" core orb
        drawCoreOrb(canvas)

        // 5. Satellite bubbles (Watch, PC, TV)
        for (i in 0 until 3) {
            drawSatellite(canvas, satellites[i], satPos[i], isDragged = draggedIndex == i)
        }
    }

    private fun drawMagneticBeam(canvas: Canvas, sx: Float, sy: Float) {
        val dist = hypot(sx - cx, sy - cy)
        val snapThreshold = orbitRadius * 0.52f
        val proximity = (1f - (dist / (orbitRadius * 1.1f))).coerceIn(0.15f, 1f)
        val inSnap = dist <= snapThreshold

        beamPath.reset()
        beamPath.moveTo(cx, cy)
        val midX = (cx + sx) / 2f + dpF(10f) * (1f - proximity)
        val midY = (cy + sy) / 2f - dpF(10f) * (1f - proximity)
        beamPath.quadTo(midX, midY, sx, sy)

        // Outer glow
        beamPaint.strokeWidth = dpF(8f) * proximity
        beamPaint.color = ColorUtils.setAlphaComponent(
            if (inSnap) goodColor else accentGlow,
            (80 * proximity).toInt(),
        )
        canvas.drawPath(beamPath, beamPaint)

        // Core beam
        beamPaint.strokeWidth = dpF(2.6f)
        beamPaint.color = if (inSnap) goodColor else accentGlow
        canvas.drawPath(beamPath, beamPaint)
    }

    private fun drawCoreOrb(canvas: Canvas) {
        val inSnap = draggedIndex >= 0 &&
            hypot(satPos[draggedIndex].x - cx, satPos[draggedIndex].y - cy) <= orbitRadius * 0.52f
        val r = if (inSnap) coreRadius * 1.09f else coreRadius

        orbFillPaint.shader = LinearGradient(
            cx - r,
            cy - r,
            cx + r,
            cy + r,
            accent,
            accentSoft,
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(cx, cy, r, orbFillPaint)
        orbFillPaint.shader = null

        orbRimPaint.color = if (inSnap) goodColor else specularRim
        orbRimPaint.strokeWidth = if (inSnap) dpF(2f) else dpF(1.3f)
        canvas.drawCircle(cx, cy, r, orbRimPaint)

        // Phone vector icon inside core
        iconPaint.color = Color.WHITE
        val iw = dpF(11f)
        val ih = dpF(17f)
        iconRect.set(cx - iw / 2f, cy - ih / 2f - dpF(2f), cx + iw / 2f, cy + ih / 2f - dpF(2f))
        canvas.drawRoundRect(iconRect, dpF(2.5f), dpF(2.5f), iconPaint)
        canvas.drawLine(cx - dpF(2.5f), iconRect.bottom - dpF(3f), cx + dpF(2.5f), iconRect.bottom - dpF(3f), iconPaint)

        // Core label below orb
        labelPaint.textSize = dpF(12f)
        labelPaint.color = textPrimary
        canvas.drawText(phoneSubtitle, cx, cy + r + dpF(15f), labelPaint)
    }

    private fun drawSatellite(
        canvas: Canvas,
        sat: SatelliteState,
        pos: PointF,
        isDragged: Boolean,
    ) {
        val r = if (isDragged) satRadius * 1.08f else satRadius

        orbFillPaint.shader = null
        orbFillPaint.color = when {
            isDragged -> accentSoft
            sat.connected -> ColorUtils.blendARGB(surface, accentSoft, 0.55f)
            else -> surfaceElevated
        }
        canvas.drawCircle(pos.x, pos.y, r, orbFillPaint)

        orbRimPaint.color = when {
            isDragged -> accentGlow
            sat.connected -> ColorUtils.setAlphaComponent(accentGlow, 170)
            sat.paired -> ColorUtils.setAlphaComponent(warnColor, 110)
            else -> hairline
        }
        orbRimPaint.strokeWidth = if (isDragged || sat.connected) dpF(1.5f) else dpF(1f)
        canvas.drawCircle(pos.x, pos.y, r, orbRimPaint)

        // Device icon
        iconPaint.color = if (sat.connected || isDragged) Color.WHITE else textSecondary
        drawRoleIcon(canvas, sat.role, pos.x, pos.y)

        // Semantic status dot at top-right of satellite orb
        val dotColor = when {
            sat.connected -> goodColor
            sat.paired -> warnColor
            else -> idleColor
        }
        val dotX = pos.x + r * 0.72f
        val dotY = pos.y - r * 0.72f
        dotPaint.color = surface
        canvas.drawCircle(dotX, dotY, dpF(5.5f), dotPaint)
        dotPaint.color = dotColor
        canvas.drawCircle(dotX, dotY, dpF(3.8f), dotPaint)

        // Label & status
        labelPaint.textSize = dpF(12f)
        labelPaint.color = if (sat.connected || isDragged) textPrimary else textSecondary
        canvas.drawText(sat.label, pos.x, pos.y + r + dpF(14f), labelPaint)

        subPaint.color = when {
            sat.connected -> goodColor
            sat.paired -> warnColor
            else -> idleColor
        }
        canvas.drawText(sat.subtitle, pos.x, pos.y + r + dpF(26f), subPaint)
    }

    private fun drawRoleIcon(canvas: Canvas, role: DeviceRole, x: Float, y: Float) {
        when (role) {
            DeviceRole.WATCH -> {
                val r = dpF(7.5f)
                iconRect.set(x - r, y - r, x + r, y + r)
                canvas.drawRoundRect(iconRect, dpF(3.5f), dpF(3.5f), iconPaint)
                canvas.drawLine(x - dpF(3.5f), y - r - dpF(3f), x + dpF(3.5f), y - r - dpF(3f), iconPaint)
                canvas.drawLine(x - dpF(3.5f), y + r + dpF(3f), x + dpF(3.5f), y + r + dpF(3f), iconPaint)
                canvas.drawLine(x, y, x, y - dpF(3.5f), iconPaint)
                canvas.drawLine(x, y, x + dpF(2.8f), y + dpF(1.5f), iconPaint)
            }
            DeviceRole.PC -> {
                val w = dpF(16f)
                val h = dpF(10.5f)
                iconRect.set(x - w / 2f, y - h / 2f - dpF(1.5f), x + w / 2f, y + h / 2f - dpF(1.5f))
                canvas.drawRoundRect(iconRect, dpF(2f), dpF(2f), iconPaint)
                canvas.drawLine(
                    x - w * 0.65f,
                    iconRect.bottom + dpF(3.5f),
                    x + w * 0.65f,
                    iconRect.bottom + dpF(3.5f),
                    iconPaint,
                )
            }
            DeviceRole.TV -> {
                val w = dpF(18f)
                val h = dpF(11.5f)
                iconRect.set(x - w / 2f, y - h / 2f - dpF(1.5f), x + w / 2f, y + h / 2f - dpF(1.5f))
                canvas.drawRoundRect(iconRect, dpF(2f), dpF(2f), iconPaint)
                canvas.drawLine(x - dpF(4f), iconRect.bottom + dpF(3.5f), x + dpF(4f), iconRect.bottom + dpF(3.5f), iconPaint)
            }
            DeviceRole.PHONE -> Unit
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val hit = findHitSatellite(event.x, event.y)
                if (hit >= 0) {
                    springAnimator?.cancel()
                    draggedIndex = hit
                    downX = event.x
                    downY = event.y
                    hasDragged = false
                    wasInSnapZone = false
                    parent?.requestDisallowInterceptTouchEvent(true)
                    invalidate()
                    return true
                }
                // Allow tapping central Phone core too
                if (hypot(event.x - cx, event.y - cy) <= coreRadius * 1.25f) {
                    OrbitSoundEngine.play(context, OrbitCue.TAP, 0.22f)
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    onDeviceSelected?.invoke(DeviceRole.PHONE)
                    return true
                }
            }

            MotionEvent.ACTION_MOVE -> {
                if (draggedIndex >= 0) {
                    val dx = event.x - downX
                    val dy = event.y - downY
                    if (!hasDragged && hypot(dx, dy) > touchSlop) {
                        hasDragged = true
                    }
                    if (hasDragged) {
                        val maxR = orbitRadius * 1.25f
                        val distFromCenter = hypot(event.x - cx, event.y - cy)
                        val clampedX: Float
                        val clampedY: Float
                        if (distFromCenter > maxR && distFromCenter > 0f) {
                            val scale = maxR / distFromCenter
                            clampedX = cx + (event.x - cx) * scale
                            clampedY = cy + (event.y - cy) * scale
                        } else {
                            clampedX = event.x
                            clampedY = event.y
                        }
                        satPos[draggedIndex].set(clampedX, clampedY)

                        val inSnap = hypot(clampedX - cx, clampedY - cy) <= orbitRadius * 0.52f
                        if (inSnap && !wasInSnapZone) {
                            wasInSnapZone = true
                            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            OrbitSoundEngine.play(context, OrbitCue.FOCUS, 0.28f)
                        } else if (!inSnap) {
                            wasInSnapZone = false
                        }
                        invalidate()
                    }
                    return true
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (draggedIndex >= 0) {
                    val idx = draggedIndex
                    val role = satellites[idx].role
                    val p = satPos[idx]
                    val inSnap = hasDragged &&
                        event.actionMasked == MotionEvent.ACTION_UP &&
                        hypot(p.x - cx, p.y - cy) <= orbitRadius * 0.52f

                    parent?.requestDisallowInterceptTouchEvent(false)
                    draggedIndex = -1

                    if (!hasDragged && event.actionMasked == MotionEvent.ACTION_UP) {
                        OrbitSoundEngine.play(context, OrbitCue.TAP, 0.25f)
                        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        onDeviceSelected?.invoke(role)
                    } else if (inSnap) {
                        OrbitSoundEngine.play(context, OrbitCue.CONNECTED, 0.4f)
                        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        springBackSatellite(idx)
                        (onDeviceLinked ?: onDeviceSelected)?.invoke(role)
                    } else {
                        springBackSatellite(idx)
                    }
                    invalidate()
                    return true
                }
            }
        }
        return super.onTouchEvent(event)
    }

    private fun findHitSatellite(x: Float, y: Float): Int {
        val hitR = satRadius * 1.45f
        for (i in 0 until 3) {
            if (hypot(x - satPos[i].x, y - satPos[i].y) <= hitR) {
                return i
            }
        }
        return -1
    }

    private fun springBackSatellite(index: Int) {
        val startX = satPos[index].x
        val startY = satPos[index].y
        val endX = satHome[index].x
        val endY = satHome[index].y

        if (OrbitMotion.isReduced(context)) {
            satPos[index].set(endX, endY)
            invalidate()
            return
        }

        springAnimator?.cancel()
        springAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 360L
            interpolator = OvershootInterpolator(1.45f)
            addUpdateListener { anim ->
                val t = anim.animatedValue as Float
                satPos[index].set(
                    startX + (endX - startX) * t,
                    startY + (endY - startY) * t,
                )
                invalidate()
            }
            start()
        }
    }
}
