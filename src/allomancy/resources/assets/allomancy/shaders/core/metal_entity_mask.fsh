#version 150

uniform sampler2D Sampler0;

in vec2 texCoord;
in vec3 entityMeta;

out vec4 fragColor;

void main()
{
    if (texture(Sampler0, texCoord).a < 0.1)
    {
        discard;
    }

    // R = baseAlpha, G = highlighted, B = distRatio, A = mask valid
    fragColor = vec4(entityMeta.z, entityMeta.x, entityMeta.y, 1.0);
}
