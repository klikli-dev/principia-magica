// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.orrery;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

/**
 * The pure animation arithmetic of the clay slate library. The bobs, sways and constant spins are continuous functions of game time plus partial
 * tick, so a pause, a backward game time or a wrap of a cycle never makes a step. The phase offset from the block position keeps neighbours
 * from moving in step. The orrery spin accumulates per client tick instead, with an eased speed factor, and is interpolated over the partial
 * tick; wrapping keeps long sessions precise. No level or renderer is touched here, so the numbers can be tested directly.
 */
public final class OrreryAnimation {

    public static final double TICKS_PER_SECOND = 20.0;

    public static final float ORRERY_RAISE = 5.0F / 16.0F;
    public static final float ORRERY_BOB = 0.5F / 16.0F;
    public static final double ORRERY_BOB_SECONDS = 4.0;

    public static final float CORE_DEGREES_PER_SECOND = 20.0F;
    public static final float INNER_DEGREES_PER_SECOND = 35.0F;
    public static final float OUTER_DEGREES_PER_SECOND = -15.0F;
    public static final float INNER_TILT_DEGREES = 20.0F;
    public static final float OUTER_TILT_DEGREES = -68.0F;
    /**
     * How many times faster the floating parts spin while the linked workshop has active orders.
     */
    public static final float ACTIVE_SPIN_FACTOR = 3.0F;
    /**
     * The exponential time constant, in client ticks, over which the orrery spin factor eases towards its target.
     */
    public static final double SPIN_EASE_TICKS = 8.0;

    public static final float WATER_CLOCK_RISE_PIXELS = 3.6F;
    public static final float WATER_CLOCK_GEAR_DEGREES = 190.0F;
    /**
     * The exponential time constant, in client ticks, over which the water clock progress eases towards its server target.
     */
    public static final double WATER_CLOCK_PROGRESS_EASE_TICKS = 10.0;

    public static final float RING_DEGREES_PER_SECOND = 25.0F;
    public static final float BEAD_DEGREES_PER_SECOND = -40.0F;
    public static final float RING_BOB = 0.5F / 16.0F;
    public static final double RING_BOB_SECONDS = 4.0;

    private OrreryAnimation() {
    }

    /**
     * @return a deterministic phase in [0, 1) from a block position, so neighbours do not move in step
     */
    public static float phase(BlockPos pos) {
        long hash = pos.asLong();
        hash ^= hash >>> 33;
        hash *= 0xff51afd7ed558ccdL;
        hash ^= hash >>> 33;
        hash *= 0xc4ceb9fe1a85ec53L;
        hash ^= hash >>> 33;
        return (hash & 0xFFFFFFL) / (float) 0x1000000;
    }

    /**
     * @return the animation time in seconds, game time plus partial tick
     */
    public static double seconds(long gameTime, float partialTicks) {
        return (gameTime + (double) partialTicks) / TICKS_PER_SECOND;
    }

    /**
     * @return a sine wave of the given amplitude and period, offset by the phase
     */
    public static float oscillate(double seconds, double periodSeconds, float phase, float amplitude) {
        return (float) (Math.sin(2.0 * Math.PI * (seconds / periodSeconds + phase)) * amplitude);
    }

    public static float orreryBob(double seconds, float phase) {
        return oscillate(seconds, ORRERY_BOB_SECONDS, phase, ORRERY_BOB);
    }

    public static float ringBob(double seconds, float phase) {
        return oscillate(seconds, RING_BOB_SECONDS, phase, RING_BOB);
    }

    /**
     * @return the angle in degrees for a part spinning at a constant rate
     */
    public static float spinDegrees(float degreesPerSecond, double seconds, float phase) {
        return (float) (degreesPerSecond * seconds + phase * 360.0);
    }

    /**
     * Eases the spin factor one client tick towards its target: 1 while the workshop has no active orders and
     * {@link #ACTIVE_SPIN_FACTOR} while it has.
     */
    public static float easeSpinFactor(float current, boolean faster) {
        float target = faster ? ACTIVE_SPIN_FACTOR : 1.0F;
        float eased = current + (target - current) * (float) (1.0 - Math.exp(-1.0 / SPIN_EASE_TICKS));
        return Math.abs(target - eased) < 1.0E-4F ? target : eased;
    }

    /**
     * Advances an accumulated angle by one client tick at the given rate and spin factor, wrapping it so a long session keeps its precision.
     */
    public static float advanceSpinDegrees(float previousDegrees, float degreesPerSecond, float spinFactor) {
        return wrapDegrees(previousDegrees + (float) (degreesPerSecond * spinFactor / TICKS_PER_SECOND));
    }

    /**
     * Eases the water clock progress one client tick towards its target, so the water, float, pointer and gear rise and drain smoothly.
     */
    public static float easeProgress(float current, float target) {
        float clampedTarget = Mth.clamp(target, 0.0F, 1.0F);
        float clampedCurrent = Mth.clamp(current, 0.0F, 1.0F);
        float eased = clampedCurrent
                + (clampedTarget - clampedCurrent) * (float) (1.0 - Math.exp(-1.0 / WATER_CLOCK_PROGRESS_EASE_TICKS));
        return Math.abs(clampedTarget - eased) < 1.0E-4F ? clampedTarget : Mth.clamp(eased, 0.0F, 1.0F);
    }

    public static float wrapDegrees(float degrees) {
        return Mth.wrapDegrees(degrees);
    }

    /**
     * Interpolates between the previous and current tick angles along the shorter arc, so the wrap at +-180 never makes the part spin backwards
     * for a frame.
     */
    public static float interpolateDegrees(float previousDegrees, float currentDegrees, float partialTicks) {
        float delta = Mth.wrapDegrees(currentDegrees - previousDegrees);
        return wrapDegrees(previousDegrees + delta * Mth.clamp(partialTicks, 0.0F, 1.0F));
    }
}
