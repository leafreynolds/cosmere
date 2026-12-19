#version 150

uniform sampler2D Sampler0;

in vec2 texCoord;
in vec2 entityMeta;

out vec4 fragColor;

void main()
{
    if (texture(Sampler0, texCoord).a < 0.1)
    {
        discard;
    }

    // R = coverage, G = highlighted, B = distRatio, A = mask valid
    fragColor = vec4(1.0, entityMeta.x, entityMeta.y, 1.0);
}
