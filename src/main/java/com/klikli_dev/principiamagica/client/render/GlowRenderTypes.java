// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.client.render;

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
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;

/**
 * Render types for unlit block-atlas geometry such as the glow overlays of the library models and the archive inscriptions.
 * <p>
 * The normal entity pipelines apply cardinal lighting in the vertex shader even when the lightmap is full bright, which darkens
 * a north or east facing glow overlay to a dull teal by day and keeps it dim at night. These pipelines skip both the cardinal
 * lighting and the lightmap, so the texture colour is drawn exactly as authored.
 */
public final class GlowRenderTypes {

    public static final RenderPipeline UNLIT_BLOCK_PIPELINE = RenderPipeline.builder()
            .withLocation(PrincipiaMagica.loc("pipeline/unlit_block"))
            .withVertexShader("core/entity")
            .withFragmentShader("core/entity")
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER)
            .withUniform("Fog", UniformType.UNIFORM_BUFFER)
            .withUniform("Lighting", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0")
            .withVertexFormat(DefaultVertexFormat.ENTITY, VertexFormat.Mode.QUADS)
            .withShaderDefine("EMISSIVE")
            .withShaderDefine("NO_CARDINAL_LIGHTING")
            .withShaderDefine("NO_OVERLAY")
            .withShaderDefine("ALPHA_CUTOUT", 0.1F)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withCull(false)
            .withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false))
            .build();

    /**
     * Unlit, alpha-cutout, translucent geometry textured from the block atlas, such as standalone glow models.
     */
    public static final RenderType UNLIT_BLOCK = RenderType.create("principiamagica_unlit_block",
            RenderSetup.builder(UNLIT_BLOCK_PIPELINE)
                    .withTexture("Sampler0", TextureAtlas.LOCATION_BLOCKS)
                    .bufferSize(RenderType.TRANSIENT_BUFFER_SIZE)
                    .sortOnUpload()
                    .createRenderSetup());

    private GlowRenderTypes() {
    }

    public static void onRegisterRenderPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(UNLIT_BLOCK_PIPELINE);
    }
}
