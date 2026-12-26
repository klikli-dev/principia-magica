// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.content.libation.LiquidArea;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public class ImbuingTroughRenderer implements BlockEntityRenderer<ImbuingTroughBlockEntity, LiquidRenderState> {

    /**
     * Depth in pixels below the liquid surface at which the item floats, so it sits submerged slightly.
     */
    private static final float ITEM_SUBMERGE = 1.0F;
    /**
     * Height in pixels above the floor of the trough that the item never goes below, so it does not clip into the floor.
     */
    private static final float ITEM_FLOOR_CLEARANCE = 0.5F;
    private static final float ITEM_SCALE = 0.3125F;

    private final ItemModelResolver itemModelResolver;
    private final SpriteGetter sprites;

    public ImbuingTroughRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
        this.sprites = context.sprites();
    }

    @Override
    public LiquidRenderState createRenderState() {
        return new LiquidRenderState();
    }

    @Override
    public void extractRenderState(ImbuingTroughBlockEntity blockEntity, LiquidRenderState state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        long gameTime = blockEntity.getLevel() != null ? blockEntity.getLevel().getGameTime() : 0L;
        LiquidRenderer.extract(state, LibationGeometry.TROUGH, blockEntity.getDisplayedVolume(gameTime, partialTicks), ChainColors.colorAt(blockEntity.getLibation().chain(), gameTime, partialTicks));
        this.itemModelResolver.updateForTopItem(state.item, blockEntity.getItem(), ItemDisplayContext.FIXED, blockEntity.getLevel(), null, (int) blockEntity.getBlockPos().asLong());
        state.blockItem = blockEntity.getItem().getItem() instanceof BlockItem;
    }

    @Override
    public void submit(LiquidRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        LiquidRenderer.submit(state, poseStack, submitNodeCollector, this.sprites);

        if (!state.item.isEmpty()) {
            // The item rests still in the trough, lying flat at the surface: no bobbing and no spinning
            float itemLevel = itemLevel(state.liquid, state.surfaceLevel);
            if (state.blockItem) {
                // A block stands upright on the surface, its footprint is that of a flat item.
                FlatItems.submitUpright(poseStack, submitNodeCollector, state.item,
                        8.0F * LibationGeometry.PIXEL,
                        itemLevel * LibationGeometry.PIXEL,
                        8.0F * LibationGeometry.PIXEL,
                        ITEM_SCALE, state.lightCoords);
            } else {
                FlatItems.submit(poseStack, submitNodeCollector, state.item,
                        8.0F * LibationGeometry.PIXEL,
                        itemLevel * LibationGeometry.PIXEL,
                        8.0F * LibationGeometry.PIXEL,
                        0.0F, ITEM_SCALE, state.lightCoords);
            }
        }
    }

    /**
     * The height of the item in pixels: just below the surface of the liquid, so it follows the amount, and clamped between the floor
     * of the trough and its top. With no liquid the surface rests at the floor, so the item lies on the floor.
     *
     * @param liquid       the liquid area of the trough.
     * @param surfaceLevel the surface height in pixels, see {@link LiquidArea#surfaceLevel}.
     */
    static float itemLevel(LiquidArea liquid, float surfaceLevel) {
        return Mth.clamp(surfaceLevel - ITEM_SUBMERGE, liquid.bottom() + ITEM_FLOOR_CLEARANCE, liquid.top());
    }
}
