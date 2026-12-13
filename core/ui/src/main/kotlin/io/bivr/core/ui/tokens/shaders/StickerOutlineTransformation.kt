package io.bivr.core.ui.tokens.shaders

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import coil3.size.Size
import coil3.transform.Transformation
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Coil transformation that turns a transparent PNG subject into a die-cut
 * sticker by stamping a thick white silhouette of the subject in [SampleAngles]
 * radial directions, then drawing the original image on top. The result is an
 * outline that follows the alpha contour of the subject rather than its
 * rectangular bounding box.
 *
 * Trade-off: more sample angles = smoother outline, more CPU. 12 is a sweet
 * spot — corners look round, transform finishes in low tens of ms for a 512px
 * input on a mid-range device. Result is cached by Coil keyed on
 * [outlineWidthPx] + [outlineColor], so the work runs once per (image, params).
 *
 * With [fitPx] above zero the empty margins are cut off first and the subject is
 * scaled so its longer side is [fitPx]: pictures drawn with different margins
 * then come out the same size, with the same outline. Request the image at its
 * original size in that case.
 */
class StickerOutlineTransformation(
    private val outlineWidthPx: Float,
    private val outlineColor: Color = Color.White,
    private val outerOutlineWidthPx: Float = 0f,
    private val outerOutlineColor: Color = Color(0xFFE0E0E0),
    private val fitPx: Int = 0,
) : Transformation() {

    override val cacheKey: String =
        "StickerOutline(width=$outlineWidthPx,color=${outlineColor.toArgb()},outerWidth=$outerOutlineWidthPx,outerColor=${outerOutlineColor.toArgb()},fit=$fitPx)"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap = outlined(if (fitPx > 0) fitted(input) else input)

    /** The subject without its transparent margins, scaled to [fitPx]. */
    private fun fitted(input: Bitmap): Bitmap {
        val width = input.width
        val row = IntArray(width)
        var left = width
        var right = -1
        var top = -1
        var bottom = -1
        for (y in 0 until input.height) {
            input.getPixels(row, 0, width, 0, y, width, 1)
            var from = 0
            while (from < width && row[from] ushr 24 <= SolidAlpha) from++
            if (from == width) continue
            var to = width - 1
            while (row[to] ushr 24 <= SolidAlpha) to--
            if (top < 0) top = y
            bottom = y
            left = minOf(left, from)
            right = maxOf(right, to)
        }
        if (top < 0) return input

        val subject = Bitmap.createBitmap(input, left, top, right - left + 1, bottom - top + 1)
        val scale = fitPx.toFloat() / maxOf(subject.width, subject.height)
        return Bitmap.createScaledBitmap(
            subject,
            (subject.width * scale).roundToInt().coerceAtLeast(1),
            (subject.height * scale).roundToInt().coerceAtLeast(1),
            true,
        )
    }

    private fun outlined(input: Bitmap): Bitmap {
        val totalWidthPx = outlineWidthPx + outerOutlineWidthPx
        val totalWidthInt = ceil(totalWidthPx).toInt().coerceAtLeast(1)
        val padding = totalWidthInt + 2 // extra to avoid clipping the outline at the bitmap edge

        val output = Bitmap.createBitmap(
            input.width + padding * 2,
            input.height + padding * 2,
            Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(output)

        // Stamp outer outline if specified
        if (outerOutlineWidthPx > 0f) {
            val outerSilhouettePaint = Paint().apply {
                isAntiAlias = true
                isFilterBitmap = true
                colorFilter = PorterDuffColorFilter(outerOutlineColor.toArgb(), PorterDuff.Mode.SRC_IN)
            }
            for (angle in SampleAngles) {
                val rad = Math.toRadians(angle.toDouble())
                val dx = (cos(rad) * totalWidthPx).toFloat()
                val dy = (sin(rad) * totalWidthPx).toFloat()
                canvas.drawBitmap(input, padding + dx, padding + dy, outerSilhouettePaint)
            }
        }

        // Paint that recolours whatever bitmap is drawn to the outline colour,
        // preserving the source alpha. Stamping the input through this paint
        // gives a pure silhouette in [outlineColor].
        if (outlineWidthPx > 0f) {
            val silhouettePaint = Paint().apply {
                isAntiAlias = true
                isFilterBitmap = true
                colorFilter = PorterDuffColorFilter(outlineColor.toArgb(), PorterDuff.Mode.SRC_IN)
            }
            for (angle in SampleAngles) {
                val rad = Math.toRadians(angle.toDouble())
                val dx = (cos(rad) * outlineWidthPx).toFloat()
                val dy = (sin(rad) * outlineWidthPx).toFloat()
                canvas.drawBitmap(input, padding + dx, padding + dy, silhouettePaint)
            }
        }

        // Draw the original on top so the subject sits inside its own outline.
        canvas.drawBitmap(input, padding.toFloat(), padding.toFloat(), null)

        return output
    }

    private companion object {
        /** 24-direction radial stamping — smooth even for a wide outline. */
        val SampleAngles: IntProgression = 0 until 360 step 15

        /** Fainter pixels than this are margin, not subject. */
        const val SolidAlpha = 16
    }
}
