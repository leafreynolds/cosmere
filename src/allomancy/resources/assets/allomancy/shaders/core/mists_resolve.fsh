#version 150

#define HISTORY_BLEND 0.9
#define HISTORY_REJECT 1.0
//variance clip width in standard deviations
#define CLIP_GAMMA 1.25
//history fades with parallax, low res pixels
#define PARALLAX_SOFT 1.0
#define PARALLAX_HARD 8.0
#define HISTORY_FAST 0.3

uniform sampler2D RawSampler;
uniform sampler2D DistSampler;
uniform sampler2D HistorySampler;
uniform sampler2D DepthSampler;
uniform sampler2D PrevDepthSampler;

uniform mat4 InvViewProj;
uniform mat4 PrevInvViewProj;
uniform mat4 PrevViewProj;
uniform vec3 CamDelta;
//bobbed eye, camera relative
uniform vec3 Eye;
uniform vec2 FullSize;
uniform vec2 LowSize;
uniform float Scale;
//sky pixels reproject at this distance
uniform float SkyMist;
uniform float HistoryValid;

in vec2 texCoord;

out vec4 fragColor;

vec3 unproject(mat4 inv, vec2 uv, float depth) {
    vec4 p = inv * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    return p.xyz / p.w;
}

//same texel the march read
ivec2 depthTexel(ivec2 low) {
    ivec2 full = low * int(Scale) + int(Scale) / 2;
    return clamp(full, ivec2(0), ivec2(FullSize) - 1);
}

void main() {
    ivec2 low = ivec2(gl_FragCoord.xy);
    ivec2 maxLow = ivec2(LowSize) - 1;
    vec4 cur = texelFetch(RawSampler, low, 0);
    if (HistoryValid < 0.5) {
        fragColor = cur;
        return;
    }

    //3x3 neighbourhood of this frame
    vec4 m1 = vec4(0.0);
    vec4 m2 = vec4(0.0);
    vec4 lo = vec4(1e9);
    vec4 hi = vec4(-1e9);
    float distSum = 0.0;
    float distWeight = 0.0;
    for (int y = -1; y <= 1; y++) {
        for (int x = -1; x <= 1; x++) {
            ivec2 at = clamp(low + ivec2(x, y), ivec2(0), maxLow);
            vec4 s = texelFetch(RawSampler, at, 0);
            float w = (1.0 - s.a) * step(0.001, texelFetch(DistSampler, at, 0).r);
            distSum += w * texelFetch(DistSampler, at, 0).r;
            distWeight += w;
            m1 += s;
            m2 += s * s;
            lo = min(lo, s);
            hi = max(hi, s);
        }
    }
    m1 /= 9.0;
    vec4 sigma = sqrt(max(m2 / 9.0 - m1 * m1, vec4(0.0)));
    vec4 clipLo = max(lo, m1 - CLIP_GAMMA * sigma);
    vec4 clipHi = min(hi, m1 + CLIP_GAMMA * sigma);

    ivec2 ft = depthTexel(low);
    vec2 uv = (vec2(ft) + 0.5) / FullSize;
    float depth = texelFetch(DepthSampler, ft, 0).r;
    bool sky = depth >= 1.0;
    vec3 dir = normalize(unproject(InvViewProj, uv, 1.0) - Eye);
    vec3 p = sky ? Eye + dir * SkyMist : unproject(InvViewProj, uv, depth);

    vec3 prevRel = p + CamDelta;
    vec4 clip = PrevViewProj * vec4(prevRel, 1.0);
    if (clip.w <= 0.0) {
        fragColor = cur;
        return;
    }
    vec2 puv = clip.xy / clip.w * 0.5 + 0.5;
    if (any(lessThan(puv, vec2(0.0))) || any(greaterThan(puv, vec2(1.0)))) {
        fragColor = cur;
        return;
    }
    //history follows the mist, not the surface
    vec2 muv = puv;
    vec3 mp = p;
    if (distWeight > 1e-4) {
        mp = Eye + dir * (distSum / distWeight);
        vec4 mc = PrevViewProj * vec4(mp + CamDelta, 1.0);
        vec2 m = mc.xy / mc.w * 0.5 + 0.5;
        if (mc.w <= 0.0 || any(lessThan(m, vec2(0.0))) || any(greaterThan(m, vec2(1.0)))) {
            fragColor = cur;
            return;
        }
        muv = m;
    }
    float pd = texture(PrevDepthSampler, puv).r;
    bool prevSky = pd >= 1.0;
    bool keep;
    if (sky || prevSky) {
        keep = sky && prevSky;
    } else {
        float expected = length(prevRel);
        float seen = length(unproject(PrevInvViewProj, puv, pd));
        keep = abs(seen - expected) <= HISTORY_REJECT * max(1.0, expected * 0.02);
    }
    if (!keep) {
        fragColor = cur;
        return;
    }
    //history outside what this frame shows can't survive
    vec4 hist = clamp(texture(HistorySampler, muv), clipLo, clipHi);
    //screen shift from moving, not turning
    vec4 still = PrevViewProj * vec4(mp, 1.0);
    vec2 suv = still.xy / still.w * 0.5 + 0.5;
    float shift = length((muv - suv) * LowSize);
    float blend = mix(HISTORY_BLEND, HISTORY_FAST, smoothstep(PARALLAX_SOFT, PARALLAX_HARD, shift));
    fragColor = mix(cur, hist, blend);
}
