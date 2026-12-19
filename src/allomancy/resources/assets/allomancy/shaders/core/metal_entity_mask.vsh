#version 150

in vec3 Position;
in vec2 UV0;
in vec2 EntityMeta; // x = highlighted, y = distRatio

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec2 texCoord;
out vec2 entityMeta;

void main()
{
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    texCoord = UV0;
    entityMeta = EntityMeta;
}
