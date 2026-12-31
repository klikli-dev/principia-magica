// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.orrery.client;

import com.klikli_dev.principiamagica.content.golem.workshop.orrery.OrreryAnimation;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.ScribalOrreryBlockEntity;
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
 * Draws the floating core and the two rings of a scribal orrery from their standalone models. The static base stays in the blockstate model.
 * All parts are raised 5/16, bob together and turn around the block centre (8, 8, 8 in model pixels); they spin faster while the workshop has
 * active orders.
 */
public class ScribalOrreryRenderer implements BlockEntityRenderer<ScribalOrreryBlockEntity, ScribalOrreryRenderState> {

    private static final double MAX_PART_HEIGHT = 21.0 / 16.0;
    /**
     * The tilted outer ring has a horizontal radius of about 0.64 blocks around the block centre, so it reaches a bit past all four sides.
     */
    private static final double PART_OVERHANG = 0.25;

    public ScribalOrreryRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public ScribalOrreryRenderState createRenderState() {
        return new ScribalOrreryRenderState();
    }

    @Override
    public void extractRenderState(ScribalOrreryBlockEntity blockEntity, ScribalOrreryRenderState state, float partialTicks,
                                   Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        BlockState blockState = blockEntity.getBlockState();
        state.baseState = blockState;
        state.facingDegrees = OrreryRenderHelper.facingDegrees(blockState.getValue(BlockStateProperties.HORIZONTAL_FACING));
        state.animationSeconds = OrreryAnimation.seconds(blockEntity.getLevel() == null ? 0L : blockEntity.getLevel().getGameTime(), partialTicks);
        state.phase = OrreryAnimation.phase(blockEntity.getBlockPos());
        state.coreAngleDegrees = blockEntity.coreAngleDegrees(partialTicks);
        state.innerRingAngleDegrees = blockEntity.innerRingAngleDegrees(partialTicks);
        state.outerRingAngleDegrees = blockEntity.outerRingAngleDegrees(partialTicks);
        OrreryStandaloneModels.populate(state.core, OrreryStandaloneModels.ORRERY_CORE);
        OrreryStandaloneModels.populate(state.ringInner, OrreryStandaloneModels.ORRERY_RING_INNER);
        OrreryStandaloneModels.populate(state.ringOuter, OrreryStandaloneModels.ORRERY_RING_OUTER);
    }

    @Override
    public void submit(ScribalOrreryRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        double seconds = state.animationSeconds;
        float phase = state.phase;
        float bob = OrreryAnimation.orreryBob(seconds, phase);
        float coreAngle = state.coreAngleDegrees;
        float innerAngle = state.innerRingAngleDegrees;
        float outerAngle = state.outerRingAngleDegrees;
        long seed = state.baseState.getSeed(state.blockPos);

        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.translate(0.0F, OrreryAnimation.ORRERY_RAISE + bob, 0.0F);

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(coreAngle));
        poseStack.mulPose(Axis.YP.rotationDegrees(state.facingDegrees));
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        OrreryRenderHelper.submit(state.core, OrreryStandaloneModels.ORRERY_CORE, poseStack, submitNodeCollector,
                state.lightCoords, state.baseState, seed, state.breakProgress);
        OrreryRenderHelper.submitGlow(OrreryStandaloneModels.ORRERY_CORE_GLOW, poseStack, submitNodeCollector,
                state.baseState, seed, state.breakProgress);
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(innerAngle));
        poseStack.mulPose(Axis.XP.rotationDegrees(OrreryAnimation.INNER_TILT_DEGREES));
        poseStack.mulPose(Axis.YP.rotationDegrees(state.facingDegrees));
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        OrreryRenderHelper.submit(state.ringInner, OrreryStandaloneModels.ORRERY_RING_INNER, poseStack, submitNodeCollector,
                state.lightCoords, state.baseState, seed, state.breakProgress);
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(outerAngle));
        poseStack.mulPose(Axis.XP.rotationDegrees(OrreryAnimation.OUTER_TILT_DEGREES));
        poseStack.mulPose(Axis.YP.rotationDegrees(state.facingDegrees));
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        OrreryRenderHelper.submit(state.ringOuter, OrreryStandaloneModels.ORRERY_RING_OUTER, poseStack, submitNodeCollector,
                state.lightCoords, state.baseState, seed, state.breakProgress);
        poseStack.popPose();

        poseStack.popPose();
    }

    /**
     * The floating parts reach y 21 in block pixels and the tilted outer ring hangs a bit past the sides of the block. The render bounds cover
     * all moving parts so culling and the debug render bounds see them.
     */
    @Override
    public AABB getRenderBoundingBox(ScribalOrreryBlockEntity blockEntity) {
        BlockPos pos = blockEntity.getBlockPos();
        return new AABB(pos.getX() - PART_OVERHANG, pos.getY(), pos.getZ() - PART_OVERHANG,
                pos.getX() + 1.0 + PART_OVERHANG, pos.getY() + MAX_PART_HEIGHT, pos.getZ() + 1.0 + PART_OVERHANG);
    }
}
