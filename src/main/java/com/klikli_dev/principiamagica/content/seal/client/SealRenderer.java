// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.klikli_dev.principiamagica.content.libation.client.ClayPhialRenderer;
import com.klikli_dev.principiamagica.content.libation.client.FlatItems;
import com.klikli_dev.principiamagica.content.seal.SealBlock;
import com.klikli_dev.principiamagica.content.seal.SealBlockEntity;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Draws the icons of a seal flat in its recess: two side by side, one centred, and the more mark is part of the model. The icons are placed
 * in the seal's model, which is authored for north, and the facing turns them with the model.
 */
public class SealRenderer implements BlockEntityRenderer<SealBlockEntity, SealRenderState> {

    private final ItemModelResolver itemModelResolver;

    public SealRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    @Override
    public SealRenderState createRenderState() {
        return new SealRenderState();
    }

    @Override
    public void extractRenderState(SealBlockEntity blockEntity, SealRenderState state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        state.facing = blockEntity.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        state.more = blockEntity.getBlockState().getValue(SealBlock.MORE);
        // The icons are drawn as in the inventory, so they use the GUI display. The phial's shift grid is off for them: it is for the GUI only.
        BlockPos pos = blockEntity.getBlockPos();
        List<ItemStack> icons = blockEntity.display().icons();
        state.items = ClayPhialRenderer.withoutShiftView(() -> FlatItems.extract(this.itemModelResolver, blockEntity.getLevel(), icons, pos, ItemDisplayContext.GUI));
    }

    @Override
    public void submit(SealRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        List<ItemStackRenderState> items = state.items;
        for (int index = 0; index < items.size(); index++) {
            ItemStackRenderState item = items.get(index);
            if (item.isEmpty()) {
                continue;
            }

            AABB box = item.getModelBoundingBox();
            float footprint = (float) Math.max(box.getXsize(), box.getYsize());
            float size = SealIcons.size(items.size());
            float scale = SealIcons.scale(size, footprint);
            float natural = SealIcons.naturalDepth((float) box.getZsize(), footprint, size);
            float flatten = SealIcons.flatten(natural);
            float depth = natural * flatten;
            float x = SealIcons.iconX(items.size(), index);
            poseStack.pushPose();
            SealIcons.place(poseStack, state.facing, x, SealIcons.iconY(items.size(), state.more), SealIcons.CENTRE_Z, scale, flatten);
            // The phial's layers are flattened with the picture, so their steps are scaled to keep their gaps in the world.
            float layerScale = ClayPhialRenderer.layerScaleFor(scale * flatten);
            ClayPhialRenderer.withLayerScale(layerScale, () -> item.submit(poseStack, submitNodeCollector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0));
            poseStack.popPose();
        }
    }
}
