// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.ai.behaviour;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlock;
import com.klikli_dev.principiamagica.content.pathing.PathingShapes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

public final class ContainerAccess {

    private ContainerAccess() {
    }

    public static Optional<ContainerLink> linkAt(Workplace workplace, BlockPos pos, Predicate<ContainerRole> role) {
        return workplace.links().stream()
                .filter(link -> link.pos().equals(pos) && role.test(link.role()))
                .findFirst();
    }

    public static @Nullable ResourceHandler<ItemResource> itemHandler(ServerLevel level, ContainerLink link) {
        if (isWorkshopPart(level, link.pos())) {
            return null;
        }
        return level.getCapability(Capabilities.Item.BLOCK, link.pos(), link.side());
    }

    /**
     * @return whether the position is a workshop part: linked to a workshop of the level, as a machine or a shelf, or a tablet shelf block. A part
     * has an item capability for pipes, but it is never a container of the golems' storage, see {@link WorkshopParts}. The linked check is a set
     * lookup and never loads a chunk; an unlinked block that is no shelf is an ordinary container.
     */
    public static boolean isWorkshopPart(Level level, BlockPos pos) {
        if (level instanceof ServerLevel server && Workshops.of(server).isLinkedPart(server.dimension(), pos)) {
            return true;
        }
        return level.hasChunkAt(pos) && level.getBlockState(pos).getBlock() instanceof TabletShelfBlock;
    }

    /**
     * Whether a link counts as a usable container for the status checks. An unloaded position is not judged and counts as usable, the same
     * as the retained-link rule of the stylus pruning. The check never loads a chunk: a loaded position needs an item handler.
     */
    public static boolean isUsable(ServerLevel level, ContainerLink link) {
        return !level.isLoaded(link.pos()) || itemHandler(level, link) != null;
    }

    /**
     * @return whether the block at pos exposes an item handler on at least one side. A block that was broken or replaced has none.
     * A handler without a side cannot be linked, as links always query a side.
     */
    public static boolean hasItemCapability(Level level, BlockPos pos) {
        return usableSide(level, pos, null) != null;
    }

    /**
     * @return whether the block at pos exposes an item handler on at least one side, whatever links it. Unlike {@link #hasItemCapability} it does not
     * ask whether the block is a workshop part, as only the server knows the links; the capability itself is the same on both sides, so a client can ask.
     */
    public static boolean exposesItemCapability(Level level, BlockPos pos) {
        return resolveSide(null, side -> level.getCapability(Capabilities.Item.BLOCK, pos, side) != null) != null;
    }

    /**
     * @return the side a container link should query: the preferred side if it exposes an item handler, otherwise the first side that does
     * @see #resolveSide(Direction, Predicate)
     */
    public static @Nullable Direction usableSide(Level level, BlockPos pos, @Nullable Direction preferred) {
        if (isWorkshopPart(level, pos)) {
            return null;
        }
        return resolveSide(preferred, side -> level.getCapability(Capabilities.Item.BLOCK, pos, side) != null);
    }

    /**
     * Picks the side a container link queries. The preferred side (e.g. the face the stylus clicked) is kept if it is exposed, so
     * containers exposing all faces keep the clicked face. Otherwise the first exposed side in {@link Direction} order is used.
     *
     * @param preferred the side to prefer, or null for none
     * @param exposes   whether the container exposes an item handler on the side
     * @return the side to link, or null if no side is exposed
     */
    public static @Nullable Direction resolveSide(@Nullable Direction preferred, Predicate<Direction> exposes) {
        if (preferred != null && exposes.test(preferred)) {
            return preferred;
        }

        for (Direction side : Direction.values()) {
            if (exposes.test(side)) {
                return side;
            }
        }

        return null;
    }

    public static @Nullable Container containerAt(ServerLevel level, BlockPos pos) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        return blockEntity instanceof Container container ? container : null;
    }

    /**
     * How far below the container a golem can stand and still reach it. The golem reaches 2.5 blocks up or down from its feet to the
     * container's centre, and the container's centre is half a block above its floor, so a cell two blocks below the container is in reach.
     */
    private static final int MAX_STAND_DROP = 2;

    /**
     * A container is solid, so the pathfinder cannot end on it. The golem walks to a free cell beside it instead, and reaches the container from there.
     * The cell may be lower than the container, down to {@link #MAX_STAND_DROP}: a chest in the top row of a wall is reached from the floor in front of it.
     *
     * Sides the golem recently failed to walk to are skipped for a while, so the next walk takes another side.
     *
     * @return the walkable, available cell beside the container that is nearest to the golem, or the container itself if no side is free
     */
    public static BlockPos standBeside(ServerLevel level, GolemEntity golem, BlockPos container) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            for (int drop = 0; drop <= MAX_STAND_DROP; drop++) {
                BlockPos cell = container.relative(side).below(drop);
                if (!isStandable(level, golem, cell) || !MoveToAndInteract.isAvailable(level, golem, cell)) {
                    continue;
                }
                int back = golem.blockPosition().getY() - CLIMB;
                if (cell.getY() < back && !hasWayUp(level, golem, cell, back)) {
                    continue;
                }

                double distance = cell.distSqr(golem.blockPosition());
                if (distance < bestDistance) {
                    best = cell;
                    bestDistance = distance;
                }
            }
        }

        return best != null ? best : container;
    }

    /**
     * How many blocks up a golem gets with one step or jump.
     */
    private static final int CLIMB = 1;

    /**
     * The most cells looked at for a way up, see {@link #hasWayUp}. A space larger than this is taken to have one.
     */
    private static final int MAX_WAY_CELLS = 128;

    /**
     * Whether a golem that stands in the cell gets back up to the height, one block at a time: a golem drops further than it climbs, and must not walk
     * into a pit it stays in.
     */
    private static boolean hasWayUp(ServerLevel level, GolemEntity golem, BlockPos from, int height) {
        Deque<BlockPos> open = new ArrayDeque<>(List.of(from));
        Set<BlockPos> seen = new HashSet<>(open);
        while (!open.isEmpty()) {
            BlockPos cell = open.poll();
            if (cell.getY() >= height) {
                return true;
            }
            for (Direction side : Direction.Plane.HORIZONTAL) {
                for (int rise = -CLIMB; rise <= CLIMB; rise++) {
                    BlockPos next = cell.relative(side).above(rise);
                    if (!seen.contains(next) && isStandable(level, golem, next)) {
                        seen.add(next);
                        open.add(next);
                    }
                }
            }
            if (seen.size() > MAX_WAY_CELLS) {
                return true;
            }
        }
        return false;
    }

    /**
     * A cell the golem can stand in: open for the golem's body, with a sturdy floor, and no block in it that is taller than the golem can step.
     */
    private static boolean isStandable(ServerLevel level, GolemEntity golem, BlockPos cell) {
        BlockPos below = cell.below();
        return level.getBlockState(cell).isPathfindable(PathComputationType.LAND)
                && level.getBlockState(cell.above()).isPathfindable(PathComputationType.LAND)
                && level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)
                && !PathingShapes.isTallerThanStep(level.getBlockState(cell), level, cell, golem.maxUpStep());
    }
}
