#version 150

uniform sampler2D DepthSampler;
uniform sampler2D HeightSampler;
uniform mat4 InvViewProj;
uniform vec3 CameraPos;
uniform vec3 HazeColor;
//horizon colour distant storm melts into
uniform vec3 FogColor;
uniform float Density;
uniform float Flash;
uniform float Time;
uniform vec2 MapOrigin;
uniform float MapSize;
uniform float FrontX;
uniform float TailX;
uniform float Detail;
uniform float TopY;
uniform float SkyDist;
uniform float FogStart;
uniform float FogEnd;

in vec2 texCoord;

out vec4 fragColor;

const int STEPS = 14;

float hash(vec3 p) {
    p = fract(p * 0.3183099 + 0.1);
    p *= 17.0;
    return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
}

float noise(vec3 x) {
    vec3 i = floor(x);
    vec3 f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(mix(hash(i), hash(i + vec3(1, 0, 0)), f.x),
            mix(hash(i + vec3(0, 1, 0)), hash(i + vec3(1, 1, 0)), f.x), f.y),
        mix(mix(hash(i + vec3(0, 0, 1)), hash(i + vec3(1, 0, 1)), f.x),
            mix(hash(i + vec3(0, 1, 1)), hash(i + vec3(1, 1, 1)), f.x), f.y),
        f.z);
}

//1 under open sky, 0 beneath cover
float open(vec3 p) {
    //past the map counts as open, long rays are outdoors
    vec2 uv = (p.xz - MapOrigin) / MapSize;
    if (uv.x < 0.0 || uv.y < 0.0 || uv.x > 1.0 || uv.y > 1.0) {
        return 1.0;
    }
    float ground = texture(HeightSampler, uv).r;
    return clamp(p.y - ground + 1.0, 0.0, 1.0);
}

//hardest at the wall, easing off through the riddens
float profile(float x) {
    float front = smoothstep(FrontX - 24.0, FrontX + 8.0, x);
    float p = (x - FrontX) / max(TailX - FrontX, 1.0);
    if (p > 1.0) {
        return 0.0;
    }
    float body = p < 0.03 ? 1.0
               : p < 0.6667 ? 1.0 - 0.35 * (p - 0.03) / 0.6367
               : 0.65 * (1.0 - (p - 0.6667) * 3.0);
    return front * body;
}

//heaped billows on broad swells, churning as the storm runs west
float top(vec3 p) {
    if (Detail < 0.5) {
        return TopY;
    }
    vec3 q = vec3(p.x / 140.0 + Time * 0.002, Time * 0.001, p.z / 140.0);
    float swell = noise(q);
    //rounded heads, sharp creases between them
    vec3 b = vec3((p.x + Time * 0.35) / 34.0, Time * 0.004, p.z / 34.0);
    float billow = 1.0 - abs(noise(b) * 2.0 - 1.0);
    return TopY - 70.0 * swell - 22.0 * (1.0 - billow);
}

//0 in the deepest troughs, 1 on the highest heads
float crest(float t) {
    return clamp((t - (TopY - 92.0)) / 92.0, 0.0, 1.0);
}

//soft round lumps in the body, tall stretched noise reads as stripes side on
float body(vec3 p) {
    if (Detail < 0.5) {
        return 1.0;
    }
    vec3 q = vec3((p.x + Time * 0.6) / 70.0, p.y / 70.0, p.z / 70.0);
    return 0.75 + 0.5 * noise(q);
}

//nearly blind just behind the wall, easing to the body
const float WALL_BOOST = 3.5;
const float WALL_SHARE = 0.05;

float density(vec3 p, float t) {
    //thins out with the wall over the last stretch, no hard edge
    float reach = 1.0 - smoothstep(SkyDist * 0.7, SkyDist, length(p.xz - CameraPos.xz));
    if (reach <= 0.0) {
        return 0.0;
    }
    float into = (p.x - FrontX) / max(TailX - FrontX, 1.0);
    float wall = 1.0 + WALL_BOOST * (1.0 - smoothstep(0.0, WALL_SHARE, into));
    //a firm cloud skin on fancy, soft haze on fast
    float skin = Detail > 0.5 ? 10.0 : 40.0;
    float shape = clamp((t - p.y) / skin, 0.0, 1.0) * open(p) * reach * body(p);
    float pr = profile(p.x);
    //the top is a thick deck, solid from above until the very end of the riddens
    float deck = 6.0 * (1.0 - smoothstep(0.0, 30.0, t - p.y)) * smoothstep(0.0, 0.15, pr);
    return shape * (pr * wall + deck);
}

//where the ray first met cloud, and how high that surface stood
vec3 entry;
float entryCrest;

//per pixel step offset, hides the step bands on long rays
float jitter;
//near gusts thicken the haze
float gust;

//haze along the ray front to back, x opacity, y light already weighted by opacity
vec2 march(vec3 dir, float dist) {
    entry = CameraPos;
    entryCrest = -1.0;
    //only march the stretch inside the storm, edges stay put as we move
    float near = 0.0;
    float far = dist;
    float lo = FrontX - 24.0;
    if (abs(dir.x) < 0.00001) {
        if (CameraPos.x < lo || CameraPos.x > TailX) {
            return vec2(0.0);
        }
    } else {
        float a = (lo - CameraPos.x) / dir.x;
        float b = (TailX - CameraPos.x) / dir.x;
        near = max(near, min(a, b));
        far = min(far, max(a, b));
    }
    //below the storm top
    if (abs(dir.y) < 0.00001) {
        if (CameraPos.y > TopY) {
            return vec2(0.0);
        }
    } else {
        float c = (TopY - CameraPos.y) / dir.y;
        if (dir.y > 0.0) {
            far = min(far, c);
        } else {
            near = max(near, c);
        }
    }
    if (far <= near) {
        return vec2(0.0);
    }

    //from among the tops, start at the cloud surface itself, fixed fractions of a moving ray ripple the deck
    //slices at fixed heights through the tops, so the test points glide with the camera instead of jumping
    if (Detail > 0.5 && CameraPos.y > TopY - 92.0 && dir.y < -0.00001) {
        float before = near;
        float after = -1.0;
        vec3 start = CameraPos + dir * near;
        if (start.y < top(start)) {
            after = near;
        }
        for (int i = 1; i <= 16 && after < 0.0; i++) {
            float sliceY = TopY - 92.0 * float(i) / 16.0;
            if (sliceY >= start.y) {
                continue;
            }
            float at = (sliceY - CameraPos.y) / dir.y;
            if (at > far) {
                break;
            }
            vec3 q = CameraPos + dir * at;
            if (q.y < top(q)) {
                after = at;
            } else {
                before = at;
            }
        }
        if (after < 0.0) {
            return vec2(0.0);
        }
        for (int i = 0; i < 5; i++) {
            float mid = (before + after) * 0.5;
            vec3 q = CameraPos + dir * mid;
            if (q.y < top(q)) {
                after = mid;
            } else {
                before = mid;
            }
        }
        near = before;
    }

    //steps bunch up near the start
    float span = far - near;
    //bands only show on long rays seen from well under the tops, anywhere else the offset is just grain
    float under = smoothstep(TopY - 60.0, TopY - 140.0, CameraPos.y);
    float offset = mix(0.5, jitter, under * smoothstep(600.0, 2500.0, span));
    //light from the nearest cloud, what lies behind it is hidden
    float clear = 1.0;
    float lit = 0.0;
    float prev = 0.0;
    for (int i = 1; i <= STEPS; i++) {
        float at = span * pow(float(i) / float(STEPS), 1.7);
        vec3 p = CameraPos + dir * (near + mix(prev, at, offset));
        float t = top(p);
        float d = density(p, t) * (at - prev);
        if (d > 0.0 && entryCrest < 0.0) {
            entry = p;
            entryCrest = crest(t);
        }
        //heads catch the sun, creases and depths stay dark
        float depthLight = smoothstep(t - 160.0, t, p.y);
        float shade = Detail < 0.5
                      ? mix(0.7, 1.6, depthLight)
                      : mix(0.6, 1.0, depthLight) * mix(0.7, 1.35, crest(t));
        float absorb = 1.0 - exp(-Density * d * gust);
        lit += clear * absorb * shade;
        clear *= 1.0 - absorb;
        prev = at;
        if (clear < 0.01) {
            break;
        }
    }
    return vec2(1.0 - clear, lit);
}

void main() {
    float depth = texture(DepthSampler, texCoord).r;
    vec4 world = InvViewProj * vec4(texCoord * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    vec3 rel = world.xyz / world.w;
    float dist = length(rel);
    vec3 dir = rel / max(dist, 0.0001);
    jitter = Detail > 0.5 ? hash(vec3(gl_FragCoord.xy, 3.7)) : 0.5;

    //gusts blowing west
    gust = 1.0;
    if (Detail > 0.5) {
        vec3 g = CameraPos + dir * min(dist, 28.0) * 0.6;
        vec3 q = vec3((g.x + Time * 1.6) / 22.0, g.y / 6.0, g.z / 9.0);
        gust = 0.6 + 0.8 * (noise(q) * 0.65 + noise(q * 2.03 + 7.1) * 0.35);
    }

    vec2 haze;
    if (depth >= 1.0) {
        //sky reaches storms far off
        haze = march(dir, SkyDist);
    } else {
        //the real distance, a cap would ring the storm's edge round the camera
        haze = march(dir, dist);
        //land fading into fog shows the storm behind it
        float fade = FogEnd > FogStart ? smoothstep(FogStart, FogEnd, dist) : 0.0;
        if (fade > 0.0) {
            haze = mix(haze, march(dir, SkyDist), fade);
        }
    }
    float alpha = haze.x;
    if (alpha <= 0.0) {
        discard;
    }
    //seen from outside, lightning glows up through a few patches, not the whole storm
    float glow = 1.0;
    bool outside = CameraPos.y > TopY - 20.0 || CameraPos.x < FrontX - 24.0 || CameraPos.x > TailX;
    if (Detail > 0.5 && outside && entryCrest >= 0.0) {
        vec3 c = vec3(entry.x / 170.0, entry.z / 170.0, floor(Time / 40.0) * 7.31);
        glow = 0.12 + 2.2 * smoothstep(0.62, 0.9, noise(c));
    }
    vec3 colour = HazeColor * (haze.y / alpha) + Flash * glow * vec3(0.5, 0.55, 0.65);
    //far storm fades into the horizon before it fades out, so its camera bound ends never show
    float horizon = smoothstep(SkyDist * 0.45, SkyDist * 0.7, length(entry.xz - CameraPos.xz));
    colour = mix(colour, FogColor, horizon);
    fragColor = vec4(colour, alpha);
}
