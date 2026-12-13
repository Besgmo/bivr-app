package io.bivr.core.ui.tokens

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Brand-level semantic colour tokens — single source of truth across Atoms,
 * Molecules, Organisms, Templates, and Feature screens.
 */
@Immutable
object BivrPalette {

    /** Primary near-black used for button fills and primary text on light surfaces. */
    val Ink: Color = Color(0xFF232323)

    /** Default light screen background. */
    val Surface: Color = Color(0xFFF6F6F6)

    /** Dark modal / overlay panel surface. */
    val DarkSurface: Color = Color(0xFF1C1C1C)

    /** Elevated dark surface for cards/controls on dark backgrounds. */
    val DarkElevated: Color = Color(0xFF2A2A2A)

    /** Monolithic silhouette tint for locked badges. */
    val LockedGrey: Color = Color(0xFF4D4D4D)

    /** White text used on top of [Ink] or dark surfaces. */
    val OnInk: Color = Color.White

    /** Subtle border for outlined components. */
    val Outline: Color = Color(0xFFECECEC)

    /** Muted chip / inactive element background. */
    val Muted: Color = Color(0xFFECECEC)

    /** Accent lavender — active chip, highlights. */
    val Accent: Color = Color(0xFFEDE0FA)

    /** Deep purple for active chip stroke / text accents. */
    val ChipPurple: Color = Color(0xFF6F49B8)

    /** Bright celebration green for solved headers, rings, and active checks. */
    val CelebrationGreen: Color = Color(0xFF01F55F)

    /** Deep brand green for achievements, progress bars, and switches. */
    val AchievementGreen: Color = Color(0xFF00B847)

    /** Semantic positive / bonus green. */
    val Success: Color = Color(0xFF15803D)

    /** Semantic danger / penalty red. */
    val Danger: Color = Color(0xFFEF4444)

    /** High-contrast dark red for inline pill warnings. */
    val DangerDark: Color = Color(0xFFB91C1C)

    /** Semantic gold / warning amber. */
    val Warning: Color = Color(0xFFF5A623)

    /** Warm laurel / highlight amber. */
    val WarmAmber: Color = Color(0xFFFF9706)

    /** Warning fill for timed-out word reveals in gameplay. */
    val TimedOutReveal: Color = Color(0xFFF5871F)

    /** Neutral card stage backdrop in mini-game. */
    val StagePlain: Color = Color(0xFFEBEBEF)

    /** Soft celebratory stage backdrop when a guess step is solved. */
    val StageSolved: Color = Color(0xFFDBF6E4)

    /** Violet accent used by developer tools. */
    val DevAccent: Color = Color(0xFF6B4EFF)

    // Settings category tile accents
    val SettingsOrange: Color = Color(0xFFFF8A3D)
    val SettingsPurple: Color = Color(0xFF8B5CF6)
    val SettingsBlue: Color = Color(0xFF2F9BF0)
    val SettingsGreen: Color = Color(0xFF22C55E)
    val SettingsSlate: Color = Color(0xFF8A8F98)

    // Shared breathing backdrop ramps (Home & Onboarding)
    val GreenBreathPaletteA: List<Color> = listOf(
        Color(0xFF63FB9D), Color(0xFF76F476), Color(0xFF8AED4F), Color(0xFF9DE627), Color(0xFFB0DF00),
    )
    val GreenBreathPaletteB: List<Color> = listOf(
        Color(0xFF3FE6CF), Color(0xFF5DF0A0), Color(0xFF8CEE5C), Color(0xFFC2E81E), Color(0xFFE2E000),
    )
    val WarmBreathPaletteA: List<Color> = listOf(
        Color(0xFFFE8025), Color(0xFFFAA023), Color(0xFFF5C021), Color(0xFFF1DF1F), Color(0xFFECFF1D),
    )
    val WarmBreathPaletteB: List<Color> = listOf(
        Color(0xFFFE7526), Color(0xFFF89724), Color(0xFFF3B82B), Color(0xFFEDDA35), Color(0xFFE2FF3E),
    )
}
