import json
import os

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
TOKENS_PATH = os.path.join(ROOT, "shared", "design", "beacon-tokens.json")
KT_OUT = os.path.join(ROOT, "shared", "src", "main", "java", "com", "pieceofsheit", "watchremote", "shared", "BeaconTokens.kt")
CS_OUT = os.path.join(ROOT, "pcApp", "OrbitPC", "BeaconTokens.g.cs")


def hex_to_kt_argb(h: str) -> str:
    h = h.lstrip("#").upper()
    if len(h) == 6:
        h = "FF" + h
    return f"0x{h}L"


def main():
    with open(TOKENS_PATH, "r", encoding="utf-8") as f:
        data = json.load(f)

    brand = data["brand"]
    sem = data["semantic"]
    radii = data["radii"]
    sp = data["spacing"]
    dark = data["dark"]
    light = data["light"]

    kt = f'''// AUTO-GENERATED from src/shared/design/beacon-tokens.json — DO NOT EDIT BY HAND.
package com.pieceofsheit.watchremote.shared

object BeaconGeneratedTokens {{
    const val APP_NAME = "{brand["appName"]}"
    const val DEVELOPER = "{brand["developer"]}"
    const val VERSION_LABEL = "{brand["versionLabel"]}"

    const val SUCCESS = {hex_to_kt_argb(sem["success"])}
    const val WARNING = {hex_to_kt_argb(sem["warning"])}
    const val DANGER = {hex_to_kt_argb(sem["danger"])}

    const val RADIUS_CARD_DP = {radii["card"]}
    const val RADIUS_BUTTON_DP = {radii["button"]}
    const val SPACE_XS_DP = {sp["xs"]}
    const val SPACE_SM_DP = {sp["sm"]}
    const val SPACE_MD_DP = {sp["md"]}
    const val SPACE_LG_DP = {sp["lg"]}
    const val SPACE_XL_DP = {sp["xl"]}

    object Dark {{
        const val NAME = "{dark["name"]}"
        const val BG_PRIMARY = {hex_to_kt_argb(dark["bgPrimary"])}
        const val BG_ELEVATED = {hex_to_kt_argb(dark["bgElevated"])}
        const val SURFACE = {hex_to_kt_argb(dark["surface"])}
        const val SURFACE_MUTED = {hex_to_kt_argb(dark["surfaceMuted"])}
        const val PRIMARY = {hex_to_kt_argb(dark["primary"])}
        const val PRIMARY_INK = {hex_to_kt_argb(dark["primaryInk"])}
        const val ACCENT = {hex_to_kt_argb(dark["accent"])}
        const val ACCENT_GLOW = {hex_to_kt_argb(dark["accentGlow"])}
        const val ACCENT_SOFT = {hex_to_kt_argb(dark["accentSoft"])}
        const val ACCENT_INK = {hex_to_kt_argb(dark["accentInk"])}
        const val TEXT_PRIMARY = {hex_to_kt_argb(dark["textPrimary"])}
        const val TEXT_SECONDARY = {hex_to_kt_argb(dark["textSecondary"])}
        const val TEXT_MUTED = {hex_to_kt_argb(dark["textMuted"])}
        const val HAIRLINE = {hex_to_kt_argb(dark["hairline"])}
        const val SPECULAR_RIM = {hex_to_kt_argb(dark["specularRim"])}
    }}

    object Light {{
        const val NAME = "{light["name"]}"
        const val BG_PRIMARY = {hex_to_kt_argb(light["bgPrimary"])}
        const val BG_ELEVATED = {hex_to_kt_argb(light["bgElevated"])}
        const val SURFACE = {hex_to_kt_argb(light["surface"])}
        const val SURFACE_MUTED = {hex_to_kt_argb(light["surfaceMuted"])}
        const val PRIMARY = {hex_to_kt_argb(light["primary"])}
        const val PRIMARY_INK = {hex_to_kt_argb(light["primaryInk"])}
        const val ACCENT = {hex_to_kt_argb(light["accent"])}
        const val ACCENT_GLOW = {hex_to_kt_argb(light["accentGlow"])}
        const val ACCENT_SOFT = {hex_to_kt_argb(light["accentSoft"])}
        const val ACCENT_INK = {hex_to_kt_argb(light["accentInk"])}
        const val TEXT_PRIMARY = {hex_to_kt_argb(light["textPrimary"])}
        const val TEXT_SECONDARY = {hex_to_kt_argb(light["textSecondary"])}
        const val TEXT_MUTED = {hex_to_kt_argb(light["textMuted"])}
        const val HAIRLINE = {hex_to_kt_argb(light["hairline"])}
        const val SPECULAR_RIM = {hex_to_kt_argb(light["specularRim"])}
    }}
}}
'''
    with open(KT_OUT, "w", encoding="utf-8") as f:
        f.write(kt)

    cs = f'''// AUTO-GENERATED from src/shared/design/beacon-tokens.json — DO NOT EDIT BY HAND.
namespace OrbitPC;

public static class BeaconTokens
{{
    public const string AppName = "{brand["appName"]}";
    public const string Developer = "{brand["developer"]}";
    public const string VersionLabel = "{brand["versionLabel"]}";

    public const string SuccessHex = "{sem["success"]}";
    public const string WarningHex = "{sem["warning"]}";
    public const string DangerHex = "{sem["danger"]}";

    public static class Dark
    {{
        public const string Name = "{dark["name"]}";
        public const string BgPrimary = "{dark["bgPrimary"]}";
        public const string BgElevated = "{dark["bgElevated"]}";
        public const string Surface = "{dark["surface"]}";
        public const string SurfaceMuted = "{dark["surfaceMuted"]}";
        public const string Primary = "{dark["primary"]}";
        public const string PrimaryInk = "{dark["primaryInk"]}";
        public const string Accent = "{dark["accent"]}";
        public const string AccentGlow = "{dark["accentGlow"]}";
        public const string AccentSoft = "{dark["accentSoft"]}";
        public const string AccentInk = "{dark["accentInk"]}";
        public const string TextPrimary = "{dark["textPrimary"]}";
        public const string TextSecondary = "{dark["textSecondary"]}";
        public const string TextMuted = "{dark["textMuted"]}";
        public const string Hairline = "{dark["hairline"]}";
        public const string SpecularRim = "{dark["specularRim"]}";
    }}

    public static class Light
    {{
        public const string Name = "{light["name"]}";
        public const string BgPrimary = "{light["bgPrimary"]}";
        public const string BgElevated = "{light["bgElevated"]}";
        public const string Surface = "{light["surface"]}";
        public const string SurfaceMuted = "{light["surfaceMuted"]}";
        public const string Primary = "{light["primary"]}";
        public const string PrimaryInk = "{light["primaryInk"]}";
        public const string Accent = "{light["accent"]}";
        public const string AccentGlow = "{light["accentGlow"]}";
        public const string AccentSoft = "{light["accentSoft"]}";
        public const string AccentInk = "{light["accentInk"]}";
        public const string TextPrimary = "{light["textPrimary"]}";
        public const string TextSecondary = "{light["textSecondary"]}";
        public const string TextMuted = "{light["textMuted"]}";
        public const string Hairline = "{light["hairline"]}";
        public const string SpecularRim = "{light["specularRim"]}";
    }}
}}
'''
    with open(CS_OUT, "w", encoding="utf-8") as f:
        f.write(cs)

    print("Synced BeaconTokens.kt and BeaconTokens.g.cs from beacon-tokens.json")


if __name__ == "__main__":
    main()
