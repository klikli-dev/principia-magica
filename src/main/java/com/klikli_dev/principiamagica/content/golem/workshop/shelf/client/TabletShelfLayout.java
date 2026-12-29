// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.shelf.client;

import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfGeometry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.core.Direction;

/**
 * The client side of the tablet placement on a tablet shelf: the pose of a tablet in its slot, see {@link TabletShelfGeometry} for the slot
 * geometry itself.
 */
public final class TabletShelfLayout {

    private TabletShelfLayout() {
    }

    /**
     * Places a tablet in its slot. The item is drawn in its GUI display, which views it from its +Z side with +X to the right and +Y up. The
     * placement turns the slot with the blockstate's rotation, and then turns the item a half turn, so its +Z face points out of the front of
     * the shelf and the picture reads as in the inventory when seen from the front. The scale is applied to all three axes, so the picture is
     * uniformly scaled down and its depth with it.
     * <p>
     * The scale is applied to the item's own bounds, centred on their middle, so a picture whose bounds are not centred on the origin still
     * lands centred on the slot.
     *
     * @param centreX the x of the item's bounds, in blocks
     * @param centreY the y of the item's bounds, in blocks
     * @param centreZ the z of the item's bounds, in blocks
     */
    public static void place(PoseStack poseStack, Direction facing, float xPixels, float yPixels, float zPixels, float scale,
                             float centreX, float centreY, float centreZ) {
        // The blockstate turns the model by 0, 90, 180 and 270 degrees for north, east, south and west, and a JSON rotation is the other way
        // round about +Y, so the same turn is 0, -90, 180 and 90 degrees here. That puts the plate, which occupies the +Z half for north,
        // on the half the block's shape occupies for each facing.
        poseStack.translate(0.5F, 0.0F, 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(switch (facing) {
            case EAST -> -90.0F;
            case SOUTH -> 180.0F;
            case WEST -> 90.0F;
            default -> 0.0F;
        }));
        poseStack.translate(-0.5F, 0.0F, -0.5F);
        poseStack.translate(xPixels / 16.0F, yPixels / 16.0F, zPixels / 16.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        poseStack.last().pose().scale(scale, scale, scale);
        poseStack.last().pose().translate(-centreX, -centreY, -centreZ);
    }
}
