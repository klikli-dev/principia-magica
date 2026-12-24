// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.Config;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;

/**
 * The rules of the workshop parts. A part's kind belongs to its linked position, see {@link PartKind}: a block is a part only when it is linked,
 * and an unlinked block is an ordinary block for the stylus, the storage and the golems, whatever its class.
 * <p>
 * A block may be marked as a machine when it is in the {@link #MACHINE_ALLOWED} block tag, is not in the {@link #MACHINE_DENIED} tag, and exposes an
 * item capability. So an allowed block with no items (or a chest, which is denied) is refused with a message. Parts are never a golem's storage
 * container: linking code and the auto-link defaults skip them, see {@link ContainerAccess#isWorkshopPart}.
 */
public final class WorkshopParts {

    /**
     * The blocks that may be marked as machines: the furnace family and the drying slab. Data packs may add blocks here.
     */
    public static final TagKey<Block> MACHINE_ALLOWED = TagKey.create(Registries.BLOCK, PrincipiaMagica.loc("workshop_machine"));

    /**
     * The blocks that are never marked as machines, even if the allowed tag names them: storage containers such as chests and barrels, and the
     * blocks that move items on their own.
     */
    public static final TagKey<Block> MACHINE_DENIED = TagKey.create(Registries.BLOCK, PrincipiaMagica.loc("workshop_machine_denied"));

    private WorkshopParts() {
    }

    /**
     * @return whether the block is of a type that may be linked as a part: a tablet shelf, or a block the machine tags allow. The type alone decides
     * nothing about a position: a block is linked only with {@link #kindOf}, and only if the position has an item capability for a machine.
     */
    public static boolean isLinkableType(BlockState state) {
        return state.getBlock() instanceof TabletShelfBlock || isMachineType(state);
    }

    /**
     * @return whether the block is denied as a machine: a container of the storage kind, or a block that moves items on its own
     */
    public static boolean isDenied(BlockState state) {
        return state.is(MACHINE_DENIED);
    }

    /**
     * @return whether the block is of a type the machine tags allow, and not deny
     */
    public static boolean isMachineType(BlockState state) {
        return state.is(MACHINE_ALLOWED) && !state.is(MACHINE_DENIED);
    }

    /**
     * @return the kind of part a position would be linked as, now: a shelf for a tablet shelf, a machine for a block that {@link #canMark}. Empty for any
     * other block. Never loads a chunk.
     */
    public static Optional<PartKind> kindOf(ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) {
            return Optional.empty();
        }

        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof TabletShelfBlock) {
            return Optional.of(PartKind.SHELF);
        }
        return canMark(level, pos) ? Optional.of(PartKind.MACHINE) : Optional.empty();
    }

    /**
     * @return whether the block at the position may be marked as a machine: its type is an allowed machine type, and it exposes an item capability,
     * so the golems can put items in and take them out. Never loads a chunk.
     */
    public static boolean canMark(ServerLevel level, BlockPos pos) {
        return level.hasChunkAt(pos) && isMachineType(level.getBlockState(pos)) && ContainerAccess.hasItemCapability(level, pos);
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
