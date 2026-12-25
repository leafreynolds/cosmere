#version 150

const vec3 BASE_COLOR = vec3(0.0, 0.0, 1.0);          // #0000ff
const vec3 HIGHLIGHT_COLOR = vec3(0.4, 0.698039, 1.0); // #66b2ff
const float BASE_ALPHA = 0.15;

in vec3 faceNormal;
in vec2 faceUv;
flat in float distRatio;
flat in float highlighted;

out vec4 fragColor;

void main()
{
    float alpha = BASE_ALPHA * clamp(1.0 - distRatio, 0.0, 1.0);
    if (alpha <= 0.001)
    {
        discard;
    }

    vec3 color = mix(BASE_COLOR, HIGHLIGHT_COLOR, highlighted);
    fragColor = vec4(color, alpha);
}
