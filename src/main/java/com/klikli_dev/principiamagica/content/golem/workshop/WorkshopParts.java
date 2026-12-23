// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.Config;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;

/**
 * What kind of part a block is, and the rules every part follows. Parts are never a golem's storage container: linking code and the auto-link
 * defaults skip them, see {@link com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess#isWorkshopPart}.
 */
public final class WorkshopParts {

    private WorkshopParts() {
    }

    /**
     * @return the kind of part the block is, or empty if it is not a workshop part. A new kind is one more block class here.
     */
    public static Optional<PartKind> kindOf(BlockState state) {
        if (state.getBlock() instanceof TabletShelfBlock) {
            return Optional.of(PartKind.SHELF);
        }
        return Optional.empty();
    }

    /**
     * @return true if the block is a workshop part of any kind
     */
    public static boolean isPart(BlockState state) {
        return kindOf(state).isPresent();
    }

    /**
     * @return the most blocks a part may be from its board, in each direction, see {@link Config#WORKSHOP_PART_RANGE}
     */
    public static int range() {
        return Config.WORKSHOP_PART_RANGE.get();
    }

    /**
     * A part can be linked if it is within the range of the board: the same dimension is checked by the caller, here only the distance.
     *
     * @return true if the part is within {@link #range()} of the board on each axis
     */
    public static boolean inRange(BlockPos board, BlockPos part) {
        return Math.abs(board.getX() - part.getX()) <= range()
                && Math.abs(board.getY() - part.getY()) <= range()
                && Math.abs(board.getZ() - part.getZ()) <= range();
    }
}
