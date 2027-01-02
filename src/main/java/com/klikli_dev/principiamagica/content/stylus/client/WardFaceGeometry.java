// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.client;

import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared full-cube face geometry of the Warding lens: the hit decal and the persistent warded-block frames both sit
 * on the 1x1x1 block cube at the same offsets, inset and axes so every warded block renders like a full block and the
 * seal is never stretched or cropped.
 */
public final class WardFaceGeometry {

    public static final double DECAL_OFFSET = 0.004;
    public static final double OUTLINE_OFFSET = 0.006;
    public static final double RIPPLE_OFFSET = 0.008;
    public static final double FACE_INSET = 0.012;
    public static final double FULL_FACE_SPAN = 1.0 - 2.0 * FACE_INSET;
    /**
     * Widest ribbon whose half width still stays inside the inset face outline.
     */
    public static final float OUTLINE_MAX_WIDTH = (float) (2.0 * FACE_INSET - 0.0005);

    private static final double EPS = 1.0E-6;
    private static final AABB FULL_BOX = new AABB(0.0, 0.0, 0.0, 1.0, 1.0, 1.0);
    private static final Vec3[] NORTH_AXES = {new Vec3(-1.0, 0.0, 0.0), new Vec3(0.0, 1.0, 0.0)};
    private static final Vec3[] SOUTH_AXES = {new Vec3(1.0, 0.0, 0.0), new Vec3(0.0, 1.0, 0.0)};
    private static final Vec3[] EAST_AXES = {new Vec3(0.0, 0.0, -1.0), new Vec3(0.0, 1.0, 0.0)};
    private static final Vec3[] WEST_AXES = {new Vec3(0.0, 0.0, 1.0), new Vec3(0.0, 1.0, 0.0)};
    private static final Vec3[] UP_AXES = {new Vec3(1.0, 0.0, 0.0), new Vec3(0.0, 0.0, -1.0)};
    private static final Vec3[] DOWN_AXES = {new Vec3(1.0, 0.0, 0.0), new Vec3(0.0, 0.0, 1.0)};
    private static final FacePatch[] LOCAL_FULL_PATCHES = buildLocalFullPatches();
    private static final double[][] FULL_FACE_CORNERS = buildFullFaceCorners();

    private WardFaceGeometry() {
    }

    public record FacePatch(Vec3 normal, Vec3 uAxis, Vec3 vAxis, Vec3 centre, float halfU, float halfV,
                            double centreU, double centreV, double minU, double maxU, double minV, double maxV) {
    }

    private static FacePatch[] buildLocalFullPatches() {
        FacePatch[] patches = new FacePatch[6];
        for (Direction face : Direction.values()) {
            Vec3[] axes = faceAxes(face);
            Vec3 uAxis = axes[0];
            Vec3 vAxis = axes[1];
            double plane = planeOf(FULL_BOX, face);
            double[] projectionU = project(FULL_BOX, uAxis);
            double[] projectionV = project(FULL_BOX, vAxis);
            Vec3 centre = fullFaceCentre(plane, face);
            patches[face.ordinal()] = new FacePatch(
                    new Vec3(face.getStepX(), face.getStepY(), face.getStepZ()),
                    uAxis, vAxis, centre, 0.5F, 0.5F,
                    (projectionU[0] + projectionU[1]) * 0.5,
                    (projectionV[0] + projectionV[1]) * 0.5,
                    projectionU[0], projectionU[1], projectionV[0], projectionV[1]);
        }
        return patches;
    }

    private static double[][] buildFullFaceCorners() {
        double[][] corners = new double[6][12];
        for (Direction face : Direction.values()) {
            int index = face.ordinal();
            FacePatch patch = LOCAL_FULL_PATCHES[index];
            double minU = patch.minU + FACE_INSET;
            double maxU = patch.maxU - FACE_INSET;
            double minV = patch.minV + FACE_INSET;
            double maxV = patch.maxV - FACE_INSET;
            Vec3 p00 = patchPoint(patch, minU, minV, OUTLINE_OFFSET);
            Vec3 p10 = patchPoint(patch, maxU, minV, OUTLINE_OFFSET);
            Vec3 p11 = patchPoint(patch, maxU, maxV, OUTLINE_OFFSET);
            Vec3 p01 = patchPoint(patch, minU, maxV, OUTLINE_OFFSET);
            corners[index] = new double[]{
                    p00.x, p00.y, p00.z,
                    p10.x, p10.y, p10.z,
                    p11.x, p11.y, p11.z,
                    p01.x, p01.y, p01.z
            };
        }
        return corners;
    }

    /**
     * Returns the precomputed outline corners for a full 1x1x1 cube face relative to the block origin,
     * as 12 doubles (p00, p10, p11, p01).
     */
    public static double[] fullFaceCorners(Direction face) {
        return FULL_FACE_CORNERS[face.ordinal()];
    }

    /**
     * Returns the full 1x1x1 cube face patch at {@code pos} for {@code face}.
     */
    public static FacePatch fullFacePatch(BlockPos pos, Direction face) {
        FacePatch local = LOCAL_FULL_PATCHES[face.ordinal()];
        Vec3 centre = new Vec3(pos.getX() + local.centre.x, pos.getY() + local.centre.y, pos.getZ() + local.centre.z);
        return new FacePatch(local.normal, local.uAxis, local.vAxis, centre, local.halfU, local.halfV,
                local.centreU, local.centreV, local.minU, local.maxU, local.minV, local.maxV);
    }

    /**
     * Determines whether a full-cube face toward {@code face} should be drawn, given the neighbour at
     * {@code neighborPos}. Hidden when the neighbour is another warded block (its cube fills the adjacent cell) or
     * when the neighbour's collision shape covers the entire shared boundary face, matching how a full block renders.
     */
    public static boolean isFullFaceVisible(BlockGetter level, BlockPos neighborPos, BlockState neighborState,
                                            boolean neighborWarded, Direction face) {
        if (WardedBlocksData.isWardClearingState(neighborState)) {
            return true;
        }
        if (neighborWarded || neighborState.isCollisionShapeFullBlock(level, neighborPos)) {
            return false;
        }
        FacePatch patch = LOCAL_FULL_PATCHES[face.ordinal()];
        List<double[]> covering = coveringRects(level, neighborPos, neighborState, face);
        return !rectCovered(patch.minU, patch.maxU, patch.minV, patch.maxV, covering);
    }

    private static Vec3 fullFaceCentre(double plane, Direction face) {
        return switch (face.getAxis()) {
            case X -> new Vec3(plane, 0.5, 0.5);
            case Y -> new Vec3(0.5, plane, 0.5);
            case Z -> new Vec3(0.5, 0.5, plane);
        };
    }

    private static double planeOf(AABB box, Direction face) {
        return switch (face.getAxis()) {
            case X -> face.getStepX() > 0 ? box.maxX : box.minX;
            case Y -> face.getStepY() > 0 ? box.maxY : box.minY;
            case Z -> face.getStepZ() > 0 ? box.maxZ : box.minZ;
        };
    }

    private static double minAxis(AABB box, Direction.Axis axis) {
        return switch (axis) {
            case X -> box.minX;
            case Y -> box.minY;
            case Z -> box.minZ;
        };
    }

    private static double maxAxis(AABB box, Direction.Axis axis) {
        return switch (axis) {
            case X -> box.maxX;
            case Y -> box.maxY;
            case Z -> box.maxZ;
        };
    }

    /**
     * @return the texture right and up axes for a face, unmirrored and upright when viewed from outside the block.
     */
    public static Vec3[] faceAxes(Direction face) {
        return switch (face) {
            case NORTH -> NORTH_AXES;
            case SOUTH -> SOUTH_AXES;
            case EAST -> EAST_AXES;
            case WEST -> WEST_AXES;
            case UP -> UP_AXES;
            case DOWN -> DOWN_AXES;
        };
    }

    public static Vec3 patchPoint(FacePatch patch, double u, double v, double offset) {
        return patch.centre
                .add(patch.uAxis.scale(u - patch.centreU))
                .add(patch.vAxis.scale(v - patch.centreV))
                .add(patch.normal.scale(offset));
    }

    public static double[] project(AABB box, Vec3 axis) {
        double centre = (box.minX + box.maxX) * 0.5 * axis.x
                + (box.minY + box.maxY) * 0.5 * axis.y
                + (box.minZ + box.maxZ) * 0.5 * axis.z;
        double half = (box.maxX - box.minX) * 0.5 * Math.abs(axis.x)
                + (box.maxY - box.minY) * 0.5 * Math.abs(axis.y)
                + (box.maxZ - box.minZ) * 0.5 * Math.abs(axis.z);
        return new double[]{centre - half, centre + half};
    }

    /**
     * Projects the neighbour shape boxes that touch the shared boundary onto the face plane, as rectangles
     * {minU, maxU, minV, maxV} ready for {@link #rectCovered}.
     */
    public static List<double[]> coveringRects(BlockGetter level, BlockPos neighborPos, BlockState neighborState,
                                               Direction face) {
        List<AABB> boxes = neighborState.getShape(level, neighborPos).toAabbs();
        List<double[]> rects = new ArrayList<>();
        if (boxes.isEmpty()) {
            return rects;
        }
        Vec3[] axes = faceAxes(face);
        Vec3 uAxis = axes[0];
        Vec3 vAxis = axes[1];
        boolean positive = face.getStepX() + face.getStepY() + face.getStepZ() > 0;
        for (AABB box : boxes) {
            boolean touchesBoundary = positive
                    ? minAxis(box, face.getAxis()) <= EPS
                    : maxAxis(box, face.getAxis()) >= 1.0 - EPS;
            if (!touchesBoundary) {
                continue;
            }
            double[] projectionU = project(box, uAxis);
            double[] projectionV = project(box, vAxis);
            rects.add(new double[]{projectionU[0], projectionU[1], projectionV[0], projectionV[1]});
        }
        return rects;
    }

    /**
     * @return whether the rectangle [minU, maxU] x [minV, maxV] is fully covered by the union of the given rectangles
     */
    public static boolean rectCovered(double minU, double maxU, double minV, double maxV, List<double[]> rects) {
        if (rects.isEmpty()) {
            return false;
        }
        List<double[]> uncovered = new ArrayList<>();
        uncovered.add(new double[]{minU, maxU, minV, maxV});
        List<double[]> next = new ArrayList<>();
        for (double[] cover : rects) {
            next.clear();
            for (double[] rect : uncovered) {
                subtract(cover, rect, next);
            }
            uncovered.clear();
            uncovered.addAll(next);
            if (uncovered.isEmpty()) {
                return true;
            }
        }
        return uncovered.isEmpty();
    }

    private static void subtract(double[] cover, double[] rect, List<double[]> out) {
        double ix0 = Math.max(rect[0], cover[0]);
        double ix1 = Math.min(rect[1], cover[1]);
        double iy0 = Math.max(rect[2], cover[2]);
        double iy1 = Math.min(rect[3], cover[3]);
        if (ix0 >= ix1 - EPS || iy0 >= iy1 - EPS) {
            out.add(rect);
            return;
        }
        if (rect[2] < iy0 - EPS) {
            out.add(new double[]{rect[0], rect[1], rect[2], iy0});
        }
        if (iy1 < rect[3] - EPS) {
            out.add(new double[]{rect[0], rect[1], iy1, rect[3]});
        }
        if (rect[0] < ix0 - EPS) {
            out.add(new double[]{rect[0], ix0, iy0, iy1});
        }
        if (ix1 < rect[1] - EPS) {
            out.add(new double[]{ix1, rect[1], iy0, iy1});
        }
    }
}
