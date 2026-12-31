// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

/**
 * Builds the voxel shapes of the blocks modelled for north, turned clockwise to each horizontal facing, the way the blockstate rotations turn the
 * model. The boxes are given in sixteenths as x1, y1, z1, x2, y2, z2.
 */
public final class RotatedShapes {

    private RotatedShapes() {
    }

    /**
     * @param boxes the boxes of the north-facing model
     * @return the shape for each horizontal facing
     */
    public static Map<Direction, VoxelShape> horizontal(double[][] boxes) {
        Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape shape = Shapes.empty();
            for (double[] box : boxes) {
                shape = Shapes.or(shape, rotated(facing, box));
            }
            shapes.put(facing, shape);
        }
        return shapes;
    }

    public static VoxelShape rotated(Direction facing, double[] box) {
        double[] xs = {box[0], box[3]};
        double[] zs = {box[2], box[5]};
        double minX = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double minZ = Double.MAX_VALUE;
        double maxZ = -Double.MAX_VALUE;
        for (double x : xs) {
            for (double z : zs) {
                double[] point = turn(facing, x, z);
                minX = Math.min(minX, point[0]);
                maxX = Math.max(maxX, point[0]);
                minZ = Math.min(minZ, point[1]);
                maxZ = Math.max(maxZ, point[1]);
            }
        }
        return Block.box(minX, box[1], minZ, maxX, box[4], maxZ);
    }

    private static double[] turn(Direction facing, double x, double z) {
        return switch (facing) {
            case EAST -> new double[]{16 - z, x};
            case SOUTH -> new double[]{16 - x, 16 - z};
            case WEST -> new double[]{z, 16 - x};
            default -> new double[]{x, z};
        };
    }
}
