package io.bivr.core.ui.tokens.shaders

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect

/**
 * AGSL fragment shader for a **metallic medal glint** — a separate, simpler
 * cousin of the sticker's [io.bivr.core.ui.sticker] holographic shimmer.
 *
 * Where the sticker shader layers a rainbow iridescence sweep, this one is
 * deliberately **monochrome**: it only adds bright white/silver light so the
 * badge reads like a polished medal catching the light, never a foil rainbow.
 * Two highlights are layered:
 *
 *  1. **Broad sheen** — a soft, wide light band along a fixed diagonal axis.
 *  2. **Bright core** — a narrower, brighter band riding inside the sheen, the
 *     metallic "swipe" of light off metal.
 *
 * Tilting the device slides both bands along that fixed axis, so the glint
 * rolls smoothly left→right instead of snapping (the axis never re-orients
 * with the tilt vector, which is what caused the highlight to flip).
 *
 * Both are masked by content alpha so the glint stays inside the badge
 * silhouette, and both scale with [strength] (tilt motion) so a still badge
 * keeps only a faint resting glint and an active tilt makes it flare.
 *
 * Requires Android 13 (API 33) for [RuntimeShader].
 */
private const val MedalShaderSrc: String = """
uniform shader content;
uniform float2 tilt;          // -1..1 device tilt
uniform float2 resolution;
uniform float glintAmount;    // overall brightness of the glint
uniform float strength;       // 0..1 master gate (resting baseline + motion)

half4 main(float2 fragCoord) {
    half4 src = content.eval(fragCoord);
    if (src.a < 0.01) {
        return src;
    }

    float2 uv = fragCoord / resolution;

    // Fixed diagonal sweep axis. Keeping it constant (it never re-orients with
    // the tilt vector) is what stops the highlight from snapping/flipping when
    // the phone moves — tilting now only SLIDES the band along this axis, so the
    // glint rolls smoothly left→right like light travelling across a medal.
    float2 sweepDir = normalize(float2(1.0, -0.4));

    // Pixel position along the sweep axis (~ -0.6..0.6 across the badge).
    float p = dot(uv - 0.5, sweepDir);

    // Tilt slides the band's centre, mirrored like a real reflection: tilting
    // right sends the glint left and vice-versa (hence the minus). The mapping
    // is linear, so a small tilt nudges the band a little and a full tilt rolls
    // it all the way to the edge — proportional to how far you turn the phone.
    float center = -(tilt.x * 0.85 + tilt.y * 0.25) * 0.7;
    float d = p - center;

    // 1) Broad glossy sheen — a wide soft band across the whole badge.
    float sheen = exp(-(d * d) * 5.0);

    // 2) Brighter narrow core riding inside the band — the metallic "swipe".
    float streak = exp(-(d * d) * 40.0);

    float glint = sheen * 0.5 + streak * 0.6;

    // Screen blend instead of plain addition: it can never push a channel past
    // 1.0 and adds far less to already-bright pixels (the silver rim), so a
    // hard tilt brightens without washing the badge out to flat white. The
    // ceiling keeps even the peak highlight a glint rather than a white-out.
    float h = clamp(glint * glintAmount * strength, 0.0, 1.0) * 0.6;
    half3 highlight = half3(h);
    half3 blended = half3(1.0) - (half3(1.0) - src.rgb) * (half3(1.0) - highlight);
    half3 result = mix(src.rgb, blended, src.a);
    return half4(result, src.a);
}
"""

/**
 * Brightness of the metallic glint. Higher than the sticker's specular amount
 * so the medal "переливається" more strongly.
 */
const val MedalGlintAmount: Float = 0.95f

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun createMedalShader(): RuntimeShader = RuntimeShader(MedalShaderSrc)

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun buildMedalRenderEffect(
    shader: RuntimeShader,
    tiltX: Float,
    tiltY: Float,
    width: Float,
    height: Float,
    strength: Float,
    glintAmount: Float = MedalGlintAmount,
): RenderEffect {
    shader.setFloatUniform("tilt", tiltX, tiltY)
    shader.setFloatUniform("resolution", width, height)
    shader.setFloatUniform("glintAmount", glintAmount)
    shader.setFloatUniform("strength", strength)
    return AndroidRenderEffect
        .createRuntimeShaderEffect(shader, "content")
        .asComposeRenderEffect()
}
