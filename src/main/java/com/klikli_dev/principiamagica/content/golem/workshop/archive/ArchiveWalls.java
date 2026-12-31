// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.archive;

import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.ChunkTicketLevelUpdatedEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * The server-side rules of formed archive walls in the world. Walls are recomputed only when an archive block is placed or removed,
 * never on a tick scan. A wall is identified by its index block, whose block entity stores its shape; each slate stores a
 * {@link ArchiveWallRef}. A position in an unloaded chunk makes a wall unavailable, not broken.
 */
public final class ArchiveWalls {

    /**
     * How a stored wall relates to the blocks currently loaded in the world.
     */
    public enum Availability {
        /**
         * Every block of the wall is loaded and still a formed archive block of the wall's facing.
         */
        VALID,
        /**
         * At least one block of the wall lies in an unloaded chunk: the wall is unavailable, not broken.
         */
        UNAVAILABLE,
        /**
         * All blocks are loaded, but at least one is gone, replaced, unformed or no longer agrees with the wall's shape.
         */
        BROKEN
    }

    /**
     * Walls whose blocks span an unloaded chunk and that still need to be reconciled when the chunks load. The wall itself carries its
     * index, facing and shape, so no chunk has to be loaded to remember it.
     */
    private static final Map<ServerLevel, Map<BlockPos, ArchiveWall>> PENDING = new WeakHashMap<>();

    /**
     * Indexes whose active state could not be fully judged because the index or a slate of its wall was unloaded. They are looked at again
     * when a chunk becomes loaded.
     */
    private static final Map<ServerLevel, Set<BlockPos>> PENDING_ACTIVE = new WeakHashMap<>();

    private ArchiveWalls() {
    }

    /**
     * A wall block was placed (or replaced by an archive block of another kind or facing): repair any stale broken wall it completes,
     * grow an adjacent formed wall first, then form a new wall from the unformed blocks around the placed block.
     */
    public static void placed(ServerLevel level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof ArchiveBlock)) {
            return;
        }
        reconcilePending(level);
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        Direction right = facing.getCounterClockWise();

        // Deterministic order: lower index positions first, so two walls that could both take a block agree on which does
        Map<BlockPos, ArchiveWall> nearby = collectNearbyWalls(level, pos, facing);
        reconcileNearby(level, nearby.values());
        nearby = collectNearbyWalls(level, pos, facing);
        List<ArchiveWall> walls = new ArrayList<>(nearby.values());
        walls.sort(Comparator.comparing(ArchiveWall::index));
        for (ArchiveWall wall : walls) {
            growWall(level, wall);
        }

        formInArea(level, facing, pos, -(ArchiveStructure.MAX_WIDTH - 1), -(ArchiveStructure.MAX_HEIGHT - 1),
                ArchiveStructure.MAX_WIDTH - 1, ArchiveStructure.MAX_HEIGHT - 1, 0, 0);
    }

    private static Map<BlockPos, ArchiveWall> collectNearbyWalls(ServerLevel level, BlockPos pos, Direction facing) {
        Direction right = facing.getCounterClockWise();
        Map<BlockPos, ArchiveWall> nearby = new LinkedHashMap<>();
        for (int dy = -(ArchiveStructure.MAX_HEIGHT - 1); dy <= ArchiveStructure.MAX_HEIGHT - 1; dy++) {
            for (int dx = -(ArchiveStructure.MAX_WIDTH - 1); dx <= ArchiveStructure.MAX_WIDTH - 1; dx++) {
                BlockPos probe = pos.relative(right, dx).above(dy);
                if (!level.isLoaded(probe)) {
                    continue;
                }
                BlockState probeState = level.getBlockState(probe);
                if (!ArchiveBlock.isArchive(probeState, facing) || !probeState.getValue(ArchiveBlock.FORMED)) {
                    continue;
                }
                wallFromBlock(level, probe, probeState).ifPresent(wall -> nearby.putIfAbsent(wall.index(), wall));
            }
        }
        return nearby;
    }

    /**
     * Repairs a broken wall whose places are all loaded and queues one that spans an unloaded chunk.
     */
    private static void reconcileNearby(ServerLevel level, Iterable<ArchiveWall> walls) {
        for (ArchiveWall wall : walls) {
            reconcileOrQueue(level, wall);
        }
    }

    /**
     * An archive block was removed: dissolve the formed wall it belonged to, recompute the remaining blocks and notify productions
     * whose slates are no longer in a formed wall. If another part of the wall is unloaded, the wall is remembered and reconciled when
     * the chunks load again.
     */
    public static void removed(ServerLevel level, BlockPos pos, BlockState oldState) {
        if (!(oldState.getBlock() instanceof ArchiveBlock) || !oldState.getValue(ArchiveBlock.FORMED)) {
            return;
        }
        Optional<ArchiveWall> found = wallContainingRemoved(level, pos, oldState);
        if (found.isEmpty()) {
            return;
        }
        ArchiveWall oldWall = found.get();
        // If another part of the wall is unloaded, remember it and reconcile when the chunks load instead of loading them now
        for (BlockPos block : oldWall.allBlocks()) {
            if (!block.equals(pos) && !level.isLoaded(block)) {
                queue(level, oldWall);
                return;
            }
        }
        loseWall(level, oldWall, pos);
    }

    private static void loseWall(ServerLevel level, ArchiveWall oldWall, @Nullable BlockPos removedPos) {
        List<BlockPos> oldSlates = new ArrayList<>(oldWall.slatePositions());
        if (removedPos != null) {
            oldSlates.remove(removedPos);
        }
        clearWall(level, oldWall, removedPos);

        BlockPos origin = oldWall.origin();
        List<ArchiveWall> formed = formInArea(level, oldWall.facing(), origin,
                -(ArchiveStructure.MAX_WIDTH - 1), -(ArchiveStructure.MAX_HEIGHT - 1),
                oldWall.width() - 1 + ArchiveStructure.MAX_WIDTH - 1, oldWall.height() - 1 + ArchiveStructure.MAX_HEIGHT - 1,
                null, null);

        Set<BlockPos> stillFormed = new HashSet<>();
        for (ArchiveWall wall : formed) {
            stillFormed.addAll(wall.slatePositions());
        }
        List<BlockPos> unformed = new ArrayList<>();
        for (BlockPos slatePos : oldSlates) {
            if (stillFormed.contains(slatePos) || !level.isLoaded(slatePos)) {
                continue;
            }
            if (level.getBlockEntity(slatePos) instanceof ArchiveSlateBlockEntity slate && slate.owner().isPresent()) {
                unformed.add(slatePos);
            }
        }
        if (!unformed.isEmpty()) {
            Productions.archiveBlocksUnformed(level, unformed);
        }
    }

    private static void queue(ServerLevel level, ArchiveWall wall) {
        PENDING.computeIfAbsent(level, ignored -> new HashMap<>()).put(wall.index(), wall);
    }

    private static void queueActive(ServerLevel level, BlockPos index) {
        PENDING_ACTIVE.computeIfAbsent(level, ignored -> new HashSet<>()).add(index.immutable());
    }

    /**
     * Reconciles a formed wall when its chunks load or a block next to it is placed. Never loads a chunk: a wall that still has an
     * unloaded block stays pending.
     */
    public static void reconcileOrQueue(ServerLevel level, ArchiveWall wall) {
        Availability availability = availability(level, wall);
        if (availability == Availability.VALID) {
            return;
        }
        if (availability == Availability.UNAVAILABLE) {
            queue(level, wall);
            return;
        }
        // A different valid wall may already stand at the index: leave it alone
        Optional<ArchiveWall> current = wallAtIndex(level, wall.index());
        if (current.isPresent() && availability(level, current.get()) == Availability.VALID) {
            return;
        }
        loseWall(level, wall, null);
    }

    private static void reconcilePending(ServerLevel level) {
        Map<BlockPos, ArchiveWall> pending = PENDING.get(level);
        if (pending == null || pending.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<BlockPos, ArchiveWall>> iterator = pending.entrySet().iterator();
        while (iterator.hasNext()) {
            ArchiveWall wall = iterator.next().getValue();
            if (!wall.allBlocks().stream().allMatch(level::isLoaded)) {
                continue;
            }
            iterator.remove();
            reconcileOrQueue(level, wall);
        }
        if (pending.isEmpty()) {
            PENDING.remove(level);
        }
    }

    private static void reconcileActive(ServerLevel level) {
        Set<BlockPos> pending = PENDING_ACTIVE.get(level);
        if (pending == null || pending.isEmpty()) {
            return;
        }
        for (BlockPos index : List.copyOf(pending)) {
            refreshActive(level, index);
        }
        if (pending.isEmpty()) {
            PENDING_ACTIVE.remove(level);
        }
    }

    private static void reconcileLoaded(ServerLevel level) {
        reconcilePending(level);
        reconcileActive(level);
    }

    /**
     * A chunk loaded: reconcile the remembered walls whose blocks are now all loaded and the index active states that were waiting for it.
     * No wall is scanned per tick and no chunk is loaded here.
     */
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level) {
            reconcileLoaded(level);
        }
    }

    /**
     * A chunk was promoted back to full (for example a border chunk next to a loaded chunk): it is accessible again without firing a
     * chunk load event, so reconcile once its full chunk future is ready. The work is not done inside the ticket event, because the
     * chunk futures are only promoted after the ticket levels changed.
     */
    public static void onTicketLevel(ChunkTicketLevelUpdatedEvent event) {
        ServerLevel level = event.getLevel();
        if (!ChunkLevel.fullStatus(event.getNewTicketLevel()).isOrAfter(FullChunkStatus.FULL)
                || ChunkLevel.fullStatus(event.getOldTicketLevel()).isOrAfter(FullChunkStatus.FULL)) {
            return;
        }
        if (!PENDING.containsKey(level) && !PENDING_ACTIVE.containsKey(level)) {
            return;
        }
        ChunkHolder holder = event.getChunkHolder();
        if (holder == null) {
            return;
        }
        level.getServer().schedule(new TickTask(level.getServer().getTickCount(), () -> {
            if (!PENDING.containsKey(level) && !PENDING_ACTIVE.containsKey(level)) {
                return;
            }
            holder.getFullChunkFuture().whenComplete((result, error) ->
                    level.getServer().execute(() -> reconcileLoaded(level)));
        }));
    }

    private static boolean growWall(ServerLevel level, ArchiveWall wall) {
        for (BlockPos block : wall.allBlocks()) {
            if (!level.isLoaded(block)) {
                return false;
            }
        }
        BlockPos origin = wall.origin();
        Set<BlockPos> own = new HashSet<>(wall.allBlocks());
        ArchiveStructure.Grid grid = grid(level, wall.facing(), origin, own);
        ArchiveStructure.Rect current = new ArchiveStructure.Rect(0, 0, wall.width(), wall.height());
        int minX = -(ArchiveStructure.MAX_WIDTH - 1);
        int minY = -(ArchiveStructure.MAX_HEIGHT - 1);
        int maxX = wall.width() - 1 + ArchiveStructure.MAX_WIDTH - 1;
        int maxY = wall.height() - 1 + ArchiveStructure.MAX_HEIGHT - 1;
        Optional<ArchiveStructure.Fit> grown = ArchiveStructure.grow(grid, current, minX, minY, maxX, maxY);
        if (grown.isEmpty()) {
            return false;
        }
        ArchiveStructure.Fit fit = grown.get();
        ArchiveStructure.Rect rect = fit.rect().orElseThrow();
        ArchiveWall grownWall = new ArchiveWall(wall.index(), wall.facing(),
                new ArchiveWallShape(rect.width(), rect.height(), fit.indexX(), fit.indexY()));
        applyWall(level, grownWall);
        return true;
    }

    /**
     * Forms valid walls from the unformed archive blocks in the local area. The largest valid rectangle wins; after each one forms it is
     * excluded as another wall's block, so touching walls form separately.
     */
    private static List<ArchiveWall> formInArea(ServerLevel level, Direction facing, BlockPos origin, int minX, int minY, int maxX, int maxY,
                                                Integer requireX, Integer requireY) {
        List<ArchiveWall> formed = new ArrayList<>();
        for (int guard = 0; guard < ArchiveStructure.MAX_WIDTH * ArchiveStructure.MAX_HEIGHT; guard++) {
            ArchiveStructure.Grid grid = grid(level, facing, origin, Set.of());
            Optional<ArchiveStructure.Fit> found = requireX != null && requireY != null
                    ? ArchiveStructure.formationContaining(grid, minX, minY, maxX, maxY, requireX, requireY)
                    : ArchiveStructure.formation(grid, minX, minY, maxX, maxY);
            if (found.isEmpty()) {
                break;
            }
            ArchiveStructure.Fit fit = found.get();
            ArchiveStructure.Rect rect = fit.rect().orElseThrow();
            BlockPos index = localPos(origin, facing, rect.minX() + fit.indexX(), rect.minY() + fit.indexY());
            ArchiveWall wall = new ArchiveWall(index, facing, new ArchiveWallShape(rect.width(), rect.height(), fit.indexX(), fit.indexY()));
            applyWall(level, wall);
            formed.add(wall);
            // A wall only forms once; the placed block is now owned, so no second wall needs to contain it
            if (requireX != null) {
                break;
            }
        }
        return formed;
    }

    private static ArchiveStructure.Grid grid(ServerLevel level, Direction facing, BlockPos origin, Set<BlockPos> ownWall) {
        Direction right = facing.getCounterClockWise();
        return (x, y) -> {
            BlockPos pos = origin.relative(right, x).above(y);
            if (!level.isLoaded(pos)) {
                return ArchiveStructure.Cell.EMPTY;
            }
            BlockState state = level.getBlockState(pos);
            if (!ArchiveBlock.isArchive(state, facing)) {
                return ArchiveStructure.Cell.EMPTY;
            }
            boolean index = state.getBlock() instanceof ArchiveIndexBlock;
            if (state.getValue(ArchiveBlock.FORMED)) {
                if (ownWall.contains(pos)) {
                    return index ? ArchiveStructure.Cell.INDEX : ArchiveStructure.Cell.SLATE;
                }
                return ArchiveStructure.Cell.OTHER_WALL;
            }
            return index ? ArchiveStructure.Cell.INDEX : ArchiveStructure.Cell.SLATE;
        };
    }

    private static BlockPos localPos(BlockPos origin, Direction facing, int x, int y) {
        return origin.relative(facing.getCounterClockWise(), x).above(y);
    }

    private static void applyWall(ServerLevel level, ArchiveWall wall) {
        for (BlockPos pos : wall.allBlocks()) {
            if (!level.isLoaded(pos)) {
                continue;
            }
            BlockState current = level.getBlockState(pos);
            if (!ArchiveBlock.isArchive(current, wall.facing())) {
                continue;
            }
            int x = wall.localX(pos);
            int y = wall.localY(pos);
            boolean left = x == 0;
            boolean right = x == wall.width() - 1;
            boolean top = y == wall.height() - 1;
            boolean bottom = y == 0;
            BlockState formed = ArchiveBlock.withForm(current, true, left, right, top, bottom);
            if (pos.equals(wall.index())) {
                if (level.getBlockEntity(pos) instanceof ArchiveIndexBlockEntity index) {
                    index.setShape(Optional.of(wall.shape()));
                }
            } else if (level.getBlockEntity(pos) instanceof ArchiveSlateBlockEntity slate) {
                slate.setWall(Optional.of(new ArchiveWallRef(wall.index(), wall.shape())));
            }
            setStateQuietly(level, pos, formed);
        }
        refreshActive(level, wall.index());
    }

    private static void clearWall(ServerLevel level, ArchiveWall wall, BlockPos removedPos) {
        for (BlockPos pos : wall.allBlocks()) {
            if (pos.equals(removedPos) || !level.isLoaded(pos)) {
                continue;
            }
            BlockState current = level.getBlockState(pos);
            if (!ArchiveBlock.isArchive(current, wall.facing())) {
                continue;
            }
            BlockState cleared = ArchiveBlock.withForm(current, false, false, false, false, false);
            if (pos.equals(wall.index())) {
                if (level.getBlockEntity(pos) instanceof ArchiveIndexBlockEntity index) {
                    index.setShape(Optional.empty());
                }
                cleared = cleared.setValue(ArchiveIndexBlock.ACTIVE, false);
            } else if (level.getBlockEntity(pos) instanceof ArchiveSlateBlockEntity slate) {
                slate.setWall(Optional.empty());
            }
            setStateQuietly(level, pos, cleared);
        }
    }

    private static void setStateQuietly(ServerLevel level, BlockPos pos, BlockState state) {
        BlockState current = level.getBlockState(pos);
        if (current != state && current.getBlock() == state.getBlock()) {
            level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    /**
     * @return the formed wall the block at the position belongs to, if the position is a formed archive block of its facing. For a slate
     * this works from the slate's own wall reference, so the index chunk need not be loaded.
     */
    public static Optional<ArchiveWall> formedWall(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return Optional.empty();
        }
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ArchiveBlock) || !state.getValue(ArchiveBlock.FORMED)) {
            return Optional.empty();
        }
        return wallFromFormedState(level, pos, state);
    }

    private static Optional<ArchiveWall> wallFromBlock(ServerLevel level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof ArchiveBlock) || !state.getValue(ArchiveBlock.FORMED)) {
            return Optional.empty();
        }
        return wallFromFormedState(level, pos, state);
    }

    private static Optional<ArchiveWall> wallFromFormedState(ServerLevel level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        if (state.getBlock() instanceof ArchiveIndexBlock) {
            if (!(level.getBlockEntity(pos) instanceof ArchiveIndexBlockEntity index) || index.shape().isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(new ArchiveWall(pos, facing, index.shape().get()));
        }
        if (!(level.getBlockEntity(pos) instanceof ArchiveSlateBlockEntity slate) || slate.wall().isEmpty()) {
            return Optional.empty();
        }
        ArchiveWallRef ref = slate.wall().get();
        return Optional.of(new ArchiveWall(ref.index(), facing, ref.shape()));
    }

    /**
     * At a given index position: the formed wall it is the index of, if the index block is there and formed.
     */
    public static Optional<ArchiveWall> wallAtIndex(ServerLevel level, BlockPos indexPos) {
        if (!level.isLoaded(indexPos)) {
            return Optional.empty();
        }
        BlockState state = level.getBlockState(indexPos);
        if (!(state.getBlock() instanceof ArchiveIndexBlock) || !state.getValue(ArchiveBlock.FORMED)) {
            return Optional.empty();
        }
        if (!(level.getBlockEntity(indexPos) instanceof ArchiveIndexBlockEntity index) || index.shape().isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new ArchiveWall(indexPos, state.getValue(BlockStateProperties.HORIZONTAL_FACING), index.shape().get()));
    }

    private static Optional<ArchiveWall> wallContainingRemoved(ServerLevel level, BlockPos pos, BlockState oldState) {
        Direction facing = oldState.getValue(BlockStateProperties.HORIZONTAL_FACING);
        Direction right = facing.getCounterClockWise();
        List<ArchiveWall> candidates = new ArrayList<>();
        for (int dy = -(ArchiveStructure.MAX_HEIGHT - 1); dy <= ArchiveStructure.MAX_HEIGHT - 1; dy++) {
            for (int dx = -(ArchiveStructure.MAX_WIDTH - 1); dx <= ArchiveStructure.MAX_WIDTH - 1; dx++) {
                if (dx == 0 && dy == 0) {
                    continue;
                }
                BlockPos probe = pos.relative(right, dx).above(dy);
                if (!level.isLoaded(probe)) {
                    continue;
                }
                BlockState state = level.getBlockState(probe);
                if (!ArchiveBlock.isArchive(state, facing) || !state.getValue(ArchiveBlock.FORMED)) {
                    continue;
                }
                wallFromBlock(level, probe, state).ifPresent(wall -> {
                    if (wall.facing() == facing && wall.contains(pos)) {
                        candidates.add(wall);
                    }
                });
            }
        }
        if (candidates.isEmpty()) {
            return Optional.empty();
        }
        candidates.sort(Comparator.comparing(ArchiveWall::index));
        return Optional.of(candidates.getFirst());
    }

    /**
     * Checks a stored wall against the loaded world.
     */
    public static Availability availability(ServerLevel level, ArchiveWall wall) {
        for (BlockPos pos : wall.allBlocks()) {
            if (!level.isLoaded(pos)) {
                return Availability.UNAVAILABLE;
            }
        }
        for (BlockPos pos : wall.allBlocks()) {
            BlockState state = level.getBlockState(pos);
            if (!ArchiveBlock.isArchive(state, wall.facing()) || !state.getValue(ArchiveBlock.FORMED)) {
                return Availability.BROKEN;
            }
            if (pos.equals(wall.index())) {
                if (!(state.getBlock() instanceof ArchiveIndexBlock)
                        || !(level.getBlockEntity(pos) instanceof ArchiveIndexBlockEntity index)
                        || index.shape().filter(shape -> shape.equals(wall.shape())).isEmpty()) {
                    return Availability.BROKEN;
                }
            } else {
                if (!(state.getBlock() instanceof ArchiveSlateBlock)
                        || !(level.getBlockEntity(pos) instanceof ArchiveSlateBlockEntity slate)
                        || slate.wall().filter(ref -> ref.index().equals(wall.index()) && ref.shape().equals(wall.shape())).isEmpty()) {
                    return Availability.BROKEN;
                }
            }
        }
        return Availability.VALID;
    }

    /**
     * Buttons the index's glow and dial state: active while any slate of its formed wall has an owning order. While a slate of the wall is
     * unloaded the current active state is kept, since the missing slate may belong to an order.
     */
    public static void refreshActive(ServerLevel level, BlockPos indexPos) {
        if (!level.isLoaded(indexPos)) {
            queueActive(level, indexPos);
            return;
        }
        BlockState state = level.getBlockState(indexPos);
        if (!(state.getBlock() instanceof ArchiveIndexBlock)) {
            Set<BlockPos> pending = PENDING_ACTIVE.get(level);
            if (pending != null) {
                pending.remove(indexPos);
            }
            return;
        }
        boolean active = false;
        boolean unseen = false;
        if (level.getBlockEntity(indexPos) instanceof ArchiveIndexBlockEntity index && index.shape().isPresent()) {
            ArchiveWall wall = new ArchiveWall(indexPos, state.getValue(BlockStateProperties.HORIZONTAL_FACING), index.shape().get());
            for (BlockPos slatePos : wall.slatePositions()) {
                if (!level.isLoaded(slatePos)) {
                    unseen = true;
                    continue;
                }
                if (level.getBlockEntity(slatePos) instanceof ArchiveSlateBlockEntity slate && slate.owner().isPresent()) {
                    active = true;
                    break;
                }
            }
        }
        if (unseen && !active) {
            active = state.getValue(ArchiveIndexBlock.ACTIVE);
        }
        if (unseen) {
            queueActive(level, indexPos);
        } else {
            Set<BlockPos> pending = PENDING_ACTIVE.get(level);
            if (pending != null) {
                pending.remove(indexPos);
            }
        }
        if (state.getValue(ArchiveIndexBlock.ACTIVE) != active) {
            // Only the state and client update change: neighbour shape updates could load an unloaded wall chunk
            level.setBlock(indexPos, state.setValue(ArchiveIndexBlock.ACTIVE, active),
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    /**
     * @return the comparator signal at the index: the share of the wall's slate slots that hold items
     */
    public static int comparatorSignal(Level level, BlockPos indexPos) {
        if (!(level.getBlockEntity(indexPos) instanceof ArchiveIndexBlockEntity index) || index.shape().isEmpty()) {
            return 0;
        }
        BlockState state = level.getBlockState(indexPos);
        if (!(state.getBlock() instanceof ArchiveIndexBlock)) {
            return 0;
        }
        ArchiveWall wall = new ArchiveWall(indexPos, state.getValue(BlockStateProperties.HORIZONTAL_FACING), index.shape().get());
        int used = 0;
        for (BlockPos slatePos : wall.slatePositions()) {
            if (level.isLoaded(slatePos) && level.getBlockEntity(slatePos) instanceof ArchiveSlateBlockEntity slate) {
                used += slate.usedSlots();
            }
        }
        return ArchiveContents.comparatorSignal(used, wall.slots());
    }

    /**
     * @return the lines a right-click on the index with an empty hand tells
     */
    public static List<Component> describe(ServerLevel level, BlockPos indexPos) {
        List<Component> lines = new ArrayList<>();
        Optional<ArchiveWall> wall = wallAtIndex(level, indexPos);
        if (wall.isEmpty()) {
            lines.add(Component.translatable("gui.principiamagica.archive.unformed." + reasonKey(reasonAt(level, indexPos))));
            return lines;
        }
        ArchiveWall formed = wall.get();
        lines.add(Component.translatable("gui.principiamagica.archive.size", formed.width(), formed.height()));
        int used = 0;
        int orders = 0;
        Set<UUID> owners = new HashSet<>();
        for (BlockPos slatePos : formed.slatePositions()) {
            if (level.isLoaded(slatePos) && level.getBlockEntity(slatePos) instanceof ArchiveSlateBlockEntity slate) {
                used += slate.usedSlots();
                slate.owner().ifPresent(owners::add);
            }
        }
        orders = owners.size();
        lines.add(Component.translatable("gui.principiamagica.archive.used", used, formed.slots()));
        lines.add(orders > 0 ? Component.translatable("gui.principiamagica.archive.orders", orders)
                : Component.translatable("gui.principiamagica.archive.no_orders"));
        return lines;
    }

    /**
     * @return the reason the archive block at the position is not formed. A formed block reports {@link ArchiveStructure.Reason#NONE}.
     */
    public static ArchiveStructure.Reason reasonAt(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return ArchiveStructure.Reason.NEEDS_RECTANGLE;
        }
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ArchiveBlock)) {
            return ArchiveStructure.Reason.NONE;
        }
        Optional<ArchiveWall> formed = formedWall(level, pos);
        if (formed.isPresent()) {
            if (availability(level, formed.get()) != Availability.BROKEN) {
                return ArchiveStructure.Reason.NONE;
            }
            // A stale broken wall still has its formed blocks: judge the group of its own positions, so a missing block is a hole and a
            // missing index is reported as such instead of claiming the wall is fine
            ArchiveWall wall = formed.get();
            ArchiveStructure.Grid grid = grid(level, wall.facing(), wall.origin(), new HashSet<>(wall.allBlocks()));
            return ArchiveStructure.reason(grid, wall.localX(pos), wall.localY(pos));
        }
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        ArchiveStructure.Grid grid = grid(level, facing, pos, Set.of());
        return ArchiveStructure.reason(grid, 0, 0);
    }

    /**
     * @return the language key suffix of a refusal reason
     */
    public static String reasonKey(ArchiveStructure.Reason reason) {
        return switch (reason) {
            case TOO_LARGE -> "too_large";
            case ONLY_ONE_INDEX -> "only_one_index";
            case NEEDS_RECTANGLE, NONE -> "needs_rectangle";
        };
    }

    /**
     * @return the loaded slates of the wall that are owned by the order, as one vessel, or empty if the wall is not valid or the order
     * owns no slate in it
     */
    public static Optional<ArchiveVessel> vesselOf(ServerLevel level, ArchiveWall wall, UUID order) {
        if (availability(level, wall) != Availability.VALID) {
            return Optional.empty();
        }
        List<ArchiveSlateBlockEntity> slates = new ArrayList<>();
        for (BlockPos pos : wall.slatePositions()) {
            if (level.getBlockEntity(pos) instanceof ArchiveSlateBlockEntity slate && slate.owner().filter(order::equals).isPresent()) {
                slates.add(slate);
            }
        }
        return slates.isEmpty() ? Optional.empty() : Optional.of(new ArchiveVessel(slates));
    }

    /**
     * @return the slates of the wall that no order owns and that hold no items, in the wall's deterministic order, or empty if the wall
     * is not valid or partly unloaded
     */
    public static List<BlockPos> freeSlates(ServerLevel level, ArchiveWall wall) {
        if (availability(level, wall) != Availability.VALID) {
            return List.of();
        }
        List<BlockPos> free = new ArrayList<>();
        for (BlockPos pos : wall.slatePositions()) {
            if (level.getBlockEntity(pos) instanceof ArchiveSlateBlockEntity slate && slate.owner().isEmpty() && slate.used() == 0) {
                free.add(pos);
            }
        }
        return List.copyOf(free);
    }

    /**
     * @return all slates of the wall that are loaded, in the wall's deterministic order
     */
    public static List<BlockPos> loadedSlates(ServerLevel level, ArchiveWall wall) {
        List<BlockPos> slates = new ArrayList<>();
        for (BlockPos pos : wall.slatePositions()) {
            if (level.isLoaded(pos)) {
                slates.add(pos);
            }
        }
        return List.copyOf(slates);
    }
}
