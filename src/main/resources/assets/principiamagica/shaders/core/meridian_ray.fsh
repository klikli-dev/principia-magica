#version 330

// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:dynamictransforms.glsl>

in float sphericalVertexDistance;
in float cylindricalVertexDistance;
in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

// Procedural Meridian light ray. texCoord0.x encodes the shape:
//   >= 7.5       ribbon, texCoord0.y goes across the ribbon from 0 to 1
//   2.5 to 5.5   star mote, centred at (texCoord0.x - 4, texCoord0.y)
//   otherwise    soft glow billboard, centred at texCoord0
// The pipeline blends translucently so a warm ray keeps its hue against a bright daytime sky instead of clipping to
// white, and fog dims the ray instead of tinting it.
void main() {
    vec4 color = vertexColor * ColorModulator;
    float profile;
    float hotCentre;
    if (texCoord0.x >= 7.5) {
        float edge = clamp(1.0 - abs(texCoord0.y * 2.0 - 1.0), 0.0, 1.0);
        if (texCoord0.x >= 9.75) {
            // core
            profile = edge * edge;
            hotCentre = edge * edge * edge * edge;
        } else if (texCoord0.x >= 9.25) {
            // halo: broader and softer so the light has a full glow around the core
            profile = sqrt(edge);
            hotCentre = 0.0;
        } else if (texCoord0.x >= 8.75) {
            // light strands
            profile = pow(edge, 1.2);
            hotCentre = edge * edge * edge * edge;
        } else {
            // travelling pulses
            profile = edge;
            hotCentre = edge * edge * edge * edge;
        }
    } else if (texCoord0.x >= 2.5) {
        vec2 p = vec2(texCoord0.x - 4.0, texCoord0.y);
        float r = length(p);
        float disc = clamp(1.0 - r, 0.0, 1.0);
        float spikeX = clamp(1.0 - abs(p.x) * 1.25, 0.0, 1.0) * clamp(1.0 - abs(p.y) * 1.6, 0.0, 1.0);
        float spikeY = clamp(1.0 - abs(p.y) * 1.25, 0.0, 1.0) * clamp(1.0 - abs(p.x) * 1.6, 0.0, 1.0);
        float star = max(disc * disc, max(spikeX, spikeY) * 1.35);
        profile = clamp(star, 0.0, 1.0);
        hotCentre = disc * disc * disc;
    } else {
        vec2 p = vec2(texCoord0.x, texCoord0.y);
        float r = length(p);
        float falloff = clamp(1.0 - r, 0.0, 1.0);
        profile = falloff * falloff * (3.0 - 2.0 * falloff);
        hotCentre = falloff * falloff * falloff;
    }

    vec3 rgb = mix(color.rgb, vec3(1.0), 0.14 * hotCentre);
    float alpha = clamp(color.a * profile, 0.0, 1.0);
    float fog = total_fog_value(sphericalVertexDistance, cylindricalVertexDistance,
            FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd);
    fragColor = vec4(rgb, alpha * (1.0 - fog));
}
