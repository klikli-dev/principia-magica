// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian;

import net.minecraft.util.Mth;

/**
 * Pure animation arithmetic of the electrum aperture on a Great Work dais. The yaw accumulates per client tick and
 * interpolates over the partial tick; the blade swing eases towards its target. No level, block entity or renderer is
 * touched here, so the numbers can be tested directly.
 */
public final class MeridianApertureAnimation {

    public static final float IDLE_SWING_DEGREES = 95.0F;
    public static final float BEAMS_SWING_DEGREES = 60.0F;
    public static final float RUNNING_SWING_DEGREES = 0.0F;

    public static final float IDLE_YAW_DEGREES_PER_TICK = -0.6F;
    public static final float RUNNING_YAW_DEGREES_PER_TICK = -1.8F;

    /**
     * Exponential time constants, in client ticks, for easing the blades open and folded again.
     */
    public static final double OPEN_EASE_TICKS = 20.0;
    public static final double CLOSE_EASE_TICKS = 30.0;

    private MeridianApertureAnimation() {
    }

    /**
     * @return the target swing angle: fully folded at rest, a half-open sunburst while beams converge without a rite,
     * and fully open while a rite runs.
     */
    public static float targetSwingDegrees(boolean running, boolean hasBeams) {
        if (running) {
            return RUNNING_SWING_DEGREES;
        }
        return hasBeams ? BEAMS_SWING_DEGREES : IDLE_SWING_DEGREES;
    }

    /**
     * Eases the blade swing one client tick towards its target. Opening uses the shorter time constant than closing.
     */
    public static float easeSwingDegrees(float currentDegrees, float targetDegrees) {
        if (Math.abs(targetDegrees - currentDegrees) < 1.0E-4F) {
            return targetDegrees;
        }
        double easeTicks = targetDegrees < currentDegrees ? OPEN_EASE_TICKS : CLOSE_EASE_TICKS;
        float eased = currentDegrees
                + (targetDegrees - currentDegrees) * (float) (1.0 - Math.exp(-1.0 / easeTicks));
        return Math.abs(targetDegrees - eased) < 1.0E-4F ? targetDegrees : eased;
    }

    /**
     * Advances the accumulated yaw by one client tick, wrapping it so a long session keeps its precision.
     */
    public static float advanceYawDegrees(float previousDegrees, boolean running) {
        float speed = running ? RUNNING_YAW_DEGREES_PER_TICK : IDLE_YAW_DEGREES_PER_TICK;
        return wrapDegrees(previousDegrees + speed);
    }

    public static float wrapDegrees(float degrees) {
        return Mth.wrapDegrees(degrees);
    }

    /**
     * Interpolates between the previous and current tick angles along the shorter arc, so the wrap at +-180 never
     * makes the ring spin backwards for a frame.
     */
    public static float interpolateDegrees(float previousDegrees, float currentDegrees, float partialTicks) {
        float delta = Mth.wrapDegrees(currentDegrees - previousDegrees);
        return wrapDegrees(previousDegrees + delta * Mth.clamp(partialTicks, 0.0F, 1.0F));
    }

    public static float interpolateLinear(float previous, float current, float partialTicks) {
        return previous + (current - previous) * Mth.clamp(partialTicks, 0.0F, 1.0F);
    }
}
