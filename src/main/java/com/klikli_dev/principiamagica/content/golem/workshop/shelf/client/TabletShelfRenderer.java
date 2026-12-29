// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.shelf.client;

import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfGeometry;
import com.klikli_dev.principiamagica.content.libation.client.FlatItems;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws the tablets of a shelf as their real item models, scaled down uniformly to fill their slots, see {@link TabletShelfGeometry}. The
 * tablets are drawn in the GUI display, so they look as in the inventory, upright with their face to the viewer of the front. The light is
 * the block's own, from {@link BlockEntityRenderState#extractBase}.
 */
public class TabletShelfRenderer implements BlockEntityRenderer<TabletShelfBlockEntity, TabletShelfRenderState> {

    private final ItemModelResolver itemModelResolver;

    public TabletShelfRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    @Override
    public TabletShelfRenderState createRenderState() {
        return new TabletShelfRenderState();
    }

    @Override
    public void extractRenderState(TabletShelfBlockEntity blockEntity, TabletShelfRenderState state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        state.facing = blockEntity.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        Level level = blockEntity.getLevel();
        if (level == null) {
            state.items = List.of();
            return;
        }
        List<ItemStack> stacks = new ArrayList<>(TabletShelfBlockEntity.SLOTS);
        for (int slot = 0; slot < TabletShelfBlockEntity.SLOTS; slot++) {
            stacks.add(blockEntity.getItem(slot));
        }
        BlockPos pos = blockEntity.getBlockPos();
        state.items = FlatItems.extract(this.itemModelResolver, level, stacks, pos, ItemDisplayContext.GUI);
    }

    @Override
    public void submit(TabletShelfRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        for (int slot = 0; slot < state.items.size() && slot < TabletShelfBlockEntity.SLOTS; slot++) {
            ItemStackRenderState item = state.items.get(slot);
            if (item.isEmpty()) {
                continue;
            }
            AABB box = item.getModelBoundingBox();
            float footprint = (float) Math.max(box.getXsize(), box.getYsize());
            float scale = TabletShelfGeometry.scale(footprint);
            poseStack.pushPose();
            TabletShelfLayout.place(poseStack, state.facing, TabletShelfGeometry.slotX(slot), TabletShelfGeometry.slotY(slot),
                    TabletShelfGeometry.CENTRE_Z, scale, (float) (box.minX + box.maxX) / 2.0F, (float) (box.minY + box.maxY) / 2.0F,
                    (float) (box.minZ + box.maxZ) / 2.0F);
            item.submit(poseStack, submitNodeCollector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
    }
}
