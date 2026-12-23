// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.klikli_dev.principiamagica.content.libation.client.FlatItems;
import com.klikli_dev.principiamagica.content.libation.client.LibationGeometry;
import com.klikli_dev.principiamagica.content.seal.SealBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Draws the icons of a seal flat in its recess: two side by side, one centred, and the more mark is part of the model. The icons are placed
 * in the seal's model, which is authored for north, and the facing turns them with the model.
 */
public class SealRenderer implements BlockEntityRenderer<SealBlockEntity, SealRenderState> {

    /**
     * The edge of an icon, in model pixels (sixteen to a block).
     */
    private static final float ICON_SIZE = 3.5F;
    /**
     * The height of the icons, in model pixels.
     */
    private static final float ICON_Y = 8.75F;
    /**
     * The depth of the icons: just in front of the recess floor at z 15.5, in model pixels.
     */
    private static final float ICON_Z = 15.45F;
    private static final float LEFT_X = 10.0F;
    private static final float RIGHT_X = 6.0F;
    private static final float SINGLE_X = 8.0F;
    /**
     * A generated item is drawn at half a block in its fixed display, so the scale is twice the edge in blocks.
     */
    private static final float ICON_SCALE = 2.0F * ICON_SIZE / 16.0F;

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
        state.items = FlatItems.extract(this.itemModelResolver, blockEntity.getLevel(), blockEntity.display().icons(), blockEntity.getBlockPos());
    }

    @Override
    public void submit(SealRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        List<ItemStackRenderState> items = state.items;
        for (int index = 0; index < items.size(); index++) {
            ItemStackRenderState item = items.get(index);
            if (item.isEmpty()) {
                continue;
            }

            float x = items.size() == 1 ? SINGLE_X : (index == 0 ? LEFT_X : RIGHT_X);
            poseStack.pushPose();
            LibationGeometry.applyFacing(poseStack, state.facing);
            poseStack.translate(x / 16.0F, ICON_Y / 16.0F, ICON_Z / 16.0F);
            // A generated item faces +Z, the seal's outside is -Z in the model's frame, so the icon turns to face out.
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            poseStack.scale(ICON_SCALE, ICON_SCALE, ICON_SCALE);
            item.submit(poseStack, submitNodeCollector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
    }
}
