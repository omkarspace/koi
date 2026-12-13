package io.github.omkarspace.koi.ui.theme

import androidx.compose.ui.graphics.Color

// =========================================================================
// KOI SPATIAL PALETTE — OBSIDIAN POND (DARK) × WASHI CERAMIC (LIGHT)
// =========================================================================

// Obsidian Pond Dark Surfaces
val KoiObsidianBg = Color(0xFF0D0C0B)
val KoiObsidianSurface = Color(0xFF191716)
val KoiObsidianElevated = Color(0xFF24201E)
val KoiObsidianBorder = Color(0xFF2C2724)

// Washi Ceramic Light Surfaces
val KoiWashiBg = Color(0xFFF6F1EA)
val KoiWashiSurface = Color(0xFFEDE5DC)
val KoiWashiElevated = Color(0xFFE3D8CC)
val KoiWashiBorder = Color(0xFFD5C8BA)

// Molten Coral / Vermilion Koi Signature Accent
val KoiCoral = Color(0xFFFF5E3A)
val KoiCoralLightMode = Color(0xFFE54B27)
val KoiCoralGlow = Color(0xFFFF855E)
val KoiCoralDeep = Color(0xFFD9381C)
val KoiOnCoral = Color(0xFFFFFFFF)

// Living Pond Water & Botanical Tokens (Dark / Light)
val KoiPondRimDark = Color(0xFF1E2B2E)
val KoiPondWaterDeepDark = Color(0xFF0A1B1F)
val KoiPondWaterMidDark = Color(0xFF122C31)
val KoiPondWaterShallowDark = Color(0xFF1C4147)
val KoiPondStoneDark = Color(0xFF2A2623)

val KoiPondRimLight = Color(0xFFBFD3CD)
val KoiPondWaterDeepLight = Color(0xFF9EC0B8)
val KoiPondWaterMidLight = Color(0xFFBBD6CF)
val KoiPondWaterShallowLight = Color(0xFFD7E9E3)
val KoiPondStoneLight = Color(0xFFD0C3B4)

val KoiLilyPadDark = Color(0xFF2B604E)
val KoiLilyPadLight = Color(0xFF47836B)
val KoiLilyVeinDark = Color(0xFF3E7F69)
val KoiLilyVeinLight = Color(0xFF6BA68E)

// Second Twin Koi Palette (Tancho Pearl-Ivory on Dark / Deep Slate-Indigo on Light)
val KoiPearlBody = Color(0xFFF3ECE4)
val KoiPearlFin = Color(0xFFD6CFC6)
val KoiIndigoBody = Color(0xFF243B55)
val KoiIndigoFin = Color(0xFF3B5A7A)
val KoiTanchoCrown = Color(0xFFFF3B2F)

// Ink Hierarchy
val KoiInkDark = Color(0xFFF6F1EA)
val KoiInkMutedDark = Color(0xFFA59D96)
val KoiInkLight = Color(0xFF1A1614)
val KoiInkMutedLight = Color(0xFF6E655E)

// Semantic Status Colors
val KoiJadeSuccessDark = Color(0xFF34D399)
val KoiJadeSuccessLight = Color(0xFF15803D)

// =========================================================================
// COMPATIBILITY ALIASES (Keeps secondary screens unified in Koi palette)
// =========================================================================
val StowCeramic = KoiWashiBg
val StowCeramicRecessed = KoiWashiSurface
val StowCharcoal = KoiObsidianSurface
val StowGraphite = KoiObsidianElevated
val StowGunmetal = KoiObsidianBorder

val StowVermilion = KoiCoral
val StowVermilionSoft = KoiCoralGlow
val StowOnVermilion = KoiOnCoral

val StowBoneCanvas = KoiWashiBg
val StowPineDark = KoiObsidianSurface
val StowPineElevated = KoiObsidianElevated
val StowPineMuted = KoiObsidianBorder
val StowLavender = KoiCoral
val StowLavenderSoft = KoiCoralGlow

val StowInkOnDark = KoiInkDark
val StowInkMutedOnDark = KoiInkMutedDark
val StowInkOnLight = KoiInkLight
val StowInkMutedOnLight = KoiInkMutedLight

val StowNightCanvas = KoiObsidianBg
val StowNightBlock = KoiObsidianSurface
val StowNightBorder = KoiObsidianBorder

// Adaptive Platform Aura Accents
val AuraYouTube = Color(0xFFFF2E4C)
val AuraInstagram = Color(0xFFE1306C)
val AuraTikTok = Color(0xFF00D2C3)
val AuraReddit = Color(0xFFFF5722)
val AuraSoundCloud = Color(0xFFFF7700)
val AuraTwitterX = Color(0xFF38BDF8)

// Semantic Status Colors
val SuccessGreenLight = KoiJadeSuccessLight
val SuccessGreenDark = KoiJadeSuccessDark
val ErrorRedLight = Color(0xFFDC2626)
val ErrorRedDark = Color(0xFFF87171)
val ErrorContainerLight = Color(0xFFFEE2E2)
val ErrorContainerDark = Color(0xFF331418)

fun platformAuraColor(platformLabel: String?): Color = when {
    platformLabel == null -> KoiCoral
    platformLabel.contains("YT", ignoreCase = true) || platformLabel.contains("YOUTUBE", ignoreCase = true) -> AuraYouTube
    platformLabel.contains("INSTAGRAM", ignoreCase = true) -> AuraInstagram
    platformLabel.contains("TIKTOK", ignoreCase = true) -> AuraTikTok
    platformLabel.contains("REDDIT", ignoreCase = true) -> AuraReddit
    platformLabel.contains("SOUNDCLOUD", ignoreCase = true) -> AuraSoundCloud
    platformLabel.contains("TWITTER", ignoreCase = true) || platformLabel.equals("X", ignoreCase = true) -> AuraTwitterX
    else -> KoiCoral
}
