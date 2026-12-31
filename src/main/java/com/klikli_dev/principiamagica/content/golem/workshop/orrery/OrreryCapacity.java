// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.orrery;

import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionLimits;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * The layout and capacity rules of a scribal orrery and the water clocks and astrolabe rings around it. The class is side-neutral and pure: it reads
 * block states through the given function, so the server scan and the client ghost preview use the same numbers and the same deterministic order.
 * <p>
 * The orrery counts water clocks and rings within {@link #HORIZONTAL_RANGE} blocks horizontally and from {@link #BELOW_RANGE} below to
 * {@link #ABOVE_RANGE} above it. An unloaded position (or a function returning null) counts nothing. A mirrored pair is two blocks of the same kind
 * at the same height whose horizontal offsets are point-mirrored through the orrery's vertical axis. The same water clock or ring is never paired
 * with itself on the axis.
 * <p>
 * Base capacity with an orrery is {@link #BASE_ORDERS} parallel order and plan depth {@link #BASE_DEPTH}. Each counted water clock, at most
 * {@link #MAX_CLOCKS}, gives one more parallel order; each ring gives one more depth; every mirrored pair of either kind gives one extra of its
 * kind. The owner's research caps the depth at {@link #RESEARCH_DEPTHS} (3, 5 or 8). Symmetry is only a bonus: it adds, it never subtracts.
 */
public final class OrreryCapacity {

    public static final int HORIZONTAL_RANGE = 4;
    public static final int BELOW_RANGE = 1;
    public static final int ABOVE_RANGE = 4;
    public static final int MAX_CLOCKS = 8;
    public static final int BASE_ORDERS = 1;
    public static final int BASE_DEPTH = 3;
    public static final int[] RESEARCH_DEPTHS = {3, 5, ProductionLimits.MAX_DEPTH};

    private OrreryCapacity() {
    }

    /**
     * The kind of block the orrery counts.
     */
    public enum Part {
        CLOCK,
        RING
    }

    /**
     * The kind of a block state, or null if the state is neither a water clock nor an astrolabe ring.
     */
    public static Part classify(BlockState state) {
        if (state == null) {
            return null;
        }
        if (state.getBlock() instanceof WaterClockBlock) {
            return Part.CLOCK;
        }
        if (state.getBlock() instanceof AstrolabeRingBlock) {
            return Part.RING;
        }
        return null;
    }

    /**
     * The blocks found around one orrery, with positions in a deterministic order: by height, then x, then z, relative to the orrery.
     *
     * @param clockPositions the water clock positions in range, sorted and immutable
     * @param ringPositions  the ring positions in range, sorted and immutable
     * @param clockPairs     the mirrored water clock pairs
     * @param ringPairs      the mirrored ring pairs
     */
    public record Scan(List<BlockPos> clockPositions, List<BlockPos> ringPositions, int clockPairs, int ringPairs) {

        public static final Scan EMPTY = new Scan(List.of(), List.of(), 0, 0);

        public Scan {
            clockPositions = List.copyOf(clockPositions);
            ringPositions = List.copyOf(ringPositions);
        }

        public int clocks() {
            return this.clockPositions.size();
        }

        public int rings() {
            return this.ringPositions.size();
        }

        public int mirroredPairs() {
            return this.clockPairs + this.ringPairs;
        }
    }

    /**
     * The capacity of one orrery with its scanned surroundings.
     *
     * @param orders        parallel orders
     * @param depth         plan depth after the research cap
     * @param uncappedDepth plan depth before the research cap
     * @param researchCap   the cap the owner's research sets
     * @param depthCapped   whether research lowered the depth
     * @param clocks        all water clocks in range
     * @param rings         all rings in range
     * @param clockPairs    mirrored water clock pairs
     * @param ringPairs     mirrored ring pairs
     */
    public record Result(int orders, int depth, int uncappedDepth, int researchCap, boolean depthCapped, int clocks, int rings, int clockPairs,
                         int ringPairs) {

        public int mirroredPairs() {
            return this.clockPairs + this.ringPairs;
        }

        public int countedClocks() {
            return Math.min(this.clocks, MAX_CLOCKS);
        }
    }

    /**
     * Scans the blocks around an orrery in a level. Only loaded positions are read, so the scan never loads a chunk.
     */
    public static Scan scan(Level level, BlockPos orrery) {
        return scan(orrery, pos -> level.isLoaded(pos) ? level.getBlockState(pos) : null);
    }

    /**
     * Scans the blocks around an orrery through the given state function. A null state is skipped as unloaded.
     *
     * @param orrery the absolute position of the orrery
     * @param states  the state at an absolute position, or null if it should not count
     */
    public static Scan scan(BlockPos orrery, Function<BlockPos, BlockState> states) {
        List<BlockPos> clocks = new ArrayList<>();
        List<BlockPos> rings = new ArrayList<>();
        Set<Long> clockOffsets = new LinkedHashSet<>();
        Set<Long> ringOffsets = new LinkedHashSet<>();
        for (int dy = -BELOW_RANGE; dy <= ABOVE_RANGE; dy++) {
            for (int dx = -HORIZONTAL_RANGE; dx <= HORIZONTAL_RANGE; dx++) {
                for (int dz = -HORIZONTAL_RANGE; dz <= HORIZONTAL_RANGE; dz++) {
                    BlockPos pos = orrery.offset(dx, dy, dz);
                    Part part = classify(states.apply(pos));
                    if (part == null) {
                        continue;
                    }
                    long offset = offsetKey(dx, dy, dz);
                    if (part == Part.CLOCK) {
                        clocks.add(pos.immutable());
                        clockOffsets.add(offset);
                    } else {
                        rings.add(pos.immutable());
                        ringOffsets.add(offset);
                    }
                }
            }
        }
        clocks.sort(relativeOrder(orrery));
        rings.sort(relativeOrder(orrery));
        return new Scan(clocks, rings, pairs(clockOffsets), pairs(ringOffsets));
    }

    /**
     * @return whether a position is within the range an orrery counts
     */
    public static boolean isInRange(BlockPos orrery, BlockPos pos) {
        int dx = pos.getX() - orrery.getX();
        int dy = pos.getY() - orrery.getY();
        int dz = pos.getZ() - orrery.getZ();
        return Math.abs(dx) <= HORIZONTAL_RANGE && Math.abs(dz) <= HORIZONTAL_RANGE && dy >= -BELOW_RANGE && dy <= ABOVE_RANGE;
    }

    /**
     * Adds a hypothetical water clock or ring to a scan without reading a level, for the ghost's effect preview. A position outside the orrery's
     * range leaves the scan unchanged.
     */
    public static Scan withPart(BlockPos orrery, Scan scan, BlockPos added, Part part) {
        if (!isInRange(orrery, added)) {
            return scan;
        }
        List<BlockPos> clocks = new ArrayList<>(scan.clockPositions());
        List<BlockPos> rings = new ArrayList<>(scan.ringPositions());
        clocks.remove(added);
        rings.remove(added);
        BlockPos immutable = added.immutable();
        if (part == Part.CLOCK) {
            clocks.add(immutable);
        } else {
            rings.add(immutable);
        }
        clocks.sort(relativeOrder(orrery));
        rings.sort(relativeOrder(orrery));
        return new Scan(clocks, rings, pairs(offsetKeys(orrery, clocks)), pairs(offsetKeys(orrery, rings)));
    }

    private static Set<Long> offsetKeys(BlockPos orrery, List<BlockPos> positions) {
        Set<Long> offsets = new LinkedHashSet<>();
        for (BlockPos pos : positions) {
            offsets.add(offsetKey(pos.getX() - orrery.getX(), pos.getY() - orrery.getY(), pos.getZ() - orrery.getZ()));
        }
        return offsets;
    }

    /**
     * @return the capacity result of a scan and a research level (0, 1 or 2; clamped)
     */
    public static Result evaluate(Scan scan, int researchLevel) {
        int counted = Math.min(scan.clocks(), MAX_CLOCKS);
        int orders = BASE_ORDERS + counted + scan.clockPairs();
        int uncappedDepth = BASE_DEPTH + scan.rings() + scan.ringPairs();
        int cap = RESEARCH_DEPTHS[Math.clamp(researchLevel, 0, RESEARCH_DEPTHS.length - 1)];
        int depth = Math.min(uncappedDepth, cap);
        return new Result(orders, depth, uncappedDepth, cap, uncappedDepth > cap, scan.clocks(), scan.rings(), scan.clockPairs(),
                scan.ringPairs());
    }

    /**
     * @return the stronger of two orrery results: more parallel orders first, then more plan depth. A tie keeps the first.
     */
    public static Result stronger(Result first, Result second) {
        if (second.orders() != first.orders()) {
            return second.orders() > first.orders() ? second : first;
        }
        return second.depth() > first.depth() ? second : first;
    }

    /**
     * Assigns the active orders of a workshop to the water clocks around one orrery. Existing assignments that are still active stay where they
     * are, so an order never hops to another clock when a neighbouring order ends. The remaining orders, sorted by id, take the remaining free
     * clocks in the scan's deterministic order; orders beyond the number of clocks stay unshown. The result is deterministic and unchanged by a
     * reload that keeps the clocks' assignments.
     *
     * @param clocks       the water clock positions in scan order
     * @param activeOrders the active order ids of the linked workshop
     * @param current      the assignments the clocks currently hold
     * @return the order assigned to each clock, in clock order; clocks without an order are absent
     */
    public static Map<BlockPos, UUID> assignOrders(List<BlockPos> clocks, List<UUID> activeOrders, Map<BlockPos, UUID> current) {
        Set<UUID> active = new HashSet<>(activeOrders);
        Map<BlockPos, UUID> assigned = new LinkedHashMap<>();
        Set<UUID> taken = new HashSet<>();
        for (BlockPos clock : clocks) {
            UUID kept = current.get(clock);
            if (kept != null && active.contains(kept) && taken.add(kept)) {
                assigned.put(clock, kept);
            }
        }
        List<UUID> pending = activeOrders.stream()
                .filter(order -> !taken.contains(order))
                .distinct()
                .sorted(Comparator.naturalOrder())
                .toList();
        int next = 0;
        for (BlockPos clock : clocks) {
            if (assigned.containsKey(clock) || next >= pending.size()) {
                continue;
            }
            UUID order = pending.get(next++);
            assigned.put(clock, order);
            taken.add(order);
        }
        return assigned;
    }

    /**
     * Assigns the active orders to the water clocks of a scan, see {@link #assignOrders(List, List, Map)}.
     */
    public static Map<BlockPos, UUID> assignOrders(Scan scan, List<UUID> activeOrders, Map<BlockPos, UUID> current) {
        return assignOrders(scan.clockPositions(), activeOrders, current);
    }

    private static Comparator<BlockPos> relativeOrder(BlockPos orrery) {
        return Comparator.comparingInt((BlockPos pos) -> pos.getY() - orrery.getY())
                .thenComparingInt(pos -> pos.getX() - orrery.getX())
                .thenComparingInt(pos -> pos.getZ() - orrery.getZ());
    }

    private static long offsetKey(int dx, int dy, int dz) {
        return ((long) (dx + 512) << 40) | ((long) (dy + 512) << 20) | (long) (dz + 512);
    }

    private static int pairs(Set<Long> offsets) {
        int pairs = 0;
        for (long offset : offsets) {
            int dx = (int) ((offset >> 40) & 0xFFFFF) - 512;
            int dy = (int) ((offset >> 20) & 0xFFFFF) - 512;
            int dz = (int) (offset & 0xFFFFF) - 512;
            if (dx == 0 && dz == 0) {
                continue;
            }
            // Count each pair once from its canonical side: negative x, or x zero and negative z.
            if (dx > 0 || (dx == 0 && dz > 0)) {
                continue;
            }
            if (offsets.contains(offsetKey(-dx, dy, -dz))) {
                pairs++;
            }
        }
        return pairs;
    }
}
