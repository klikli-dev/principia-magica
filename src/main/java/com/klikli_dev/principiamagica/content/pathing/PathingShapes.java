// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.pathing;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Decides which blocks mobs can walk into, by their collision shape.
 * <p>
 * Vanilla treats every block that is not a full cube as open ground, so a vase or a jar looks like floor that mobs can stand in. A block whose
 * collision rises above the step height is solid for them instead. Such blocks must not be pathable on land or in air, and they are not stand
 * cells for golems. Blocks whose collision stays within the step height are unchanged, so mobs can still walk up onto slabs and similar blocks.
 */
public final class PathingShapes {
    /**
     * Vanilla's default step height, the height a mob or golem steps onto without jumping.
     */
    public static final double STEP_HEIGHT = 0.6;

    private PathingShapes() {
    }

    /**
     * @return true if the collision of the state rises above the step height. Uses the state alone, so it can be called from the
     * {@code isPathfindable} override of a block, which has no level.
     */
    public static boolean isTallerThanStep(BlockState state) {
        return isTallerThanStep(state, EmptyBlockGetter.INSTANCE, BlockPos.ZERO, STEP_HEIGHT);
    }

    /**
     * @return true if the collision of the block at pos rises above the step height. The state of the block in the level is used, so a block
     * that is only tall in some states is judged by the state it is in.
     */
    public static boolean isTallerThanStep(BlockState state, BlockGetter level, BlockPos pos, double stepHeight) {
        VoxelShape shape = state.getCollisionShape(level, pos);
        return !shape.isEmpty() && shape.max(Direction.Axis.Y) > stepHeight;
    }
}
