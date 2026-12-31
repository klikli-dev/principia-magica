// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.Config;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveIndexBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveStructure;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveWall;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveWalls;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.ScribalOrreryBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.mat.WorkMatBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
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
     * The blocks that may be marked as machines: the furnace family, the drying slab and the imbuing trough. Data packs may add blocks here.
     */
    public static final TagKey<Block> MACHINE_ALLOWED = TagKey.create(Registries.BLOCK, PrincipiaMagica.loc("workshop_machine"));

    /**
     * The blocks that are never marked as machines, even if the allowed tag names them: storage containers such as chests and barrels, and the
     * blocks that move items on their own.
     */
    public static final TagKey<Block> MACHINE_DENIED = TagKey.create(Registries.BLOCK, PrincipiaMagica.loc("workshop_machine_denied"));

    /**
     * The ticks between two looks at the same built part. Every built part is looked at once in each span of this many ticks, at a phase of its own,
     * see {@link WorkshopPartWatch}.
     */
    public static final int LOOK_TICKS = 20;

    private WorkshopParts() {
    }

    /**
     * @return whether the block is of a type that may be linked as a part by its type alone: a tablet shelf, or a block the machine tags allow. A
     * type is only a hint: a block is linked only with {@link #kindOf}, which also checks the position.
     */
    public static boolean isLinkableType(BlockState state) {
        return isBuiltPart(state) || isAllowed(state);
    }

    /**
     * @return whether the block is one of the workshop's own parts by its type: a tablet shelf, an archive wall block, a work mat or a
     * scribal orrery. These are linked by their type and never need an item capability, so the stylus treats them as parts without a
     * machine check.
     */
    public static boolean isBuiltPart(BlockState state) {
        Block block = state.getBlock();
        return block instanceof TabletShelfBlock || block instanceof ArchiveBlock || block instanceof WorkMatBlock || block instanceof ScribalOrreryBlock;
    }

    /**
     * The position a part is linked at. An archive wall is linked by its index: clicking any block of a formed wall resolves to that
     * wall's index; an unformed archive block resolves to itself so the click can say why it is not formed. Every other position is its own.
     *
     * @return the position of the part the click at the position is about. Never loads a chunk.
     */
    public static BlockPos linkPosition(ServerLevel level, BlockPos pos) {
        if (level.hasChunkAt(pos) && level.getBlockState(pos).getBlock() instanceof ArchiveBlock) {
            return ArchiveWalls.formedWall(level, pos).map(ArchiveWall::index).orElse(pos.immutable());
        }
        return pos.immutable();
    }

    /**
     * @return why an archive block is not part of a formed wall, or empty if it is formed or not an archive block
     */
    public static Optional<ArchiveStructure.Reason> archiveProblem(ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) {
            return Optional.empty();
        }
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ArchiveBlock)) {
            return Optional.empty();
        }
        Optional<ArchiveWall> wall = ArchiveWalls.formedWall(level, pos);
        if (wall.isPresent() && ArchiveWalls.availability(level, wall.get()) != ArchiveWalls.Availability.BROKEN) {
            return Optional.empty();
        }
        return Optional.of(ArchiveWalls.reasonAt(level, pos));
    }

    /**
     * @return whether the block is denied as a machine, whatever else it is: a storage container such as a chest or a barrel, or a block that moves
     * items on its own, such as a hopper
     */
    public static boolean isDenied(BlockState state) {
        return state.is(MACHINE_DENIED);
    }

    /**
     * @return whether the machine tags allow the block, and it is not denied. An allowed block is marked with a golem or with the board, see
     * {@link #markable}.
     */
    public static boolean isAllowed(BlockState state) {
        return state.is(MACHINE_ALLOWED) && !isDenied(state);
    }

    /**
     * The rule for marking a block as a machine, by the type of the block alone. Denied blocks never. An allowed block may be marked with a golem or
     * with the board. Any other block may be marked only with the board selected and no golem, so a modded chest that a golem links stays a normal
     * container link.
     *
     * @param viaBoard true if the click selects the workshop and no golem, see {@link #kindOf}
     * @return whether a block of the state may be marked this way. Does not check the item capability, see {@link #canMark}.
     */
    public static boolean markable(BlockState state, boolean viaBoard) {
        if (isDenied(state)) {
            return false;
        }
        return isAllowed(state) || viaBoard;
    }

    /**
     * @return the kind of part a position would be linked as, now: a shelf for a tablet shelf, a machine for a block that {@link #canMark}. Empty for any
     * other block. Never loads a chunk.
     *
     * @param viaBoard true if the click selects the workshop and no golem, see {@link #markable}
     */
    public static Optional<PartKind> kindOf(ServerLevel level, BlockPos pos, boolean viaBoard) {
        if (!level.hasChunkAt(pos)) {
            return Optional.empty();
        }

        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();
        if (block instanceof TabletShelfBlock) {
            return Optional.of(PartKind.SHELF);
        }
        if (block instanceof ArchiveBlock) {
            // An archive wall is linked by its index only; an unformed or broken block is no part of its own
            Optional<ArchiveWall> wall = block instanceof ArchiveIndexBlock ? ArchiveWalls.wallAtIndex(level, pos) : Optional.empty();
            return wall.isPresent() && ArchiveWalls.availability(level, wall.get()) != ArchiveWalls.Availability.BROKEN
                    ? Optional.of(PartKind.ARCHIVE) : Optional.empty();
        }
        if (block instanceof WorkMatBlock) {
            return Optional.of(PartKind.MAT);
        }
        if (block instanceof ScribalOrreryBlock) {
            return Optional.of(PartKind.ORRERY);
        }
        return canMark(level, pos, viaBoard) ? Optional.of(PartKind.MACHINE) : Optional.empty();
    }

    /**
     * @return whether the block at the position may be marked as a machine: {@link #markable} for its type, and it exposes an item capability, so the
     * golems can put items in and take them out. Never loads a chunk.
     *
     * @param viaBoard true if the click selects the workshop and no golem, see {@link #markable}
     */
    public static boolean canMark(ServerLevel level, BlockPos pos, boolean viaBoard) {
        return level.hasChunkAt(pos) && markable(level.getBlockState(pos), viaBoard) && ContainerAccess.hasItemCapability(level, pos);
    }

    /**
     * The tablet's rule for a block it is used on, the same on the client and the server: the block may be a machine by its type, see
     * {@link #markable}, it is not a tablet shelf, and it exposes an item capability. The workshop links are left out on purpose: a client does not
     * know them, and a machine that is already linked still takes a tablet's machine form. The stylus marking keeps its own check, see {@link #canMark}.
     *
     * @return whether a tablet used on the block takes the use and writes its machine
     */
    public static boolean canBeMachine(Level level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) {
            return false;
        }

        BlockState state = level.getBlockState(pos);
        return !(state.getBlock() instanceof TabletShelfBlock) && !(state.getBlock() instanceof ArchiveBlock)
                && markable(state, false) && ContainerAccess.exposesItemCapability(level, pos);
    }

    /**
     * @return whether the block is a block of the kind: a tablet shelf for a shelf, an archive index for an archive, a work mat for a
     * mat, a scribal orrery for an orrery. A machine is never judged by its type, see {@link #broken}.
     */
    public static boolean isOfKind(BlockState state, PartKind kind) {
        return switch (kind) {
            case SHELF -> state.getBlock() instanceof TabletShelfBlock;
            case ARCHIVE -> state.getBlock() instanceof ArchiveIndexBlock;
            case MAT -> state.getBlock() instanceof WorkMatBlock;
            case ORRERY -> state.getBlock() instanceof ScribalOrreryBlock;
            case MACHINE -> true;
        };
    }

    /**
     * A built part is broken when its position is in a loaded chunk and the block there is no block of its kind any more, see {@link #isOfKind}. An
     * unloaded position is never broken, and a machine is never broken here: a machine that went away only ends its batch, see
     * {@link MachineBatches#standing}.
     *
     * @return whether the part is broken, so it leaves its workshop. Never loads a chunk.
     */
    public static boolean broken(ServerLevel level, WorkshopPart part) {
        if (part.kind() == PartKind.MACHINE || !level.isLoaded(part.pos())) {
            return false;
        }
        return !isOfKind(level.getBlockState(part.pos()), part.kind());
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
