// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.seep;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The route of a stream of seeped water from a seep jar to one of its receivers, as the waypoints of an essentia
 * stream like the Sema Table's: the stream leaves the mouth of the jar, rises straight up above the jar, bends over
 * in a rounded corner, crosses to above the receiver and drops down into it. The peak of the arc grows with the
 * horizontal distance, capped, so a stream to a near receiver is a short fountain hop while a long stream arcs high.
 * A receiver directly below the jar is a short near-vertical stream with no lift, launched downwards.
 * <p>
 * Pure maths on positions: the server never draws with it, the clients build their essentia streams from the route.
 */
public final class SeepStreamPath {

    /**
     * How far above the bottom of the jar the stream starts, inside the mouth of the jar.
     */
    private static final double MOUTH_HEIGHT = 0.92;
    /**
     * How far above the top face of the receiver the stream ends, so it visibly descends into the receiver.
     */
    private static final double ENTRY_LIFT = 0.06;
    /**
     * The arc lift earned per block of horizontal distance, capped.
     */
    private static final double LIFT_PER_BLOCK = 0.30;
    private static final double MAX_LIFT = 1.6;
    /**
     * The least lift of an arc, so even a short hop rises clear of the jar mouth and the corner at the peak has room.
     */
    private static final double MIN_LIFT = 0.5;
    private static final Vec3 UP = new Vec3(0.0D, 1.0D, 0.0D);
    private static final Vec3 DOWN = new Vec3(0.0D, -1.0D, 0.0D);

    private SeepStreamPath() {
    }

    /**
     * The route of one stream: where it leaves the jar, the waypoints it bends through in travel order, where it
     * enters the receiver and the direction it leaves the jar in.
     *
     * @param start           the point the stream leaves the jar at.
     * @param waypoints       the points the stream bends through, in travel order: above the jar, then above the receiver.
     * @param end             the point the stream enters the receiver at.
     * @param launchDirection the direction the stream leaves the jar in.
     */
    public record Route(Vec3 start, List<Vec3> waypoints, Vec3 end, Vec3 launchDirection) {
    }

    /**
     * @return the point the stream leaves the jar at: the centre of its mouth.
     */
    public static Vec3 mouth(BlockPos jar) {
        return new Vec3(jar.getX() + 0.5, jar.getY() + MOUTH_HEIGHT, jar.getZ() + 0.5);
    }

    /**
     * @return the point the stream enters the receiver at: just above the centre of its top face.
     */
    public static Vec3 entry(BlockPos target) {
        return new Vec3(target.getX() + 0.5, target.getY() + 1.0 + ENTRY_LIFT, target.getZ() + 0.5);
    }

    /**
     * @return the route of the stream from the jar to the receiver. A receiver in the same column as the jar has no
     * waypoints: the stream runs straight down or straight up between them.
     */
    public static Route route(BlockPos jar, BlockPos target) {
        Vec3 start = mouth(jar);
        Vec3 end = entry(target);
        double dx = end.x - start.x;
        double dz = end.z - start.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        if (horizontal <= 1.0E-4) {
            return new Route(start, List.of(), end, end.y < start.y ? DOWN : UP);
        }
        double lift = Mth.clamp(horizontal * LIFT_PER_BLOCK, MIN_LIFT, MAX_LIFT);
        double peakY = Math.max(start.y, end.y) + lift;
        List<Vec3> waypoints = List.of(
                new Vec3(start.x, peakY, start.z),
                new Vec3(end.x, peakY, end.z));
        return new Route(start, waypoints, end, UP);
    }

    /**
     * @return true when the peak of the stream clears the straight chord between its ends by some lift: the arc rises
     * above the line from jar to receiver instead of hugging it.
     */
    public static boolean arcsAboveChord(BlockPos jar, BlockPos target) {
        Route route = route(jar, target);
        if (route.waypoints().isEmpty()) {
            return false;
        }
        double chordMidY = (route.start().y + route.end().y) / 2.0;
        return route.waypoints().getFirst().y > chordMidY + 0.05;
    }
}
