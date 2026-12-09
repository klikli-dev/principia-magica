// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight;

import net.minecraft.core.BlockPos;

/**
 * The sparkles around a Sight glint: a fixed number of slots, each a point in a small cube at the centre of the suspicious block, that twinkle in
 * and out and respawn at a new point when their life ends. Shared by the client, which draws the sparkles, and the GameTests, which check the
 * placement and the lifecycle.
 * <p>
 * Across each axis a slot's place is uniform within {@link #CUBE_HALF_EXTENT} of the centre of the block, so the cube spans 0.3 to 0.7 of the block.
 * Positions are relative to the corner of the block, so they lie in [{@link #CENTRE} - {@link #CUBE_HALF_EXTENT}, {@link #CENTRE} +
 * {@link #CUBE_HALF_EXTENT}] on each axis, before the rise of {@link #RISE}, which lifts a slot over its life.
 * <p>
 * Every slot has its own life of {@link #LIFE_MIN_TICKS} to {@link #LIFE_MIN_TICKS} + {@link #LIFE_SPAN_TICKS} ticks, its own start age, and a
 * random place that is redrawn at each respawn. The start ages are spread across the first life, so the sparkles never blink in unison. All the
 * randomness comes from a hash of the block position, the slot and its cycle, so the same block always has the same pattern, and nothing is
 * allocated per tick.
 */
public final class SightSparkles {

    /**
     * How many sparkle slots a glint has.
     */
    public static final int SLOT_COUNT = 5;

    /**
     * The shortest life of a slot, in ticks: two seconds.
     */
    public static final int LIFE_MIN_TICKS = 40;

    /**
     * The range of lives above the shortest, in ticks, so a life is 40 to 60 ticks, two to three seconds.
     */
    public static final int LIFE_SPAN_TICKS = 21;

    /**
     * The centre of the block on each axis, relative to the corner of the block.
     */
    public static final double CENTRE = 0.5D;

    /**
     * How far the cube of slots reaches from the centre on each axis, in blocks. The cube spans 0.3 to 0.7 of the block.
     */
    public static final double CUBE_HALF_EXTENT = 0.2D;

    /**
     * How far a slot drifts up over its whole life, in blocks. There is no gravity, so the drift is slight and steady. It is capped so a slot at the
     * top of the cube ends just above it.
     */
    public static final float RISE = 0.05F;

    private static final long GAMMA = 0x9E3779B97F4A7C15L;
    private static final double UNIT_SCALE = 0x1.0p-53D;

    private final long seed;
    private final float[] positions = new float[SLOT_COUNT * 3];
    private final int[] lives = new int[SLOT_COUNT];
    private final int[] ages = new int[SLOT_COUNT];
    private final int[] cycles = new int[SLOT_COUNT];

    /**
     * Creates the sparkles of the block at the position. Each slot starts at a point of its own, at an age spread across the first life.
     */
    public SightSparkles(BlockPos pos) {
        this.seed = mix(pos.asLong());
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            long key = key(this.seed, slot, 0);
            this.lives[slot] = life(key);
            this.ages[slot] = (int) (this.lives[slot] * ((slot + unit(key, 2)) / SLOT_COUNT));
            place(key, this.positions, slot * 3);
        }
    }

    /**
     * Moves every slot on by one tick. A slot whose life has ended respawns at a new point of the cube, with a new life.
     */
    public void tick() {
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            this.ages[slot]++;
            if (this.ages[slot] < this.lives[slot]) {
                continue;
            }
            int cycle = ++this.cycles[slot];
            long key = key(this.seed, slot, cycle);
            this.lives[slot] = life(key);
            this.ages[slot] = 0;
            place(key, this.positions, slot * 3);
        }
    }

    /**
     * @return the coordinate of the slot on the axis, relative to the corner of the block, before the rise: 0 is the x, y or z of the block's minimum
     * corner.
     * @param axis 0 for x, 1 for y, 2 for z.
     */
    public float position(int slot, int axis) {
        return this.positions[slot * 3 + axis];
    }

    /**
     * @return the age of the slot in ticks, from 0 at its respawn up to its life.
     */
    public int age(int slot) {
        return this.ages[slot];
    }

    /**
     * @return the life of the slot in ticks, which is between {@link #LIFE_MIN_TICKS} and {@link #LIFE_MIN_TICKS} + {@link #LIFE_SPAN_TICKS}.
     */
    public int life(int slot) {
        return this.lives[slot];
    }

    /**
     * @return how many times the slot has respawned.
     */
    public int cycle(int slot) {
        return this.cycles[slot];
    }

    /**
     * @return how far through its life the slot is, from 0 at its respawn to 1 at its end, with the partial tick. Clamped to [0, 1].
     */
    public float progress(int slot, float partialTick) {
        float progress = (this.ages[slot] + partialTick) / this.lives[slot];
        return Math.max(0.0F, Math.min(1.0F, progress));
    }

    /**
     * @return the twinkle of a slot at the progress: 0 at its respawn, 1 halfway through its life, and 0 at its end. A triangle, so it fades in and
     * out at a steady rate.
     */
    public static float envelope(float progress) {
        return 1.0F - Math.abs(2.0F * progress - 1.0F);
    }

    /**
     * @return the size swell of a slot at the progress: 0 at its respawn, 1 halfway through its life, and 0 at its end, eased by a sine.
     */
    public static float swell(float progress) {
        return (float) Math.sin(Math.PI * progress);
    }

    /**
     * @return how far a slot has drifted up at the progress, in blocks: 0 at its respawn and {@link #RISE} at its end.
     */
    public static float rise(float progress) {
        return RISE * progress;
    }

    /**
     * Places a slot in the cube. Each axis is drawn uniformly within {@link #CUBE_HALF_EXTENT} of the centre.
     */
    static void place(long key, float[] out, int offset) {
        for (int axis = 0; axis < 3; axis++) {
            double value = CENTRE + (2.0D * unit(key, 3 + axis) - 1.0D) * CUBE_HALF_EXTENT;
            out[offset + axis] = (float) value;
        }
    }

    private static int life(long key) {
        return LIFE_MIN_TICKS + (int) (unit(key, 1) * LIFE_SPAN_TICKS);
    }

    private static long key(long seed, int slot, int cycle) {
        return mix(seed + slot * GAMMA + cycle);
    }

    /**
     * @return a value in [0, 1) from the key and the index of the draw.
     */
    private static double unit(long key, int index) {
        return (mix(key + index * GAMMA) >>> 11) * UNIT_SCALE;
    }

    /**
     * The SplitMix64 finaliser, a cheap, well mixed hash of a long.
     */
    private static long mix(long value) {
        long z = value;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
