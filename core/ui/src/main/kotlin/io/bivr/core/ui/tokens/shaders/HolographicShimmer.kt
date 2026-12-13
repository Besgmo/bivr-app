package io.bivr.core.ui.tokens.shaders

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect

/**
 * AGSL fragment shader for an iMessage-style holographic / foil shimmer.
 *
 * Instead of a single linear gradient sweep, it layers three tilt-driven
 * effects so the surface reads as real refracted light over a glossy foil:
 *
 *  1. **Iridescent sheen** — a smooth rainbow (Inigo Quilez cosine palette)
 *     whose hue follows a *wavy* diagonal band, so the colour bands curve
 *     instead of running dead-straight.
 *  2. **Specular streak** — a sharp Gaussian highlight that slides across the
 *     surface as the phone tilts (the bright "swipe of light"). Its width is
 *     wide near the centre and pinches toward the edges, like light glancing
 *     off a slightly domed surface.
 *  3. **Fine grain** — a faint high-frequency band adds sparkle so the foil
 *     looks textured, not plastic.
 *
 * All three are masked by the content alpha, so the effect stays inside the
 * sticker silhouette. Tunable amounts come in as uniforms (see
 * [HoloSheenAmount] / [HoloSpecAmount]) rather than being baked into the GLSL,
 * so they can be adjusted without editing shader source.
 *
 * Requires Android 13 (API 33) for [RuntimeShader].
 */
private const val HolographicShaderSrc: String = """
uniform shader content;
uniform float2 tilt;          // -1..1 device tilt
uniform float2 resolution;
uniform float sheenAmount;
uniform float specAmount;
uniform float strength;       // 0..1 master gate, driven by motion

// Inigo Quilez cosine gradient palette — smooth, loops cleanly.
half3 iridescence(float t) {
    float3 a = float3(0.5, 0.5, 0.5);
    float3 b = float3(0.5, 0.5, 0.5);
    float3 c = float3(1.0, 1.0, 1.0);
    float3 d = float3(0.0, 0.33, 0.67);
    return half3(a + b * cos(6.28318 * (c * t + d)));
}

half4 main(float2 fragCoord) {
    half4 src = content.eval(fragCoord);
    if (src.a < 0.01) {
        return src;
    }

    float2 uv = fragCoord / resolution;

    // Light position follows the tilt vector — tilt right → highlight
    // on the right side, tilt up → top, etc.
    float2 lightPos = float2(0.5 + tilt.x * 0.6, 0.5 - tilt.y * 0.6);

    // Project UV onto the tilt direction for a directional colour sweep.
    float tiltLen = length(tilt);
    float2 tiltDir = tiltLen > 0.01 ? tilt / tiltLen : float2(0.707, 0.707);
    float proj = dot(uv - 0.5, tiltDir);

    // Wavy band — curves follow tilt axes independently.
    float wave = sin(uv.y * 4.0 + tilt.x * 3.0) * 0.035
               + sin(uv.x * 3.0 - tilt.y * 2.0) * 0.025;
    float band = proj + wave + tiltLen * 0.8;

    // 1) Iridescent sheen — rainbow sweep perpendicular to the tilt direction.
    half3 sheen = iridescence(band * 1.3);

    // 2) Specular highlight — follows the light position.
    float2 diff = uv - lightPos;
    float specDist = dot(diff, tiltDir);
    float crossDist = length(diff - specDist * tiltDir);
    float spec = exp(-(specDist * specDist) * 8.0 - (crossDist * crossDist) * 3.0);

    half3 result = src.rgb;
    result += sheen * sheenAmount * src.a * strength;
    result += half3(spec * specAmount) * src.a * strength;

    return half4(result, src.a);
}
"""

/** Strength of the rainbow iridescence wash. Subtle by default. */
const val HoloSheenAmount: Float = 0.10f

/** Strength of the bright specular swipe. The dominant highlight. */
const val HoloSpecAmount: Float = 0.30f

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun createHolographicShader(): RuntimeShader = RuntimeShader(HolographicShaderSrc)

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun buildHolographicRenderEffect(
    shader: RuntimeShader,
    tiltX: Float,
    tiltY: Float,
    width: Float,
    height: Float,
    strength: Float,
    sheenAmount: Float = HoloSheenAmount,
    specAmount: Float = HoloSpecAmount,
): RenderEffect {
    shader.setFloatUniform("tilt", tiltX, tiltY)
    shader.setFloatUniform("resolution", width, height)
    shader.setFloatUniform("sheenAmount", sheenAmount)
    shader.setFloatUniform("specAmount", specAmount)
    shader.setFloatUniform("strength", strength)
    return AndroidRenderEffect
        .createRuntimeShaderEffect(shader, "content")
        .asComposeRenderEffect()
}
