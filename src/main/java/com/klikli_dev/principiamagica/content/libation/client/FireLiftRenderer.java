// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.content.libation.lift.FireLiftBlock;
import com.klikli_dev.principiamagica.content.libation.lift.FireLiftBlockEntity;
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
 * Draws the liquid of the inlets of a fire lift: each side with an open inlet shows the liquid of the channel beside it, see
 * {@link TroughRendering}. Only the direct neighbours are read.
 */
public class FireLiftRenderer implements BlockEntityRenderer<FireLiftBlockEntity, TroughRenderState> {

    private final SpriteGetter sprites;

    public FireLiftRenderer(BlockEntityRendererProvider.Context context) {
        this.sprites = context.sprites();
    }

    @Override
    public TroughRenderState createRenderState() {
        return new TroughRenderState();
    }

    @Override
    public void extractRenderState(FireLiftBlockEntity blockEntity, TroughRenderState state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        state.troughs.clear();
        Level level = blockEntity.getLevel();
        if (level == null) {
            return;
        }
        BlockState lift = blockEntity.getBlockState();
        if (!(lift.getBlock() instanceof FireLiftBlock)) {
            return;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (lift.getValue(FireLiftBlock.inletProperty(side))) {
                TroughRendering.addChannel(state, level, blockEntity.getBlockPos().relative(side), LibationGeometry.liftInletSections(side), partialTicks);
            }
        }
    }

    @Override
    public void submit(TroughRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        TroughRendering.submit(state, poseStack, submitNodeCollector, this.sprites);
    }
}
