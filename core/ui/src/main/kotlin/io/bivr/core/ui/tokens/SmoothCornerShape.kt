package io.bivr.core.ui.tokens

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon

/**
 * iOS-style continuous corner shape (squircle), backed by AndroidX
 * `graphics-shapes` — the same engine Material 3 uses. Unlike
 * [androidx.compose.foundation.shape.RoundedCornerShape] (a single circular
 * arc), this produces a true superellipse: the curvature eases in and out so
 * the corner blends into the straight edge with no visible seam.
 *
 * [smoothing] is the continuity factor (0 = plain rounded, 1 = Figma "100%").
 * The default [IOS_SMOOTHING] (0.6) matches the iPhone corner.
 *
 * Each corner can take its own radius — pass 0.dp to keep a corner square.
 */
class SmoothCornerShape(
    private val topLeft: Dp,
    private val topRight: Dp = topLeft,
    private val bottomRight: Dp = topLeft,
    private val bottomLeft: Dp = topLeft,
    private val smoothing: Float = IOS_SMOOTHING,
) : Shape {

    /** Single-radius constructor — every corner gets the same smoothing. */
    constructor(cornerRadius: Dp, smoothing: Float = IOS_SMOOTHING) :
        this(cornerRadius, cornerRadius, cornerRadius, cornerRadius, smoothing)

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline = with(density) {
        if (size.minDimension <= 0f) return Outline.Generic(Path())
        val maxR = size.minDimension / 2f
        fun rounding(dp: Dp) = CornerRounding(dp.toPx().coerceIn(0f, maxR), smoothing)

        // Vertices clockwise from bottom-right; perVertexRounding follows the
        // same order, so map our corner names onto it.
        val polygon = RoundedPolygon(
            vertices = floatArrayOf(
                size.width, size.height, // bottom-right
                0f, size.height,         // bottom-left
                0f, 0f,                  // top-left
                size.width, 0f,          // top-right
            ),
            perVertexRounding = listOf(
                rounding(bottomRight),
                rounding(bottomLeft),
                rounding(topLeft),
                rounding(topRight),
            ),
            centerX = size.width / 2f,
            centerY = size.height / 2f,
        )
        Outline.Generic(polygon.toComposePath())
    }

    override fun toString(): String =
        "SmoothCornerShape(tl=$topLeft, tr=$topRight, br=$bottomRight, bl=$bottomLeft, s=$smoothing)"

    companion object {
        /** iPhone continuous-corner smoothing factor. */
        const val IOS_SMOOTHING = 0.6f
    }
}

/** Convert a [RoundedPolygon]'s cubic outline into a Compose [Path]. */
private fun RoundedPolygon.toComposePath(): Path {
    val path = Path()
    val cubics = cubics
    if (cubics.isEmpty()) return path
    cubics.forEachIndexed { index, c ->
        if (index == 0) path.moveTo(c.anchor0X, c.anchor0Y)
        path.cubicTo(c.control0X, c.control0Y, c.control1X, c.control1Y, c.anchor1X, c.anchor1Y)
    }
    path.close()
    return path
}
