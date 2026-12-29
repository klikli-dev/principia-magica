// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.workplace.GlyphTargeting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

/**
 * Pure ray picking for choosing a linked container of a workshop in the world.
 * Works through blocks up to {@link GlyphTargeting#MAX_RANGE}, nearest target to the eye first, with each box slightly inflated so far chests are
 * easier to aim at. A double chest is supplied as one candidate whose box covers both halves.
 */
public final class PlacePicking {

    /**
     * Extra padding added around each candidate box for ray picking, making distant chests easier to hit.
     */
    public static final double BOX_INFLATE = 0.08;

    /**
     * One targetable container in the world.
     *
     * @param pos the canonical block position reported to the server
     * @param box the uninflated world bounding box of the container (both halves for a double chest)
     */
    public record Candidate(BlockPos pos, AABB box) {
    }

    /**
     * The closest container hit by a ray.
     *
     * @param candidate the hit candidate
     * @param distance  distance from ray origin to entry point (0 when inside)
     */
    public record Hit(Candidate candidate, double distance) {
    }

    private PlacePicking() {
    }

    /**
     * Picks the nearest candidate hit by the ray from {@code from} to {@code to}, ignoring terrain and enforcing {@link GlyphTargeting#MAX_RANGE}.
     *
     * @param from       ray origin (eye position)
     * @param to         ray end point
     * @param candidates the loaded linked containers to test
     * @return the nearest hit within range, or empty if none is hit
     */
    public static Optional<Hit> pick(Vec3 from, Vec3 to, List<Candidate> candidates) {
        double maxDist = Math.min(from.distanceTo(to), GlyphTargeting.MAX_RANGE);
        Hit nearest = null;
        for (Candidate candidate : candidates) {
            AABB inflated = candidate.box().inflate(BOX_INFLATE);
            double distance;
            if (inflated.contains(from)) {
                distance = 0.0;
            } else {
                Optional<Vec3> entry = inflated.clip(from, to);
                if (entry.isEmpty()) {
                    continue;
                }
                distance = from.distanceTo(entry.get());
            }

            if (distance > maxDist) {
                continue;
            }

            if (nearest == null || distance < nearest.distance()) {
                nearest = new Hit(candidate, distance);
            }
        }
        return Optional.ofNullable(nearest);
    }

    /**
     * Builds the bounding box covering a single block or both halves of a double chest.
     *
     * @param first  one block position
     * @param second the connected half, or empty for a single block
     * @return the combined world AABB
     */
    public static AABB boxOf(BlockPos first, Optional<BlockPos> second) {
        AABB box = new AABB(first);
        return second.map(other -> box.minmax(new AABB(other))).orElse(box);
    }

    /**
     * Pure check for whether two container positions refer to the same single or double chest.
     *
     * @param a      first position
     * @param aOther connected half of {@code a}, if any
     * @param b      second position
     * @param bOther connected half of {@code b}, if any
     * @return true if the two positions share either half
     */
    public static boolean sameContainer(BlockPos a, Optional<BlockPos> aOther, BlockPos b, Optional<BlockPos> bOther) {
        if (a.equals(b)) {
            return true;
        }
        if (aOther.isPresent() && (aOther.get().equals(b) || bOther.equals(aOther))) {
            return true;
        }
        return bOther.isPresent() && bOther.get().equals(a);
    }

    /**
     * @return the connected half of a loaded double chest at {@code pos}, or empty for a single block or unloaded chunk
     */
    public static Optional<BlockPos> connectedHalf(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return Optional.empty();
        }
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ChestBlock && state.hasProperty(ChestBlock.TYPE) && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            Direction connected = ChestBlock.getConnectedDirection(state);
            return Optional.of(pos.relative(connected));
        }
        return Optional.empty();
    }

    /**
     * Shared check for whether {@code a} and {@code b} refer to the same container in {@code level} (including opposite halves of a loaded double chest).
     */
    public static boolean sameContainer(Level level, BlockPos a, BlockPos b) {
        return a.equals(b) || sameContainer(a, connectedHalf(level, a), b, connectedHalf(level, b));
    }

    /**
     * @return the combined world box of the container at {@code pos} (both halves if it is a loaded double chest)
     */
    public static AABB containerBox(Level level, BlockPos pos) {
        return boxOf(pos, connectedHalf(level, pos));
    }
}
