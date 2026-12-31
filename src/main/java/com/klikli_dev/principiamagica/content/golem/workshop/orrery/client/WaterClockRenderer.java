// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.orrery.client;

import com.klikli_dev.principiamagica.content.golem.workshop.orrery.OrreryAnimation;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.WaterClockBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.WaterClockBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Draws the moving parts of a water clock: the water surface and the float with its pointer rise up to 3.6 pixels, the gear turns about its
 * model pivot on the Z axis by about 190 degrees over the full rise, and the glow overlay is drawn full bright only while the clock is tracking.
 * The static body is the rotated blockstate model so nothing is drawn twice.
 */
public class WaterClockRenderer implements BlockEntityRenderer<WaterClockBlockEntity, WaterClockRenderState> {

    private static final double GEAR_PIVOT_X = 12.5 / 16.0;
    private static final double GEAR_PIVOT_Y = 13.0 / 16.0;
    private static final double GEAR_PIVOT_Z = 13.75 / 16.0;
    private static final double PART_MARGIN = 0.0625;

    public WaterClockRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public WaterClockRenderState createRenderState() {
        return new WaterClockRenderState();
    }

    @Override
    public void extractRenderState(WaterClockBlockEntity blockEntity, WaterClockRenderState state, float partialTicks,
                                   Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        BlockState blockState = blockEntity.getBlockState();
        state.baseState = blockState;
        state.tracking = blockState.getValue(WaterClockBlock.TRACKING);
        state.progress = blockEntity.displayProgress(partialTicks);
        state.facingDegrees = OrreryRenderHelper.facingDegrees(blockState.getValue(BlockStateProperties.HORIZONTAL_FACING));
        OrreryStandaloneModels.populate(state.water,
                state.tracking ? OrreryStandaloneModels.WATER_CLOCK_WATER_ACTIVE : OrreryStandaloneModels.WATER_CLOCK_WATER);
        OrreryStandaloneModels.populate(state.floatPointer,
                state.tracking ? OrreryStandaloneModels.WATER_CLOCK_FLOAT_ACTIVE : OrreryStandaloneModels.WATER_CLOCK_FLOAT);
        OrreryStandaloneModels.populate(state.gear, OrreryStandaloneModels.WATER_CLOCK_GEAR);
    }

    @Override
    public void submit(WaterClockRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        long seed = state.baseState.getSeed(state.blockPos);
        float progress = state.progress;
        float rise = progress * OrreryAnimation.WATER_CLOCK_RISE_PIXELS / 16.0F;
        int movingLight = state.tracking ? LightCoordsUtil.FULL_BRIGHT : state.lightCoords;

        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(state.facingDegrees));
        poseStack.translate(-0.5F, -0.5F, -0.5F);

        poseStack.pushPose();
        poseStack.translate(0.0F, rise, 0.0F);
        OrreryRenderHelper.submit(state.water, state.tracking ? OrreryStandaloneModels.WATER_CLOCK_WATER_ACTIVE
                        : OrreryStandaloneModels.WATER_CLOCK_WATER, poseStack, submitNodeCollector, movingLight,
                state.baseState, seed, state.breakProgress);
        OrreryRenderHelper.submit(state.floatPointer, state.tracking ? OrreryStandaloneModels.WATER_CLOCK_FLOAT_ACTIVE
                        : OrreryStandaloneModels.WATER_CLOCK_FLOAT, poseStack, submitNodeCollector, movingLight,
                state.baseState, seed, state.breakProgress);
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.translate(GEAR_PIVOT_X, GEAR_PIVOT_Y, GEAR_PIVOT_Z);
        poseStack.mulPose(Axis.ZP.rotationDegrees(progress * OrreryAnimation.WATER_CLOCK_GEAR_DEGREES));
        poseStack.translate(-GEAR_PIVOT_X, -GEAR_PIVOT_Y, -GEAR_PIVOT_Z);
        OrreryRenderHelper.submit(state.gear, OrreryStandaloneModels.WATER_CLOCK_GEAR, poseStack, submitNodeCollector,
                state.lightCoords, state.baseState, seed, state.breakProgress);
        poseStack.popPose();

        if (state.tracking) {
            OrreryRenderHelper.submitGlow(OrreryStandaloneModels.WATER_CLOCK_GLOW, poseStack, submitNodeCollector,
                    state.baseState, seed, state.breakProgress);
        }
        poseStack.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(WaterClockBlockEntity blockEntity) {
        BlockPos pos = blockEntity.getBlockPos();
        return new AABB(pos).inflate(PART_MARGIN);
    }
}
