package com.pieceofsheit.watchremote.wear

/**
 * Converts rotary bezel scroll pixels into discrete click steps with a cooldown
 * so accidental bezel brushes do not fire rapid ghost clicks.
 */
internal class RotaryClicks(
    private val detentPixels: Float = 64f,
    private val cooldownMs: Long = 260L,
) {
    private var remainder = 0f
    private var lastClickMs = 0L

    fun onScroll(delta: Float): Int {
        if (!delta.isFinite() || delta == 0f) return 0
        remainder += delta
        val steps = (remainder / detentPixels).toInt()
        if (steps != 0) remainder -= steps * detentPixels
        return steps.coerceIn(-4, 4)
    }

    fun reset() {
        remainder = 0f
    }

    /**
     * Bezel direction to click: turning left (negative steps) is a left click,
     * turning right (positive steps) is a right click.
     */
    fun clickRightForSteps(steps: Int, nowMs: Long = System.currentTimeMillis()): Boolean? {
        if (steps == 0) return null
        if (nowMs - lastClickMs < cooldownMs) return null
        lastClickMs = nowMs
        return steps > 0
    }
}
