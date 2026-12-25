#version 150

in vec2 Position;

void main()
{
    gl_Position = vec4(Position * 2.0 - 1.0, 0.0, 1.0);
}
