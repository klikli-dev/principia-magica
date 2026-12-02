// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.content.libation.LiquidArea;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Renders the liquid of a libation channel: the surface of its core, and of the arm of each connected side. The model is in block space,
 * so no transform is needed.
 */
public class ChannelRenderer implements BlockEntityRenderer<ChannelBlockEntity, ChannelRenderState> {

    private final SpriteGetter sprites;

    public ChannelRenderer(BlockEntityRendererProvider.Context context) {
        this.sprites = context.sprites();
    }

    @Override
    public ChannelRenderState createRenderState() {
        return new ChannelRenderState();
    }

    @Override
    public void extractRenderState(ChannelBlockEntity blockEntity, ChannelRenderState state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        long gameTime = blockEntity.getLevel() == null ? 0L : blockEntity.getLevel().getGameTime();
        LiquidRenderer.extract(state, ChannelBlockEntity.LIQUID_CORE, blockEntity.getDisplayedVolume(gameTime, partialTicks), blockEntity.getLibation().chain().color());
        state.sections = ChannelBlockEntity.liquidSections(blockEntity.getBlockState());
    }

    @Override
    public void submit(ChannelRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        for (LiquidArea section : state.sections) {
            state.liquid = section;
            LiquidRenderer.submit(state, poseStack, submitNodeCollector, this.sprites);
        }
    }
}
