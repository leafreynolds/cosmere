#version 150

uniform vec4 Tint;

in vec2 texCoord;

out vec4 fragColor;

void main() {
    fragColor = Tint;
}
