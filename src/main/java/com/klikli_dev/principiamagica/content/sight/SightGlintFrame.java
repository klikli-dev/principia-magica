// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight;

import net.minecraft.core.BlockPos;

/**
 * The geometry of the Sight glint frame, which is drawn around a suspicious block, see {@link SightGlintRule}. Shared by the client, which draws
 * the frame, and the GameTests, which check it.
 * <p>
 * A corner of the block is an index in 0..7, where bit 0 selects x, bit 1 y and bit 2 z, as in the workplace geometry. The twelve edges of the
 * block are pairs of corners in a fixed order. The first eight edges form a closed loop around the block, so a pulse that runs through the
 * edges in order travels around the frame; the last four are the struts that close the box.
 * <p>
 * The loop phase is a value in [0, 1) that differs per block, so neighbouring frames do not pulse in sync. A point on an edge has the phase
 * {@link #edgePhase}: the loop phase plus its share of the twelve edges. Over one loop of the frame the phase runs once from the loop phase to
 * one more, so a pulse that moves with the phase runs around the whole frame.
 */
public final class SightGlintFrame {

    /**
     * The edges as pairs of corners. See the class docs for the order.
     */
    private static final int[][] EDGES = {
            {0, 1}, {1, 3}, {3, 2}, {2, 6}, {6, 7}, {7, 5}, {5, 4}, {4, 0},
            {0, 2}, {1, 5}, {3, 7}, {4, 6}
    };

    /**
     * How many edges a frame has.
     */
    public static final int EDGE_COUNT = EDGES.length;

    /**
     * Two to the power of 24, the range of the 24 bits of the loop phase hash.
     */
    private static final float PHASE_STEPS = 16777216.0F;

    private SightGlintFrame() {
    }

    /**
     * @return the corner at the start of the edge, see the class docs.
     */
    public static int startCorner(int edge) {
        return EDGES[edge][0];
    }

    /**
     * @return the corner at the end of the edge, see the class docs.
     */
    public static int endCorner(int edge) {
        return EDGES[edge][1];
    }

    /**
     * @return true if the two corners of the edge differ in exactly one bit, so they are neighbours on the cube.
     */
    public static boolean isCubeEdge(int edge) {
        int difference = startCorner(edge) ^ endCorner(edge);
        return difference != 0 && (difference & (difference - 1)) == 0;
    }

    /**
     * @return a per block value in [0, 1) that offsets the pulse of the frame, so that neighbouring blocks do not pulse in sync. The same block
     * always gets the same value.
     */
    public static float loopPhase(BlockPos pos) {
        long hash = pos.asLong() * 0x9E3779B97F4A7C15L;
        hash ^= hash >>> 29;
        hash *= 0xBF58476D1CE4E5B9L;
        hash ^= hash >>> 32;
        return (hash >>> 40) / PHASE_STEPS;
    }

    /**
     * @return the phase of a point on an edge of the frame. {@code along} is the place on the edge, 0 at the start corner and 1 at the end corner.
     * The result is not wrapped: the phase of the last edge at its end is one more than the loop phase.
     */
    public static float edgePhase(float loopPhase, int edge, float along) {
        return loopPhase + (edge + along) / EDGE_COUNT;
    }
}
