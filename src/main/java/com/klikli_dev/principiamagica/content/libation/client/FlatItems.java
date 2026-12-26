// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared rendering of up to four items lying flat on a surface, in the same way as the campfire renders its items.
 */
public final class FlatItems {

    private FlatItems() {
    }

    public static List<ItemStackRenderState> extract(ItemModelResolver itemModelResolver, Level level, List<ItemStack> stacks, BlockPos pos) {
        return extract(itemModelResolver, level, stacks, pos, ItemDisplayContext.FIXED);
    }

    /**
     * Resolves the stacks in the given display context. The seal draws its icons in the GUI context, the others use the fixed one.
     */
    public static List<ItemStackRenderState> extract(ItemModelResolver itemModelResolver, Level level, List<ItemStack> stacks, BlockPos pos, ItemDisplayContext displayContext) {
        int seed = (int) pos.asLong();
        List<ItemStackRenderState> states = new ArrayList<>(stacks.size());
        for (int slot = 0; slot < stacks.size(); slot++) {
            ItemStackRenderState itemState = new ItemStackRenderState();
            itemModelResolver.updateForTopItem(itemState, stacks.get(slot), displayContext, level, null, seed + slot);
            states.add(itemState);
        }
        return states;
    }

    /**
     * Submits a block item standing upright on the surface. A block's fixed display is half its size, so the block is scaled up by two to
     * cover the footprint that a flat item of the given scale covers. Its bottom rests at the given height.
     *
     * @param x     the horizontal position in blocks, the block is centred on it.
     * @param y     the height of the surface in blocks, the bottom of the block rests on it.
     * @param z     the horizontal position in blocks, the block is centred on it.
     * @param scale the edge length of the block in blocks, the same footprint a flat item of this scale has.
     */
    public static void submitUpright(PoseStack poseStack, SubmitNodeCollector collector, ItemStackRenderState item, float x, float y, float z, float scale, int light) {
        poseStack.pushPose();
        poseStack.translate(x, y + scale / 2.0F, z);
        poseStack.scale(2.0F * scale, 2.0F * scale, 2.0F * scale);
        item.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
    }

    /**
     * Submits one item lying flat, centred on the given position in blocks, spun around the vertical axis by the given degrees.
     */
    public static void submit(PoseStack poseStack, SubmitNodeCollector collector, ItemStackRenderState item, float x, float y, float z, float spinDegrees, float scale, int light) {
        poseStack.pushPose();
        poseStack.translate(x, y, z);
        poseStack.mulPose(Axis.YP.rotationDegrees(spinDegrees));
        poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
        poseStack.scale(scale, scale, scale);
        item.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
    }
}
