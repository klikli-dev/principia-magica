// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.world;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Collection;

/**
 * The shared client/server anchor aiming function: an angular tolerance around the view vector that grows with the
 * anchor's distance, choosing the anchor closest to the crosshair. Both sides call this exact function, the client for
 * the HUD and in-world markers and the server to validate teleport requests.
 */
public final class PassageAnchorAim {

    /**
     * Angular tolerance right in front of the player, in degrees.
     */
    public static final double BASE_TOLERANCE_DEGREES = 4.0;
    /**
     * Additional tolerance per block of distance, in degrees, so distant anchors are easier to hit.
     */
    public static final double TOLERANCE_DEGREES_PER_BLOCK = 0.18;
    /**
     * Maximum angular tolerance, in degrees.
     */
    public static final double MAX_TOLERANCE_DEGREES = 16.0;

    private PassageAnchorAim() {
    }

    public static double toleranceDegrees(double distance) {
        return Mth.clamp(BASE_TOLERANCE_DEGREES + Math.max(0.0, distance) * TOLERANCE_DEGREES_PER_BLOCK,
                BASE_TOLERANCE_DEGREES, MAX_TOLERANCE_DEGREES);
    }

    public static @Nullable BlockPos pick(Vec3 eye, Vec3 look, Collection<BlockPos> candidates, double maxRange) {
        return pick(eye, look, candidates, maxRange, null);
    }

    /**
     * @param exclude an anchor to leave out, such as the one underfoot, or null.
     * @return the anchor closest to the crosshair within the angular tolerance and range, or null.
     */
    public static @Nullable BlockPos pick(Vec3 eye, Vec3 look, Collection<BlockPos> candidates, double maxRange,
                                          @Nullable BlockPos exclude) {
        if (candidates.isEmpty() || maxRange <= 0.0) {
            return null;
        }
        Vec3 unitLook = look.lengthSqr() < 1.0E-8 ? new Vec3(0.0, 0.0, 1.0) : look.normalize();
        double maxRangeSqr = maxRange * maxRange;
        BlockPos best = null;
        double bestAngle = Double.MAX_VALUE;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos pos : candidates) {
            if (exclude != null && pos.equals(exclude)) {
                continue;
            }
            double dx = pos.getX() + 0.5 - eye.x;
            double dy = pos.getY() + 0.5 - eye.y;
            double dz = pos.getZ() + 0.5 - eye.z;
            double distanceSqr = dx * dx + dy * dy + dz * dz;
            // Cheap squared-distance prefilter before any angle maths or allocations.
            if (distanceSqr <= 1.0E-8 || distanceSqr > maxRangeSqr) {
                continue;
            }
            double distance = Math.sqrt(distanceSqr);
            double cosine = Mth.clamp((dx * unitLook.x + dy * unitLook.y + dz * unitLook.z) / distance, -1.0, 1.0);
            double angle = Math.toDegrees(Math.acos(cosine));
            if (angle > toleranceDegrees(distance)) {
                continue;
            }
            if (angle < bestAngle - 1.0E-6 || (Math.abs(angle - bestAngle) <= 1.0E-6 && distance < bestDistance)) {
                best = pos;
                bestAngle = angle;
                bestDistance = distance;
            }
        }
        return best;
    }
}
