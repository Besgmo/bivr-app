package io.bivr.core.achievements.model

/**
 * Declarative "display event" config for an achievement — read by the frontend
 * to decide HOW to celebrate an unlock (which overlay/animation, accent, emoji).
 * Lives in the catalog so designers can tweak presentation without touching
 * logic. The backend never renders anything; it only carries these hints.
 */
data class AchievementDisplay(
    /** Show the full-screen unlock overlay (vs. a quiet badge on the page). */
    val showOverlay: Boolean = true,

    /** Which overlay animation the frontend should play. */
    val overlayStyle: OverlayStyle = OverlayStyle.STANDARD,

    /** Optional accent colour (ARGB) for the badge / overlay. */
    val accentColorArgb: Long? = null,

    /** Optional emoji / glyph shown on the badge. */
    val emoji: String? = null,
)

/** Animation flavour the frontend maps to a concrete overlay. */
enum class OverlayStyle {
    /** Default celebratory pop. */
    STANDARD,

    /** Bigger, rarer moment (high tiers). */
    EPIC,

    /** Special overlay that also announces a newly available app icon. */
    ICON_UNLOCK,
}
