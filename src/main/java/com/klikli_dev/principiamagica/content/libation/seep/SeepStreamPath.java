// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.seep;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The curved path of a stream of seeped water from a seep jar to one of its receivers.
 * <p>
 * The stream leaves the mouth of the jar, rises on a cubic Bézier arc and descends into the top of the receiver.
 * The horizontal control points are pushed sideways by a sway derived deterministically from the jar-receiver pair,
 * so the streams of one jar fan out in different curves and the same pair always takes the same curve. The lift of
 * the arc grows with the horizontal distance, so a stream to the block below is a short near-vertical dribble while
 * a long stream arcs like a fountain. A gentle wobble, phase-shifted per pair, keeps the arc alive without moving
 * its ends.
 * <p>
 * Pure maths on positions: the server never draws with it, the clients sample it for the ribbon and the droplets.
 */
public final class SeepStreamPath {

    /**
     * How far above the mouth the stream starts, inside the top of the jar.
     */
    private static final double MOUTH_HEIGHT = 0.92;
    /**
     * How far above the top face of the receiver the stream ends, so it visibly descends into the receiver.
     */
    private static final double ENTRY_LIFT = 0.06;
    /**
     * The most sideways sway of a control point, in blocks, before the distance scaling.
     */
    private static final double MAX_SWAY = 0.32;
    /**
     * The arc lift earned per block of horizontal distance, capped.
     */
    private static final double LIFT_PER_BLOCK = 0.30;
    private static final double MAX_LIFT = 1.6;
    /**
     * The sideways wobble of the middle of the stream, in blocks.
     */
    private static final double WOBBLE = 0.035;

    private SeepStreamPath() {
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
     * @return a deterministic phase in radians for the pair, so streams wobble out of step with each other.
     */
    public static double phase(BlockPos jar, BlockPos target) {
        return (hash(jar, target) & 0x3FFL) / 1023.0 * Math.PI * 2.0;
    }

    /**
     * @param t    0 at the jar mouth, 1 at the receiver.
     * @param time the current time in ticks (game time plus partial tick on the renderer, game time in the effects),
     *             driving the gentle wobble of the middle of the arc.
     * @return the point of the stream at {@code t}.
     */
    public static Vec3 point(BlockPos jar, BlockPos target, double t, double time) {
        Vec3 start = mouth(jar);
        Vec3 end = entry(target);

        double dx = end.x - start.x;
        double dz = end.z - start.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);

        // The horizontal direction, or a deterministic one for a purely vertical stream (the block below).
        double dirX;
        double dirZ;
        if (horizontal > 1.0E-4) {
            dirX = dx / horizontal;
            dirZ = dz / horizontal;
        } else {
            double angle = phase(jar, target);
            dirX = Math.cos(angle);
            dirZ = Math.sin(angle);
        }
        double perpX = -dirZ;
        double perpZ = dirX;

        // Deterministic sideways sway of both control points, scaled down for near-vertical streams.
        long hash = hash(jar, target);
        double swayScale = Math.min(1.0, horizontal / 1.5);
        double sway1 = signedUnit(hash & 0xFFFFL) * MAX_SWAY * swayScale;
        double sway2 = signedUnit((hash >>> 16) & 0xFFFFL) * MAX_SWAY * swayScale;

        double lift = Math.min(MAX_LIFT, horizontal * LIFT_PER_BLOCK);
        double c1x = start.x + dirX * horizontal * 0.25 + perpX * sway1;
        double c1y = start.y + lift;
        double c1z = start.z + dirZ * horizontal * 0.25 + perpZ * sway1;
        double c2x = end.x - dirX * horizontal * 0.25 + perpX * sway2;
        double c2y = end.y + lift;
        double c2z = end.z - dirZ * horizontal * 0.25 + perpZ * sway2;

        double mt = 1.0 - t;
        double w0 = mt * mt * mt;
        double w1 = 3.0 * mt * mt * t;
        double w2 = 3.0 * mt * t * t;
        double w3 = t * t * t;
        double x = w0 * start.x + w1 * c1x + w2 * c2x + w3 * end.x;
        double y = w0 * start.y + w1 * c1y + w2 * c2y + w3 * end.y;
        double z = w0 * start.z + w1 * c1z + w2 * c2z + w3 * end.z;

        double wobble = Math.sin(Math.PI * t) * WOBBLE * Math.sin(time * 0.30 + phase(jar, target) + t * 4.0);
        return new Vec3(x + perpX * wobble, y, z + perpZ * wobble);
    }

    /**
     * @return {@code segments + 1} points along the stream, ends included.
     */
    public static List<Vec3> sample(BlockPos jar, BlockPos target, int segments, double time) {
        List<Vec3> points = new ArrayList<>(segments + 1);
        for (int i = 0; i <= segments; i++) {
            points.add(point(jar, target, (double) i / segments, time));
        }
        return points;
    }

    /**
     * @return true when the point of the stream at {@code t} without wobble clears the straight chord between its
     * ends by some lift: the arc rises above the line from jar to receiver instead of hugging it.
     */
    public static boolean arcsAboveChord(BlockPos jar, BlockPos target) {
        Vec3 mid = point(jar, target, 0.5, 0.0);
        Vec3 chord = mouth(jar).lerp(entry(target), 0.5);
        return mid.y > chord.y + 0.05;
    }

    private static long hash(BlockPos jar, BlockPos target) {
        long hash = jar.asLong() ^ target.asLong() * 0x9E3779B97F4A7C15L;
        hash ^= hash >>> 33;
        hash *= 0xC2B2AE3D27D4EB4FL;
        hash ^= hash >>> 29;
        return hash;
    }

    private static double signedUnit(long bits) {
        return Mth.clamp(bits / 65535.0 * 2.0 - 1.0, -1.0, 1.0);
    }
}
