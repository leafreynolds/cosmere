#version 150

#define SKY_DIST 10000.0

uniform sampler2D MistSampler;
uniform sampler2D DepthSampler;

uniform mat4 InvViewProj;
uniform vec2 FullSize;
uniform vec2 LowSize;
uniform float Scale;

in vec2 texCoord;

//rgb mist light, a transmittance
out vec4 fragColor;

float distanceAt(ivec2 texel) {
    float depth = texelFetch(DepthSampler, texel, 0).r;
    if (depth >= 1.0) {
        return SKY_DIST;
    }
    vec2 uv = (vec2(texel) + 0.5) / FullSize;
    vec4 p = InvViewProj * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    return length(p.xyz / p.w);
}

//full res texel the march read
ivec2 depthTexel(ivec2 low) {
    ivec2 full = low * int(Scale) + int(Scale) / 2;
    return clamp(full, ivec2(0), ivec2(FullSize) - 1);
}

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    float here = distanceAt(pixel);

    vec2 lp = (vec2(pixel) + 0.5) / Scale - 0.5;
    ivec2 base = ivec2(floor(lp));
    vec2 f = lp - vec2(base);
    ivec2 maxLow = ivec2(LowSize) - 1;

    vec4 sum = vec4(0.0);
    float weight = 0.0;
    vec4 nearest = vec4(0.0, 0.0, 0.0, 1.0);
    float nearestDiff = 1e9;
    for (int i = 0; i < 4; i++) {
        ivec2 o = ivec2(i & 1, i >> 1);
        ivec2 tap = clamp(base + o, ivec2(0), maxLow);
        vec4 mist = texelFetch(MistSampler, tap, 0);
        float d = distanceAt(depthTexel(tap));
        float diff = abs(d - here);
        //depth edge taps barely count
        float wb = (o.x == 1 ? f.x : 1.0 - f.x) * (o.y == 1 ? f.y : 1.0 - f.y);
        float wd = 1.0 / (1.0 + diff / (0.02 * here + 0.1));
        float w = wb * wd * wd;
        sum += mist * w;
        weight += w;
        if (diff < nearestDiff) {
            nearestDiff = diff;
            nearest = mist;
        }
    }
    fragColor = weight > 1e-4 ? sum / weight : nearest;
}
