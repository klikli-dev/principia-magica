// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.archive;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.List;

/**
 * A formed archive wall in the world: its index position, the facing all its blocks share, and the wall's shape. Local column 0 is the
 * viewer's left, local row 0 is the bottom; x grows to the viewer's right along {@code facing.getCounterClockWise()} and y grows up.
 */
public record ArchiveWall(BlockPos index, Direction facing, ArchiveWallShape shape) {

    public ArchiveWall {
        index = index.immutable();
        if (!facing.getAxis().isHorizontal()) {
            throw new IllegalArgumentException("An archive wall faces horizontally, got " + facing);
        }
    }

    /**
     * @return the direction of increasing local x, the viewer's right
     */
    public Direction right() {
        return this.facing.getCounterClockWise();
    }

    /**
     * @return the world position of the block at local column x and row y, counted from the bottom-left
     */
    public BlockPos posAt(int x, int y) {
        return this.index.relative(this.right(), x - this.shape.indexX()).above(y - this.shape.indexY());
    }

    /**
     * @return the world position of the index block
     */
    public BlockPos index() {
        return this.index;
    }

    /**
     * @return the world position of the bottom-left corner block
     */
    public BlockPos origin() {
        return this.posAt(0, 0);
    }

    public int width() {
        return this.shape.width();
    }

    public int height() {
        return this.shape.height();
    }

    public int slateCount() {
        return this.shape.slateCount();
    }

    public int slots() {
        return this.shape.slots();
    }

    /**
     * @return whether the position is a block of this wall (same plane, facing implicit, inside the rectangle)
     */
    public boolean contains(BlockPos pos) {
        int dx = pos.getX() - this.index.getX();
        int dy = pos.getY() - this.index.getY();
        int dz = pos.getZ() - this.index.getZ();
        int forward = dx * this.facing.getStepX() + dz * this.facing.getStepZ();
        if (forward != 0) {
            return false;
        }
        int x = this.shape.indexX() + dx * this.right().getStepX() + dz * this.right().getStepZ();
        int y = this.shape.indexY() + dy;
        return x >= 0 && x < this.shape.width() && y >= 0 && y < this.shape.height();
    }

    public int localX(BlockPos pos) {
        int dx = pos.getX() - this.index.getX();
        int dz = pos.getZ() - this.index.getZ();
        return this.shape.indexX() + dx * this.right().getStepX() + dz * this.right().getStepZ();
    }

    public int localY(BlockPos pos) {
        return this.shape.indexY() + pos.getY() - this.index.getY();
    }

    /**
     * @return every block of the wall, in row-major order from the top row to the bottom, left to right, including the index
     */
    public List<BlockPos> allBlocks() {
        List<BlockPos> blocks = new ArrayList<>(this.shape.width() * this.shape.height());
        for (int y = this.shape.height() - 1; y >= 0; y--) {
            for (int x = 0; x < this.shape.width(); x++) {
                blocks.add(this.posAt(x, y));
            }
        }
        return List.copyOf(blocks);
    }

    /**
     * @return the slate positions of the wall in the same deterministic order as {@link #allBlocks()}, without the index
     */
    public List<BlockPos> slatePositions() {
        List<BlockPos> slates = new ArrayList<>(this.slateCount());
        for (int y = this.shape.height() - 1; y >= 0; y--) {
            for (int x = 0; x < this.shape.width(); x++) {
                BlockPos pos = this.posAt(x, y);
                if (!pos.equals(this.index)) {
                    slates.add(pos);
                }
            }
        }
        return List.copyOf(slates);
    }

    /**
     * @return the state with this wall's shape; used when growing or shrinking keeps the same index block
     */
    public ArchiveWall withShape(ArchiveWallShape newShape) {
        return new ArchiveWall(this.index, this.facing, newShape);
    }
}
