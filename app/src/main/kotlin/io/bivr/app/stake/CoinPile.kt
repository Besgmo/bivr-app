package io.bivr.app.stake

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The winnings in 3D: stacks of coins that drop in and turn, with one big coin
 * spinning above them. Drawn on a canvas, so it needs no picture or library.
 */
@Composable
fun CoinPile(modifier: Modifier = Modifier) {
    val drop = remember { Animatable(0f) }
    LaunchedEffect(Unit) { drop.animateTo(1f, tween(DropMs, easing = LinearEasing)) }

    val loop = rememberInfiniteTransition(label = "coins")
    val turn by loop.animateFloat(
        initialValue = 0f,
        targetValue = Turn,
        animationSpec = infiniteRepeatable(tween(14_000, easing = LinearEasing), RepeatMode.Restart),
        label = "pile",
    )
    val spin by loop.animateFloat(
        initialValue = 0f,
        targetValue = Turn,
        animationSpec = infiniteRepeatable(tween(3_600, easing = LinearEasing), RepeatMode.Restart),
        label = "hero",
    )

    Canvas(modifier) {
        val scene = Scene(
            center = Offset(size.width / 2f, size.height * BaseLine),
            unit = min(size.width / SceneWidth, size.height / SceneHeight),
        )
        shadow(scene)
        pile(scene, turn, drop.value)
        hero(scene, spin, drop.value)
        sparkles(scene, spin)
    }
}

private data class V(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: V) = V(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: V) = V(x - o.x, y - o.y, z - o.z)
    operator fun times(k: Float) = V(x * k, y * k, z * k)
    infix fun dot(o: V) = x * o.x + y * o.y + z * o.z
}

/** A camera looking slightly down, with a little perspective. */
private class Scene(val center: Offset, val unit: Float) {
    private val cosPitch = cos(Pitch)
    private val sinPitch = sin(Pitch)

    fun view(p: V) = V(p.x, p.y * cosPitch - p.z * sinPitch, p.y * sinPitch + p.z * cosPitch)

    fun screen(v: V): Offset {
        val scale = Distance / (Distance - v.z) * unit
        return Offset(center.x + v.x * scale, center.y - v.y * scale)
    }

    fun faces(normal: V, at: V) = normal dot (V(0f, 0f, Distance) - at) > 0f
}

private class Stack(val x: Float, val z: Float, val coins: Int)

private val Stacks = listOf(
    Stack(0f, 0f, 8),
    Stack(-1.95f, 0.35f, 5),
    Stack(1.95f, 0.25f, 6),
    Stack(-0.95f, 1.8f, 3),
    Stack(1.05f, 1.8f, 2),
    Stack(-1.05f, -1.7f, 6),
    Stack(1.0f, -1.75f, 4),
)

private fun DrawScope.shadow(scene: Scene) {
    val middle = scene.screen(scene.view(V(0f, 0f, 0f)))
    val radius = scene.unit * 4.2f
    drawOval(
        brush = Brush.radialGradient(
            listOf(Color.Black.copy(alpha = 0.16f), Color.Transparent),
            center = middle,
            radius = radius,
        ),
        topLeft = Offset(middle.x - radius, middle.y - radius * 0.42f),
        size = Size(radius * 2f, radius * 0.84f),
    )
}

private fun DrawScope.pile(scene: Scene, turn: Float, drop: Float) {
    val c = cos(turn)
    val s = sin(turn)
    val path = Path()
    var order = 0
    // Far stacks first, so the near ones cover them.
    Stacks.map { stack -> V(stack.x * c + stack.z * s, 0f, -stack.x * s + stack.z * c) to stack }
        .sortedBy { it.first.z }
        .forEach { (at, stack) ->
            repeat(stack.coins) { level ->
                // Lower coins land first, all stacks together.
                val start = level * 0.07f + (order % 7) * 0.018f
                val fall = ((drop - start) / 0.38f).coerceIn(0f, 1f)
                if (fall > 0f) {
                    // Each coin sits a hair off the one below, as real stacks do.
                    val jitter = ((stack.coins * 31 + level * 17) % 7 - 3) * 0.022f
                    coin(
                        scene = scene,
                        path = path,
                        center = V(at.x + jitter, Thickness * (level + 0.5f) + (1f - bounce(fall)) * 5f, at.z - jitter),
                        axis = V(0f, 1f, 0f),
                        u = V(c, 0f, -s),
                        v = V(s, 0f, c),
                        radius = Radius,
                        half = Thickness / 2f,
                        emblem = level == stack.coins - 1,
                    )
                }
            }
            order++
        }
}

private fun DrawScope.hero(scene: Scene, spin: Float, drop: Float) {
    val appear = ((drop - 0.45f) / 0.55f).coerceIn(0f, 1f)
    if (appear <= 0f) return
    val axis = V(sin(spin), 0f, cos(spin))
    coin(
        scene = scene,
        path = Path(),
        center = V(0f, 4.9f + 0.18f * sin(spin * 2f) + (1f - bounce(appear)) * 3f, 0f),
        axis = axis,
        u = V(axis.z, 0f, -axis.x),
        v = V(0f, 1f, 0f),
        radius = 1.55f * min(1f, appear * 2f),
        half = 0.2f,
        emblem = true,
    )
}

/** One coin: its visible edge, then the face turned to the camera. */
private fun DrawScope.coin(
    scene: Scene,
    path: Path,
    center: V,
    axis: V,
    u: V,
    v: V,
    radius: Float,
    half: Float,
    emblem: Boolean,
) {
    fun ring(angle: Float, r: Float, lift: Float): V =
        scene.view(center + axis * lift + u * (cos(angle) * r) + v * (sin(angle) * r))

    val step = Turn / Segments
    for (i in 0 until Segments) {
        val from = i * step
        val to = from + step
        val normal = scene.view(u * cos(from + step / 2f) + v * sin(from + step / 2f))
        val a = ring(from, radius, half)
        if (!scene.faces(normal, a)) continue
        path.rewind()
        path.polygon(
            listOf(
                scene.screen(a),
                scene.screen(ring(to, radius, half)),
                scene.screen(ring(to, radius, -half)),
                scene.screen(ring(from, radius, -half)),
            ),
        )
        // Every other slice is darker: the reeded edge of a coin.
        val lit = light(normal) * if (i % 2 == 0) 1f else 0.82f
        val color = shade(lit)
        drawPath(path, color)
        drawPath(path, color, style = Stroke(width = 1f))
    }

    val front = scene.faces(scene.view(axis), ring(0f, 0f, half))
    val side = if (front) half else -half
    val normal = scene.view(axis * if (front) 1f else -1f)
    val lit = light(normal)

    fun disc(r: Float) {
        path.rewind()
        for (i in 0 until Segments) {
            val p = scene.screen(ring(i * step, r, side))
            if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        }
        path.close()
    }

    val top = scene.screen(ring((PI * 0.6f).toFloat(), radius, side))
    val bottom = scene.screen(ring((PI * 1.6f).toFloat(), radius, side))
    disc(radius)
    drawPath(path, Brush.linearGradient(listOf(shade(lit + 0.25f), shade(lit - 0.1f)), top, bottom))
    disc(radius * 0.76f)
    drawPath(path, shade(lit - 0.28f), style = Stroke(width = max(1f, scene.unit * radius * 0.07f)))

    if (emblem) {
        // A star pressed into the face.
        path.rewind()
        for (i in 0 until 10) {
            val angle = (PI / 2 + i * PI / 5).toFloat()
            val p = scene.screen(ring(angle, radius * if (i % 2 == 0) 0.52f else 0.23f, side))
            if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        }
        path.close()
        drawPath(path, shade(lit - 0.22f))
    }
}

private fun DrawScope.sparkles(scene: Scene, phase: Float) {
    val path = Path()
    Sparkles.forEachIndexed { i, (x, y) ->
        val glow = abs(sin(phase + i * 1.3f))
        val at = Offset(scene.center.x + x * scene.unit, scene.center.y - y * scene.unit)
        val long = scene.unit * 0.42f * glow
        val short = long * 0.22f
        path.rewind()
        path.polygon(
            listOf(
                Offset(0f, -long), Offset(short, -short), Offset(long, 0f), Offset(short, short),
                Offset(0f, long), Offset(-short, short), Offset(-long, 0f), Offset(-short, -short),
            ).map { at + it },
        )
        drawPath(path, SparkleColor.copy(alpha = glow))
    }
}

private fun Path.polygon(points: List<Offset>) {
    moveTo(points[0].x, points[0].y)
    for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
    close()
}

private fun light(normal: V): Float {
    val length = sqrt(normal dot normal)
    return 0.3f + 0.7f * max(0f, (normal dot LightFrom) / length)
}

/** Gold from shadow to highlight. */
private fun shade(lit: Float): Color {
    val x = lit.coerceIn(0f, 1f)
    return if (x < 0.6f) lerp(GoldDark, Gold, x / 0.6f) else lerp(Gold, GoldLight, (x - 0.6f) / 0.4f)
}

/** Fall, hit, hop once and settle. */
private fun bounce(t: Float): Float =
    if (t < 0.7f) {
        (t / 0.7f) * (t / 0.7f)
    } else {
        val hop = (t - 0.7f) / 0.3f
        1f - 0.08f * 4f * hop * (1f - hop)
    }

private const val Turn = (2 * PI).toFloat()
private const val Segments = 36
private const val Radius = 0.92f
private const val Thickness = 0.3f
private const val Distance = 22f
private const val Pitch = 0.5f
private const val DropMs = 1_500
private const val SceneWidth = 7.6f
/** Room for the spinning coin above the pile, with its shadow below. */
private const val SceneHeight = 8.7f
private const val BaseLine = 0.79f

private val LightFrom = V(-0.45f, 0.65f, 0.62f)
private val GoldDark = Color(0xFF9A5B0E)
private val Gold = Color(0xFFF2AE2E)
private val GoldLight = Color(0xFFFFE9A6)
private val SparkleColor = Color(0xFFFFC93C)
private val Sparkles = listOf(-3.2f to 4.6f, 3.1f to 5.4f, -2.4f to 5.4f, 2.6f to 2.9f, -3.5f to 1.8f)
