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
 * The render types of the Sight glint: the sparkles, see {@link SightSparkleRenderer}, and the ore highlight, see
 * {@link SightOreRenderer}. Both are drawn through the cover on purpose, so their pipelines do not test or write depth.
 */
public final class SightRenderTypes {

    /**
     * The vertex shader is the generic ribbon one of the workplace: it passes the position, the uv and the colour through.
     */
    private static final Identifier VERTEX_SHADER = PrincipiaMagica.loc("core/workplace_ribbon");
    private static final Identifier FRAGMENT_SHADER = PrincipiaMagica.loc("core/sight_sparkle");

    /**
     * The two sparkle sprites, see textures/particle. They are bound as plain textures, so they do not need the particle atlas or a particle type.
     */
    public static final Identifier SPARKLE_TEXTURE_0 = PrincipiaMagica.loc("textures/particle/sight_sparkle_0.png");
    public static final Identifier SPARKLE_TEXTURE_1 = PrincipiaMagica.loc("textures/particle/sight_sparkle_1.png");

    /**
     * Textured camera-facing sparkles. Additive, with no depth test and no depth write, so the sparkles show through the cover.
     */
    public static final RenderPipeline SPARKLE_PIPELINE = RenderPipeline.builder()
            .withLocation(PrincipiaMagica.loc("pipeline/sight_sparkle"))
            .withVertexShader(VERTEX_SHADER)
            .withFragmentShader(FRAGMENT_SHADER)
            .withSampler("Sampler0")
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER)
            .withUniform("Fog", UniformType.UNIFORM_BUFFER)
            .withUniform("Globals", UniformType.UNIFORM_BUFFER)
            .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS)
            .withColorTargetState(new ColorTargetState(BlendFunction.ADDITIVE))
            .withCull(false)
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
            .build();

    public static final RenderType SPARKLE_0 = createTextured("principiamagica_sight_sparkle_0", SPARKLE_PIPELINE, SPARKLE_TEXTURE_0);
    public static final RenderType SPARKLE_1 = createTextured("principiamagica_sight_sparkle_1", SPARKLE_PIPELINE, SPARKLE_TEXTURE_1);

    /**
     * The ore sense highlight, see {@link SightOreRenderer}: plain coloured boxes, translucent and with no depth test or write,
     * so the sensed ores shine through the cover.
     */
    public static final RenderPipeline ORE_PIPELINE = RenderPipeline.builder()
            .withLocation(PrincipiaMagica.loc("pipeline/sight_ore_highlight"))
            .withVertexShader("core/position_color")
            .withFragmentShader("core/position_color")
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER)
            .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withCull(false)
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
            .build();

    public static final RenderType ORE_HIGHLIGHT = RenderType.create("principiamagica_sight_ore_highlight",
            RenderSetup.builder(ORE_PIPELINE)
                    .bufferSize(RenderType.TRANSIENT_BUFFER_SIZE)
                    .createRenderSetup());

    private SightRenderTypes() {
    }

    public static void onRegisterRenderPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(SPARKLE_PIPELINE);
        event.registerPipeline(ORE_PIPELINE);
    }

    private static RenderType createTextured(String name, RenderPipeline pipeline, Identifier texture) {
        RenderSetup setup = RenderSetup.builder(pipeline)
                .withTexture("Sampler0", texture)
                .bufferSize(RenderType.TRANSIENT_BUFFER_SIZE)
                .createRenderSetup();
        return RenderType.create(name, setup);
    }
}
