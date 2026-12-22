#version 150

const vec3 BASE_COLOR = vec3(0.0, 0.0, 1.0);          // #0000ff
const vec3 HIGHLIGHT_COLOR = vec3(0.4, 0.698039, 1.0); // #66b2ff

uniform sampler2D Sampler0;

in vec2 texCoord;
in vec3 entityMeta; // x = highlighted, y = distRatio, z = baseAlpha

out vec4 fragColor;

void main()
{
    if (texture(Sampler0, texCoord).a < 0.1)
    {
        discard;
    }

    float alpha = entityMeta.z * clamp(1.0 - entityMeta.y, 0.0, 1.0);
    if (alpha <= 0.001)
    {
        discard;
    }

    vec3 color = mix(BASE_COLOR, HIGHLIGHT_COLOR, entityMeta.x);
    fragColor = vec4(color, alpha);
}
