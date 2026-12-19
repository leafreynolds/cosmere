#version 150

const vec3 BASE_COLOR = vec3(0.0, 0.0, 1.0);          // #0000ff
const vec3 HIGHLIGHT_COLOR = vec3(0.4, 0.698039, 1.0); // #66b2ff
const float GRAIN_SIZE_PX = 3.25;                      // grain cell size in screen pixels
const float GRAIN_ALPHA = 0.55;                        // opacity breakup from grain (0 = solid, 1 = full cutout)
const float GRAIN_BRIGHTNESS = 0.25;
const float GRAIN_SPEED = 8.0;

uniform float Time;

smooth in float lineAlong;
noperspective in float lineAcross;
noperspective in float linePx;
flat in float distRatio;
flat in float highlighted;
flat in float weight;             // block cluster size (1.0 for entities)
flat in float halfWidthPx;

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

void main()
{
    float distFade = clamp(1.0 - distRatio, 0.0, 1.0);

    float acrossPx = lineAcross * halfWidthPx;
    float edgeDistPx = abs(acrossPx);
    float edgeAlpha = smoothstep(halfWidthPx, max(halfWidthPx - 1.0, 0.0), edgeDistPx);

    // line-aligned pixel grain shifting smoothly over time
    vec2 grainCoord = vec2(linePx, acrossPx) / GRAIN_SIZE_PX;
    float t = Time * GRAIN_SPEED;
    float ti = mod(floor(t), 4096.0);
    float tf = smoothstep(0.0, 1.0, fract(t));
    float grain = mix(grainSample(grainCoord, ti), grainSample(grainCoord, mod(ti + 1.0, 4096.0)), tf);
    float grainAlpha = mix(1.0 - GRAIN_ALPHA, 1.0, grain);

    float alpha = distFade * edgeAlpha * grainAlpha;
    if (alpha <= 0.001)
    {
        discard;
    }

    vec3 color = mix(BASE_COLOR, HIGHLIGHT_COLOR, highlighted);
    float tone = (grain - 0.5) * GRAIN_BRIGHTNESS;
    color = clamp(color * (1.0 + tone) + vec3(0.35, 0.65, 1.0) * max(tone, 0.0), 0.0, 1.0);

    fragColor = vec4(color, alpha);
}
