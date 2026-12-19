#version 150

const vec3 BASE_COLOR = vec3(0.0, 0.0, 1.0);          // #0000ff
const vec3 HIGHLIGHT_COLOR = vec3(0.4, 0.698039, 1.0); // #66b2ff

smooth in float lineAlong;
noperspective in float lineAcross;
flat in float distRatio;
flat in float highlighted;
flat in float weight;             // block cluster size (1.0 for entities)
flat in float halfWidthPx;

out vec4 fragColor;

void main()
{
    float distFade = clamp(1.0 - distRatio, 0.0, 1.0);

    float edgeDistPx = abs(lineAcross) * halfWidthPx;
    float edgeAlpha = smoothstep(halfWidthPx, max(halfWidthPx - 1.0, 0.0), edgeDistPx);

    float alpha = distFade * edgeAlpha;
    if (alpha <= 0.001)
    {
        discard;
    }

    vec3 color = mix(BASE_COLOR, HIGHLIGHT_COLOR, highlighted);
    fragColor = vec4(color, alpha);
}
