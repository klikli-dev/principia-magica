// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.seal.client.SealIcons;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Checks where the seal's icons are placed, on every facing, with the same maths the renderer uses.
 */
public class SealIconGameTests {

    private static final float EPSILON = 1.0E-4F;
    /**
     * Half the thickness of an item's picture in its model: the extrusion runs from z 7.5 to 8.5 of 16 model pixels.
     */
    private static final float HALF_THICKNESS = 0.5F / 16.0F;
    /**
     * The recess of the seal in its north-facing model, in model pixels.
     */
    private static final float RECESS_MIN = 4.0F;
    private static final float RECESS_MAX = 12.0F;

    /**
     * The icon is a flat picture of the edge from {@link SealIcons#ICON_SIZE}, with its front facing out and not mirrored, on every facing. The
     * depth of the item is squashed to nothing, and the picture is in front of the plate's face.
     */
    public static void sealIconsAreFlatAndFaceOutOnEveryFacing(GameTestHelper helper) {
        float unit = SealIcons.scale(1.0F);
        helper.assertTrue(near(unit * 16.0F, SealIcons.ICON_SIZE), "A picture one block wide should be " + SealIcons.ICON_SIZE + " pixels, it is " + unit * 16.0F);
        helper.assertTrue(near(SealIcons.scale(0.5F), 2.0F * unit), "A picture half a block wide should be scaled up twice, it is " + SealIcons.scale(0.5F));

        for (Direction facing : Direction.Plane.HORIZONTAL) {
            checkFlatFacing(helper, facing, unit);
        }
        helper.succeed();
    }

    /**
     * The icons sit inside the recess on the north-facing seal, on the outside of the plate, for one and two icons.
     */
    public static void sealIconsSitInTheRecess(GameTestHelper helper) {
        float unit = SealIcons.scale(1.0F);
        for (int count = 1; count <= 2; count++) {
            for (int index = 0; index < count; index++) {
                float x = SealIcons.iconX(count, index);
                PoseStack stack = new PoseStack();
                SealIcons.place(stack, Direction.NORTH, x, SealIcons.ICON_Y, SealIcons.ICON_Z, unit);
                Vector3f centre = point(stack.last().pose(), 0.0F, 0.0F, 0.0F);
                Vector3f cornerLow = point(stack.last().pose(), -0.5F, -0.5F, 0.0F);
                Vector3f cornerHigh = point(stack.last().pose(), 0.5F, 0.5F, 0.0F);
                float left = cornerLow.x * 16.0F;
                float right = cornerHigh.x * 16.0F;
                float bottom = cornerLow.y * 16.0F;
                float top = cornerHigh.y * 16.0F;
                helper.assertTrue(left >= RECESS_MIN && right <= RECESS_MAX && bottom >= RECESS_MIN && top <= RECESS_MAX,
                        "Icon " + index + " of " + count + " should sit inside the recess, it spans x " + left + " to " + right + " and y "
                                + bottom + " to " + top);
                helper.assertTrue(near(centre.x * 16.0F, x) && near(centre.y * 16.0F, SealIcons.ICON_Y),
                        "Icon " + index + " of " + count + " should be centred at " + x + ", " + SealIcons.ICON_Y + ", it is at " + centre.x * 16.0F
                                + ", " + centre.y * 16.0F);
                helper.assertTrue(centre.z * 16.0F > 15.0F && centre.z * 16.0F < 15.5F,
                        "The icons should sit between the plate's face at 15 and the recess floor at 15.5, they sit at " + centre.z * 16.0F);
            }
        }
        helper.succeed();
    }

    private static void checkFlatFacing(GameTestHelper helper, Direction facing, float scale) {
        PoseStack stack = new PoseStack();
        SealIcons.place(stack, facing, SealIcons.SINGLE_X, SealIcons.ICON_Y, SealIcons.ICON_Z, scale);
        Matrix4f pose = stack.last().pose();
        Matrix3f normal = stack.last().normal();
        String name = facing.getName();

        Vector3f centre = point(pose, 0.0F, 0.0F, 0.0F);
        Vector3f topLeft = point(pose, -0.5F, 0.5F, 0.0F);
        Vector3f topRight = point(pose, 0.5F, 0.5F, 0.0F);
        Vector3f bottomRight = point(pose, 0.5F, -0.5F, 0.0F);
        float edge = SealIcons.ICON_SIZE / 16.0F;
        helper.assertTrue(near(topLeft.distance(topRight), edge) && near(topRight.distance(bottomRight), edge),
                name + ": the picture should be " + SealIcons.ICON_SIZE + " pixels on each side, its edges are " + topLeft.distance(topRight) + " and "
                        + topRight.distance(bottomRight) + " blocks");

        // The depth of the item is squashed: its front and back, a full thickness apart, end up almost on one plane.
        Vector3f front = point(pose, 0.5F, 0.5F, -HALF_THICKNESS);
        Vector3f back = point(pose, 0.5F, 0.5F, HALF_THICKNESS);
        helper.assertTrue(front.distance(back) < EPSILON, name + ": the picture should be flat, its front and back are " + front.distance(back) + " apart");

        // The picture's front is the item's -Z face, and it must face out of the seal, not show its back.
        Vector3f out = new Vector3f(facing.getStepX(), facing.getStepY(), facing.getStepZ());
        Vector3f pictureFront = new Vector3f(0.0F, 0.0F, -1.0F).mul(normal);
        helper.assertTrue(pictureFront.distance(out) < 1.0E-3F, name + ": the picture's front should face out, its normal is " + pictureFront + ", expected " + out);

        // Not mirrored: the picture's x and y axes, crossed, point against its front, as they do for an upright picture seen from outside.
        Vector3f xAxis = point(pose, 1.0F, 0.0F, 0.0F).sub(centre);
        Vector3f yAxis = point(pose, 0.0F, 1.0F, 0.0F).sub(centre);
        Vector3f cross = xAxis.cross(yAxis, new Vector3f()).normalize();
        helper.assertTrue(cross.dot(pictureFront) < -0.999F, name + ": the picture should not be mirrored");

        // The picture sits behind the outside of the block by the same distance as on the north facing, at the plate's face.
        float expectedDepth = -(SealIcons.ICON_Z / 16.0F - 0.5F);
        float depth = new Vector3f(centre).sub(0.5F, 0.5F, 0.5F).dot(out);
        helper.assertTrue(near(depth, expectedDepth), name + ": the picture should be " + expectedDepth + " blocks from the block's centre along its facing, it is " + depth);
    }

    private static Vector3f point(Matrix4f pose, float x, float y, float z) {
        return new Vector3f(x, y, z).mulPosition(pose);
    }

    private static boolean near(float a, float b) {
        return Math.abs(a - b) < EPSILON;
    }
}
