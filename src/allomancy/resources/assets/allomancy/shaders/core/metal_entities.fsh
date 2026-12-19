#version 150

const vec3 BASE_COLOR = vec3(0.0, 0.0, 1.0);          // #0000ff
const vec3 HIGHLIGHT_COLOR = vec3(0.4, 0.698039, 1.0); // #66b2ff
const float BASE_ALPHA = 0.35;

uniform sampler2D MaskSampler;

out vec4 fragColor;

void main()
{
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    vec4 mask = texelFetch(MaskSampler, pixel, 0);
    if (mask.a < 0.5)
    {
        discard;
    }

    float highlighted = mask.g;
    float distRatio = mask.b;
    float alpha = BASE_ALPHA * clamp(1.0 - distRatio, 0.0, 1.0);
    if (alpha <= 0.001)
    {
        discard;
    }

    vec3 color = mix(BASE_COLOR, HIGHLIGHT_COLOR, highlighted);
    fragColor = vec4(color, alpha);
}
