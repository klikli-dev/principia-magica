// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.libation.client.ClayPhialRenderer;
import com.klikli_dev.principiamagica.content.seal.client.SealIcons;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Checks where the seal's icons are placed, and how deep, on every facing, with the same maths the renderer uses.
 */
public class SealIconGameTests {

    private static final float EPSILON = 1.0E-4F;
    /**
     * The margin the icons keep from the recess's edges and from each other, in model pixels.
     */
    private static final float MARGIN = 0.25F;
    /**
     * Half the thickness of a generated item's picture in its model: the extrusion runs from z 7.5 to 8.5 of 16 model pixels.
     */
    private static final float GENERATED_DEPTH_BLOCKS = 1.0F / 16.0F;
    /**
     * The "more" mark, see {@link SealIcons#MORE_MIN_X}.
     */
    private static final float[] MORE = {SealIcons.MORE_MIN_X, SealIcons.MORE_MAX_X, SealIcons.MORE_MIN_Y, SealIcons.MORE_MAX_Y};

    /**
     * The icon is a picture of the edge of its size, with its front facing out and not mirrored, on every facing. Its depth is the flattened depth,
     * and its back sits in front of the recess floor.
     */
    public static void sealIconsAreFlatAndFaceOutOnEveryFacing(GameTestHelper helper) {
        float size = SealIcons.size(1);
        float scale = SealIcons.scale(size, 1.0F);
        float natural = SealIcons.naturalDepth(GENERATED_DEPTH_BLOCKS, 1.0F, size);
        float flatten = SealIcons.flatten(natural);
        float depth = natural * flatten;
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            checkFlatFacing(helper, facing, size, scale, flatten, depth);
        }
        helper.succeed();
    }

    /**
     * The icons sit in the recess, clear of its edges, of each other and of the "more" mark, with and without the mark. Two icons are evenly
     * spaced around the middle of the recess. A single icon is never shown with the mark: the mark means two icons are shown.
     */
    public static void sealIconsFitTheRecessWithAndWithoutMore(GameTestHelper helper) {
        checkLayout(helper, 1, false);
        checkLayout(helper, 2, false);
        checkLayout(helper, 2, true);
        helper.assertTrue(SealIcons.LEFT_X - SealIcons.SINGLE_X == SealIcons.SINGLE_X - SealIcons.RIGHT_X,
                "Two icons should be evenly spaced around the middle, at " + SealIcons.LEFT_X + " and " + SealIcons.RIGHT_X);
        helper.succeed();
    }

    /**
     * The depth of a picture is the natural depth of its item, flattened to at most {@link SealIcons#MAX_DEPTH}. A thin item keeps its depth. Blocks,
     * which are deep in their GUI display, are flattened. The back of each picture sits in front of the recess floor, and the front behind the rim.
     */
    public static void sealIconDepthStaysInTheRecess(GameTestHelper helper) {
        float[] block = blockGuiExtents();
        checkDepth(helper, "generated item, one icon", GENERATED_DEPTH_BLOCKS, 1.0F, SealIcons.size(1), false);
        checkDepth(helper, "generated item, two icons", GENERATED_DEPTH_BLOCKS, 1.0F, SealIcons.size(2), true);
        checkDepth(helper, "block, one icon", block[2], block[0], SealIcons.size(1), false);
        checkDepth(helper, "block, two icons", block[2], block[0], SealIcons.size(2), false);
        helper.succeed();
    }

    /**
     * The phial's layers keep their gaps in the world when the seal flattens them. Each layer step is at least {@link ClayPhialRenderer#MIN_LAYER_GAP}
     * blocks, and the icon stays in front of the body and behind the floor's front. Outside a seal the steps are the phial's own.
     */
    public static void phialLayersKeepTheirGapInTheWorld(GameTestHelper helper) {
        checkPhialLayers(helper, SealIcons.size(1), 1.0F);
        checkPhialLayers(helper, SealIcons.size(2), 1.0F);

        // Outside a seal the steps are the phial's own, 0.001 block for each.
        helper.assertTrue(near(ClayPhialRenderer.outlineZ() - ClayPhialRenderer.bodyFrontZ(), ClayPhialRenderer.LAYER_STEP),
                "Outside a seal the outline should be one step in front of the body");
        helper.assertTrue(near(ClayPhialRenderer.iconZ() - ClayPhialRenderer.bodyFrontZ(), 2 * ClayPhialRenderer.LAYER_STEP),
                "Outside a seal the icon should be two steps in front of the body");
        helper.succeed();
    }

    /**
     * The shift grid is off only inside the scope of a seal's extraction, and the scopes nest and restore.
     */
    public static void shiftViewIsOffOnlyInsideItsScope(GameTestHelper helper) {
        helper.assertTrue(!ClayPhialRenderer.shiftViewSuppressed(), "The shift grid should be on outside a seal's extraction");
        boolean inside = ClayPhialRenderer.withoutShiftView(ClayPhialRenderer::shiftViewSuppressed);
        helper.assertTrue(inside, "The shift grid should be off inside a seal's extraction");
        boolean nested = ClayPhialRenderer.withoutShiftView(() -> ClayPhialRenderer.withoutShiftView(ClayPhialRenderer::shiftViewSuppressed));
        helper.assertTrue(nested, "The shift grid should stay off in a nested scope");
        helper.assertTrue(!ClayPhialRenderer.shiftViewSuppressed(), "The shift grid should be on again after the scope");
        helper.succeed();
    }

    private static void checkLayout(GameTestHelper helper, int count, boolean more) {
        String name = count + " icon(s)" + (more ? " with the more mark" : "");
        float size = SealIcons.size(count);
        float[][] boxes = new float[count][];
        for (int index = 0; index < count; index++) {
            float x = SealIcons.iconX(count, index);
            boxes[index] = new float[]{x - size / 2, x + size / 2, SealIcons.ICON_Y - size / 2, SealIcons.ICON_Y + size / 2};
            float[] box = boxes[index];
            helper.assertTrue(box[0] >= SealIcons.RECESS_MIN + MARGIN - EPSILON && box[1] <= SealIcons.RECESS_MAX - MARGIN + EPSILON
                            && box[2] >= SealIcons.RECESS_MIN + MARGIN - EPSILON && box[3] <= SealIcons.RECESS_MAX - MARGIN + EPSILON,
                    name + ": icon " + index + " should sit a quarter pixel inside the recess, it spans x " + box[0] + " to " + box[1] + " and y "
                            + box[2] + " to " + box[3]);
        }
        if (count == 2) {
            // The boxes' left edges are 4 apart, and each box is size wide: the gap is what is left between them.
            float gap = Math.abs(boxes[0][0] - boxes[1][0]) - size;
            helper.assertTrue(gap >= 0.5F - EPSILON, name + ": the icons should have a gap of at least half a pixel, it is " + gap);
        }
        if (more) {
            for (int index = 0; index < count; index++) {
                helper.assertTrue(separated(boxes[index], MORE, MARGIN),
                        name + ": icon " + index + " should be a quarter pixel clear of the more mark");
            }
        }
    }

    private static void checkDepth(GameTestHelper helper, String name, float depthBlocks, float footprint, float size, boolean expectUnflattened) {
        float natural = SealIcons.naturalDepth(depthBlocks, footprint, size);
        float flatten = SealIcons.flatten(natural);
        float depth = natural * flatten;
        helper.assertTrue(depth <= SealIcons.MAX_DEPTH + EPSILON, name + ": the depth should be at most " + SealIcons.MAX_DEPTH + ", it is " + depth);
        if (expectUnflattened) {
            helper.assertTrue(flatten == 1.0F, name + ": a thin picture should keep its depth, its factor is " + flatten);
        }
        float back = SealIcons.centreZ(depth) + depth / 2;
        float front = SealIcons.centreZ(depth) - depth / 2;
        helper.assertTrue(near(back, SealIcons.BACK_Z), name + ": the back should sit at " + SealIcons.BACK_Z + ", it is at " + back);
        helper.assertTrue(front >= SealIcons.RIM_Z + 0.04F, name + ": the front should be behind the rim, it is at " + front);
        helper.assertTrue(back <= SealIcons.FLOOR_Z - 0.02F, name + ": the back should be in front of the recess floor, it is at " + back);
    }

    private static void checkPhialLayers(GameTestHelper helper, float size, float footprint) {
        String name = "phial, " + (size == SealIcons.SINGLE_SIZE ? "one icon" : "two icons");
        float scale = SealIcons.scale(size, footprint);
        float natural = SealIcons.naturalDepth(GENERATED_DEPTH_BLOCKS, footprint, size);
        float flatten = SealIcons.flatten(natural);
        float depth = natural * flatten;
        float layer = ClayPhialRenderer.layerScaleFor(scale * flatten);

        PoseStack stack = new PoseStack();
        SealIcons.place(stack, Direction.NORTH, SealIcons.SINGLE_X, SealIcons.ICON_Y, SealIcons.centreZ(depth), scale, flatten);
        Matrix4f pose = stack.last().pose();

        float[] layers = new float[2];
        ClayPhialRenderer.withLayerScale(layer, () -> {
            layers[0] = ClayPhialRenderer.outlineZ();
            layers[1] = ClayPhialRenderer.iconZ();
        });
        float body = worldZ(pose, ClayPhialRenderer.bodyFrontZ());
        float outline = worldZ(pose, layers[0]);
        float icon = worldZ(pose, layers[1]);
        float minGap = ClayPhialRenderer.MIN_LAYER_GAP * 16.0F;

        helper.assertTrue(outline - body >= minGap - EPSILON, name + ": the outline should be " + minGap + " pixels in front of the body, it is "
                + (outline - body));
        helper.assertTrue(icon - outline >= minGap - EPSILON, name + ": the icon should be " + minGap + " pixels in front of the outline, it is "
                + (icon - outline));
        helper.assertTrue(icon <= SealIcons.FLOOR_Z - 0.02F, name + ": the icon should stay in front of the recess floor, it is at " + icon);
        helper.assertTrue(body >= SealIcons.RIM_Z + 0.04F && body <= SealIcons.BACK_Z + EPSILON,
                name + ": the body front should sit between the rim and the back, it is at " + body);
    }

    private static void checkFlatFacing(GameTestHelper helper, Direction facing, float size, float scale, float flatten, float depth) {
        PoseStack stack = new PoseStack();
        SealIcons.place(stack, facing, SealIcons.SINGLE_X, SealIcons.ICON_Y, SealIcons.centreZ(depth), scale, flatten);
        Matrix4f pose = stack.last().pose();
        Matrix3f normal = stack.last().normal();
        String name = facing.getName();

        Vector3f centre = point(pose, 0.0F, 0.0F, 0.0F);
        Vector3f topLeft = point(pose, -0.5F, 0.5F, 0.0F);
        Vector3f topRight = point(pose, 0.5F, 0.5F, 0.0F);
        Vector3f bottomRight = point(pose, 0.5F, -0.5F, 0.0F);
        float edge = size / 16.0F;
        helper.assertTrue(near(topLeft.distance(topRight), edge) && near(topRight.distance(bottomRight), edge),
                name + ": the picture should be " + size + " pixels on each side, its edges are " + topLeft.distance(topRight) * 16.0F + " and "
                        + topRight.distance(bottomRight) * 16.0F + " pixels");

        // The depth of the picture is its flattened depth: its front and back are that far apart.
        Vector3f front = point(pose, 0.5F, 0.5F, -0.5F / 16.0F);
        Vector3f back = point(pose, 0.5F, 0.5F, 0.5F / 16.0F);
        helper.assertTrue(near(front.distance(back) * 16.0F, depth), name + ": the picture should be " + depth + " pixels deep, it is "
                + front.distance(back) * 16.0F);

        // The picture's front is the item's -Z face, and it must face out of the seal, not show its back.
        Vector3f out = new Vector3f(facing.getStepX(), facing.getStepY(), facing.getStepZ());
        Vector3f pictureFront = new Vector3f(0.0F, 0.0F, -1.0F).mul(normal);
        helper.assertTrue(pictureFront.distance(out) < 1.0E-3F, name + ": the picture's front should face out, its normal is " + pictureFront + ", expected " + out);

        // Not mirrored: the picture's x and y axes, crossed, point against its front, as they do for an upright picture seen from outside.
        Vector3f xAxis = point(pose, 1.0F, 0.0F, 0.0F).sub(centre);
        Vector3f yAxis = point(pose, 0.0F, 1.0F, 0.0F).sub(centre);
        Vector3f cross = xAxis.cross(yAxis, new Vector3f()).normalize();
        helper.assertTrue(cross.dot(pictureFront) < -0.999F, name + ": the picture should not be mirrored");

        // The picture sits at the back of the block's outside by the depth the north-facing seal gives it, on every facing.
        float expectedDepth = -(SealIcons.centreZ(depth) / 16.0F - 0.5F);
        float offset = new Vector3f(centre).sub(0.5F, 0.5F, 0.5F).dot(out);
        helper.assertTrue(near(offset, expectedDepth), name + ": the picture should be " + expectedDepth + " blocks from the block's centre along its facing, it is "
                + offset);
    }

    /**
     * @return the extents of a block's GUI picture, as {@code {footprint, depth}} in blocks, with the sizes in order: the footprint is the larger
     * of its width and height in the picture, and the depth is along the view. Computed from the block's GUI transform, the rotation 30, 225, 0
     * and the scale 0.625 of the block model.
     */
    private static float[] blockGuiExtents() {
        Matrix4f transform = new Matrix4f()
                .rotate(new Quaternionf().rotationXYZ((float) Math.toRadians(30.0), (float) Math.toRadians(225.0), 0.0F))
                .scale(0.625F)
                .translate(-0.5F, -0.5F, -0.5F);
        float minX = Float.MAX_VALUE;
        float minY = Float.MAX_VALUE;
        float minZ = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        float maxZ = -Float.MAX_VALUE;
        for (int corner = 0; corner < 8; corner++) {
            Vector3f point = new Vector3f(corner & 1, (corner >> 1) & 1, (corner >> 2) & 1).mulPosition(transform);
            minX = Math.min(minX, point.x);
            minY = Math.min(minY, point.y);
            minZ = Math.min(minZ, point.z);
            maxX = Math.max(maxX, point.x);
            maxY = Math.max(maxY, point.y);
            maxZ = Math.max(maxZ, point.z);
        }
        return new float[]{Math.max(maxX - minX, maxY - minY), 0.0F, maxZ - minZ};
    }

    /**
     * @return whether the box {@code {minX, maxX, minY, maxY}} lies clear of the other one by the gap, along one of the axes.
     */
    private static boolean separated(float[] box, float[] other, float gap) {
        return box[1] + gap <= other[0] || other[1] + gap <= box[0] || box[3] + gap <= other[2] || other[3] + gap <= box[2];
    }

    /**
     * @return the z of a point of the north-facing icon, in model pixels.
     */
    private static float worldZ(Matrix4f pose, float localZ) {
        return point(pose, 0.0F, 0.0F, localZ).z * 16.0F;
    }

    private static Vector3f point(Matrix4f pose, float x, float y, float z) {
        return new Vector3f(x, y, z).mulPosition(pose);
    }

    private static boolean near(float a, float b) {
        return Math.abs(a - b) < EPSILON;
    }
}
