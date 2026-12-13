package io.bivr.app.common

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import coil3.ImageLoader
import coil3.Uri
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.request.Options

/**
 * Draws `emoji:🍎` image addresses: the stand-in of a card whose picture has not
 * been drawn yet. The result is transparent around the emoji, so it takes the
 * same sticker outline as the real pictures, and it needs no download.
 */
class EmojiFetcher(private val emoji: String) : Fetcher {

    override suspend fun fetch(): FetchResult {
        val bitmap = Bitmap.createBitmap(Side, Side, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = Side * 0.62f
            textAlign = Paint.Align.CENTER
        }
        val metrics = paint.fontMetrics
        Canvas(bitmap).drawText(emoji, Side / 2f, Side / 2f - (metrics.ascent + metrics.descent) / 2f, paint)
        return ImageFetchResult(image = bitmap.asImage(), isSampled = false, dataSource = DataSource.MEMORY)
    }

    class Factory : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? =
            emojiOf(data.toString())?.let(::EmojiFetcher)
    }

    private companion object {
        const val Side = 512
    }
}

/** The emoji of an `emoji:` address, without the cache version, else null. */
fun emojiOf(address: String): String? =
    address.takeIf { it.startsWith(EmojiScheme) }
        ?.removePrefix(EmojiScheme)
        ?.substringBefore('?')
        ?.takeIf { it.isNotBlank() }

private const val EmojiScheme = "emoji:"
