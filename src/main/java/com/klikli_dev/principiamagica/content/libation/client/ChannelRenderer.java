// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.content.libation.channel.ChannelBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Renders the liquid of a libation channel in its trough, turned to the facing the channel flows to.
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
        state.facing = blockEntity.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        LiquidRenderer.extract(state, ChannelBlockEntity.LIQUID, blockEntity.getLibation().volume(), blockEntity.getLibation().chain().color());
    }

    @Override
    public void submit(ChannelRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        poseStack.pushPose();
        LibationGeometry.applyFacing(poseStack, state.facing);
        LiquidRenderer.submit(state, poseStack, submitNodeCollector, this.sprites);
        poseStack.popPose();
    }
}
