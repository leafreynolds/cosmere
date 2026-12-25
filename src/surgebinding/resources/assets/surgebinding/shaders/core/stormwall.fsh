#version 150

uniform sampler2D Sampler0;
//scene depth, so the wall can sit at its true distance past the far plane
uniform sampler2D SceneDepth;
uniform float DepthTest;
uniform vec2 ScreenSize;
uniform vec2 SceneRange;
uniform vec2 WallRange;
uniform vec2 FogRange;
uniform float Time;
uniform float Detail;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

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

float fbm(vec3 p, int octaves) {
    float sum = 0.0;
    float amp = 0.5;
    for (int i = 0; i < octaves; i++) {
        sum += amp * noise(p);
        p = p * 2.03 + vec3(1.7, 9.2, 3.1);
        amp *= 0.5;
    }
    return sum;
}

//view distance from a depth sample, x near y far
float linear(float z, vec2 range) {
    float ndc = z * 2.0 - 1.0;
    return 2.0 * range.x * range.y / (range.y + range.x - ndc * (range.y - range.x));
}

void main() {
    //clear land in front hides the wall, land already in fog lets it through
    float seen = 1.0;
    if (DepthTest > 0.5) {
        float scene = texture(SceneDepth, gl_FragCoord.xy / ScreenSize).r;
        if (scene < 1.0) {
            float land = linear(scene, SceneRange);
            if (land < linear(gl_FragCoord.z, WallRange)) {
                seen = smoothstep(FogRange.x, FogRange.y, land);
            }
        }
        if (seen <= 0.0) {
            discard;
        }
    }
    vec2 uv = texCoord0;

    //cloud rises up the face and over the lip
    vec2 p = vec2(uv.x * 5.0, uv.y * 3.5 + Time * 0.012);
    int octaves = Detail > 0.5 ? 5 : 3;
    vec3 w = vec3(p, Time * 0.004);
    vec2 q = vec2(fbm(w, 2), fbm(w + vec3(5.2, 1.3, 0.0), 2));
    vec3 s = vec3(p + 1.6 * q, Time * 0.003);
    float d = fbm(s, octaves);
    //lumps lit from above, undersides dark
    float above = fbm(s - vec3(0.0, 0.06, 0.0), octaves);
    float lit = clamp(0.85 + 3.5 * (d - above), 0.45, 1.4);

    float outline = texture(Sampler0, uv + (q - 0.5) * 0.08).a;
    float body = smoothstep(0.25, 0.7, d);
    float alpha = vertexColor.a * outline * (0.5 + 0.5 * body);
    vec3 colour = vertexColor.rgb * (0.65 + 0.6 * d) * lit;
    fragColor = vec4(colour, alpha * seen);
}
