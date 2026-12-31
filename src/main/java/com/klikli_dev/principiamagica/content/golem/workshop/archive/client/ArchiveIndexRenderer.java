// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.archive.client;

import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveIndexBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Draws the archive index's dial as a standalone model around the pivot at (8, 8, 8) pixels on the z axis. The dial turns slowly while the
 * index is ACTIVE and stops where it is when idle.
 */
public class ArchiveIndexRenderer implements BlockEntityRenderer<ArchiveIndexBlockEntity, ArchiveIndexRenderState> {

    public ArchiveIndexRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public ArchiveIndexRenderState createRenderState() {
        return new ArchiveIndexRenderState();
    }

    @Override
    public void extractRenderState(ArchiveIndexBlockEntity blockEntity, ArchiveIndexRenderState state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        BlockState blockState = blockEntity.getBlockState();
        state.baseState = blockState;
        state.facingDegrees = -blockState.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite().toYRot();
        state.dialAngleDegrees = blockEntity.dialAngle();
        ArchiveStandaloneModels.populate(state.dial,
                blockState.getValue(ArchiveBlock.FORMED) ? ArchiveStandaloneModels.INDEX_DIAL : ArchiveStandaloneModels.INDEX_DIAL_UNFORMED);
    }

    @Override
    public void submit(ArchiveIndexRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(state.facingDegrees));
        poseStack.mulPose(Axis.ZP.rotationDegrees(state.dialAngleDegrees));
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        long seed = state.baseState.getSeed(state.blockPos);
        state.dial.submit(poseStack, submitNodeCollector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(ArchiveIndexBlockEntity blockEntity) {
        BlockPos pos = blockEntity.getBlockPos();
        return new AABB(pos).inflate(0.125);
    }
}
