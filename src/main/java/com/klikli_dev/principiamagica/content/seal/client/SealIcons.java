// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.klikli_dev.principiamagica.content.libation.client.LibationGeometry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.core.Direction;

/**
 * The placement of the icons in a seal's recess. An icon is an item drawn in its GUI display, so it looks as it does in the inventory, and it is
 * squashed to a flat picture in the recess. The placement is kept apart from the renderer so that the tests can check it.
 * <p>
 * The seal's model is authored for north, with its outside at -Z. The facing turns it, and so the icons, into the block's place.
 */
public final class SealIcons {

    /**
     * The edge of an icon's picture, in model pixels (sixteen to a block).
     */
    public static final float ICON_SIZE = 3.5F;
    /**
     * The height of the icons' centres, in model pixels.
     */
    public static final float ICON_Y = 8.75F;
    /**
     * The depth of the icons' centres, in model pixels: between the plate's front at z 15 and the recess floor at z 15.5, on the outside.
     */
    public static final float ICON_Z = 15.45F;
    public static final float LEFT_X = 10.0F;
    public static final float RIGHT_X = 6.0F;
    public static final float SINGLE_X = 8.0F;
    /**
     * The factor that squashes the depth of an icon, so that it is a flat picture on the recess floor. Applied to the picture after its GUI
     * transform, so the picture keeps its shape and only its thickness goes.
     */
    public static final float FLAT_DEPTH = 0.001F;

    private SealIcons() {
    }

    /**
     * @return the x of the icon with the index, in model pixels, of the icons on a seal with the count of icons
     */
    public static float iconX(int count, int index) {
        if (count == 1) {
            return SINGLE_X;
        }
        return index == 0 ? LEFT_X : RIGHT_X;
    }

    /**
     * @param footprint the width of the item's picture in its GUI display, in blocks. A picture of one block is 1.
     * @return the scale that makes the picture {@link #ICON_SIZE} model pixels wide.
     */
    public static float scale(float footprint) {
        float width = footprint > 0.0F ? footprint : 1.0F;
        return (ICON_SIZE / 16.0F) / width;
    }

    /**
     * Places an icon's picture in the seal's recess. The picture is centred on the given point, in model pixels of the north-facing seal,
     * and the facing turns it into the place of the block. The picture's xy scale is applied to the position only, and its depth is squashed by
     * {@link #FLAT_DEPTH}. The normals keep the rotation of the facing, so the faces are shaded by the light of their direction.
     *
     * @param scale the scale of the picture, as given by {@link #scale(float)}
     */
    public static void place(PoseStack poseStack, Direction facing, float xPixels, float yPixels, float zPixels, float scale) {
        LibationGeometry.applyFacing(poseStack, facing);
        poseStack.translate(xPixels / 16.0F, yPixels / 16.0F, zPixels / 16.0F);
        poseStack.last().pose().scale(scale, scale, FLAT_DEPTH);
    }
}
