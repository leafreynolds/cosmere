#version 150

uniform sampler2D DepthSampler;
uniform vec2 ScreenSize;
uniform float Near;
uniform float Far;
uniform float Time;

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

float linear(float depth) {
    float z = depth * 2.0 - 1.0;
    return 2.0 * Near * Far / (Far + Near - z * (Far - Near));
}

void main() {
    //local card position, seed carried in whole v
    float u = texCoord0.x;
    float seed = floor(texCoord0.y);
    float v = texCoord0.y - seed;

    //soft at every edge of the card
    float edge = smoothstep(0.0, 0.3, u) * smoothstep(1.0, 0.7, u)
               * smoothstep(0.0, 0.35, v) * smoothstep(1.0, 0.55, v);

    //long streaks torn sideways by the wind
    vec3 q = vec3(u * 2.5 + Time * 0.05, v * 9.0, seed * 3.7 + Time * 0.015);
    float streak = noise(q) * 0.6 + noise(q * vec3(2.0, 2.3, 1.0) + 5.1) * 0.4;
    float body = smoothstep(0.25, 0.8, streak);

    //fade where it meets the ground
    float scene = linear(texture(DepthSampler, gl_FragCoord.xy / ScreenSize).r);
    float soft = clamp((scene - linear(gl_FragCoord.z)) / 3.0, 0.0, 1.0);

    float alpha = vertexColor.a * edge * body * soft;
    if (alpha < 0.003) {
        discard;
    }
    fragColor = vec4(vertexColor.rgb * (0.85 + 0.3 * streak), alpha);
}
