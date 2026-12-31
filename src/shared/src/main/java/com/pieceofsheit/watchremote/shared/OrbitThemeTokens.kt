package com.pieceofsheit.watchremote.shared

import android.content.Context
import android.provider.Settings

/**
 * Brand identity & shared design tokens across Kova Watch, Phone, Android TV, and Windows.
 * All palette hex values are driven from src/shared/design/beacon-tokens.json via BeaconGeneratedTokens.
 */
object AetherBrand {
    const val APP_NAME = BeaconGeneratedTokens.APP_NAME
    const val DEVELOPER = BeaconGeneratedTokens.DEVELOPER
    const val VERSION_LABEL = BeaconGeneratedTokens.VERSION_LABEL
}

enum class BeaconSurfaceMode(val label: String) {
    DARK("Pearl & Ice"),
    LIGHT("Pearl & Gold"),
}

enum class OrbitAccent(
    val label: String,
    val primaryArgb: Long,
    val softSurfaceArgb: Long,
    val inkOnPrimaryArgb: Long,
) {
    BLUE("Ice", BeaconGeneratedTokens.Dark.ACCENT, BeaconGeneratedTokens.Dark.ACCENT_SOFT, BeaconGeneratedTokens.Dark.ACCENT_INK),
    PINK("Quartz", 0xFFF472B6L, 0xFF2D121BL, 0xFF06070AL),
    PURPLE("Lilac", 0xFFC4B5FDL, 0xFF221338L, 0xFF06070AL),
    TEAL("Mint", 0xFF2EE59DL, 0xFF0C261DL, 0xFF06070AL),
    AMBER("Gold", BeaconGeneratedTokens.Light.ACCENT, BeaconGeneratedTokens.Light.ACCENT_SOFT, BeaconGeneratedTokens.Light.ACCENT_INK),
    SILVER("Pearl", BeaconGeneratedTokens.Dark.PRIMARY, BeaconGeneratedTokens.Dark.SURFACE_MUTED, BeaconGeneratedTokens.Dark.PRIMARY_INK),
    ;

    fun next(): OrbitAccent {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

object OrbitPaletteTokens {
    const val BG_PRIMARY = BeaconGeneratedTokens.Dark.BG_PRIMARY
    const val BG_ELEVATED = BeaconGeneratedTokens.Dark.BG_ELEVATED
    const val SURFACE = BeaconGeneratedTokens.Dark.SURFACE
    const val SURFACE_MUTED = BeaconGeneratedTokens.Dark.SURFACE_MUTED
    const val HAIRLINE = BeaconGeneratedTokens.Dark.HAIRLINE
    const val SPECULAR_RIM = BeaconGeneratedTokens.Dark.SPECULAR_RIM

    const val ACCENT_PRIMARY = BeaconGeneratedTokens.Dark.ACCENT
    const val ACCENT_GLOW = BeaconGeneratedTokens.Dark.ACCENT_GLOW
    const val ACCENT_SOFT = BeaconGeneratedTokens.Dark.ACCENT_SOFT
    const val ACCENT_INK = BeaconGeneratedTokens.Dark.ACCENT_INK

    const val TEXT_PRIMARY = BeaconGeneratedTokens.Dark.TEXT_PRIMARY
    const val TEXT_SECONDARY = BeaconGeneratedTokens.Dark.TEXT_SECONDARY
    const val TEXT_MUTED = BeaconGeneratedTokens.Dark.TEXT_MUTED

    const val SUCCESS = BeaconGeneratedTokens.SUCCESS
    const val WARNING = BeaconGeneratedTokens.WARNING
    const val DANGER = BeaconGeneratedTokens.DANGER
}

object OrbitMotion {
    fun isReduced(context: Context): Boolean = runCatching {
        Settings.Global.getFloat(
            context.applicationContext.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) <= 0f
    }.getOrDefault(false)
}

object OrbitThemeStore {
    private const val PREFS_NAME = "orbit_theme_prefs"
    private const val KEY_ACCENT = "accent_name"
    private const val KEY_SURFACE_MODE = "surface_mode"

    fun load(context: Context): OrbitAccent {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ACCENT, OrbitAccent.BLUE.name)
        return OrbitAccent.entries.firstOrNull { it.name == raw } ?: OrbitAccent.BLUE
    }

    fun save(context: Context, accent: OrbitAccent) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACCENT, accent.name)
            .apply()
    }

    fun loadMode(context: Context): BeaconSurfaceMode {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SURFACE_MODE, BeaconSurfaceMode.DARK.name)
        return BeaconSurfaceMode.entries.firstOrNull { it.name == raw } ?: BeaconSurfaceMode.DARK
    }

    fun saveMode(context: Context, mode: BeaconSurfaceMode) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SURFACE_MODE, mode.name)
            .apply()
    }
}
