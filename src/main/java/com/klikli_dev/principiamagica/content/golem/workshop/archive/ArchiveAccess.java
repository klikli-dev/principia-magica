// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.archive;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Golem access to an archive wall: a wall is used as a whole from the floor. A golem walks to a standable spot in front of a wall
 * column and can use every slate of the wall, also a top row four blocks high. Several columns give several spots, so golems take
 * different spots instead of crowding one.
 */
public final class ArchiveAccess {

    private static final int MAX_COLUMN_SCAN = ArchiveStructure.MAX_HEIGHT;

    private ArchiveAccess() {
    }

    /**
     * The standable spots in front of a formed wall, nearest to the golem first, ties by position. With {@code availableOnly} spots the
     * golem gave up or that another golem holds are left out.
     */
    public static List<BlockPos> spots(ServerLevel level, GolemEntity golem, ArchiveWall wall, boolean availableOnly) {
        Set<BlockPos> unique = new LinkedHashSet<>();
        for (BlockPos block : wall.allBlocks()) {
            BlockPos front = block.relative(wall.facing());
            if (isStandable(level, front)) {
                if (!availableOnly || MoveToAndInteract.isAvailable(level, golem, front)) {
                    unique.add(front);
                }
            }
        }
        List<BlockPos> spots = new ArrayList<>(unique);
        spots.sort(Comparator.comparingDouble((BlockPos pos) -> pos.distSqr(golem.blockPosition())).thenComparing(pos -> pos));
        return List.copyOf(spots);
    }

    /**
     * @return the standable spots in front of the wall, regardless of golem reservations, for reachability checks
     */
    public static List<BlockPos> standableSpots(ServerLevel level, GolemEntity golem, ArchiveWall wall) {
        return spots(level, golem, wall, false);
    }

    /**
     * @return a reachable standable spot in front of the wall, nearest to the golem, or empty when every spot is blocked
     */
    public static Optional<BlockPos> spot(ServerLevel level, GolemEntity golem, ArchiveWall wall) {
        return spots(level, golem, wall, true).stream().findFirst();
    }

    /**
     * @return the standable floor spots in front of a slate's column, scanning downward up to the wall's maximum height. Used for
     * returning items from a wall that may already be unformed.
     */
    public static List<BlockPos> returnSpots(ServerLevel level, GolemEntity golem, BlockPos slatePos, boolean availableOnly) {
        if (!level.isLoaded(slatePos)) {
            return List.of();
        }
        BlockState state = level.getBlockState(slatePos);
        if (!(state.getBlock() instanceof ArchiveBlock)) {
            return List.of();
        }
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        List<BlockPos> spots = new ArrayList<>();
        BlockPos front = slatePos.relative(facing);
        for (int drop = 0; drop <= MAX_COLUMN_SCAN; drop++) {
            BlockPos cell = front.below(drop);
            if (!isStandable(level, cell)) {
                continue;
            }
            if (availableOnly && !MoveToAndInteract.isAvailable(level, golem, cell)) {
                continue;
            }
            spots.add(cell);
        }
        spots.sort(Comparator.comparingDouble((BlockPos pos) -> pos.distSqr(golem.blockPosition())).thenComparing(pos -> pos));
        return List.copyOf(spots);
    }

    /**
     * @return whether the cell is an empty standing cell on a sturdy floor: not a container, mat, machine or other block placed in front of
     * the wall
     */
    private static boolean isStandable(Level level, BlockPos cell) {
        if (!level.isLoaded(cell) || !level.isLoaded(cell.above()) || !level.isLoaded(cell.below())) {
            return false;
        }
        BlockPos below = cell.below();
        return level.getBlockState(cell).isAir() && level.getBlockState(cell.above()).isAir()
                && level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    /**
     * @return whether the position is a stand spot in front of an archive block column
     */
    public static boolean isAccessSpot(Level level, BlockPos pos) {
        if (!isStandable(level, pos)) {
            return false;
        }
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            BlockPos column = pos.relative(facing.getOpposite());
            for (int above = 0; above <= MAX_COLUMN_SCAN; above++) {
                BlockPos block = column.above(above);
                if (!level.isLoaded(block)) {
                    continue;
                }
                BlockState state = level.getBlockState(block);
                if (ArchiveBlock.isArchive(state, facing)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * @return the archive blocks of the column whose front is the spot, bottom to top
     */
    public static List<BlockPos> archiveColumnInFront(Level level, BlockPos spot) {
        List<BlockPos> blocks = new ArrayList<>();
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            BlockPos column = spot.relative(facing.getOpposite());
            for (int above = 0; above <= MAX_COLUMN_SCAN; above++) {
                BlockPos block = column.above(above);
                if (!level.isLoaded(block)) {
                    continue;
                }
                BlockState state = level.getBlockState(block);
                if (ArchiveBlock.isArchive(state, facing) && !blocks.contains(block)) {
                    blocks.add(block);
                }
            }
        }
        return List.copyOf(blocks);
    }

    /**
     * @return the archive block to show as the item of a golem walk to the access spot
     */
    public static ItemStack displayItem(Level level, BlockPos spot) {
        List<BlockPos> column = archiveColumnInFront(level, spot);
        if (column.isEmpty()) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(level.getBlockState(column.getFirst()).getBlock().asItem());
    }

    /**
     * @return the wall a production owns slates in whose front column contains the access spot, deterministically the lowest index
     */
    public static Optional<ArchiveWall> wallFor(ServerLevel level, Production production, BlockPos spot) {
        List<ArchiveWall> candidates = new ArrayList<>();
        Set<BlockPos> seenWalls = new LinkedHashSet<>();
        for (BlockPos slatePos : production.slates()) {
            if (!level.isLoaded(slatePos)) {
                continue;
            }
            Optional<ArchiveWall> found = ArchiveWalls.formedWall(level, slatePos);
            if (found.isEmpty()) {
                continue;
            }
            ArchiveWall wall = found.get();
            if (!seenWalls.add(wall.index())) {
                continue;
            }
            boolean front = wall.allBlocks().stream().anyMatch(block -> block.relative(wall.facing()).equals(spot));
            if (front && ArchiveWalls.availability(level, wall) == ArchiveWalls.Availability.VALID) {
                candidates.add(wall);
            }
        }
        if (candidates.isEmpty()) {
            return Optional.empty();
        }
        candidates.sort(Comparator.comparing(ArchiveWall::index));
        return Optional.of(candidates.getFirst());
    }
}
