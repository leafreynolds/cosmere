#version 150

#moj_import <fog.glsl>

uniform sampler2D Sampler0;

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform float GameTime;

in float vertexDistance;
in vec4 vertexColor;
in vec4 lightColor;
in vec2 texCoord0;
in vec3 viewNormal;
in vec3 viewPos;

out vec4 fragColor;

// mother-of-pearl sheen laid over the block: a pale base whose pink, green and blue tints
// shift with the angle it is seen at, broken up by the sand's own grain like nacre
void main() {
    vec4 base = texture(Sampler0, texCoord0);
    if (base.a < 0.1) {
        discard;
    }

    float facing = abs(dot(normalize(viewNormal), normalize(-viewPos)));
    float grain = dot(base.rgb, vec3(0.299, 0.587, 0.114));

    // thin-film colours walk with the viewing angle, the grain, and slowly over time (GameTime is 0-1 over a day)
    float phase = 6.2831853 * (facing * 1.2 + grain * 0.6 + GameTime * 200.0);
    vec3 film = 0.5 + 0.5 * cos(phase + vec3(0.0, 2.1, 4.2));
    vec3 pearl = mix(vec3(1.0), film, 0.7);

    // surfaces seen edge-on catch more of the sheen
    float sheen = mix(0.3, 0.75, pow(1.0 - facing, 2.0));

    vec4 colour = vec4(pearl * vertexColor.rgb * lightColor.rgb, sheen * vertexColor.a) * ColorModulator;
    fragColor = linear_fog(colour, vertexDistance, FogStart, FogEnd, FogColor);
}
