// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.shelf;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.OptionalInt;

/**
 * The placement of the tablets on a tablet shelf, in the model pixels of the north-facing {@code tablet_shelf.json} (sixteen to a block). The
 * shelf is its plate alone: each tablet is drawn by the renderer as its real item model, scaled down uniformly to fill the slot it used to
 * have in the multipart models. The placement is kept apart from the renderer so that the server can ask which slot a hit falls in, and the
 * tests can check it, without any client class.
 * <p>
 * The nine slots are a three by three grid, the first slot at the top right seen from the front: x centres 12.4, 8.0 and 3.6, y centres 12.8, 7.8
 * and 2.8, and every slot 3.6 pixels on a side. The slot centres are at z 11.0, in front of the boards at z 8.5 and between them: the rows at
 * y 11 to 14.6, 6 to 9.6 and 1 to 4.6 leave the upper board (y 10 to 11) and the lower board (y 5 to 6) clear. A generated item is a pixel deep,
 * so scaled to 3.6 pixels it spans z 10.8875 to 11.1125: it neither reaches a board nor z-fights with one.
 * <p>
 * A hit is judged on the tablets' plane, not on the front face of the plate: from above, a ray that meets the front face in one row can meet
 * the plane, three pixels deeper, in another row or in a gap. The client therefore projects the view ray onto the plane, see
 * {@link #projectToTabletPlane}, and the server re-checks that the hit it receives lies on the plane. The nine cells then cover the whole
 * opening (model x and y from 1 to 15) without gaps: a hit in the opening belongs to the nearest slot centre.
 */
public final class TabletShelfGeometry {

    /**
     * The edge of a slot, in model pixels: the size of the tablet models the multipart used.
     */
    public static final float SIZE = 3.6F;
    /**
     * The z of the slot centres, in model pixels: the middle of the old tablet models, from z 10.5 to 11.5.
     */
    public static final float CENTRE_Z = 11.0F;

    private static final float[] SLOT_X = {12.4F, 8.0F, 3.6F, 12.4F, 8.0F, 3.6F, 12.4F, 8.0F, 3.6F};
    private static final float[] SLOT_Y = {12.8F, 12.8F, 12.8F, 7.8F, 7.8F, 7.8F, 2.8F, 2.8F, 2.8F};

    /**
     * The opening of the shelf, in model pixels: the plate's sides, top and bottom lie inside model 0 to 1 and 15 to 16.
     */
    public static final float OPENING_MIN = 1.0F;
    public static final float OPENING_MAX = 15.0F;

    /**
     * How far, in blocks, a hit may sit from the tablets' plane and still count as lying on it.
     */
    private static final double PLANE_TOLERANCE = 0.02D;

    /**
     * The local coordinate of the front face of the plate along the facing axis, in blocks: the plate is eight pixels deep, its front at
     * eight pixels from the back of the block.
     */
    private static final double FRONT_LOCAL = 0.5D;

    private TabletShelfGeometry() {
    }

    /**
     * @return the x of the centre of the given slot, 0 to 8, in model pixels
     */
    public static float slotX(int slot) {
        return SLOT_X[slot];
    }

    /**
     * @return the y of the centre of the given slot, 0 to 8, in model pixels
     */
    public static float slotY(int slot) {
        return SLOT_Y[slot];
    }

    /**
     * @param footprint the width of the item's picture in its GUI display, in blocks. A generated item's picture is 1.
     * @return the scale of the item's model, which makes its picture {@link #SIZE} model pixels wide
     */
    public static float scale(float footprint) {
        return (SIZE / 16.0F) / positiveOr(footprint, 1.0F);
    }

    /**
     * @return the depth of the picture in model pixels, before scaling the model: the depth of the GUI display scaled as the picture is. A
     * generated item is a sixteenth of a block deep, so 0.225 pixels at {@link #SIZE}.
     */
    public static float depthPixels(float depthBlocks, float footprint) {
        return depthBlocks * SIZE / positiveOr(footprint, 1.0F);
    }

    /**
     * @return the local coordinate, in blocks, of the tablets' plane along the facing axis (z for north and south, x for east and west):
     * the slot centres at model z {@link #CENTRE_Z}, three pixels behind the front face
     */
    public static double tabletPlaneLocal(Direction facing) {
        return switch (facing) {
            case NORTH, WEST -> CENTRE_Z / 16.0D;
            default -> 1.0D - CENTRE_Z / 16.0D;
        };
    }

    /**
     * Continues the view ray, from {@code eye} through {@code hit}, to the tablets' plane, so the slot under the crosshair is the one the
     * player sees at the tablets' depth rather than the one under the hit on the plate's front face. Only a hit on the front face is
     * projected: a hit on a side, the back or the top is returned unchanged, and {@link #slotAt} then finds no slot in it. A ray parallel
     * to the plane, or one that would meet the plane behind the eye, is likewise returned unchanged.
     *
     * @param facing the facing of the shelf
     * @param eye    the eye position the ray starts from
     * @param hit    the hit location on the shelf, in world coordinates
     * @param pos    the position of the shelf
     * @return the hit continued to the tablets' plane, or {@code hit} itself when it is not a front-face hit
     */
    public static Vec3 projectToTabletPlane(Direction facing, Vec3 eye, Vec3 hit, BlockPos pos) {
        boolean alongZ = facing == Direction.NORTH || facing == Direction.SOUTH;
        double hitAxis = (alongZ ? hit.z : hit.x) - (alongZ ? pos.getZ() : pos.getX());
        if (Math.abs(hitAxis - FRONT_LOCAL) > 1.0E-4D) {
            return hit;
        }
        double plane = tabletPlaneLocal(facing);
        double eyeAxis = (alongZ ? eye.z : eye.x) - (alongZ ? pos.getZ() : pos.getX());
        Vec3 direction = hit.subtract(eye);
        double step = alongZ ? direction.z : direction.x;
        if (Math.abs(step) < 1.0E-9D) {
            return hit;
        }
        double t = (plane - eyeAxis) / step;
        if (t < 0.0D) {
            return hit;
        }
        return eye.add(direction.scale(t));
    }

    /**
     * The slot under a hit on the tablets' plane, if the hit lies in the shelf's opening: the model x runs along the front, from the
     * viewer's left to the right, so it follows the facing. The nine cells cover the whole opening without gaps, so a hit belongs to the
     * nearest slot centre; a hit off the plane (on the front face, a side, the back or the top) or outside the opening is no slot.
     *
     * @param facing the facing of the shelf
     * @param hit    the hit location, in world coordinates
     * @param pos    the position of the shelf
     * @return the slot, 0 to 8, or empty if the hit is not on the plane in the opening
     */
    public static OptionalInt slotAt(Direction facing, Vec3 hit, BlockPos pos) {
        double localX = hit.x - pos.getX();
        double localZ = hit.z - pos.getZ();
        double axisLocal = facing == Direction.NORTH || facing == Direction.SOUTH ? localZ : localX;
        if (Math.abs(axisLocal - tabletPlaneLocal(facing)) > PLANE_TOLERANCE) {
            return OptionalInt.empty();
        }
        double modelX = switch (facing) {
            case EAST -> (1.0D - localZ) * 16.0D;
            case SOUTH -> (1.0D - localX) * 16.0D;
            case WEST -> localZ * 16.0D;
            default -> localX * 16.0D;
        };
        double modelY = (hit.y - pos.getY()) * 16.0D;
        if (modelX < OPENING_MIN || modelX > OPENING_MAX || modelY < OPENING_MIN || modelY > OPENING_MAX) {
            return OptionalInt.empty();
        }
        int nearest = 0;
        double nearestDistance = Double.MAX_VALUE;
        for (int slot = 0; slot < 9; slot++) {
            double distance = Math.pow(modelX - slotX(slot), 2.0D) + Math.pow(modelY - slotY(slot), 2.0D);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = slot;
            }
        }
        return OptionalInt.of(nearest);
    }

    private static float positiveOr(float value, float fallback) {
        return value > 0.0F ? value : fallback;
    }
}
