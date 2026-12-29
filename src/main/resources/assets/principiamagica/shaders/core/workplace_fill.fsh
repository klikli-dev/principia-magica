#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:globals.glsl>
#moj_import <minecraft:dynamictransforms.glsl>

in float sphericalVertexDistance;
in float cylindricalVertexDistance;
in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

// Static, faint fill of the zone faces. The x-ray variant takes its alpha as given, so the pick-mode glow sets the alpha it wants.
void main() {
#ifdef FILL_XRAY
    vec4 color = vec4(vertexColor.rgb, vertexColor.a) * ColorModulator;
#else
    vec4 color = vec4(vertexColor.rgb, vertexColor.a * 0.6) * ColorModulator;
#endif
    fragColor = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
