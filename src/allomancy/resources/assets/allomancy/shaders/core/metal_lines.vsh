#version 150

in vec2 Corner;
in vec3 TargetPos;
in vec2 LineMeta;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec3 Origin;
uniform vec2 ScreenSize;
uniform float Near;
uniform float Range;
uniform float LineWidth;
uniform int MistActive;

// extra half-pixel margin for anti-aliased edge smoothing in fragment shader
const float AA_PAD_PX = 0.5;
// extra margin for soft mist-scatter halo around the line when mists are active
const float MIST_HALO_PAD_PX = 4.0;

smooth out float lineAlong;
noperspective out float lineAcross;
noperspective out float linePx;
flat out float distRatio;
flat out float highlighted;
flat out float weight;
flat out float coreHalfWidthPx;
flat out float quadHalfWidthPx;
flat out vec3 lineTarget;

void main()
{
    float dist = length(TargetPos - Origin);
    float ratio = dist / max(Range, 0.001);
    if (ratio >= 1.0)
    {
        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
        return;
    }

    vec3 v0 = (ModelViewMat * vec4(Origin, 1.0)).xyz;
    vec3 v1 = (ModelViewMat * vec4(TargetPos, 1.0)).xyz;

    if (v0.z > -Near && v1.z > -Near)
    {
        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
        return;
    }

    float u0 = 0.0;
    float u1 = 1.0;
    if (v0.z > -Near)
    {
        float t = (-Near - v0.z) / (v1.z - v0.z);
        v0 = mix(v0, v1, t);
        u0 = t;
    }
    else if (v1.z > -Near)
    {
        float t = (-Near - v0.z) / (v1.z - v0.z);
        v1 = mix(v0, v1, t);
        u1 = t;
    }

    vec4 c0 = ProjMat * vec4(v0, 1.0);
    vec4 c1 = ProjMat * vec4(v1, 1.0);

    vec2 ndc0 = c0.xy / c0.w;
    vec2 ndc1 = c1.xy / c1.w;

    vec2 screenDelta = (ndc1 - ndc0) * (ScreenSize * 0.5);
    float segLen = length(screenDelta);
    if (segLen < 1e-5)
    {
        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
        return;
    }

    vec2 dir = screenDelta / segLen;
    vec2 perp = vec2(-dir.y, dir.x);

    vec4 clip = mix(c0, c1, Corner.x);
    float u = mix(u0, u1, Corner.x);
    float coreHw = LineWidth * 0.5 + AA_PAD_PX;
    float quadHw = coreHw + (MistActive != 0 ? MIST_HALO_PAD_PX : 0.0);

    vec2 offsetNdc = perp * Corner.y * quadHw * (2.0 / ScreenSize);
    clip.xy += offsetNdc * clip.w;

    gl_Position = clip;
    lineAlong = u;
    lineAcross = Corner.y;
    // pixel distance from the target end so near-plane clipping at the origin does not shift the grain
    linePx = (1.0 - Corner.x) * segLen;
    distRatio = ratio;
    highlighted = LineMeta.x;
    weight = LineMeta.y;
    coreHalfWidthPx = coreHw;
    quadHalfWidthPx = quadHw;
    lineTarget = TargetPos;
}
