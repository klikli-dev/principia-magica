// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.orrery.client;

import com.klikli_dev.principiamagica.content.golem.workshop.orrery.AstrolabeRingBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.OrreryAnimation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Draws the floating astrolabe ring: the ring turns one way, the bead the other, both bob together, and the graduation glow is drawn full bright
 * while an orrery is in range to count the ring. The static blockstate model is empty so nothing is drawn twice.
 */
public class AstrolabeRingRenderer implements BlockEntityRenderer<AstrolabeRingBlockEntity, AstrolabeRingRenderState> {

    /**
     * The bobbing ring reaches just above the block, so the render bounds add a small margin all around.
     */
    private static final double PART_MARGIN = 0.0625;

    public AstrolabeRingRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public AstrolabeRingRenderState createRenderState() {
        return new AstrolabeRingRenderState();
    }

    @Override
    public void extractRenderState(AstrolabeRingBlockEntity blockEntity, AstrolabeRingRenderState state, float partialTicks,
                                   Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        BlockState blockState = blockEntity.getBlockState();
        state.baseState = blockState;
        state.counts = blockEntity.countsForOrrery();
        state.facingDegrees = OrreryRenderHelper.facingDegrees(blockState.getValue(BlockStateProperties.HORIZONTAL_FACING));
        state.animationSeconds = OrreryAnimation.seconds(blockEntity.getLevel() == null ? 0L : blockEntity.getLevel().getGameTime(), partialTicks);
        state.phase = OrreryAnimation.phase(blockEntity.getBlockPos());
        OrreryStandaloneModels.populate(state.main, OrreryStandaloneModels.RING_MAIN);
        OrreryStandaloneModels.populate(state.bead, OrreryStandaloneModels.RING_BEAD);
    }

    @Override
    public void submit(AstrolabeRingRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        double seconds = state.animationSeconds;
        float phase = state.phase;
        float bob = OrreryAnimation.ringBob(seconds, phase);
        float ringAngle = OrreryAnimation.spinDegrees(OrreryAnimation.RING_DEGREES_PER_SECOND, seconds, phase);
        float beadAngle = OrreryAnimation.spinDegrees(OrreryAnimation.BEAD_DEGREES_PER_SECOND, seconds, phase);
        long seed = state.baseState.getSeed(state.blockPos);

        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.translate(0.0F, bob, 0.0F);

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(ringAngle));
        poseStack.mulPose(Axis.YP.rotationDegrees(state.facingDegrees));
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        OrreryRenderHelper.submit(state.main, OrreryStandaloneModels.RING_MAIN, poseStack, submitNodeCollector,
                state.lightCoords, state.baseState, seed, state.breakProgress);
        if (state.counts) {
            OrreryRenderHelper.submitGlow(OrreryStandaloneModels.RING_GLOW, poseStack, submitNodeCollector,
                    state.baseState, seed, state.breakProgress);
        }
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(beadAngle));
        poseStack.mulPose(Axis.YP.rotationDegrees(state.facingDegrees));
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        OrreryRenderHelper.submit(state.bead, OrreryStandaloneModels.RING_BEAD, poseStack, submitNodeCollector,
                state.lightCoords, state.baseState, seed, state.breakProgress);
        poseStack.popPose();

        poseStack.popPose();
    }

    /**
     * The bobbing ring reaches just past the block bounds. The render bounds cover all moving parts so culling and the debug render bounds see
     * them.
     */
    @Override
    public AABB getRenderBoundingBox(AstrolabeRingBlockEntity blockEntity) {
        BlockPos pos = blockEntity.getBlockPos();
        return new AABB(pos).inflate(PART_MARGIN);
    }
}
