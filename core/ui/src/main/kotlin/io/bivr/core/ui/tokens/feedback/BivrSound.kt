package io.bivr.core.ui.tokens.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.RawRes
import io.bivr.core.ui.R

/**
 * Game-feel sound effects, the audio twin of
 * [io.bivr.core.ui.tokens.feedback.BivrHaptics] — call from anywhere with a [Context]
 * (screens or deep in reusable components like chips), no Compose plumbing.
 *
 * Backed by one lazily-created [SoundPool]; each clip loads once and is reused.
 * Call [preload] when a sound-using screen appears so the first taps don't hit
 * cold-load latency.
 *
 * A clip won't retrigger while a copy of it is still playing: each play is
 * blocked until the previous one has run its full length (read from the WAV
 * header). So hammering a chip plays the sound cleanly once per length instead
 * of stacking overlapping copies that choke the mixer.
 */
object BivrSound {

    /** Celebratory clip for a solved round / win. Pair with the success haptic. */
    fun win(context: Context) = play(context, R.raw.win)

    /**
     * Buzzer for a wrong answer or a tap on an inert chip. Pair with
     * error/rejection haptics. Won't retrigger until the previous buzz has
     * fully played out. Quieter than the win — it fires often.
     */
    fun error(context: Context) = play(context, R.raw.error, volume = FeedbackVolume, fade = true)

    /** Light affirmative chime — e.g. opening a word hint on an active chip. */
    fun correct(context: Context) = play(context, R.raw.correct, volume = FeedbackVolume, fade = true)

    /** Warm every clip up front so the first taps play instantly. */
    fun preload(context: Context) {
        val sp = ensurePool(context)
        intArrayOf(R.raw.win, R.raw.error, R.raw.correct).forEach { loadSample(sp, context, it) }
    }

    private var pool: SoundPool? = null

    /** resId → loaded SoundPool sample id. */
    private val sampleIds = mutableMapOf<Int, Int>()

    /** sample id → clip length (ms), so we can block retriggers until it ends. */
    private val lengthMs = mutableMapOf<Int, Long>()

    /** Sample ids that have finished loading and are safe to play. */
    private val ready = mutableSetOf<Int>()

    /** Sample ids requested before they finished loading — play once ready. */
    private val pending = mutableSetOf<Int>()

    /** When each sample's current playback is expected to finish (uptime ms). */
    private val busyUntil = mutableMapOf<Int, Long>()

    /** Requested playback volume per sample (so a pending play uses it too). */
    private val sampleVolume = mutableMapOf<Int, Float>()

    /** Samples that have played at least once — the first hit is crisp (no
     *  fade); every one after eases in/out. */
    private val firstDone = mutableSetOf<Int>()

    private val handler = Handler(Looper.getMainLooper())

    private fun play(
        context: Context,
        @RawRes resId: Int,
        minGapMs: Long = 0L,
        volume: Float = Volume,
        fade: Boolean = false,
    ) {
        val sp = ensurePool(context)
        val sampleId = loadSample(sp, context, resId)
        sampleVolume[sampleId] = volume

        // Block re-triggers until the longer of the clip's own length and any
        // caller-requested minimum gap has elapsed — the next play waits for the
        // current one to fully play out, so a clip never overlaps itself.
        val gap = maxOf(lengthMs[sampleId] ?: DefaultLengthMs, minGapMs)
        val now = SystemClock.uptimeMillis()
        if (now < (busyUntil[sampleId] ?: 0L)) return
        busyUntil[sampleId] = now + gap

        if (sampleId in ready) {
            if (fade && sampleId in firstDone) {
                playFaded(sp, sampleId, volume)
            } else {
                sp.play(sampleId, volume, volume, 1, 0, 1f)
            }
            firstDone += sampleId
        } else {
            pending += sampleId
        }
    }

    /** Play with a volume ramp up at the start and back down before the end. */
    private fun playFaded(sp: SoundPool, sampleId: Int, target: Float) {
        val streamId = sp.play(sampleId, 0f, 0f, 1, 0, 1f)
        if (streamId == 0) return // pool was full — nothing to ramp

        val length = lengthMs[sampleId] ?: DefaultLengthMs
        ramp(sp, streamId, from = 0f, to = target, durationMs = FadeInMs, startDelay = 0L)
        val outStart = (length - FadeOutMs).coerceAtLeast(FadeInMs)
        ramp(sp, streamId, from = target, to = 0f, durationMs = FadeOutMs, startDelay = outStart)
    }

    /** Step a stream's volume from [from] to [to] over [durationMs], beginning
     *  [startDelay] ms from now (posted on the main thread). */
    private fun ramp(sp: SoundPool, streamId: Int, from: Float, to: Float, durationMs: Long, startDelay: Long) {
        val steps = (durationMs / RampStepMs).toInt().coerceAtLeast(1)
        for (i in 0..steps) {
            val v = from + (to - from) * (i.toFloat() / steps)
            handler.postDelayed({ sp.setVolume(streamId, v, v) }, startDelay + i * RampStepMs)
        }
    }

    /** Load (once) and measure a clip, returning its SoundPool sample id. */
    private fun loadSample(sp: SoundPool, context: Context, @RawRes resId: Int): Int =
        sampleIds.getOrPut(resId) {
            val id = sp.load(context.applicationContext, resId, 1)
            lengthMs[id] = wavDurationMs(context, resId)
            id
        }

    private fun ensurePool(context: Context): SoundPool {
        pool?.let { return it }
        val sp = SoundPool.Builder()
            .setMaxStreams(8)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .build()
        sp.setOnLoadCompleteListener { p, sampleId, status ->
            if (status == 0) {
                ready += sampleId
                if (pending.remove(sampleId)) {
                    // A tap arrived while still loading — play it now.
                    val v = sampleVolume[sampleId] ?: Volume
                    p.play(sampleId, v, v, 1, 0, 1f)
                } else {
                    // Warm the audio path with a silent play so the first audible
                    // hit doesn't crackle on a freshly-opened (cold) output stream.
                    p.play(sampleId, 0f, 0f, 0, 0, 1f)
                }
            }
        }
        pool = sp
        return sp
    }

    /**
     * Clip length in ms, parsed from the raw `.wav` header (PCM). Reads only the
     * leading chunks, not the audio body. Falls back to [DefaultLengthMs] on any
     * unexpected layout so a malformed file never breaks playback.
     */
    private fun wavDurationMs(context: Context, @RawRes resId: Int): Long = runCatching {
        val head = context.resources.openRawResource(resId).use { input ->
            val buf = ByteArray(4096)
            val n = input.read(buf)
            if (n <= 0) return DefaultLengthMs else buf.copyOf(n)
        }
        fun le16(i: Int) = (head[i].toInt() and 0xFF) or ((head[i + 1].toInt() and 0xFF) shl 8)
        fun le32(i: Int) = (head[i].toLong() and 0xFF) or
            ((head[i + 1].toLong() and 0xFF) shl 8) or
            ((head[i + 2].toLong() and 0xFF) shl 16) or
            ((head[i + 3].toLong() and 0xFF) shl 24)

        var pos = 12 // skip "RIFF" + size + "WAVE"
        var channels = 0
        var sampleRate = 0L
        var bits = 0
        while (pos + 8 <= head.size) {
            val id = String(head, pos, 4, Charsets.US_ASCII)
            val size = le32(pos + 4)
            when (id) {
                "fmt " -> {
                    channels = le16(pos + 10)
                    sampleRate = le32(pos + 12)
                    bits = le16(pos + 22)
                }
                "data" -> {
                    val bytesPerSec = sampleRate * channels * (bits / 8)
                    return if (bytesPerSec > 0) size * 1000L / bytesPerSec else DefaultLengthMs
                }
            }
            pos += 8 + size.toInt() + (size.toInt() and 1) // chunks are word-aligned
        }
        DefaultLengthMs
    }.getOrDefault(DefaultLengthMs)

    /** Used when a clip's length can't be read — generous enough to avoid pileup. */
    private const val DefaultLengthMs = 400L

    /** Default volume — used by the win clip (loud-ish, fires rarely). */
    private const val Volume = 0.65f

    /** Volume for frequent tap feedback (error / hint) — ~25% so it's gentle. */
    private const val FeedbackVolume = 0.25f

    /** Volume-ramp timings for the faded (non-first) plays. */
    private const val FadeInMs = 70L
    private const val FadeOutMs = 130L
    private const val RampStepMs = 16L
}
