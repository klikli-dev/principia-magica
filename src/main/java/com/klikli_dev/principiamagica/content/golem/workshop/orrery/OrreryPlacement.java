// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.orrery;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The pure placement geometry of the floor-standing water clock and the floating astrolabe ring: where the suggested and mirror ghosts sit, which
 * ghost the crosshair aims at, where the free ghost lands, how a ghost faces and what placing it would do to the capacity. It reads no level and
 * uses only block positions, directions and the given predicates, so the client preview and the server validation go through the same numbers and
 * the same tests can exercise them without a world.
 */
public final class OrreryPlacement {

    public static final int CLOCK_HEIGHT = 0;
    public static final int RING_HEIGHT = 1;

    /**
     * The offsets of the suggested water clock spots around the orrery at its own height: the four cardinal and four diagonal spots.
     */
    private static final int[][] CLOCK_OFFSETS = {
            {3, 0}, {-3, 0}, {0, 3}, {0, -3},
            {2, 2}, {-2, 2}, {2, -2}, {-2, -2}
    };

    /**
     * The offsets of the suggested astrolabe ring spots around the orrery at height +1.
     */
    private static final int[][] RING_OFFSETS = {
            {2, 0}, {-2, 0}, {0, 2}, {0, -2}
    };

    public static final int MAX_GHOSTS = 12;

    /**
     * The box around the player searched for a nearby orrery while a water clock or ring is held.
     */
    public static final int NEAR_HORIZONTAL = 8;
    public static final int NEAR_BELOW = 8;
    public static final int NEAR_ABOVE = 8;
    public static final double NEAR_DISTANCE = 10.0;

    public static final double MIN_FREE_DISTANCE = 1.0;
    public static final double DEFAULT_FREE_DISTANCE = 3.0;
    public static final double MAX_FREE_DISTANCE = 4.5;
    public static final double FREE_DISTANCE_STEP = 0.5;
    /**
     * The reach the server allows for a ghost placement, matching vanilla's block interaction range margin.
     */
    public static final double SERVER_REACH_MARGIN = 1.0;
    /**
     * Extra size around a ghost block for ray picking, so a ghost is easy to aim at.
     */
    public static final double GHOST_PICK_INFLATE = 0.08;

    private OrreryPlacement() {
    }

    /**
     * What kind of ghost a position is.
     */
    public enum GhostKind {
        /**
         * The mirror of an unpaired placed block; gold and taking priority over the suggestions.
         */
        MIRROR,
        /**
         * One of the ring of suggested free spots around the orrery.
         */
        SUGGESTED,
        /**
         * The free placement spot in the air the player looks at when not aiming at a block face. Rings only; water clocks need a floor.
         */
        FREE
    }

    /**
     * One translucent ghost of the held block.
     */
    public record Ghost(BlockPos pos, GhostKind kind, Direction facing) {
    }

    /**
     * What placing the held block at a position would do. Outside the orrery's range the results are null.
     */
    public record Preview(OrreryCapacity.Part part, boolean inRange, OrreryCapacity.@Nullable Result before,
                          OrreryCapacity.@Nullable Result after, boolean mirroredPair) {

        public int orderGain() {
            return this.before == null || this.after == null ? 0 : this.after.orders() - this.before.orders();
        }

        public int depthGain() {
            return this.before == null || this.after == null ? 0 : this.after.depth() - this.before.depth();
        }

        public boolean clockCapReached() {
            return this.before != null && this.before.clocks() >= OrreryCapacity.MAX_CLOCKS;
        }

        /**
         * @return true when the placement would not increase the depth because research caps it
         */
        public boolean depthCapped() {
            return this.before != null && this.after != null && this.after.depth() == this.before.depth()
                    && this.after.depthCapped();
        }
    }

    /**
     * @return whether the kind is placed on the floor and needs a sturdy block below when ghost-placed
     */
    public static boolean needsFloor(OrreryCapacity.Part part) {
        return part == OrreryCapacity.Part.CLOCK;
    }

    /**
     * @return the suggested free positions for the kind around the orrery: at its own height for water clocks and at height +1 for rings
     */
    public static List<BlockPos> suggestedPositions(BlockPos orrery, OrreryCapacity.Part part) {
        int[][] offsets = part == OrreryCapacity.Part.CLOCK ? CLOCK_OFFSETS : RING_OFFSETS;
        int height = part == OrreryCapacity.Part.CLOCK ? CLOCK_HEIGHT : RING_HEIGHT;
        List<BlockPos> result = new ArrayList<>(offsets.length);
        for (int[] offset : offsets) {
            result.add(orrery.offset(offset[0], height, offset[1]));
        }
        return List.copyOf(result);
    }

    /**
     * @return the mirror positions of the placed blocks of the kind that have no same-height mirror partner, if the mirror position is free
     */
    public static List<BlockPos> mirrorPositions(BlockPos orrery, OrreryCapacity.Scan scan, OrreryCapacity.Part part,
                                                  Predicate<BlockPos> free) {
        List<BlockPos> positions = part == OrreryCapacity.Part.CLOCK ? scan.clockPositions() : scan.ringPositions();
        Set<BlockPos> present = new HashSet<>(positions);
        Set<BlockPos> mirrors = new LinkedHashSet<>();
        for (BlockPos pos : positions) {
            int dx = pos.getX() - orrery.getX();
            int dy = pos.getY() - orrery.getY();
            int dz = pos.getZ() - orrery.getZ();
            if (dx == 0 && dz == 0) {
                continue;
            }
            BlockPos mirror = orrery.offset(-dx, dy, -dz);
            if (present.contains(mirror) || !free.test(mirror)) {
                continue;
            }
            mirrors.add(mirror);
        }
        return List.copyOf(mirrors);
    }

    private static boolean isMirrorPosition(BlockPos orrery, OrreryCapacity.Scan scan, BlockPos target, OrreryCapacity.Part part) {
        List<BlockPos> positions = part == OrreryCapacity.Part.CLOCK ? scan.clockPositions() : scan.ringPositions();
        Set<BlockPos> present = new HashSet<>(positions);
        for (BlockPos pos : positions) {
            int dx = pos.getX() - orrery.getX();
            int dy = pos.getY() - orrery.getY();
            int dz = pos.getZ() - orrery.getZ();
            if (dx == 0 && dz == 0) {
                continue;
            }
            BlockPos mirror = orrery.offset(-dx, dy, -dz);
            if (!present.contains(mirror) && mirror.equals(target)) {
                return true;
            }
        }
        return false;
    }

    /**
     * @param orrery          the nearest orrery, or null when none is near
     * @param free            whether a position is free for a ghost
     * @param support         whether the block below a position can hold a floor-standing water clock; ignored for rings
     * @param playerDirection the player's look direction
     * @param freeGhost       the free placement ghost, or null when no free spot is shown
     * @return the ghosts of the nearest orrery: mirror ghosts first, then suggested free spots. Positions are unique, mirror taking priority
     * over suggested. Water clocks need a free spot with a sturdy floor below and never get the free mid-air ghost; rings keep their free
     * ghost in the air.
     */
    public static List<Ghost> ghosts(@Nullable BlockPos orrery, OrreryCapacity.Scan scan, OrreryCapacity.Part part,
                                     Predicate<BlockPos> free, Predicate<BlockPos> support, Direction playerDirection,
                                     @Nullable Ghost freeGhost) {
        List<Ghost> result = new ArrayList<>();
        Set<BlockPos> used = new HashSet<>();
        Direction fallback = playerDirection.getOpposite();
        Predicate<BlockPos> usable = part == OrreryCapacity.Part.CLOCK
                ? pos -> free.test(pos) && support.test(pos) : free;
        if (orrery != null) {
            for (BlockPos mirror : mirrorPositions(orrery, scan, part, usable)) {
                if (used.add(mirror)) {
                    result.add(new Ghost(mirror, GhostKind.MIRROR, facingToward(mirror, orrery, fallback)));
                }
            }
            for (BlockPos suggested : suggestedPositions(orrery, part)) {
                if (!usable.test(suggested) || !used.add(suggested)) {
                    continue;
                }
                result.add(new Ghost(suggested, GhostKind.SUGGESTED, facingToward(suggested, orrery, fallback)));
            }
        }
        if (part != OrreryCapacity.Part.CLOCK && freeGhost != null && used.add(freeGhost.pos())) {
            result.add(freeGhost);
        }
        if (result.size() > MAX_GHOSTS) {
            return List.copyOf(result.subList(0, MAX_GHOSTS));
        }
        return List.copyOf(result);
    }

    /**
     * @return the orrery whose centre is nearest to the centre and within the given box and distance, if any
     */
    public static Optional<BlockPos> nearestOrrery(BlockPos center, Predicate<BlockPos> isOrrery, int horizontal, int minDy, int maxDy,
                                                   double maxDistance) {
        BlockPos best = null;
        double bestDistance = maxDistance * maxDistance;
        for (int dy = minDy; dy <= maxDy; dy++) {
            for (int dx = -horizontal; dx <= horizontal; dx++) {
                for (int dz = -horizontal; dz <= horizontal; dz++) {
                    BlockPos candidate = center.offset(dx, dy, dz);
                    if (!isOrrery.test(candidate)) {
                        continue;
                    }
                    double cx = candidate.getX() - center.getX();
                    double cy = candidate.getY() - center.getY();
                    double cz = candidate.getZ() - center.getZ();
                    double distance = cx * cx + cy * cy + cz * cz;
                    if (distance > bestDistance) {
                        continue;
                    }
                    if (best == null || distance < bestDistance || distance == bestDistance && comparePositions(candidate, best) < 0) {
                        best = candidate.immutable();
                        bestDistance = distance;
                    }
                }
            }
        }
        return Optional.ofNullable(best);
    }

    private static int comparePositions(BlockPos first, BlockPos second) {
        if (first.getY() != second.getY()) {
            return Integer.compare(first.getY(), second.getY());
        }
        if (first.getX() != second.getX()) {
            return Integer.compare(first.getX(), second.getX());
        }
        return Integer.compare(first.getZ(), second.getZ());
    }

    /**
     * @return whether a ring at the position lies in the range of an orrery for which the predicate is true
     */
    public static boolean ringCounts(BlockPos ring, Predicate<BlockPos> isOrrery) {
        for (int dy = -OrreryCapacity.ABOVE_RANGE; dy <= OrreryCapacity.BELOW_RANGE; dy++) {
            for (int dx = -OrreryCapacity.HORIZONTAL_RANGE; dx <= OrreryCapacity.HORIZONTAL_RANGE; dx++) {
                for (int dz = -OrreryCapacity.HORIZONTAL_RANGE; dz <= OrreryCapacity.HORIZONTAL_RANGE; dz++) {
                    if (isOrrery.test(ring.offset(dx, dy, dz))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * @return the nearest ghost hit by the view ray within reach that is in front of the aimed block face, if any. A block face nearer than
     * the ghost wins, so normal placement keeps working.
     */
    public static Optional<Ghost> select(Vec3 eye, Vec3 look, double reach, List<Ghost> ghosts, double blockHitDistance) {
        if (ghosts.isEmpty() || reach <= 0.0 || look.lengthSqr() < 1.0E-12) {
            return Optional.empty();
        }
        Vec3 end = eye.add(look.normalize().scale(reach));
        Ghost best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Ghost ghost : ghosts) {
            AABB box = new AABB(ghost.pos()).inflate(GHOST_PICK_INFLATE);
            double distance;
            if (box.contains(eye)) {
                distance = 0.0;
            } else {
                Optional<Vec3> hit = box.clip(eye, end);
                if (hit.isEmpty()) {
                    continue;
                }
                distance = eye.distanceTo(hit.get());
            }
            if (distance > reach || blockHitDistance <= distance + 1.0E-9) {
                continue;
            }
            if (distance < bestDistance - 1.0E-9 || Math.abs(distance - bestDistance) <= 1.0E-9 && best != null
                    && priority(ghost.kind()) < priority(best.kind())) {
                best = ghost;
                bestDistance = distance;
            }
        }
        return Optional.ofNullable(best);
    }

    private static int priority(GhostKind kind) {
        return switch (kind) {
            case MIRROR -> 0;
            case SUGGESTED -> 1;
            case FREE -> 2;
        };
    }

    /**
     * @return the block position of the free ghost at the given distance along the view ray
     */
    public static BlockPos freeTarget(Vec3 eye, Vec3 look, double distance) {
        Vec3 point = look.lengthSqr() < 1.0E-12 ? eye : eye.add(look.normalize().scale(distance));
        return BlockPos.containing(point);
    }

    /**
     * @return the free placement distance after scrolling the given number of steps, clamped between {@link #MIN_FREE_DISTANCE} and
     * {@link #MAX_FREE_DISTANCE} and within the reach
     */
    public static double adjustFreeDistance(double current, int steps, double maxReach) {
        double maximum = Math.min(MAX_FREE_DISTANCE, Math.max(MIN_FREE_DISTANCE, maxReach));
        double value = current + steps * FREE_DISTANCE_STEP;
        value = Math.max(MIN_FREE_DISTANCE, Math.min(maximum, value));
        return Math.round(value * 100.0) / 100.0;
    }

    /**
     * @return the block facing the server should place at the target: toward the orrery for a suggested or mirror ghost spot, toward the player
     * otherwise (free placement and no orrery)
     */
    public static Direction facing(@Nullable BlockPos orrery, OrreryCapacity.Scan scan, BlockPos target,
                                   OrreryCapacity.Part part, Direction playerDirection) {
        Direction towardPlayer = playerDirection.getOpposite();
        if (orrery == null) {
            return towardPlayer;
        }
        boolean ghostSpot = suggestedPositions(orrery, part).contains(target) || isMirrorPosition(orrery, scan, target, part);
        if (!ghostSpot) {
            return towardPlayer;
        }
        return facingToward(target, orrery, towardPlayer);
    }

    /**
     * @return the horizontal direction from the target to the orrery, or the fallback when they share a column
     */
    public static Direction facingToward(BlockPos target, BlockPos orrery, Direction fallback) {
        int dx = orrery.getX() - target.getX();
        int dz = orrery.getZ() - target.getZ();
        if (dx == 0 && dz == 0) {
            return fallback;
        }
        if (Math.abs(dx) >= Math.abs(dz)) {
            return dx > 0 ? Direction.EAST : Direction.WEST;
        }
        return dz > 0 ? Direction.SOUTH : Direction.NORTH;
    }

    public static Preview outsideRange(OrreryCapacity.Part part) {
        return new Preview(part, false, null, null, false);
    }

    /**
     * @return what placing the kind at the target would do around the orrery, computed with {@link OrreryCapacity#withPart}
     */
    public static Preview preview(@Nullable BlockPos orrery, OrreryCapacity.Scan scan, BlockPos target,
                                  OrreryCapacity.Part part, int researchLevel) {
        if (orrery == null || !OrreryCapacity.isInRange(orrery, target)) {
            return outsideRange(part);
        }
        OrreryCapacity.Result before = OrreryCapacity.evaluate(scan, researchLevel);
        OrreryCapacity.Result after = OrreryCapacity.evaluate(OrreryCapacity.withPart(orrery, scan, target, part), researchLevel);
        boolean pair = part == OrreryCapacity.Part.CLOCK
                ? after.clockPairs() > before.clockPairs()
                : after.ringPairs() > before.ringPairs();
        return new Preview(part, true, before, after, pair);
    }
}
