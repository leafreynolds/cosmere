#version 150

in vec3 CornerPos;
in vec3 FaceNormal;
in vec2 FaceUv;

in vec3 BoxPos;
in float Highlighted; // 1.0 when targeted, 0.0 otherwise

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform float Range;

// I don't know why this is needed but the clanker said it is and it doesn't work without, so
const vec3 BOX_MIN_OFFSET = vec3(-0.001);
const vec3 BOX_SIZE = vec3(1.0025);

out vec3 faceNormal;
out vec2 faceUv;
flat out float distRatio;
flat out float highlighted;

void main()
{
    vec3 center = BoxPos + vec3(0.5);
    float ratio = length(center) / max(Range, 0.001);
    if (ratio >= 1.0)
    {
        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
        return;
    }

    vec3 worldRel = BoxPos + BOX_MIN_OFFSET + CornerPos * BOX_SIZE;
    gl_Position = ProjMat * ModelViewMat * vec4(worldRel, 1.0);

    faceNormal = FaceNormal;
    faceUv = FaceUv;
    distRatio = ratio;
    highlighted = Highlighted;
}
