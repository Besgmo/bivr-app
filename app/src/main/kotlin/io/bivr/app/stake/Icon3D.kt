package io.bivr.app.stake

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ShaderBrush
import kotlin.math.sin

/**
 * The stake's icons as real 3D metallic enamel pin badges, drawn by a small ray
 * marcher on the GPU in the style of the achievement pins: no picture files on
 * Android 13+, and they turn smoothly in the light. Older phones show [fallback].
 */
@Composable
fun Icon3D(model: Model3D, modifier: Modifier = Modifier, fallback: @Composable () -> Unit) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Marched(model, modifier)
    } else {
        fallback()
    }
}

/** What enamel pin to draw, how it turns and the SDF of its cells. */
enum class Model3D(internal val shape: String) {
    Hammer(HammerPinShape),
    Cap(CapPinShape),
    Trophy(TrophyPinShape),
    HeroTrophy(HeroTrophyPinShape),
    ;

    /** Yaw, pitch and roll in radians, [t] seconds after appearing. */
    internal fun pose(t: Float): Triple<Float, Float, Float> = when (this) {
        Hammer -> Triple(t * 1.05f - 0.25f, 0.18f + 0.06f * sin(t * 1.7f), -0.04f + 0.05f * sin(t * 2.1f))
        Cap -> Triple(t * 1.16f + 0.45f, 0.20f + 0.06f * sin(t * 1.9f), 0.05f * sin(t * 2.3f))
        Trophy -> Triple(t * 1.26f + 1.15f, 0.18f + 0.06f * sin(t * 2.0f), 0.05f * sin(t * 1.8f))
        HeroTrophy -> Triple(t * 1.10f - 0.22f, 0.18f + 0.07f * sin(t * 1.6f), 0.05f * sin(t * 2.0f))
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun Marched(model: Model3D, modifier: Modifier) {
    val shader = remember(model) { RuntimeShader(Head + model.shape + Tail) }
    val brush = remember(shader) { ShaderBrush(shader) }
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { time = (it - start) / 1_000_000_000f }
        }
    }
    Canvas(modifier) {
        val (yaw, pitch, roll) = model.pose(time)
        shader.setFloatUniform("size", size.width, size.height)
        shader.setFloatUniform("angles", yaw, pitch, roll)
        drawRect(brush)
    }
}

/**
 * Uniforms and 2D-to-3D die-struck soft-enamel pin primitives.
 *
 * Material IDs:
 *  1.0 = Polished silver-chrome metal
 *  2.0 = Polished 24K gold metal
 *  3.0 = Bivr signature green enamel
 *  4.0 = Warm amber-gold enamel
 *  5.0 = Crisp white enamel
 *  6.0 = Deep ink charcoal enamel
 *  7.0 = Coral red enamel
 */
private const val Head = """
uniform float2 size;
uniform float3 angles;

float3 rotX(float3 p, float a) { float c = cos(a); float s = sin(a); return float3(p.x, c * p.y - s * p.z, s * p.y + c * p.z); }
float3 rotY(float3 p, float a) { float c = cos(a); float s = sin(a); return float3(c * p.x + s * p.z, p.y, -s * p.x + c * p.z); }
float3 rotZ(float3 p, float a) { float c = cos(a); float s = sin(a); return float3(c * p.x - s * p.y, s * p.x + c * p.y, p.z); }
float2 rot2(float2 p, float a) { float c = cos(a); float s = sin(a); return float2(c * p.x - s * p.y, s * p.x + c * p.y); }

// From the screen's space into the turning pin's.
float3 local(float3 p) { return rotY(rotX(rotZ(p, -angles.z), -angles.y), -angles.x); }

float2 pick(float2 a, float2 b) { return a.x < b.x ? a : b; }

float smin(float a, float b, float k) {
    float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);
    return mix(b, a, h) - k * h * (1.0 - h);
}

float sdBox2(float2 p, float2 b, float r) {
    float2 d = abs(p) - b + r;
    return length(max(d, 0.0)) + min(max(d.x, d.y), 0.0) - r;
}

float sdSeg2(float2 p, float2 a, float2 b, float r) {
    float2 pa = p - a;
    float2 ba = b - a;
    float h = clamp(dot(pa, ba) / dot(ba, ba), 0.0, 1.0);
    return length(pa - ba * h) - r;
}

float sdTrap2(float2 p, float r1, float r2, float he) {
    float2 k1 = float2(r2, he);
    float2 k2 = float2(r2 - r1, 2.0 * he);
    p.x = abs(p.x);
    float2 ca = float2(p.x - min(p.x, p.y < 0.0 ? r1 : r2), abs(p.y) - he);
    float2 cb = p - k1 + k2 * clamp(dot(k1 - p, k2) / dot(k2, k2), 0.0, 1.0);
    float s = (cb.x < 0.0 && ca.y < 0.0) ? -1.0 : 1.0;
    return s * sqrt(min(dot(ca, ca), dot(cb, cb)));
}

float sdStar5(float2 p, float r, float rf) {
    float2 k1 = float2(0.809016994, -0.587785252);
    float2 k2 = float2(-k1.x, k1.y);
    p.x = abs(p.x);
    p -= 2.0 * max(dot(k1, p), 0.0) * k1;
    p -= 2.0 * max(dot(k2, p), 0.0) * k2;
    p.x = abs(p.x);
    p.y -= r;
    float2 ba = rf * float2(-k1.y, k1.x) - float2(0.0, 1.0);
    float h = clamp(dot(p, ba) / dot(ba, ba), 0.0, r);
    float s = (p.y * ba.x - p.x * ba.y >= 0.0) ? 1.0 : -1.0;
    return length(p - ba * h) * s;
}

float extrude(float d2, float az, float h, float r) {
    float2 w = float2(d2 + r, az - h + r);
    return min(max(w.x, w.y), 0.0) + length(max(w, 0.0)) - r;
}

// Die-struck metal pin body with raised partition ribs and recessed glossy soft-enamel meniscus.
float2 assemblePin(float3 p, float dSil, float2 cell, float metalMat, float halfH) {
    float az = abs(p.z);
    float dome = 0.018 * max(0.0, 1.0 - dot(p.xy, p.xy) * 0.72);
    float hTop = halfH + dome;

    float dCore = extrude(dSil, az, hTop - 0.048, 0.020);
    float dWalls = extrude(max(dSil, -cell.x), az, hTop, 0.021);
    float dMetal = min(dCore, dWalls);

    float lip = smoothstep(-0.034, 0.0, cell.x);
    float meniscus = 0.014 * lip * lip;
    float hEnamel = (hTop - 0.025) + meniscus;
    float2 we = float2(cell.x - 0.012, az - hEnamel);
    float dEnamel = min(max(we.x, we.y), 0.0) + length(max(we, 0.0));
    return pick(float2(dMetal, metalMat), float2(dEnamel, cell.y));
}
"""

/** Chrome enamel pin of a sledgehammer: charcoal head, coral-red faces and amber handle. */
private const val HammerPinShape = """
float2 map(float3 p) {
    float2 hq = rot2(p.xy + float2(0.02, -0.02), 0.56);
    float aqx = abs(hq.x);

    float headCenter = sdBox2(hq - float2(0.0, 0.33), float2(0.27, 0.24), 0.055);
    float caps = sdBox2(float2(aqx - 0.43, hq.y - 0.33), float2(0.135, 0.275), 0.055);
    float topTip = sdBox2(hq - float2(0.0, 0.61), float2(0.095, 0.042), 0.022);

    float shaft = sdBox2(hq - float2(0.0, -0.16), float2(0.092, 0.25), 0.02);
    float grip = sdTrap2(hq - float2(0.0, -0.61), 0.142, 0.110, 0.21) - 0.032;

    float gap = 0.022;
    float cCaps = caps + gap;
    float cCenter = max(headCenter + gap, -(caps - 0.024));
    float cTip = max(topTip + 0.012, -(headCenter - 0.022));
    float cShaft = max(max(shaft + gap, -(headCenter - 0.024)), -(grip - 0.024));
    float cGrip = grip + gap;

    float fgUnion = min(min(min(headCenter, caps), topTip), min(shaft, grip));
    float dSil = fgUnion - 0.058;

    float2 cell = float2(cCenter, 6.0);
    cell = pick(cell, float2(cCaps, 7.0));
    cell = pick(cell, float2(cTip, 4.0));
    cell = pick(cell, float2(cShaft, 4.0));
    cell = pick(cell, float2(cGrip, 6.0));
    return assemblePin(p, dSil, cell, 1.0, 0.082);
}

const float floorY = -0.94;
"""

/** Chrome enamel pin of a graduation cap: green diamond board, white & ink cap, gold tassel. */
private const val CapPinShape = """
float2 map(float3 p) {
    float2 q = p.xy;
    float cx = q.x + 0.04;
    float2 bq = float2(cx * 0.75, (q.y - 0.17) * 1.32);
    float board = sdBox2(rot2(bq, 0.785398), float2(0.47, 0.47), 0.055) / 1.08;

    float skullRaw = sdTrap2(float2(cx, q.y + 0.19), 0.37, 0.45, 0.24) - 0.065;
    float bandCut = (q.y + 0.31) - 0.14 * cx * cx;

    float button = length(float2(cx, q.y - 0.17)) - 0.085;
    float cord = min(
        sdSeg2(q, float2(0.03, 0.17), float2(0.68, 0.11), 0.038),
        sdSeg2(q, float2(0.68, 0.11), float2(0.68, -0.20), 0.038)
    );
    float bell = sdTrap2(q - float2(0.68, -0.35), 0.13, 0.065, 0.145) - 0.024;

    float gap = 0.021;
    float tasselUnion = min(button, min(cord, bell));
    float cBoard = max(board + gap, -(tasselUnion - 0.034));
    float skullBehind = max(skullRaw, -(board - 0.036));
    float cSkullTop = max(skullBehind + gap, -bandCut + 0.020);
    float cSkullBand = max(skullBehind + gap, bandCut + 0.020);
    float cButton = button + 0.010;
    float cCord = max(cord + 0.004, max(-(button - 0.026), -(bell - 0.026)));
    float cBell = bell + 0.014;

    float dSil = min(min(board, skullRaw), tasselUnion) - 0.058;

    float2 cell = float2(cBoard, 3.0);
    cell = pick(cell, float2(cSkullTop, 5.0));
    cell = pick(cell, float2(cSkullBand, 6.0));
    cell = pick(cell, float2(cButton, 4.0));
    cell = pick(cell, float2(cCord, 4.0));
    cell = pick(cell, float2(cBell, 4.0));
    return assemblePin(p, dSil, cell, 1.0, 0.082);
}

const float floorY = -0.82;
"""

/** Chrome enamel pin of a trophy cup for the rules list: golden cup, white star, green plinth. */
private const val TrophyPinShape = """
float2 map(float3 p) {
    float2 q = p.xy;
    float aqx = abs(q.x);

    float bowlTop = sdTrap2(q - float2(0.0, 0.29), 0.29, 0.45, 0.26) - 0.04;
    float bowlBot = length(float2(q.x * 0.90, (q.y - 0.05) * 1.22)) - 0.31;
    float bowl = smin(bowlTop, bowlBot, 0.08);
    float rim = sdBox2(q - float2(0.0, 0.58), float2(0.48, 0.055), 0.04);
    float star = sdStar5(q - float2(0.0, 0.26), 0.195, 0.47);

    float stem = sdBox2(q - float2(0.0, -0.34), float2(0.09, 0.14), 0.02);
    float foot = sdTrap2(q - float2(0.0, -0.50), 0.26, 0.16, 0.058) - 0.025;
    float plinth = sdTrap2(q - float2(0.0, -0.67), 0.39, 0.32, 0.088) - 0.03;

    float handleOuter = sdBox2(float2(aqx - 0.47, q.y - 0.31), float2(0.17, 0.20), 0.13);
    float handleInner = sdBox2(float2(aqx - 0.47, q.y - 0.31), float2(0.082, 0.112), 0.068);
    float handleRing = max(handleOuter, -handleInner);
    float handleHole = max(handleInner, -(bowl - 0.055));

    float gap = 0.020;
    float cRim = rim + gap;
    float cStar = star + 0.010;
    float cBowl = max(max(bowl + gap, -(rim - 0.026)), -(star - 0.038));
    float cHandle = max(handleRing + 0.016, -(bowl - 0.034));
    float cStem = max(max(stem + gap, -(bowl - 0.026)), -(foot - 0.026));
    float cFoot = max(foot + gap, -(plinth - 0.026));
    float cPlinth = plinth + gap;

    float bodyUnion = min(min(min(bowl, rim), min(stem, foot)), min(plinth, handleOuter));
    float dSil = max(bodyUnion - 0.054, -handleHole);

    float2 cell = float2(cBowl, 4.0);
    cell = pick(cell, float2(cRim, 4.0));
    cell = pick(cell, float2(cHandle, 4.0));
    cell = pick(cell, float2(cStar, 5.0));
    cell = pick(cell, float2(cStem, 4.0));
    cell = pick(cell, float2(cFoot, 4.0));
    cell = pick(cell, float2(cPlinth, 3.0));
    return assemblePin(p, dSil, cell, 1.0, 0.082);
}

const float floorY = -0.92;
"""

/** Grand 24K-gold championship winged trophy pin shown while a challenge sprint is active. */
private const val HeroTrophyPinShape = """
float2 map(float3 p) {
    float2 q = p.xy;
    float aqx = abs(q.x);

    float bowlTop = sdTrap2(q - float2(0.0, 0.32), 0.28, 0.45, 0.27) - 0.04;
    float bowlBot = length(float2(q.x * 0.90, (q.y - 0.06) * 1.22)) - 0.30;
    float bowl = smin(bowlTop, bowlBot, 0.08);
    float rim = sdBox2(q - float2(0.0, 0.62), float2(0.48, 0.058), 0.042);
    float star = sdStar5(q - float2(0.0, 0.30), 0.20, 0.47);

    float handleOuter = sdBox2(float2(aqx - 0.46, q.y - 0.34), float2(0.16, 0.19), 0.125);
    float handleInner = sdBox2(float2(aqx - 0.46, q.y - 0.34), float2(0.075, 0.105), 0.062);
    float handleRing = max(handleOuter, -handleInner);

    float stem = sdBox2(q - float2(0.0, -0.31), float2(0.09, 0.14), 0.02);
    float foot = sdTrap2(q - float2(0.0, -0.48), 0.27, 0.16, 0.058) - 0.022;
    float plinth = sdTrap2(q - float2(0.0, -0.66), 0.46, 0.37, 0.10) - 0.032;
    float plaque = sdBox2(q - float2(0.0, -0.66), float2(0.25, 0.042), 0.018);

    float cupUnion = min(
        min(bowl, rim),
        min(min(stem, foot), min(plinth, handleOuter))
    );

    float2 uw = rot2(float2(aqx - 0.54, q.y - 0.38), -0.36);
    float2 lw = rot2(float2(aqx - 0.49, q.y - 0.15), -0.20);
    float2 bw = rot2(float2(aqx - 0.41, q.y + 0.06), -0.05);
    float wingTop = sdTrap2(float2(uw.y, uw.x), 0.062, 0.105, 0.31) - 0.025;
    float wingMid = sdTrap2(float2(lw.y, lw.x), 0.058, 0.096, 0.27) - 0.025;
    float wingLow = sdTrap2(float2(bw.y, bw.x), 0.052, 0.084, 0.22) - 0.024;
    float wingsUnion = min(wingTop, min(wingMid, wingLow));

    float gap = 0.020;
    float cRim = rim + gap;
    float cStar = star + 0.010;
    float cBowl = max(max(bowl + gap, -(rim - 0.026)), -(star - 0.036));
    float cHandle = max(handleRing + 0.015, -(bowl - 0.032));
    float cStem = max(max(stem + gap, -(bowl - 0.025)), -(foot - 0.025));
    float cFoot = max(foot + gap, -(plinth - 0.025));
    float cPlaque = plaque + 0.008;
    float cPlinth = max(plinth + gap, -(plaque - 0.028));

    float cWingTop = max(wingTop + gap, -(cupUnion - 0.038));
    float cWingMid = max(max(wingMid + gap, -(cupUnion - 0.038)), -(wingTop - 0.024));
    float cWingLow = max(max(wingLow + gap, -(cupUnion - 0.038)), -(wingMid - 0.024));

    float dSil = min(cupUnion, wingsUnion) - 0.054;

    float2 cell = float2(cWingTop, 3.0);
    cell = pick(cell, float2(cWingMid, 3.0));
    cell = pick(cell, float2(cWingLow, 3.0));
    cell = pick(cell, float2(cBowl, 4.0));
    cell = pick(cell, float2(cRim, 4.0));
    cell = pick(cell, float2(cHandle, 4.0));
    cell = pick(cell, float2(cStar, 5.0));
    cell = pick(cell, float2(cStem, 4.0));
    cell = pick(cell, float2(cFoot, 4.0));
    cell = pick(cell, float2(cPlinth, 6.0));
    cell = pick(cell, float2(cPlaque, 3.0));
    return assemblePin(p, dSil, cell, 2.0, 0.088);
}

const float floorY = -0.94;
"""

/** Camera, studio metal/enamel shading and soft floating shadow. */
private const val Tail = """
float3 normalAt(float3 p) {
    float2 e = float2(1.0, -1.0) * 0.0022;
    return normalize(
        e.xyy * map(p + e.xyy).x + e.yyx * map(p + e.yyx).x +
        e.yxy * map(p + e.yxy).x + e.xxx * map(p + e.xxx).x);
}

float3 enamelBase(float m) {
    if (m < 3.5) return float3(0.00, 0.76, 0.28);
    if (m < 4.5) return float3(0.99, 0.65, 0.06);
    if (m < 5.5) return float3(0.95, 0.97, 0.99);
    if (m < 6.5) return float3(0.14, 0.15, 0.20);
    return float3(0.95, 0.22, 0.24);
}

float3 shade(float3 p, float3 rd, float3 light, float3 fill, float3 up, float3 window) {
    float3 n = normalAt(p);
    float m = map(p).y;
    float occ = clamp(map(p + n * 0.06).x / 0.06, 0.0, 1.0);
    float3 mirrored = reflect(rd, n);

    float rUp = dot(mirrored, up);
    float rLight = dot(mirrored, light);
    float rFill = dot(mirrored, fill);
    float rWin = dot(mirrored, window);

    float ndotl = max(dot(n, light), 0.0);
    float ndotf = max(dot(n, fill), 0.0);
    float fresnel = pow(1.0 - max(dot(n, -rd), 0.0), 3.0);

    if (m < 2.5) {
        bool isGold = m > 1.5;
        float3 mLight = isGold ? float3(1.00, 0.86, 0.42) : float3(0.96, 0.98, 1.00);
        float3 mMid = isGold ? float3(0.82, 0.56, 0.14) : float3(0.58, 0.61, 0.67);
        float3 mDark = isGold ? float3(0.28, 0.15, 0.03) : float3(0.14, 0.16, 0.20);

        float bandA = smoothstep(0.42, 0.88, rWin);
        float bandB = smoothstep(0.25, 0.80, rFill) * 0.65;
        float skyRef = smoothstep(-0.15, 0.75, rUp);
        float horizon = (rUp + 0.10) * 5.2;
        float horizonCut = exp(-horizon * horizon);
        float tone = clamp(0.25 + 0.60 * skyRef + 0.55 * bandA + 0.35 * bandB - 0.52 * horizonCut, 0.0, 1.0);

        float3 metal = tone < 0.5
            ? mix(mDark, mMid, tone * 2.0)
            : mix(mMid, mLight, tone * 2.0 - 1.0);
        float spec = pow(max(rLight, 0.0), 40.0) * 0.90 + smoothstep(0.84, 0.98, rWin) * 0.55;
        float3 specTint = isGold ? float3(1.0, 0.96, 0.84) : float3(1.0, 1.0, 1.0);
        float3 color = metal * mix(0.45, 1.0, occ) + spec * specTint;
        return clamp(color, 0.0, 1.0);
    }

    float3 base = enamelBase(m);
    float sky = smoothstep(-0.5, 0.9, dot(n, up));
    float lit = (0.60 + 0.44 * ndotl + 0.18 * ndotf) * mix(0.92, 1.08, sky) * mix(0.55, 1.0, occ);
    float clearF = 0.05 + 0.50 * fresnel;
    float winSweep = smoothstep(0.76, 0.96, rWin) * 0.46 + smoothstep(0.45, 0.88, rWin) * 0.14;
    float specEnamel = pow(max(rLight, 0.0), 48.0) * 0.60;
    float3 color = base * lit + (winSweep + specEnamel + clearF * 0.14);
    return clamp(color, 0.0, 1.0);
}

half4 main(float2 coord) {
    float side = min(size.x, size.y);
    float2 uv = (coord - size * 0.5) / side * 2.0;
    uv.y = -uv.y;
    float span = 1.14;
    float3 eye = float3(0.0, 0.0, 3.8);
    float3 ray = normalize(float3(uv * span, 0.0) - eye);

    float2 s = (uv - float2(0.0, floorY)) / float2(0.52, 0.072);
    float shadow = 0.16 * smoothstep(1.0, 0.0, length(s));

    float b = dot(eye, ray);
    float c = dot(eye, eye) - 1.35 * 1.35;
    float h = b * b - c;
    if (h < 0.0) return half4(0.0, 0.0, 0.0, shadow);

    float3 ro = local(eye);
    float3 rd = local(ray);
    float t = -b - sqrt(h);
    float far = -b + sqrt(h);
    float pixel = 2.0 * span / side;
    float closest = 1.0;
    float closestAt = t;
    float hit = 0.0;
    for (int i = 0; i < 68; i++) {
        float d = map(ro + rd * t).x;
        if (d < closest) { closest = d; closestAt = t; }
        if (d < pixel * 0.25) { hit = 1.0; break; }
        t += d * 0.80;
        if (t > far) break;
    }

    float cover = hit > 0.5 ? 1.0 : clamp(1.0 - closest / (pixel * 1.35), 0.0, 1.0);
    if (cover <= 0.0) return half4(0.0, 0.0, 0.0, shadow);

    float3 light = local(normalize(float3(-0.50, 0.72, 0.65)));
    float3 fill = local(normalize(float3(0.75, -0.15, 0.55)));
    float3 up = local(float3(0.0, 1.0, 0.0));
    float3 window = local(normalize(float3(-0.38, 0.44, 0.81)));
    float3 color = shade(ro + rd * (hit > 0.5 ? t : closestAt), rd, light, fill, up, window);
    float alpha = cover + shadow * (1.0 - cover);
    return half4(half3(color * cover), half(alpha));
}
"""
