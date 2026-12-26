// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.klikli_dev.principiamagica.content.libation.client.ClayPhialRenderer;
import com.klikli_dev.principiamagica.content.libation.client.LibationGeometry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.core.Direction;

/**
 * The placement of the icons in a seal's recess. An icon is an item drawn in its GUI display, so it looks as it does in the inventory. Its
 * picture is sized to the recess, and its depth is flattened only as far as the recess needs. The placement is kept apart from the renderer so
 * that the tests can check it.
 * <p>
 * All numbers are model pixels of the north-facing seal (sixteen to a block), as in {@code clay_seal.json} and {@code clay_seal_more.json}: the
 * rim of the plate is at z 15, the recess floor at z 15.5, and the recess spans x and y from 4 to 12. The seal's outside is -Z, and the facing
 * turns the model, and so the icons, into the block's place.
 */
public final class SealIcons {

    /**
     * The edge of the picture of a single icon: it fills the usable area of the seal's face, with a pixel of its own to spare on each side.
     */
    public static final float SINGLE_SIZE = 6.0F;
    /**
     * The edge of each picture of two icons. Two of them and their gap fill the usable area with a quarter pixel to spare on each side.
     */
    public static final float PAIR_SIZE = 3.5F;
    /**
     * The height of the icons' centres. A single icon and a pair without the more mark are centred on the usable area's height.
     */
    public static final float ICON_Y = 7.5F;
    /**
     * The height of a pair's centres with the more mark: the middle between the mark's top and the usable area's bottom at y 11.
     */
    public static final float ICON_Y_WITH_MORE = 8.5F;
    public static final float LEFT_X = 10.0F;
    public static final float RIGHT_X = 6.0F;
    public static final float SINGLE_X = 8.0F;

    /**
     * The usable area of the seal's face, in model pixels along x and y. The texture has a high-contrast row at the top of the recess, and a border
     * of one pixel at the sides and bottom, so the icons stay within x 4 to 12 and y 4 to 11.
     */
    public static final float USABLE_MIN_X = 4.0F;
    public static final float USABLE_MAX_X = 12.0F;
    public static final float USABLE_MIN_Y = 4.0F;
    public static final float USABLE_MAX_Y = 11.0F;
    /**
     * The plate's rim, which is the outside of the seal, and the recess floor, in model pixels along z.
     */
    public static final float RIM_Z = 15.0F;
    public static final float FLOOR_Z = 15.5F;
    /**
     * The depth of the icons' centres. A picture is at most {@link #MAX_DEPTH} deep, so it spans 15.205 to 15.455 at most: the front is outside
     * the floor and behind the rim, and the back is in front of the floor. The phial's layers stack outwards from the body's front, see
     * {@link ClayPhialRenderer#MIN_LAYER_GAP}, and stay between the rim and the floor too.
     */
    public static final float CENTRE_Z = 15.33F;
    /**
     * The deepest a picture may be, in model pixels. Items thinner than this keep their own depth.
     */
    public static final float MAX_DEPTH = 0.25F;

    /**
     * The "more" mark's quad in {@code clay_seal_more.json}: x 6 to 10, y 4.5 to 6.1, at z 15.45. Its visible pixels fill the quad.
     */
    public static final float MORE_MIN_X = 6.0F;
    public static final float MORE_MAX_X = 10.0F;
    public static final float MORE_MIN_Y = 4.5F;
    public static final float MORE_MAX_Y = 6.1F;

    private SealIcons() {
    }

    /**
     * @return the edge of each picture, in model pixels, on a seal with the count of icons: one fills the recess, two share it.
     */
    public static float size(int count) {
        return count == 1 ? SINGLE_SIZE : PAIR_SIZE;
    }

    /**
     * @return the y of the icons' centres, in model pixels: the more mark moves a pair of icons down, below the mark.
     */
    public static float iconY(int count, boolean more) {
        return count == 2 && more ? ICON_Y_WITH_MORE : ICON_Y;
    }

    /**
     * @return the x of the icon with the index, in model pixels, of the icons on a seal with the count of icons. Two icons are evenly spaced around
     * the middle of the recess.
     */
    public static float iconX(int count, int index) {
        if (count == 1) {
            return SINGLE_X;
        }
        return index == 0 ? LEFT_X : RIGHT_X;
    }

    /**
     * @param size      the edge of the picture in model pixels, see {@link #size(int)}
     * @param footprint the width of the item's picture in its GUI display, in blocks. A picture of one block is 1.
     * @return the scale of the item's model, which makes its picture {@code size} model pixels wide.
     */
    public static float scale(float size, float footprint) {
        return (size / 16.0F) / positiveOr(footprint, 1.0F);
    }

    /**
     * @return the depth of the picture in model pixels, before any flattening: the depth of the GUI display scaled as the picture is.
     */
    public static float naturalDepth(float depthBlocks, float footprint, float size) {
        return depthBlocks * size / positiveOr(footprint, 1.0F);
    }

    /**
     * @return the factor that flattens a picture of the natural depth to at most {@link #MAX_DEPTH}. A thinner picture is not flattened.
     */
    public static float flatten(float naturalDepthPixels) {
        if (naturalDepthPixels <= MAX_DEPTH) {
            return 1.0F;
        }
        return MAX_DEPTH / naturalDepthPixels;
    }

    /**
     * Places an icon's picture in the seal's recess. The picture is centred on the given point, in model pixels, and the facing turns it into the
     * place of the block.
     * <p>
     * The item is drawn in its GUI display, which views it from its +Z side with +X to the right and +Y up. A seal's outside is the facing's
     * direction, so the item is turned a half turn about Y before it is placed: its +Z side then faces out, and the picture reads as in the
     * inventory when seen from outside. Its xy scale and its depth are applied to the position only, so the normals keep the rotation of the
     * turns and the faces are lit by the direction they face.
     *
     * @param scale   the xy scale of the item, see {@link #scale(float, float)}
     * @param flatten the depth factor, see {@link #flatten(float)}
     */
    public static void place(PoseStack poseStack, Direction facing, float xPixels, float yPixels, float zPixels, float scale, float flatten) {
        LibationGeometry.applyFacing(poseStack, facing);
        poseStack.translate(xPixels / 16.0F, yPixels / 16.0F, zPixels / 16.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        poseStack.last().pose().scale(scale, scale, scale * flatten);
    }

    private static float positiveOr(float value, float fallback) {
        return value > 0.0F ? value : fallback;
    }
}
