// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight.client;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;

/**
 * The render type of the Sight glint frame. The frame is drawn through the cover on purpose, so its pipeline does not test or write depth.
 */
public final class SightRenderTypes {

    /**
     * The vertex shader is the generic ribbon one of the workplace: it passes the position, the uv and the colour through.
     */
    private static final Identifier VERTEX_SHADER = PrincipiaMagica.loc("core/workplace_ribbon");
    private static final Identifier FRAGMENT_SHADER = PrincipiaMagica.loc("core/sight_frame");

    /**
     * Glowing camera-facing ribbons of the frame. Additive, with no depth test and no depth write, so the frame shows through the cover.
     */
    public static final RenderPipeline FRAME_PIPELINE = RenderPipeline.builder()
            .withLocation(PrincipiaMagica.loc("pipeline/sight_frame"))
            .withVertexShader(VERTEX_SHADER)
            .withFragmentShader(FRAGMENT_SHADER)
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER)
            .withUniform("Fog", UniformType.UNIFORM_BUFFER)
            .withUniform("Globals", UniformType.UNIFORM_BUFFER)
            .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS)
            .withColorTargetState(new ColorTargetState(BlendFunction.ADDITIVE))
            .withCull(false)
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
            .build();

    public static final RenderType FRAME = create("principiamagica_sight_frame", FRAME_PIPELINE);

    private SightRenderTypes() {
    }

    public static void onRegisterRenderPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(FRAME_PIPELINE);
    }

    private static RenderType create(String name, RenderPipeline pipeline) {
        RenderSetup setup = RenderSetup.builder(pipeline)
                .bufferSize(RenderType.TRANSIENT_BUFFER_SIZE)
                .createRenderSetup();
        return RenderType.create(name, setup);
    }
}
