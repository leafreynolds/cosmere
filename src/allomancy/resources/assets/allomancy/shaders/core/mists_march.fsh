#version 330

//constants from the mists preview
#define MIST vec3(0.40, 0.44, 0.52)
#define WARM vec3(1.0, 0.75, 0.45)
#define STEP_POWER 1.7
#define HUG_FALLOFF 32.0
#define TOP_PER_RISE 12.0
#define ABOVE_TOP_FALLOFF 6.0
#define SWIRL_RADIUS 8.0
#define SWIRL_ABOVE 4.0
#define SWIRL_BELOW 1.0
#define SWIRL_PERIOD 6.0
#define TENDRIL_SHARP 18.0
#define TENDRIL_DENSITY 2.0
//far tail steps and the mean wisp density they stand in for
#define TAIL_STEPS 8
#define TAIL_WISP 0.7
#define SKY_DIST 10000.0
#define MAX_SWIRL 8
#define MAX_SHUN 4
#define SHUN_INNER 2.0
#define SHUN_HEIGHT 2.0
//map to far ground handover blocks
#define EDGE_FADE 12.0
#define FAR_SPAN 1024.0

uniform sampler2D DepthSampler;

//bound to the MistVolumes units
uniform sampler2D OpenSkySampler;
uniform sampler2D RegionalSampler;
uniform sampler3D OpennessSampler;
uniform sampler3D LightSampler;
uniform sampler3D NoiseSampler;
uniform sampler2D FarSampler;

uniform mat4 InvViewProj;
//bobbed eye, camera relative
uniform vec3 Eye;
uniform vec3 CamWorld;
uniform vec2 FullSize;
uniform float Scale;

uniform vec2 SkyOrigin;
//regional ground y under camera
uniform float FogStart;
uniform float FogEnd;
uniform vec2 FarOrigin;
uniform vec3 OpenOrigin;
uniform vec3 LightOrigin;
//slot of each origin, volumes wrap
uniform vec3 OpenRing;
uniform vec3 LightRing;

uniform float Time;
uniform float Sigma;
uniform float SkyEnd;
uniform float MaxEnd;
uniform float Steps;
uniform float Rise;
uniform float Amount;
uniform float GroundFade;
uniform float Tin;
uniform float Bright;
uniform float Frame;
//render distance in blocks
uniform float TailEnd;

//xyz camera relative feet, w burn seconds
uniform vec4 Swirl[MAX_SWIRL];
uniform int SwirlCount;
//spiked feet, w radius
uniform vec4 Shun[MAX_SHUN];
uniform int ShunCount;

in vec2 texCoord;

layout(location = 0) out vec4 fragColor;
//opacity weighted mist distance
layout(location = 1) out float mistDist;

float distSum = 0.0;
float distWeight = 0.0;

vec3 unproject(mat4 inv, vec2 uv, float depth) {
    vec4 p = inv * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    return p.xyz / p.w;
}

//same texel the composite reads
ivec2 depthTexel(ivec2 low) {
    ivec2 full = low * int(Scale) + int(Scale) / 2;
    return clamp(full, ivec2(0), ivec2(FullSize) - 1);
}

float noise(vec3 q) {
    vec3 i = floor(q);
    vec3 f = fract(q);
    f = f * f * (3.0 - 2.0 * f);
    return texture(NoiseSampler, (i + f + 0.5) / 64.0).r;
}

//nearest column, first y seeing sky
float skyHeight(vec3 p) {
    ivec2 c = ivec2(floor(p.xz - SkyOrigin));
    return texelFetch(OpenSkySampler, clamp(c, ivec2(0), ivec2(127)), 0).r;
}

float regionalGround(vec3 p) {
    return texture(RegionalSampler, (p.xz - SkyOrigin) / 128.0).r;
}

//r ground, g regional ground, b loaded share
vec3 farGround(vec3 p) {
    vec2 uv = (p.xz - FarOrigin) / FAR_SPAN;
    if (any(lessThan(uv, vec2(0.0))) || any(greaterThan(uv, vec2(1.0)))) {
        return vec3(0.0);
    }
    return texture(FarSampler, uv).rgb;
}

//1 inside the map, 0 past it
float mapWeight(vec3 p) {
    vec2 c = p.xz - SkyOrigin;
    float edge = min(min(c.x, c.y), min(128.0 - c.x, 128.0 - c.y));
    return clamp(edge / EDGE_FADE, 0.0, 1.0);
}

//half a slot in, no wrap blend
float ringSample(sampler3D tex, vec3 local, vec3 size, vec3 ring) {
    return texture(tex, (clamp(local, vec3(0.5), size - 0.5) + ring) / size).r;
}

//open sky test outside the box
float openness(vec3 p, float wy, float sky) {
    vec3 size = vec3(96.0, 64.0, 96.0);
    vec3 local = p - OpenOrigin;
    if (all(greaterThanEqual(local, vec3(0.0))) && all(lessThanEqual(local, size))) {
        return ringSample(OpennessSampler, local, size, OpenRing);
    }
    return wy >= sky ? 1.0 : 0.0;
}

//normalised r8 is level / 15
float blockLight(vec3 p) {
    vec3 size = vec3(64.0, 32.0, 64.0);
    vec3 local = p - LightOrigin;
    if (all(greaterThanEqual(local, vec3(0.0))) && all(lessThanEqual(local, size))) {
        return ringSample(LightSampler, local, size, LightRing);
    }
    return 0.0;
}

//wisps, returns density and ridge
float wisps(vec3 s, vec3 q, out float ten) {
    //slow current curls the ribbons
    vec3 c0 = vec3(s.x * 0.05 + Time * 0.04, s.y * 0.1, s.z * 0.05 - Time * 0.03);
    float n1 = noise(c0);
    float n2 = noise(c0 + vec3(13.7, 5.1, 9.3));
    q.x += (n1 - 0.5) * 18.0;
    q.z += (n2 - 0.5) * 18.0;
    q.y += (n1 - n2) * 3.0 + 0.8 * sin(s.x * 0.25 + Time * 0.6);
    q *= vec3(0.09, 0.22, 0.09);
    float fn = 0.7 * noise(q) + 0.3 * noise(q * 2.1 + vec3(3.3, 1.7, 5.9));
    //noise ridges as sheets and tendrils
    float rid = 1.0 - abs(2.0 * fn - 1.0);
    float r2 = rid * rid;
    ten = r2 * r2 * rid;
    return 0.08 + 3.6 * ten;
}

vec3 swirled(vec3 s, vec3 drift, vec2 axis, float t, float k) {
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

//three thin strands winding in and climbing
float swirlTendrils(vec2 d, float dy, float age, vec3 s) {
    float r = length(d);
    float ph = 3.0 * atan(d.y, d.x) + 1.4 * r - 0.5 * dy - 2.4 * age;
    float strand = pow(0.5 + 0.5 * cos(ph), TENDRIL_SHARP);
    //broken into wisps
    float br = noise(vec3(s.x * 0.35, s.y * 0.5 - age * 0.8, s.z * 0.35));
    return strand * smoothstep(0.35, 0.65, br);
}

vec4 march(vec3 dir, float tEnd, vec2 pixel) {
    //per frame blue noise jitter
    vec2 jp = pixel + 5.588238 * Frame;
    float j = fract(52.9829189 * fract(0.06711056 * jp.x + 0.00583715 * jp.y));
    vec3 drift = vec3(0.7, 0.05, 0.3) * Time;

    float T = 1.0;
    vec3 acc = vec3(0.0);
    int n = int(Steps);
    for (int i = 0; i < n; i++) {
        float u0 = float(i) / Steps;
        float u1 = float(i + 1) / Steps;
        float uc = (float(i) + j) / Steps;
        float t = tEnd * pow(uc, STEP_POWER);
        float dt = tEnd * (pow(u1, STEP_POWER) - pow(u0, STEP_POWER));
        vec3 p = Eye + dir * t;
        vec3 s = CamWorld + p;
        float mw = mapWeight(p);
        vec3 far = farGround(p);
        float sky = mw > 0.0 ? mix(far.r, skyHeight(p), mw) : far.r;

        float oo = openness(p, s.y, sky) * mix(smoothstep(0.3, 1.0, far.b), 1.0, mw);
        if (oo <= 0.002) {
            continue;
        }
        //ground hug, stops above regional top
        float hf = exp(-max(s.y - sky, 0.0) / HUG_FALLOFF);
        float ground = mw > 0.0 ? mix(far.g, regionalGround(p), mw) : far.g;
        float top = ground + TOP_PER_RISE * Rise;
        if (s.y > top) {
            hf *= exp(-(s.y - top) / ABOVE_TOP_FALLOFF);
        }
        //mist shies from spikes
        for (int e = 0; e < ShunCount; e++) {
            vec3 d = p - Shun[e].xyz;
            d.y -= clamp(d.y, 0.0, SHUN_HEIGHT);
            oo *= smoothstep(SHUN_INNER, Shun[e].w, length(d));
        }
        //skip noise above the mist
        if (oo * hf < 0.0005) {
            continue;
        }

        //allomancer swirl column
        float boost = 1.0;
        float k = 0.0;
        float age = 0.0;
        vec2 axis = vec2(0.0);
        float tend = 0.0;
        float armK = 0.0;
        for (int e = 0; e < SwirlCount; e++) {
            vec4 sw = Swirl[e];
            vec2 d = p.xz - sw.xz;
            float da = length(d);
            float dy = p.y - sw.y;
            if (da < SWIRL_RADIUS && dy < SWIRL_ABOVE && dy > -SWIRL_BELOW) {
                k = 1.0 - da / SWIRL_RADIUS;
                age = sw.w;
                //clear of the eye at the centre
                armK = smoothstep(0.8, 2.0, da) * smoothstep(0.0, 0.25, k)
                        * (1.0 - smoothstep(SWIRL_ABOVE - 1.5, SWIRL_ABOVE, dy));
                tend = swirlTendrils(d, dy, age, s);
                axis = CamWorld.xz + sw.xz;
                break;
            }
        }

        float ten;
        float wd;
        if (k > 0.0) {
            //thins the body so strands read
            boost = mix(1.0 + 0.3 * k * k, 0.8, armK);
            //two phases half a period apart
            float ph = fract(age / SWIRL_PERIOD);
            float wa = 1.0 - abs(2.0 * ph - 1.0);
            float tenA;
            float tenB;
            float wdA = wisps(s, swirled(s, drift, axis, ph * SWIRL_PERIOD, k), tenA);
            float wdB = wisps(s, swirled(s, drift, axis, fract(ph + 0.5) * SWIRL_PERIOD, k), tenB);
            wd = mix(wdB, wdA, wa);
            ten = mix(tenB, tenA, wa);
        } else {
            wd = wisps(s, s + drift, ten);
        }

        //patchy ground layer
        float gd = 0.0;
        float gh = s.y - sky;
        if (gh < 4.0) {
            float gl = exp(-max(gh, 0.0) / 0.7);
            float pn = noise(vec3(s.x * 0.12 + Time * 0.05, 0.5, s.z * 0.12 - Time * 0.02));
            float pt = smoothstep(0.0, 1.0, (pn - 0.42) / 0.22);
            gd = 4.2 * gl * pt * (0.5 + 1.2 * ten) * GroundFade;
        }

        //tin thins the body, keeps ribbons
        float dens = (1.0 - 0.9 * Tin) * wd + 0.8 * Tin * max(wd - 1.0, 0.0);
        dens += gd * (1.0 - 0.6 * Tin);
        float body = dens * boost + TENDRIL_DENSITY * tend * armK;
        float a = 1.0 - exp(-Sigma * body * oo * hf * Amount * dt);

        vec3 col = MIST;
        if (gd > 0.0) {
            float lift = 0.32 * min(gd / (wd + gd), 1.0);
            col += vec3(lift, lift, 1.1 * lift);
        }
        //strands catch a little more light
        col += vec3(0.07) * tend * armK;
        col *= Bright;
        //power 10 matches the preview falloff
        float bl = blockLight(p);
        col += WARM * (0.75 * pow(bl, 10.0));

        acc += T * a * col;
        distSum += T * a * t;
        distWeight += T * a;
        T *= 1.0 - a;
        if (T < 0.01) {
            break;
        }
    }
    return vec4(acc, T);
}

//noise free mist from the far map, past the detailed march
vec4 tail(vec3 dir, float t0, float t1, vec4 near) {
    float T = near.a;
    vec3 acc = near.rgb;
    if (t1 <= t0 || T < 0.01) {
        return near;
    }
    vec3 col = MIST * Bright;
    float body = (1.0 - 0.9 * Tin) * TAIL_WISP;
    for (int i = 0; i < TAIL_STEPS; i++) {
        float u0 = float(i) / float(TAIL_STEPS);
        float u1 = float(i + 1) / float(TAIL_STEPS);
        float ta = mix(t0, t1, u0 * u0);
        float tb = mix(t0, t1, u1 * u1);
        float t = 0.5 * (ta + tb);
        vec3 p = Eye + dir * t;
        vec3 s = CamWorld + p;
        vec3 far = farGround(p);
        //fades out over unloaded land
        float oo = clamp(s.y - far.r + 1.0, 0.0, 1.0) * smoothstep(0.3, 1.0, far.b);
        float hf = exp(-max(s.y - far.r, 0.0) / HUG_FALLOFF);
        float top = far.g + TOP_PER_RISE * Rise;
        if (s.y > top) {
            hf *= exp(-(s.y - top) / ABOVE_TOP_FALLOFF);
        }
        //fades out with the terrain fog
        float fog = 1.0 - smoothstep(FogStart, FogEnd, t);
        float a = (1.0 - exp(-Sigma * body * oo * hf * Amount * (tb - ta))) * fog;
        acc += T * a * col;
        distSum += T * a * t;
        distWeight += T * a;
        T *= 1.0 - a;
    }
    return vec4(acc, T);
}

void main() {
    ivec2 low = ivec2(gl_FragCoord.xy);
    ivec2 ft = depthTexel(low);
    vec2 uv = (vec2(ft) + 0.5) / FullSize;
    float depth = texelFetch(DepthSampler, ft, 0).r;
    bool sky = depth >= 1.0;

    vec3 far = unproject(InvViewProj, uv, 1.0);
    vec3 dir = normalize(far - Eye);
    vec3 p = sky ? dir * SKY_DIST : unproject(InvViewProj, uv, depth) - Eye;
    float dist = sky ? SKY_DIST : length(p);
    float tEnd = sky ? SkyEnd : min(dist, MaxEnd);

    vec4 cur = march(dir, tEnd, vec2(low));
    float t1 = sky ? TailEnd : min(dist, TailEnd);
    fragColor = tail(dir, tEnd, t1, cur);
    mistDist = distWeight > 1e-4 ? distSum / distWeight : 0.0;
}

