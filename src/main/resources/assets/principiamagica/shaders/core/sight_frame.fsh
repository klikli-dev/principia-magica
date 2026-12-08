#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:globals.glsl>
#moj_import <minecraft:dynamictransforms.glsl>

in float sphericalVertexDistance;
in float cylindricalVertexDistance;
in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

// texCoord0.x: the edge phase of the vertex, see SightGlintFrame.edgePhase in the common code. One whole unit of phase is one loop around the
// frame, and the pulse is a band of phase that moves round it once every LOOP_TICKS.
// texCoord0.y: 0..1 across the ribbon.
// GameTime wraps every 24000 ticks, and both periods divide 24000, so the wrap is seamless.
const float LOOP_TICKS = 60.0;
const float BREATH_TICKS = 80.0;
const float PULSE_HALF_WIDTH = 0.07;

void main() {
    float ticks = GameTime * 24000.0;

    float edge = 1.0 - abs(texCoord0.y * 2.0 - 1.0);
    float core = edge * edge * edge;
    float halo = edge * edge * 0.35;

    // Distance from the vertex to the head of the pulse, measured around the loop, so it wraps from the last edge to the first.
    float head = ticks / LOOP_TICKS;
    float distance = abs(fract(texCoord0.x - head + 0.5) - 0.5);
    float pulse = 1.0 - smoothstep(0.0, PULSE_HALF_WIDTH, distance);

    // The base frame breathes gently, and it is faint, so the frame reads through the cover without shouting.
    float breath = 0.8 + 0.2 * sin(6.2831853 * ticks / BREATH_TICKS);

    vec3 rgb = mix(vertexColor.rgb, vec3(1.0), core * 0.35 + pulse * 0.6);
    float alpha = ((core * 0.35 + halo * 0.5) * breath + pulse * edge * 0.9) * vertexColor.a;

    vec4 color = vec4(rgb, alpha) * ColorModulator;
    fragColor = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
