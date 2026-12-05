// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.content.libation.lift.FireRiserBlock;
import com.klikli_dev.principiamagica.content.libation.lift.FireRiserBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Draws the liquid of the outlets of a riser: each side that is an outlet shows the liquid of the channel beside it, see
 * {@link TroughRendering}. Only the direct neighbours are read.
 */
public class FireRiserRenderer implements BlockEntityRenderer<FireRiserBlockEntity, TroughRenderState> {

    private final SpriteGetter sprites;

    public FireRiserRenderer(BlockEntityRendererProvider.Context context) {
        this.sprites = context.sprites();
    }

    @Override
    public TroughRenderState createRenderState() {
        return new TroughRenderState();
    }

    @Override
    public void extractRenderState(FireRiserBlockEntity blockEntity, TroughRenderState state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        state.troughs.clear();
        Level level = blockEntity.getLevel();
        if (level == null) {
            return;
        }
        BlockState riser = blockEntity.getBlockState();
        if (!(riser.getBlock() instanceof FireRiserBlock)) {
            return;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (riser.getValue(FireRiserBlock.outletProperty(side))) {
                TroughRendering.addChannel(state, level, blockEntity.getBlockPos().relative(side), LibationGeometry.riserOutletSections(side), partialTicks);
            }
        }
    }

    @Override
    public void submit(TroughRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        TroughRendering.submit(state, poseStack, submitNodeCollector, this.sprites);
    }
}
