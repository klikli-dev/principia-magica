// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.orrery.client;

import com.klikli_dev.principiamagica.client.render.GlowRenderTypes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Shared submission of the moving orrery models: draws the model from the resolved render state and, while the block is being broken, the
 * crumbling overlay on the same moving geometry. The chunk renderer draws the breaking overlay of the static block model; the moving parts are
 * only known to the block entity renderer, so they need their own overlay.
 */
final class OrreryRenderHelper {

    private OrreryRenderHelper() {
    }

    static void submit(BlockModelRenderState model, StandaloneModelKey<BlockStateModel> standaloneKey, PoseStack poseStack,
                       SubmitNodeCollector collector, int lightCoords, @Nullable BlockState crumblingState, long seed,
                       ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        model.submit(poseStack, collector, lightCoords, OverlayTexture.NO_OVERLAY, 0);
        if (breakProgress != null && crumblingState != null) {
            BlockStateModel blockModel = OrreryStandaloneModels.model(standaloneKey);
            if (blockModel != null) {
                collector.submitBreakingBlockModel(poseStack, blockModel, seed, breakProgress.progress());
            }
        }
    }

    /**
     * Draws the glow overlay of a standalone model unlit, so its texture keeps its authored colour by day and at night, and submits the
     * same geometry for the crumbling overlay while the block is being broken.
     */
    static void submitGlow(StandaloneModelKey<BlockStateModel> standaloneKey, PoseStack poseStack, SubmitNodeCollector collector,
                           @Nullable BlockState crumblingState, long seed, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockStateModel model = OrreryStandaloneModels.model(standaloneKey);
        if (model == null) {
            return;
        }
        List<BakedQuad> quads = OrreryStandaloneModels.quads(standaloneKey);
        if (!quads.isEmpty()) {
            collector.submitCustomGeometry(poseStack, GlowRenderTypes.UNLIT_BLOCK, (pose, buffer) -> {
                QuadInstance instance = new QuadInstance();
                for (BakedQuad quad : quads) {
                    buffer.putBakedQuad(pose, quad, instance);
                }
            });
        }
        if (breakProgress != null && crumblingState != null) {
            collector.submitBreakingBlockModel(poseStack, model, seed, breakProgress.progress());
        }
    }

    /**
     * @return the rotation around +Y in degrees that matches the blockstate rotation for the facing, as the blockstate models are authored
     * facing north: north 0, east -90, south 180, west 90.
     */
    static float facingDegrees(Direction facing) {
        return -facing.getOpposite().toYRot();
    }
}
