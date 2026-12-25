#version 150

const vec3 BASE_COLOR = vec3(0.0, 0.0, 1.0);          // #0000ff
const vec3 HIGHLIGHT_COLOR = vec3(0.4, 0.698039, 1.0); // #66b2ff

const vec3 MIST_RGB = vec3(0.40, 0.44, 0.52);
const float HUG_FALLOFF = 32.0;
const float TOP_PER_RISE = 12.0;
const float ABOVE_TOP_FALLOFF = 6.0;
const float TAIL_WISP = 0.7;
const float SKY_DIST = 10000.0;
const float EDGE_FADE = 12.0;
const float FAR_SPAN = 1024.0;

uniform sampler2D Sampler0;

// volumetric mist mixing: 0 = off, 1 = active
uniform int MistActive;
uniform sampler2D MistSampler;
uniform sampler2D DepthSampler;
uniform sampler2D OpenSkySampler;
uniform sampler2D RegionalSampler;
uniform sampler3D OpennessSampler;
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
uniform vec3 OpenRing;
uniform float Sigma;
uniform float Rise;
uniform float Amount;
uniform float Tin;
uniform float Bright;

in vec2 texCoord;
in vec3 entityMeta; // x = highlighted, y = distRatio, z = baseAlpha
in vec3 worldPos;
in float fragDist;

out vec4 fragColor;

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

float opennessAt(vec3 p, out float hf)
{
    vec3 s = CamWorld + p;
    float mw = mapWeight(p);
    vec3 far = farGround(p);
    float sky = mw > 0.0 ? mix(far.r, skyHeight(p), mw) : far.r;

    vec3 size = vec3(96.0, 64.0, 96.0);
    vec3 local = p - OpenOrigin;
    float oo;
    if (all(greaterThanEqual(local, vec3(0.0))) && all(lessThanEqual(local, size)))
    {
        oo = texture(OpennessSampler, (clamp(local, vec3(0.5), size - 0.5) + OpenRing) / size).r;
    }
    else
    {
        oo = s.y >= sky ? 1.0 : 0.0;
    }
    oo *= mix(smoothstep(0.3, 1.0, far.b), 1.0, mw);

    hf = exp(-max(s.y - sky, 0.0) / HUG_FALLOFF);
    float ground = mw > 0.0 ? mix(far.g, regionalGround(p), mw) : far.g;
    float top = ground + TOP_PER_RISE * Rise;
    if (s.y > top)
    {
        hf *= exp(-(s.y - top) / ABOVE_TOP_FALLOFF);
    }
    return oo;
}

vec4 evaluateMist()
{
    ivec2 pixel = clamp(ivec2(gl_FragCoord.xy), ivec2(0), ivec2(FullSize) - 1);
    float sceneDist;
    vec4 mist = sampleSceneMist(pixel, sceneDist);

    if (fragDist < sceneDist - 0.25)
    {
        float ratio = clamp(fragDist / max(sceneDist, 0.001), 0.0, 1.0);
        float scaledT = pow(max(mist.a, 1e-4), ratio);
        float origVeil = max(1.0 - mist.a, 1e-4);
        mist.rgb *= (1.0 - scaledT) / origVeil;
        mist.a = scaledT;
    }
    else if (fragDist > sceneDist + 1.25)
    {
        // estimate extra mist behind thin outdoor occluders without adding mist inside solid walls/houses
        vec3 dir = fragDist > 1e-4 ? normalize(worldPos - Eye) : vec3(0.0, 0.0, -1.0);
        float extraDist = fragDist - sceneDist;
        float hfMid, hfNear;
        float ooMid = opennessAt(Eye + dir * (sceneDist + extraDist * 0.5), hfMid);
        float ooNear = opennessAt(worldPos - dir * min(1.0, extraDist * 0.5), hfNear);
        float avgDens = 0.5 * (ooMid * hfMid + ooNear * hfNear);
        if (avgDens > 0.002)
        {
            float body = (1.0 - 0.9 * Tin) * TAIL_WISP;
            float extraA = 1.0 - exp(-Sigma * body * avgDens * Amount * extraDist);
            mist.rgb += mist.a * extraA * (MIST_RGB * Bright);
            mist.a *= 1.0 - extraA;
        }
    }

    return mist;
}

void main()
{
    if (texture(Sampler0, texCoord).a < 0.1)
    {
        discard;
    }

    float baseAlpha = entityMeta.z * clamp(1.0 - entityMeta.y, 0.0, 1.0);
    if (baseAlpha <= 0.001)
    {
        discard;
    }

    float highlighted = entityMeta.x;
    vec3 color = mix(BASE_COLOR, HIGHLIGHT_COLOR, highlighted);

    if (MistActive == 0)
    {
        fragColor = vec4(color, baseAlpha);
        return;
    }

    vec4 mist = evaluateMist();
    float mistVeil = clamp(1.0 - mist.a, 0.0, 1.0);
    if (mistVeil <= 0.001)
    {
        fragColor = vec4(color, baseAlpha);
        return;
    }

    vec3 mistColor = mist.rgb / max(mistVeil, 0.001);
    vec3 scatterBlue = mix(vec3(0.20, 0.46, 1.0), vec3(0.58, 0.85, 1.0), highlighted);
    vec3 veiledColor = clamp(mix(scatterBlue, mistColor * 0.85 + scatterBlue * 0.65, 0.42), 0.0, 1.0);

    color = mix(color, veiledColor, mistVeil * 0.78);
    float mistVis = mix(1.0, mix(0.70, 0.85, highlighted), mistVeil);
    float alpha = baseAlpha * mistVis;
    if (alpha <= 0.001)
    {
        discard;
    }

    fragColor = vec4(color, alpha);
}
