// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.optics;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Quantised look-direction orientation for any aimable optical block in the Meridian system.
 * Uses 16 compass yaw steps (22.5°) and 7 stepped pitch angles (-90° to +90°).
 *
 * @param yawIndex   0..15 clockwise starting from North (0 = -Z, 4 = +X, 8 = +Z, 12 = -X).
 * @param pitchIndex 0..6 indexing {@link #PITCH_DEGREES} (3 = level 0°).
 * @param locked     when true, normal aim clicks and minor bumps do not alter orientation.
 */
public record OpticAim(int yawIndex, int pitchIndex, boolean locked) {

    public static final int YAW_STEPS = 16;
    public static final int LEVEL_PITCH_INDEX = 3;
    public static final float[] PITCH_DEGREES = {-90.0F, -45.0F, -22.5F, 0.0F, 22.5F, 45.0F, 90.0F};
    public static final String[] COMPASS_LABELS = {
            "N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE",
            "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW"
    };

    public static final OpticAim DEFAULT = new OpticAim(0, 3, false);

    public static final Codec<OpticAim> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("yaw").forGetter(OpticAim::yawIndex),
            Codec.INT.fieldOf("pitch").forGetter(OpticAim::pitchIndex),
            Codec.BOOL.optionalFieldOf("locked", false).forGetter(OpticAim::locked)
    ).apply(instance, OpticAim::new));

    public static final StreamCodec<FriendlyByteBuf, OpticAim> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, OpticAim::yawIndex,
            ByteBufCodecs.VAR_INT, OpticAim::pitchIndex,
            ByteBufCodecs.BOOL, OpticAim::locked,
            OpticAim::new
    );

    public OpticAim {
        yawIndex = Math.floorMod(yawIndex, YAW_STEPS);
        pitchIndex = Math.clamp(pitchIndex, 0, PITCH_DEGREES.length - 1);
    }

    /**
     * Snaps an arbitrary look vector to the nearest valid (yawIndex, pitchIndex).
     */
    public static OpticAim fromLookVector(Vec3 look) {
        return fromLookVector(look, false);
    }

    /**
     * Snaps an arbitrary look vector to the nearest valid (yawIndex, pitchIndex), preserving {@code locked}.
     */
    public static OpticAim fromLookVector(Vec3 look, boolean locked) {
        if (look.lengthSqr() < 1.0E-6) {
            return new OpticAim(0, 3, locked);
        }
        Vec3 n = look.normalize();
        double pitchDeg = Math.toDegrees(Math.asin(Mth.clamp(n.y, -1.0, 1.0)));
        int bestPitch = 3;
        double bestDiff = Double.MAX_VALUE;
        for (int i = 0; i < PITCH_DEGREES.length; i++) {
            double diff = Math.abs(pitchDeg - PITCH_DEGREES[i]);
            if (diff < bestDiff) {
                bestDiff = diff;
                bestPitch = i;
            }
        }
        // Yaw index 0 = North (0, -1), 4 = East (1, 0), 8 = South (0, 1), 12 = West (-1, 0)
        double horizontal = n.x * n.x + n.z * n.z;
        int yaw = 0;
        if (horizontal > 1.0E-6) {
            double angle = Math.atan2(n.x, -n.z);
            double deg = Math.toDegrees(angle);
            yaw = Math.floorMod((int) Math.round(deg / 22.5), YAW_STEPS);
        }
        return new OpticAim(yaw, bestPitch, locked);
    }

    /**
     * Snaps the horizontal component of {@code look} to the nearest compass yaw at level (0°) pitch.
     * Falls back to {@code fallbackYaw} if the look vector is nearly vertical.
     */
    public static OpticAim fromHorizontalLook(Vec3 look, int fallbackYaw, boolean locked) {
        double horizontal = look.x * look.x + look.z * look.z;
        int yaw = fallbackYaw;
        if (horizontal > 1.0E-6) {
            double angle = Math.atan2(look.x, -look.z);
            double deg = Math.toDegrees(angle);
            yaw = Math.floorMod((int) Math.round(deg / 22.5), YAW_STEPS);
        }
        return new OpticAim(yaw, LEVEL_PITCH_INDEX, locked);
    }

    /**
     * Snaps the vector from {@code from} to {@code to} to the nearest valid (yawIndex, pitchIndex).
     */
    public static OpticAim aimAt(Vec3 from, Vec3 to, boolean locked) {
        return fromLookVector(to.subtract(from), locked);
    }

    /**
     * @return the unit direction vector represented by this aim.
     */
    public Vec3 direction() {
        double yawRad = Math.toRadians(this.yawIndex * 22.5);
        double pitchRad = Math.toRadians(PITCH_DEGREES[this.pitchIndex]);
        double cosPitch = Math.cos(pitchRad);
        double x = Math.sin(yawRad) * cosPitch;
        double y = Math.sin(pitchRad);
        double z = -Math.cos(yawRad) * cosPitch;
        return new Vec3(x, y, z).normalize();
    }

    public float yawDegrees() {
        return this.yawIndex * 22.5F;
    }

    public float pitchDegrees() {
        return PITCH_DEGREES[this.pitchIndex];
    }

    public OpticAim withYawOffset(int delta) {
        return new OpticAim(this.yawIndex + delta, this.pitchIndex, this.locked);
    }

    public OpticAim withPitchOffset(int delta) {
        return new OpticAim(this.yawIndex, this.pitchIndex + delta, this.locked);
    }

    public OpticAim withLocked(boolean locked) {
        return new OpticAim(this.yawIndex, this.pitchIndex, locked);
    }

    /**
     * Knocks this optic slightly off-axis during a Refraction Slip Isfet event.
     */
    public OpticAim withSlip(RandomSource random) {
        int magnitude = random.nextBoolean() ? 1 : 2;
        int sign = random.nextBoolean() ? 1 : -1;
        return new OpticAim(this.yawIndex + sign * magnitude, this.pitchIndex, false);
    }

    public OpticAim mirrorHorizontal() {
        return new OpticAim((this.yawIndex + YAW_STEPS / 2) % YAW_STEPS, this.pitchIndex, this.locked);
    }

    public Component describe() {
        String compass = COMPASS_LABELS[this.yawIndex];
        float pitch = PITCH_DEGREES[this.pitchIndex];
        String pitchText = pitch == 0.0F ? "Level" : (pitch > 0.0F ? "+" : "") + formatPitch(pitch) + "°";
        return Component.literal(compass + " · " + pitchText + (this.locked ? " [Locked]" : ""));
    }

    private static String formatPitch(float pitch) {
        return pitch == (int) pitch ? Integer.toString((int) pitch) : Float.toString(pitch);
    }
}
