// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.content.libation.seep.SeepJarBlockEntity;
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
 * Renders the water level inside a seep jar, like the liquid of a vessel: the surface of the tank's water, scaled by
 * the synced amount against the jar's capacity, tinted in vanilla water blue. The streams to the receivers are
 * essentia streams drawn by {@link SeepJarEffects}, not by this renderer.
 */
public class SeepJarRenderer implements BlockEntityRenderer<SeepJarBlockEntity, LiquidRenderState> {

    private final SpriteGetter sprites;

    public SeepJarRenderer(BlockEntityRendererProvider.Context context) {
        this.sprites = context.sprites();
    }

    @Override
    public LiquidRenderState createRenderState() {
        return new LiquidRenderState();
    }

    @Override
    public void extractRenderState(SeepJarBlockEntity blockEntity, LiquidRenderState state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        long gameTime = blockEntity.getLevel() != null ? blockEntity.getLevel().getGameTime() : 0L;
        LiquidRenderer.extract(state, blockEntity.liquidArea(),
                blockEntity.getDisplayedWater(gameTime, partialTicks), LiquidRenderer.WATER_COLOR);
    }

    @Override
    public void submit(LiquidRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        LiquidRenderer.submit(state, poseStack, submitNodeCollector, this.sprites);
    }
}
