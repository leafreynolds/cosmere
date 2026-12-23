#version 150

const vec3 BASE_COLOR = vec3(0.0, 0.0, 1.0);          // #0000ff
const vec3 HIGHLIGHT_COLOR = vec3(0.4, 0.698039, 1.0); // #66b2ff
const float GRAIN_SIZE_PX = 3.25;                      // grain cell size in screen pixels
const float GRAIN_ALPHA = 0.55;                        // opacity breakup from grain (0 = solid, 1 = full cutout)
const float GRAIN_BRIGHTNESS = 0.25;
const float GRAIN_SPEED = 8.0;

// constants matching mists_march.fsh
const vec3 MIST_RGB = vec3(0.40, 0.44, 0.52);
const vec3 WARM_RGB = vec3(1.0, 0.75, 0.45);
const float HUG_FALLOFF = 32.0;
const float TOP_PER_RISE = 12.0;
const float ABOVE_TOP_FALLOFF = 6.0;
const float SWIRL_RADIUS = 8.0;
const float SWIRL_ABOVE = 4.0;
const float SWIRL_BELOW = 1.0;
const float SWIRL_PERIOD = 6.0;
const float TENDRIL_SHARP = 18.0;
const float TENDRIL_DENSITY = 2.0;
const float SKY_DIST = 10000.0;
const int MAX_SWIRL = 8;
const int MAX_SHUN = 4;
const float SHUN_INNER = 2.0;
const float SHUN_HEIGHT = 2.0;
const float EDGE_FADE = 12.0;
const float FAR_SPAN = 1024.0;
const int MAX_LINE_MIST_STEPS = 14;
const float LINE_STEP_POWER = 1.5;

uniform float Time;
uniform vec3 Origin;

// volumetric mist mixing: 0 = off, 1 = active
uniform int MistActive;
uniform sampler2D MistSampler;
uniform sampler2D DepthSampler;
uniform sampler2D OpenSkySampler;
uniform sampler2D RegionalSampler;
uniform sampler3D OpennessSampler;
uniform sampler3D LightSampler;
uniform sampler3D NoiseSampler;
uniform sampler2D FarSampler;

uniform mat4 InvViewProj;
uniform vec3 Eye;
uniform vec3 CamWorld;
uniform vec2 FullSize;
uniform vec2 LowSize;
uniform float Scale;
uniform vec2 SkyOrigin;
uniform vec2 FarOrigin;
uniform vec3 OpenOrigin;
uniform vec3 LightOrigin;
uniform vec3 OpenRing;
uniform vec3 LightRing;
uniform float MistTime;
uniform float Sigma;
uniform float MaxEnd;
uniform float Rise;
uniform float Amount;
uniform float GroundFade;
uniform float Tin;
uniform float Bright;
uniform vec4 Swirl[MAX_SWIRL];
uniform int SwirlCount;
uniform vec4 Shun[MAX_SHUN];
uniform int ShunCount;

smooth in float lineAlong;
noperspective in float lineAcross;
noperspective in float linePx;
flat in float distRatio;
flat in float highlighted;
flat in float weight;             // block cluster size (1.0 for entities)
flat in float coreHalfWidthPx;
flat in float quadHalfWidthPx;
flat in vec3 lineTarget;

out vec4 fragColor;

float hash13(vec3 p3)
{
    p3 = fract(p3 * 0.1031);
    p3 += dot(p3, p3.zyx + 31.32);
    return fract((p3.x + p3.y) * p3.z);
}

float valueNoise(vec2 p, float seed)
{
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash13(vec3(i, seed));
    float b = hash13(vec3(i + vec2(1.0, 0.0), seed));
    float c = hash13(vec3(i + vec2(0.0, 1.0), seed));
    float d = hash13(vec3(i + vec2(1.0, 1.0), seed));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float grainSample(vec2 coord, float seed)
{
    return hash13(vec3(floor(coord), seed)) * 0.55 + valueNoise(coord * 0.5, seed) * 0.45;
}

vec3 unproject(mat4 inv, vec2 uv, float depth)
{
    vec4 p = inv * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    return p.xyz / p.w;
}

float distanceAt(ivec2 texel)
{
    float depth = texelFetch(DepthSampler, texel, 0).r;
    if (depth >= 1.0)
    {
        return SKY_DIST;
    }
    vec2 uv = (vec2(texel) + 0.5) / FullSize;
    return length(unproject(InvViewProj, uv, depth) - Eye);
}

ivec2 depthTexel(ivec2 low)
{
    ivec2 full = low * int(Scale) + int(Scale) / 2;
    return clamp(full, ivec2(0), ivec2(FullSize) - 1);
}

vec4 sampleSceneMist(ivec2 pixel, out float here)
{
    here = distanceAt(pixel);

    vec2 lp = (vec2(pixel) + 0.5) / Scale - 0.5;
    ivec2 base = ivec2(floor(lp));
    vec2 f = lp - vec2(base);
    ivec2 maxLow = ivec2(LowSize) - 1;

    vec4 sum = vec4(0.0);
    float wSum = 0.0;
    vec4 nearest = vec4(0.0, 0.0, 0.0, 1.0);
    float nearestDiff = 1e9;
    for (int i = 0; i < 4; i++)
    {
        ivec2 o = ivec2(i & 1, i >> 1);
        ivec2 tap = clamp(base + o, ivec2(0), maxLow);
        vec4 mist = texelFetch(MistSampler, tap, 0);
        float d = distanceAt(depthTexel(tap));
        float diff = abs(d - here);
        float wb = (o.x == 1 ? f.x : 1.0 - f.x) * (o.y == 1 ? f.y : 1.0 - f.y);
        float wd = 1.0 / (1.0 + diff / (0.02 * here + 0.1));
        float w = wb * wd * wd;
        sum += mist * w;
        wSum += w;
        if (diff < nearestDiff)
        {
            nearestDiff = diff;
            nearest = mist;
        }
    }
    return wSum > 1e-4 ? sum / wSum : nearest;
}

float mistNoise(vec3 q)
{
    vec3 i = floor(q);
    vec3 f = fract(q);
    f = f * f * (3.0 - 2.0 * f);
    return texture(NoiseSampler, (i + f + 0.5) / 64.0).r;
}

float skyHeight(vec3 p)
{
    ivec2 c = ivec2(floor(p.xz - SkyOrigin));
    return texelFetch(OpenSkySampler, clamp(c, ivec2(0), ivec2(127)), 0).r;
}

float regionalGround(vec3 p)
{
    return texture(RegionalSampler, (p.xz - SkyOrigin) / 128.0).r;
}

vec3 farGround(vec3 p)
{
    vec2 uv = (p.xz - FarOrigin) / FAR_SPAN;
    if (any(lessThan(uv, vec2(0.0))) || any(greaterThan(uv, vec2(1.0))))
    {
        return vec3(0.0);
    }
    return texture(FarSampler, uv).rgb;
}

float mapWeight(vec3 p)
{
    vec2 c = p.xz - SkyOrigin;
    float edge = min(min(c.x, c.y), min(128.0 - c.x, 128.0 - c.y));
    return clamp(edge / EDGE_FADE, 0.0, 1.0);
}

float ringSample(sampler3D tex, vec3 local, vec3 size, vec3 ring)
{
    return texture(tex, (clamp(local, vec3(0.5), size - 0.5) + ring) / size).r;
}

float openness(vec3 p, float wy, float sky)
{
    vec3 size = vec3(96.0, 64.0, 96.0);
    vec3 local = p - OpenOrigin;
    if (all(greaterThanEqual(local, vec3(0.0))) && all(lessThanEqual(local, size)))
    {
        return ringSample(OpennessSampler, local, size, OpenRing);
    }
    return wy >= sky ? 1.0 : 0.0;
}

float blockLight(vec3 p)
{
    vec3 size = vec3(64.0, 32.0, 64.0);
    vec3 local = p - LightOrigin;
    if (all(greaterThanEqual(local, vec3(0.0))) && all(lessThanEqual(local, size)))
    {
        return ringSample(LightSampler, local, size, LightRing);
    }
    return 0.0;
}

float wisps(vec3 s, vec3 q, out float ten)
{
    vec3 c0 = vec3(s.x * 0.05 + MistTime * 0.04, s.y * 0.1, s.z * 0.05 - MistTime * 0.03);
    float n1 = mistNoise(c0);
    float n2 = mistNoise(c0 + vec3(13.7, 5.1, 9.3));
    q.x += (n1 - 0.5) * 18.0;
    q.z += (n2 - 0.5) * 18.0;
    q.y += (n1 - n2) * 3.0 + 0.8 * sin(s.x * 0.25 + MistTime * 0.6);
    q *= vec3(0.09, 0.22, 0.09);
    float fn = 0.7 * mistNoise(q) + 0.3 * mistNoise(q * 2.1 + vec3(3.3, 1.7, 5.9));
    float rid = 1.0 - abs(2.0 * fn - 1.0);
    float r2 = rid * rid;
    ten = r2 * r2 * rid;
    return 0.08 + 3.6 * ten;
}

vec3 swirled(vec3 s, vec3 drift, vec2 axis, float t, float k)
{
    vec2 a = s.xz - axis;
    float an = t * 1.8 * k * k;
    float ca = cos(an);
    float sa = sin(an);
    vec3 q;
    q.x = axis.x + a.x * ca - a.y * sa + drift.x;
    q.z = axis.y + a.x * sa + a.y * ca + drift.z;
    q.y = s.y + drift.y + t * 0.6 * k;
    return q;
}

float swirlTendrils(vec2 d, float dy, float age, vec3 s)
{
    float r = length(d);
    float ph = 3.0 * atan(d.y, d.x) + 1.4 * r - 0.5 * dy - 2.4 * age;
    float strand = pow(0.5 + 0.5 * cos(ph), TENDRIL_SHARP);
    float br = mistNoise(vec3(s.x * 0.35, s.y * 0.5 - age * 0.8, s.z * 0.35));
    return strand * smoothstep(0.35, 0.65, br);
}

vec4 marchMist(vec3 dir, float tEnd)
{
    if (tEnd <= 0.05)
    {
        return vec4(0.0, 0.0, 0.0, 1.0);
    }
    vec3 drift = vec3(0.7, 0.05, 0.3) * MistTime;
    int steps = clamp(int(ceil(tEnd * 0.75)), 4, MAX_LINE_MIST_STEPS);
    float fSteps = float(steps);

    float T = 1.0;
    vec3 acc = vec3(0.0);
    for (int i = 0; i < MAX_LINE_MIST_STEPS; i++)
    {
        if (i >= steps)
        {
            break;
        }
        float u0 = float(i) / fSteps;
        float u1 = float(i + 1) / fSteps;
        float uc = (float(i) + 0.5) / fSteps;
        float t = tEnd * pow(uc, LINE_STEP_POWER);
        float dt = tEnd * (pow(u1, LINE_STEP_POWER) - pow(u0, LINE_STEP_POWER));
        vec3 p = Eye + dir * t;
        vec3 s = CamWorld + p;
        float mw = mapWeight(p);
        vec3 far = farGround(p);
        float sky = mw > 0.0 ? mix(far.r, skyHeight(p), mw) : far.r;

        float oo = openness(p, s.y, sky) * mix(smoothstep(0.3, 1.0, far.b), 1.0, mw);
        if (oo <= 0.002)
        {
            continue;
        }

        float hf = exp(-max(s.y - sky, 0.0) / HUG_FALLOFF);
        float ground = mw > 0.0 ? mix(far.g, regionalGround(p), mw) : far.g;
        float top = ground + TOP_PER_RISE * Rise;
        if (s.y > top)
        {
            hf *= exp(-(s.y - top) / ABOVE_TOP_FALLOFF);
        }

        for (int e = 0; e < MAX_SHUN; e++)
        {
            if (e >= ShunCount)
            {
                break;
            }
            vec3 d = p - Shun[e].xyz;
            d.y -= clamp(d.y, 0.0, SHUN_HEIGHT);
            oo *= smoothstep(SHUN_INNER, Shun[e].w, length(d));
        }

        if (oo * hf < 0.0005)
        {
            continue;
        }

        float boost = 1.0;
        float k = 0.0;
        float age = 0.0;
        vec2 axis = vec2(0.0);
        float tend = 0.0;
        float armK = 0.0;
        for (int e = 0; e < MAX_SWIRL; e++)
        {
            if (e >= SwirlCount)
            {
                break;
            }
            vec4 sw = Swirl[e];
            vec2 d = p.xz - sw.xz;
            float da = length(d);
            float dy = p.y - sw.y;
            if (da < SWIRL_RADIUS && dy < SWIRL_ABOVE && dy > -SWIRL_BELOW)
            {
                k = 1.0 - da / SWIRL_RADIUS;
                age = sw.w;
                armK = smoothstep(0.8, 2.0, da) * smoothstep(0.0, 0.25, k)
                        * (1.0 - smoothstep(SWIRL_ABOVE - 1.5, SWIRL_ABOVE, dy));
                tend = swirlTendrils(d, dy, age, s);
                axis = CamWorld.xz + sw.xz;
                break;
            }
        }

        float ten;
        float wd;
        if (k > 0.0)
        {
            boost = mix(1.0 + 0.3 * k * k, 0.8, armK);
            float ph = fract(age / SWIRL_PERIOD);
            float wa = 1.0 - abs(2.0 * ph - 1.0);
            float tenA;
            float tenB;
            float wdA = wisps(s, swirled(s, drift, axis, ph * SWIRL_PERIOD, k), tenA);
            float wdB = wisps(s, swirled(s, drift, axis, fract(ph + 0.5) * SWIRL_PERIOD, k), tenB);
            wd = mix(wdB, wdA, wa);
            ten = mix(tenB, tenA, wa);
        }
        else
        {
            wd = wisps(s, s + drift, ten);
        }

        float gd = 0.0;
        float gh = s.y - sky;
        if (gh < 4.0)
        {
            float gl = exp(-max(gh, 0.0) / 0.7);
            float pn = mistNoise(vec3(s.x * 0.12 + MistTime * 0.05, 0.5, s.z * 0.12 - MistTime * 0.02));
            float pt = smoothstep(0.0, 1.0, (pn - 0.42) / 0.22);
            gd = 4.2 * gl * pt * (0.5 + 1.2 * ten) * GroundFade;
        }

        float dens = (1.0 - 0.9 * Tin) * wd + 0.8 * Tin * max(wd - 1.0, 0.0);
        dens += gd * (1.0 - 0.6 * Tin);
        float body = dens * boost + TENDRIL_DENSITY * tend * armK;
        float a = 1.0 - exp(-Sigma * body * oo * hf * Amount * dt);

        vec3 col = MIST_RGB;
        if (gd > 0.0)
        {
            float lift = 0.32 * min(gd / (wd + gd), 1.0);
            col += vec3(lift, lift, 1.1 * lift);
        }
        col += vec3(0.07) * tend * armK;
        col *= Bright;
        float bl = blockLight(p);
        col += WARM_RGB * (0.75 * pow(bl, 10.0));

        acc += T * a * col;
        T *= 1.0 - a;
        if (T < 0.01)
        {
            break;
        }
    }
    return vec4(acc, T);
}

vec4 evaluateMist(vec3 worldPos)
{
    vec3 toFrag = worldPos - Eye;
    float fragDist = length(toFrag);

    ivec2 pixel = clamp(ivec2(gl_FragCoord.xy), ivec2(0), ivec2(FullSize) - 1);
    float sceneDist;
    vec4 sceneMist = sampleSceneMist(pixel, sceneDist);

    bool hasSurface = sceneDist < SKY_DIST * 0.5;
    if (hasSurface && fragDist >= sceneDist - 0.1 && fragDist <= sceneDist + 1.0)
    {
        return sceneMist;
    }

    vec3 dir = fragDist > 1e-4 ? (toFrag / fragDist) : vec3(0.0, 0.0, -1.0);
    vec4 marched = marchMist(dir, min(fragDist, MaxEnd));
    if (hasSurface)
    {
        float inFront = smoothstep(sceneDist - 0.75, sceneDist - 0.1, fragDist);
        float behind = 1.0 - smoothstep(sceneDist + 1.0, sceneDist + 1.85, fragDist);
        return mix(marched, sceneMist, inFront * behind);
    }
    return marched;
}

void main()
{
    float distFade = clamp(1.0 - distRatio, 0.0, 1.0);

    float acrossPx = lineAcross * quadHalfWidthPx;
    float edgeDistPx = abs(acrossPx);
    float coreEdge = smoothstep(coreHalfWidthPx, max(coreHalfWidthPx - 1.0, 0.0), edgeDistPx);

    if (MistActive == 0 && coreEdge <= 0.001)
    {
        discard;
    }

    // line-aligned pixel grain shifting smoothly over time
    vec2 grainCoord = vec2(linePx, acrossPx) / GRAIN_SIZE_PX;
    float t = Time * GRAIN_SPEED;
    float ti = mod(floor(t), 4096.0);
    float tf = smoothstep(0.0, 1.0, fract(t));
    float grain = mix(grainSample(grainCoord, ti), grainSample(grainCoord, mod(ti + 1.0, 4096.0)), tf);
    float grainAlpha = mix(1.0 - GRAIN_ALPHA, 1.0, grain);

    vec3 baseColor = mix(BASE_COLOR, HIGHLIGHT_COLOR, highlighted);
    float tone = (grain - 0.5) * GRAIN_BRIGHTNESS;
    vec3 coreColor = clamp(baseColor * (1.0 + tone) + vec3(0.35, 0.65, 1.0) * max(tone, 0.0), 0.0, 1.0);

    if (MistActive == 0)
    {
        float alpha = distFade * coreEdge * grainAlpha;
        if (alpha <= 0.001)
        {
            discard;
        }
        fragColor = vec4(coreColor, alpha);
        return;
    }

    vec3 worldPos = mix(Origin, lineTarget, clamp(lineAlong, 0.0, 1.0));
    vec4 mist = evaluateMist(worldPos);
    float mistVeil = clamp(1.0 - mist.a, 0.0, 1.0);

    if (mistVeil <= 0.001)
    {
        float alpha = distFade * coreEdge * grainAlpha;
        if (alpha <= 0.001)
        {
            discard;
        }
        fragColor = vec4(coreColor, alpha);
        return;
    }

    vec3 mistColor = mist.rgb / max(mistVeil, 0.001);
    vec3 scatterBlue = mix(vec3(0.20, 0.46, 1.0), vec3(0.58, 0.85, 1.0), highlighted);
    vec3 veiledColor = clamp(mix(scatterBlue, mistColor * 0.85 + scatterBlue * 0.65, 0.42), 0.0, 1.0);

    coreColor = mix(coreColor, veiledColor, mistVeil * 0.78);
    float mistVis = mix(1.0, mix(0.55, 0.72, highlighted), mistVeil);
    float effGrainAlpha = mix(grainAlpha, mix(grainAlpha, 1.0, 0.28), mistVeil);
    float coreAlpha = distFade * coreEdge * effGrainAlpha * mistVis;

    // soft blue scatter halo in the mist surrounding the line
    float haloSigma = 1.6 + 1.5 * mistVeil;
    float haloFalloff = exp(-pow(edgeDistPx / haloSigma, 2.0))
                      * smoothstep(quadHalfWidthPx, coreHalfWidthPx * 0.4, edgeDistPx);
    float haloAlpha = distFade * mistVeil * haloFalloff * mix(0.30, 0.44, highlighted);

    float alpha = clamp(coreAlpha + haloAlpha * (1.0 - coreAlpha), 0.0, 1.0);
    if (alpha <= 0.001)
    {
        discard;
    }

    vec3 haloColor = mix(scatterBlue, veiledColor, 0.45);
    float haloShare = (haloAlpha * (1.0 - coreAlpha)) / max(alpha, 0.001);
    vec3 color = mix(coreColor, haloColor, haloShare);

    fragColor = vec4(color, alpha);
}
