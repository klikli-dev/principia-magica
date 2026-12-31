// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.ray;

import net.minecraft.world.phys.Vec3;

/**
 * Client-free geometry for the Meridian light rays.
 * <p>
 * A ray is built from a soft swaying core ribbon, a wider halo, two or three twisting light strands, travelling pulses, a
 * few glinting motes and an optional arrival glow where the ray meets an optic. Every position is computed from the
 * segment endpoints, the game time with partial tick and a seed derived from the endpoints, so the result is
 * deterministic and cannot jump when another segment is added, removed or changes.
 * <p>
 * The output is written into a reusable {@link Mesh} (interleaved x, y, z, u, v, r, g, b, a) to avoid per-frame
 * allocations. The renderer only converts the vertices to a vertex consumer; all motion and layer decisions live here.
 * The shader interprets the uv channel: x values at or above {@link #UV_RIBBON_MIN} are ribbons with y across the
 * ribbon, x values around {@link #UV_STAR_OFFSET} are star motes and the remaining values are soft glow billboards.
 */
public final class MeridianRayGeometry {

    public enum Character {
        SOLAR,
        LUNAR,
        CHAIN,
        ERROR
    }

    public enum ParticleLevel {
        ALL,
        DECREASED,
        MINIMAL
    }

    public enum Detail {
        FULL,
        MEDIUM,
        FAR
    }

    /**
     * Tuning constants. They are grouped here so the look of the rays can be adjusted without touching the maths.
     */
    public static final float INTENSITY_MAX = 1.5F;
    public static final double CORE_HALF_WIDTH_MIN = 0.026;
    public static final double CORE_HALF_WIDTH_MAX = 0.070;
    public static final double HALO_WIDTH_MIN_FACTOR = 2.4;
    public static final double HALO_WIDTH_MAX_FACTOR = 3.2;
    public static final float CORE_ALPHA_MIN = 0.40F;
    public static final float CORE_ALPHA_MAX = 0.98F;
    public static final float HALO_ALPHA_MIN = 0.06F;
    public static final float HALO_ALPHA_MAX = 0.32F;

    public static final double SWAY_MAX_BLOCKS = 0.14;
    public static final double SWAY_BASE_BLOCKS = 0.010;
    public static final double SWAY_PER_BLOCK = 0.010;

    public static final double FULL_DETAIL_DISTANCE = 18.0;
    public static final double MEDIUM_DETAIL_DISTANCE = 34.0;

    public static final int MAX_STRANDS = 3;
    public static final int MAX_MOTES = 3;
    public static final int MAX_PULSES = 3;
    public static final int CORE_SEGMENTS_MAX = 18;
    public static final int HALO_SEGMENTS_MAX = 10;
    public static final int STRAND_SEGMENTS_MAX = 16;
    public static final int PULSE_SAMPLES = 5;
    public static final int ARRIVAL_GLOW_QUADS = 2;

    public static final double PULSE_SPACING_BLOCKS = 6.0;
    public static final double PULSE_HALF_LENGTH_BLOCKS = 1.05;
    public static final double PULSE_EDGE_FADE = 0.08;

    public static final float STRAND_RADIUS_MIN_FACTOR = 1.8F;
    public static final float STRAND_RADIUS_MAX_FACTOR = 2.8F;
    public static final float STRAND_WIDTH_FACTOR = 0.36F;
    public static final float MOTE_BASE_HALF_SIZE_MIN = 0.045F;
    public static final float MOTE_BASE_HALF_SIZE_MAX = 0.100F;
    public static final float ARRIVAL_GLOW_HALF_SIZE_MIN = 0.24F;
    public static final float ARRIVAL_GLOW_HALF_SIZE_MAX = 0.32F;

    public static final float UV_RIBBON_MIN = 7.5F;
    public static final float UV_CORE = 10.0F;
    public static final float UV_HALO = 9.5F;
    public static final float UV_STRAND = 9.0F;
    public static final float UV_PULSE = 8.5F;
    public static final float UV_STAR_OFFSET = 4.0F;
    public static final float UV_STAR_MIN = 2.5F;

    public static final int FLOATS_PER_VERTEX = 9;
    public static final int VERTICES_PER_QUAD = 4;
    /**
     * Upper bound of the vertices one segment can add at full detail, including motes and arrival glow.
     */
    public static final int MAX_VERTICES_PER_SEGMENT =
            (CORE_SEGMENTS_MAX + HALO_SEGMENTS_MAX + MAX_STRANDS * STRAND_SEGMENTS_MAX
                    + MAX_PULSES * (PULSE_SAMPLES - 1) + ARRIVAL_GLOW_QUADS + MAX_MOTES) * VERTICES_PER_QUAD;
    /**
     * Quad budget for all rays of one dais and frame. Core ribbons are always emitted first, decoration stops when the
     * budget is spent and a very large court degrades the core to a single quad instead of exceeding the budget.
     */
    public static final int MAX_QUADS_PER_DAIS = 8192;
    private static final int INITIAL_QUADS = 64;
    private static final int MAX_SAMPLES = Math.max(CORE_SEGMENTS_MAX, Math.max(HALO_SEGMENTS_MAX, STRAND_SEGMENTS_MAX)) + 1;
    private static final double MIN_SEGMENT_LENGTH = 1.0E-4;
    private static final double TWO_PI = Math.PI * 2.0;

    private static final Style[] STYLES = new Style[Character.values().length];

    static {
        STYLES[Character.SOLAR.ordinal()] = new Style(
                1.0F, 0.050, 0.24, 0.035, 1.0, 0.018, 3, 3, 0.19, 0.085,
                0xFFF4D2, 0xFFF6DD, 0.34F, 0.42F, 0.58F, 0.45F, 0.10F, 0.78F, 0.82F, 1.0F);
        STYLES[Character.LUNAR.ordinal()] = new Style(
                0.85F, 0.030, 0.13, 0.020, 0.75, 0.010, 2, 2, 0.085, 0.045,
                0xE6F3FF, 0xEAF4FF, 0.28F, 0.32F, 0.45F, 0.35F, 0.10F, 0.62F, 0.68F, 0.85F);
        STYLES[Character.CHAIN.ordinal()] = new Style(
                0.95F, 0.044, 0.21, 0.030, 0.90, 0.015, 3, 2, 0.18, 0.070,
                0xFFFFFF, 0xFFFFFF, 0.20F, 0.22F, 0.34F, 0.20F, 0.08F, 0.76F, 0.78F, 1.0F);
        STYLES[Character.ERROR.ordinal()] = new Style(
                0.75F, 0.042, 0.16, 0.026, 0.80, 0.012, 2, 2, 0.11, 0.050,
                0xFFE2CC, 0xFFE2CC, 0.24F, 0.28F, 0.42F, 0.30F, 0.08F, 0.66F, 0.72F, 0.95F);
    }

    private record Style(
            float swayAmplitude,
            double swaySpeed,
            double pulseSpeedBlocksPerTick,
            double strandSpinSpeed,
            double strandTwistFactor,
            double strandWaveSpeed,
            int strandCount,
            int moteCount,
            double moteSpeedBlocksPerTick,
            double moteGlintSpeed,
            int coreTargetRgb,
            int accentTargetRgb,
            float coreLighten,
            float strandLighten,
            float pulseLighten,
            float moteLighten,
            float haloLighten,
            float strandAlpha,
            float pulseAlpha,
            float moteSize
    ) {
    }

    private MeridianRayGeometry() {
    }

    /**
     * Centerline point at normalised position {@code t}. The sway envelope is zero with zero slope at both ends, so the
     * endpoints are pinned exactly and the ray enters and leaves every optic along the traced aim.
     */
    public static Vec3 centerline(double fromX, double fromY, double fromZ, double toX, double toY, double toZ,
                                  double t, double timeTicks, Character character) {
        double[] frame = new double[9];
        double dx = toX - fromX;
        double dy = toY - fromY;
        double dz = toZ - fromZ;
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        long seed = seedFor(fromX, fromY, fromZ, toX, toY, toZ);
        double[] out = new double[3];
        if (!(length > MIN_SEGMENT_LENGTH) || !Double.isFinite(length)) {
            double clamped = clampUnit(t);
            return new Vec3(fromX + dx * clamped, fromY + dy * clamped, fromZ + dz * clamped);
        }
        frame(frame, dx / length, dy / length, dz / length);
        centerPoint(fromX, fromY, fromZ, frame, length, timeTicks, character, seed, clampUnit(t), out);
        return new Vec3(out[0], out[1], out[2]);
    }

    /**
     * Normalised travel progress in [0, 1) of one pulse along a segment. Increases with time, so pulses travel from
     * {@code from} to {@code to}.
     */
    public static double pulseProgress(double fromX, double fromY, double fromZ, double toX, double toY, double toZ,
                                       double timeTicks, Character character, int slot) {
        double length = distance(fromX, fromY, fromZ, toX, toY, toZ);
        if (!(length > MIN_SEGMENT_LENGTH) || !Double.isFinite(length)) {
            return 0.0;
        }
        long seed = seedFor(fromX, fromY, fromZ, toX, toY, toZ);
        return pulseProgress(timeTicks, length, seed, character, slot);
    }

    /**
     * Normalised travel progress in [0, 1) of one mote along a segment. Increases with time, so motes travel from
     * {@code from} to {@code to}.
     */
    public static double moteProgress(double fromX, double fromY, double fromZ, double toX, double toY, double toZ,
                                      double timeTicks, Character character, int slot) {
        double length = distance(fromX, fromY, fromZ, toX, toY, toZ);
        if (!(length > MIN_SEGMENT_LENGTH) || !Double.isFinite(length)) {
            return 0.0;
        }
        long seed = seedFor(fromX, fromY, fromZ, toX, toY, toZ);
        return moteProgress(timeTicks, length, seed, character, slot);
    }

    private static double pulseProgress(double timeTicks, double length, long seed, Character character, int slot) {
        int pulses = pulseCount(length);
        int safeSlot = Math.floorMod(slot, pulses);
        double offset = unit(seed, 30) + (double) safeSlot / pulses;
        return wrap01(timeTicks * (STYLES[character.ordinal()].pulseSpeedBlocksPerTick / length) + offset);
    }

    private static double moteProgress(double timeTicks, double length, long seed, Character character, int slot) {
        int motes = STYLES[character.ordinal()].moteCount;
        int safeSlot = Math.floorMod(slot, motes);
        double offset = unit(seed, 40) + (double) safeSlot / motes;
        return wrap01(timeTicks * (STYLES[character.ordinal()].moteSpeedBlocksPerTick / length) + offset);
    }

    private static int pulseCount(double length) {
        return clampInt((int) Math.round(length / PULSE_SPACING_BLOCKS), 1, MAX_PULSES);
    }

    private static long seedFor(double fromX, double fromY, double fromZ, double toX, double toY, double toZ) {
        long hash = 0x9E3779B97F4A7C15L;
        hash = mixSeed(hash, Double.doubleToLongBits(fromX));
        hash = mixSeed(hash, Double.doubleToLongBits(fromY));
        hash = mixSeed(hash, Double.doubleToLongBits(fromZ));
        hash = mixSeed(hash, Double.doubleToLongBits(toX));
        hash = mixSeed(hash, Double.doubleToLongBits(toY));
        hash = mixSeed(hash, Double.doubleToLongBits(toZ));
        return hash;
    }

    private static long mixSeed(long hash, long value) {
        long z = hash ^ value;
        z ^= z >>> 30;
        z *= 0xBF58476D1CE4E5B9L;
        z ^= z >>> 27;
        z *= 0x94D049BB133111EBL;
        z ^= z >>> 31;
        return z;
    }

    private static double unit(long seed, int salt) {
        long z = mixSeed(seed + salt * 0x9E3779B97F4A7C15L, salt);
        return (z >>> 11) * (1.0 / (1L << 53));
    }

    private static void frame(double[] out, double dx, double dy, double dz) {
        out[0] = dx;
        out[1] = dy;
        out[2] = dz;
        double refX = 0.0;
        double refY = 1.0;
        double refZ = 0.0;
        if (Math.abs(dy) >= 0.9) {
            refX = 1.0;
            refY = 0.0;
        }
        double sx = dy * refZ - dz * refY;
        double sy = dz * refX - dx * refZ;
        double sz = dx * refY - dy * refX;
        double sl = Math.sqrt(sx * sx + sy * sy + sz * sz);
        if (sl < 1.0E-9) {
            sx = 1.0;
            sy = 0.0;
            sz = 0.0;
            sl = 1.0;
        }
        sx /= sl;
        sy /= sl;
        sz /= sl;
        // up = dir x side (right handed orthonormal basis around the ray)
        double ux = dy * sz - dz * sy;
        double uy = dz * sx - dx * sz;
        double uz = dx * sy - dy * sx;
        double ul = Math.sqrt(ux * ux + uy * uy + uz * uz);
        if (ul < 1.0E-9) {
            ux = 0.0;
            uy = 1.0;
            uz = 0.0;
            ul = 1.0;
        }
        out[3] = sx;
        out[4] = sy;
        out[5] = sz;
        out[6] = ux / ul;
        out[7] = uy / ul;
        out[8] = uz / ul;
    }

    private static void centerPoint(double fromX, double fromY, double fromZ, double[] frame, double length,
                                    double time, Character character, long seed, double t, double[] out) {
        Style style = STYLES[character.ordinal()];
        double baseX = fromX + frame[0] * length * t;
        double baseY = fromY + frame[1] * length * t;
        double baseZ = fromZ + frame[2] * length * t;
        double envelope = Math.sin(Math.PI * t);
        envelope *= envelope;
        double amplitude = Math.min(SWAY_MAX_BLOCKS, SWAY_BASE_BLOCKS + SWAY_PER_BLOCK * length) * style.swayAmplitude;
        double phaseA = unit(seed, 11) * TWO_PI;
        double phaseB = unit(seed, 12) * TWO_PI;
        double offSide = amplitude * envelope * sinWave(time, style.swaySpeed, phaseA);
        double offUp = amplitude * envelope * 0.45 * cosWave(time, style.swaySpeed * 0.73, phaseB);
        if (character == Character.ERROR) {
            double tremor = amplitude * envelope * 0.28 * sinWave(time, 0.19, unit(seed, 13) * TWO_PI);
            offSide += tremor;
        }
        out[0] = baseX + frame[3] * offSide + frame[6] * offUp;
        out[1] = baseY + frame[4] * offSide + frame[7] * offUp;
        out[2] = baseZ + frame[5] * offSide + frame[8] * offUp;
    }

    private static float errorFlicker(double time, long seed) {
        double raw = 0.66
                + 0.20 * sinWave(time, 0.19, unit(seed, 21) * TWO_PI)
                + 0.11 * sinWave(time, 0.31, unit(seed, 22) * TWO_PI)
                + 0.06 * sinWave(time, 0.43, unit(seed, 23) * TWO_PI);
        return (float) clamp(raw, 0.28, 1.0);
    }

    private static double sinWave(double time, double radiansPerTick, double phase) {
        double cycles = time * (radiansPerTick / TWO_PI) + phase / TWO_PI;
        return Math.sin((cycles - Math.floor(cycles)) * TWO_PI);
    }

    private static double cosWave(double time, double radiansPerTick, double phase) {
        double cycles = time * (radiansPerTick / TWO_PI) + phase / TWO_PI;
        return Math.cos((cycles - Math.floor(cycles)) * TWO_PI);
    }

    private static double angleAt(double time, double radiansPerTick, double phase) {
        double cycles = time * (radiansPerTick / TWO_PI) + phase / TWO_PI;
        return (cycles - Math.floor(cycles)) * TWO_PI;
    }

    private static double wrap01(double value) {
        return value - Math.floor(value);
    }

    private static double smoothstep(double edge0, double edge1, double x) {
        if (edge1 <= edge0) {
            return x >= edge1 ? 1.0 : 0.0;
        }
        double t = clampUnit((x - edge0) / (edge1 - edge0));
        return t * t * (3.0 - 2.0 * t);
    }

    private static double clampUnit(double value) {
        return value < 0.0 ? 0.0 : Math.min(value, 1.0);
    }

    private static double clamp(double value, double min, double max) {
        return value < min ? min : Math.min(value, max);
    }

    private static int clampInt(int value, int min, int max) {
        return value < min ? min : Math.min(value, max);
    }

    private static double distance(double fromX, double fromY, double fromZ, double toX, double toY, double toZ) {
        double dx = toX - fromX;
        double dy = toY - fromY;
        double dz = toZ - fromZ;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static float mix(float from, float to, float t) {
        return from + (to - from) * t;
    }

    private static float channel(int rgb, int shift) {
        return ((rgb >> shift) & 0xFF) / 255.0F;
    }

    private static float mixChannel(float from, int targetRgb, int shift, float t) {
        return mix(from, channel(targetRgb, shift), t);
    }

    private static float clampChannel(float value) {
        return value < 0.0F ? 0.0F : Math.min(value, 1.0F);
    }

    public static Detail detailFor(double cameraDistance, ParticleLevel particleLevel) {
        Detail detail = cameraDistance <= FULL_DETAIL_DISTANCE ? Detail.FULL
                : cameraDistance <= MEDIUM_DETAIL_DISTANCE ? Detail.MEDIUM : Detail.FAR;
        if (particleLevel == ParticleLevel.DECREASED) {
            detail = detail == Detail.FULL ? Detail.MEDIUM : Detail.FAR;
        } else if (particleLevel == ParticleLevel.MINIMAL) {
            detail = Detail.FAR;
        }
        return detail;
    }

    /**
     * Reusable geometry output for all rays of one dais and frame. Not thread safe; the renderer uses one instance per
     * render thread and builds inside the custom geometry callback during the render phase.
     */
    public static final class Mesh {
        private float[] vertices = new float[INITIAL_QUADS * VERTICES_PER_QUAD * FLOATS_PER_VERTEX];
        private int vertexCount;
        private int quadCount;
        private int quadBudget = MAX_QUADS_PER_DAIS;

        private double time;
        private double camX;
        private double camY;
        private double camZ;
        private ParticleLevel particleLevel = ParticleLevel.ALL;
        private int remainingRays;

        // Current ray
        private double fromX;
        private double fromY;
        private double fromZ;
        private double length;
        private double[] frame = new double[9];
        private Character character = Character.SOLAR;
        private Style style = STYLES[0];
        private long seed;
        private float presence;
        private float flickerFactor = 1.0F;
        private double coreHalfWidth;
        private double haloHalfWidth;
        private double coreAlpha;
        private double haloAlpha;
        private float coreR;
        private float coreG;
        private float coreB;
        private float haloR;
        private float haloG;
        private float haloB;
        private float strandR;
        private float strandG;
        private float strandB;
        private float pulseR;
        private float pulseG;
        private float pulseB;
        private float moteR;
        private float moteG;
        private float moteB;
        private float glowR;
        private float glowG;
        private float glowB;

        // Scratch buffers, reused by every layer of every ray.
        private final double[] pX = new double[MAX_SAMPLES];
        private final double[] pY = new double[MAX_SAMPLES];
        private final double[] pZ = new double[MAX_SAMPLES];
        private final float[] pAlpha = new float[MAX_SAMPLES];
        private final float[] pWidth = new float[MAX_SAMPLES];
        private final double[] point = new double[3];

        public void reset() {
            this.vertexCount = 0;
            this.quadCount = 0;
            this.quadBudget = MAX_QUADS_PER_DAIS;
            this.remainingRays = 0;
        }

        /**
         * Prepares a frame. Positions of the rays and the camera are in the same local coordinate space.
         */
        public void begin(double timeTicks, double cameraX, double cameraY, double cameraZ, ParticleLevel particles) {
            this.begin(timeTicks, cameraX, cameraY, cameraZ, particles, 0);
        }

        /**
         * Prepares a frame and reserves one core quad for each of the {@code rayCount} rays that are about to be added,
         * so decorations never hide a ray in a large court. Pass 0 when the call is not driven by a synced beam list.
         */
        public void begin(double timeTicks, double cameraX, double cameraY, double cameraZ, ParticleLevel particles,
                          int rayCount) {
            this.reset();
            this.time = timeTicks;
            this.camX = cameraX;
            this.camY = cameraY;
            this.camZ = cameraZ;
            this.particleLevel = particles == null ? ParticleLevel.ALL : particles;
            this.remainingRays = Math.max(0, rayCount);
        }

        private boolean canAfford(int quads) {
            return this.quadCount + quads + this.remainingRays <= this.quadBudget;
        }

        public void addRay(double fromX, double fromY, double fromZ, double toX, double toY, double toZ,
                           int rgb, Character character, float intensity, boolean arrivalGlow) {
            double dx = toX - fromX;
            double dy = toY - fromY;
            double dz = toZ - fromZ;
            double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (!(len > MIN_SEGMENT_LENGTH) || !Double.isFinite(len) || !Double.isFinite(fromX) || !Double.isFinite(fromY)
                    || !Double.isFinite(fromZ) || !Double.isFinite(toX) || !Double.isFinite(toY) || !Double.isFinite(toZ)) {
                return;
            }
            if (this.remainingRays > 0) {
                this.remainingRays--;
            }
            this.fromX = fromX;
            this.fromY = fromY;
            this.fromZ = fromZ;
            this.length = len;
            this.character = character == null ? Character.SOLAR : character;
            this.style = STYLES[this.character.ordinal()];
            this.seed = seedFor(fromX, fromY, fromZ, toX, toY, toZ);
            frame(this.frame, dx / len, dy / len, dz / len);

            double midX = (fromX + toX) * 0.5;
            double midY = (fromY + toY) * 0.5;
            double midZ = (fromZ + toZ) * 0.5;
            double viewX = midX - this.camX;
            double viewY = midY - this.camY;
            double viewZ = midZ - this.camZ;
            double cameraDistance = Math.sqrt(viewX * viewX + viewY * viewY + viewZ * viewZ);
            Detail detail = detailFor(cameraDistance, this.particleLevel);

            float norm = (float) clamp(intensity / INTENSITY_MAX, 0.0, 1.0);
            this.presence = (float) Math.sqrt(norm);
            this.flickerFactor = this.character == Character.ERROR
                    ? 0.45F + 0.55F * errorFlicker(this.time, this.seed)
                    : 1.0F;
            this.coreHalfWidth = mix((float) CORE_HALF_WIDTH_MIN, (float) CORE_HALF_WIDTH_MAX, this.presence);
            if (this.character == Character.ERROR) {
                // Error rays also narrow and widen unsteadily, so the fault reads without colour.
                this.coreHalfWidth *= 0.88 + 0.12 * this.flickerFactor;
            }
            this.haloHalfWidth = this.coreHalfWidth * mix((float) HALO_WIDTH_MIN_FACTOR, (float) HALO_WIDTH_MAX_FACTOR, this.presence);
            // Brightness follows the raw intensity so a weak ray is visibly dimmer, not only thinner.
            this.coreAlpha = mix(CORE_ALPHA_MIN, CORE_ALPHA_MAX, norm) * this.flickerFactor;
            this.haloAlpha = mix(HALO_ALPHA_MIN, HALO_ALPHA_MAX, norm) * this.flickerFactor;

            float baseR = channel(rgb, 16);
            float baseG = channel(rgb, 8);
            float baseB = channel(rgb, 0);
            this.coreR = clampChannel(mixChannel(baseR, this.style.coreTargetRgb, 16, this.style.coreLighten));
            this.coreG = clampChannel(mixChannel(baseG, this.style.coreTargetRgb, 8, this.style.coreLighten));
            this.coreB = clampChannel(mixChannel(baseB, this.style.coreTargetRgb, 0, this.style.coreLighten));
            this.haloR = clampChannel(mixChannel(baseR, this.style.accentTargetRgb, 16, this.style.haloLighten));
            this.haloG = clampChannel(mixChannel(baseG, this.style.accentTargetRgb, 8, this.style.haloLighten));
            this.haloB = clampChannel(mixChannel(baseB, this.style.accentTargetRgb, 0, this.style.haloLighten));
            this.strandR = clampChannel(mixChannel(baseR, this.style.accentTargetRgb, 16, this.style.strandLighten));
            this.strandG = clampChannel(mixChannel(baseG, this.style.accentTargetRgb, 8, this.style.strandLighten));
            this.strandB = clampChannel(mixChannel(baseB, this.style.accentTargetRgb, 0, this.style.strandLighten));
            this.pulseR = clampChannel(mixChannel(baseR, this.style.accentTargetRgb, 16, this.style.pulseLighten));
            this.pulseG = clampChannel(mixChannel(baseG, this.style.accentTargetRgb, 8, this.style.pulseLighten));
            this.pulseB = clampChannel(mixChannel(baseB, this.style.accentTargetRgb, 0, this.style.pulseLighten));
            this.moteR = clampChannel(mixChannel(baseR, this.style.accentTargetRgb, 16, this.style.moteLighten));
            this.moteG = clampChannel(mixChannel(baseG, this.style.accentTargetRgb, 8, this.style.moteLighten));
            this.moteB = clampChannel(mixChannel(baseB, this.style.accentTargetRgb, 0, this.style.moteLighten));
            this.glowR = clampChannel(mixChannel(baseR, this.style.accentTargetRgb, 16, 0.16F));
            this.glowG = clampChannel(mixChannel(baseG, this.style.accentTargetRgb, 8, 0.16F));
            this.glowB = clampChannel(mixChannel(baseB, this.style.accentTargetRgb, 0, 0.16F));

            int availableForCore = this.quadBudget - this.quadCount - this.remainingRays;
            if (availableForCore <= 0) {
                return;
            }
            int coreSegments = Math.min(clampInt((int) Math.ceil(len * 1.0), 2, CORE_SEGMENTS_MAX), availableForCore);
            emitCore(coreSegments);

            if (detail == Detail.FULL || detail == Detail.MEDIUM) {
                int haloQuads = clampInt((int) Math.ceil(len * 0.6), 2, HALO_SEGMENTS_MAX);
                if (canAfford(haloQuads)) {
                    emitHalo(haloQuads);
                }
            }

            if (detail == Detail.FULL || detail == Detail.MEDIUM) {
                int strands = detail == Detail.FULL
                        ? this.style.strandCount
                        : Math.max(1, this.style.strandCount - 1);
                int strandQuads = clampInt((int) Math.ceil(len * 0.9), 2, STRAND_SEGMENTS_MAX);
                for (int strand = 0; strand < strands; strand++) {
                    if (!canAfford(strandQuads)) {
                        break;
                    }
                    emitStrand(strand, strandQuads);
                }
            }

            int pulses = pulseCount(len);
            int pulseQuads = PULSE_SAMPLES - 1;
            for (int pulse = 0; pulse < pulses; pulse++) {
                if (!canAfford(pulseQuads)) {
                    break;
                }
                emitPulse(pulse, pulses, pulseQuads);
            }

            if (arrivalGlow && detail != Detail.FAR) {
                if (canAfford(ARRIVAL_GLOW_QUADS)) {
                    emitArrivalGlow(toX, toY, toZ);
                }
            }

            if (detail == Detail.FULL || detail == Detail.MEDIUM) {
                int motes = detail == Detail.FULL
                        ? this.style.moteCount
                        : Math.max(1, this.style.moteCount - 1);
                for (int mote = 0; mote < motes; mote++) {
                    if (!canAfford(1)) {
                        break;
                    }
                    emitMote(mote, motes);
                }
            }
        }

        public int vertexCount() {
            return this.vertexCount;
        }

        public int quadCount() {
            return this.quadCount;
        }

        public int quadBudget() {
            return this.quadBudget;
        }

        public float[] vertices() {
            return this.vertices;
        }

        private void sampleCenter(double t) {
            centerPoint(this.fromX, this.fromY, this.fromZ, this.frame, this.length, this.time,
                    this.character, this.seed, t, this.point);
        }

        private void fillCenterline(int segments, double widthStart, double widthEnd, float alphaStart, float alphaEnd) {
            int count = segments + 1;
            for (int i = 0; i < count; i++) {
                double t = (double) i / segments;
                sampleCenter(t);
                this.pX[i] = this.point[0];
                this.pY[i] = this.point[1];
                this.pZ[i] = this.point[2];
                this.pWidth[i] = (float) mix((float) widthStart, (float) widthEnd, (float) t);
                this.pAlpha[i] = mix(alphaStart, alphaEnd, (float) t);
            }
        }

        private void emitCore(int segments) {
            fillCenterline(segments, this.coreHalfWidth, this.coreHalfWidth, (float) this.coreAlpha, (float) this.coreAlpha);
            emitRibbon(segments + 1, UV_CORE, this.coreR, this.coreG, this.coreB);
        }

        private void emitHalo(int segments) {
            fillCenterline(segments, this.haloHalfWidth, this.haloHalfWidth, (float) this.haloAlpha, (float) this.haloAlpha);
            emitRibbon(segments + 1, UV_HALO, this.haloR, this.haloG, this.haloB);
        }

        private void emitStrand(int strandIndex, int segments) {
            double radiusMax = this.coreHalfWidth
                    * mix(STRAND_RADIUS_MIN_FACTOR, STRAND_RADIUS_MAX_FACTOR, this.presence);
            double basePhase = unit(this.seed, 100 + strandIndex * 17) * TWO_PI;
            double twistVariation = 0.80 + 0.40 * unit(this.seed, 101 + strandIndex * 17);
            double turns = clamp(this.length * 0.14 * this.style.strandTwistFactor * twistVariation, 0.25, 2.4);
            double wobblePhase = unit(this.seed, 102 + strandIndex * 17) * TWO_PI;
            double fadePhase = unit(this.seed, 103 + strandIndex * 17) * TWO_PI;
            double radiusPhase = unit(this.seed, 104 + strandIndex * 17) * TWO_PI;
            double wobbleTurns = 0.60 + 0.35 * unit(this.seed, 105 + strandIndex * 17);
            double spin = angleAt(this.time, this.style.strandSpinSpeed, basePhase);
            double fadeTravel = this.style.strandWaveSpeed * 0.35;
            double strandHalfWidth = Math.max(0.007, this.coreHalfWidth * STRAND_WIDTH_FACTOR);
            float strandAlpha = this.style.strandAlpha * (0.65F + 0.35F * this.presence) * this.flickerFactor;

            int count = segments + 1;
            for (int i = 0; i < count; i++) {
                double t = (double) i / segments;
                sampleCenter(t);
                double pinch = Math.max(0.0, Math.sin(Math.PI * t));
                double envelope = Math.pow(pinch, 1.15);
                double radiusPulse = 0.66 + 0.34 * sinWave(this.time, this.style.strandWaveSpeed * 0.8,
                        radiusPhase + TWO_PI * t * 1.3);
                double radius = radiusMax * envelope * radiusPulse;
                double wobble = 0.85 * Math.sin(TWO_PI * (t * wobbleTurns) + wobblePhase
                        - angleAt(this.time, this.style.strandWaveSpeed * 1.3, 0.0));
                double angle = spin + TWO_PI * turns * t + wobble;
                double cos = Math.cos(angle) * radius;
                double sin = Math.sin(angle) * radius;
                this.pX[i] = this.point[0] + this.frame[3] * cos + this.frame[6] * sin;
                this.pY[i] = this.point[1] + this.frame[4] * cos + this.frame[7] * sin;
                this.pZ[i] = this.point[2] + this.frame[5] * cos + this.frame[8] * sin;
                double fadeWave = 0.5 + 0.5 * sinWave(this.time, -fadeTravel, fadePhase - TWO_PI * t * 1.1);
                double fade = Math.pow(pinch, 0.65) * (0.42 + 0.58 * fadeWave * fadeWave);
                this.pAlpha[i] = (float) (strandAlpha * fade);
                this.pWidth[i] = (float) (strandHalfWidth * (0.80 + 0.30 * fadeWave));
            }
            emitRibbon(count, UV_STRAND, this.strandR, this.strandG, this.strandB);
        }

        private void emitPulse(int pulseIndex, int pulses, int windowQuads) {
            double progress = pulseProgress(this.time, this.length, this.seed, this.character, pulseIndex);
            double edgeFade = smoothstep(0.0, PULSE_EDGE_FADE, progress)
                    * smoothstep(0.0, PULSE_EDGE_FADE, 1.0 - progress);
            if (edgeFade <= 1.0E-6) {
                emitDegeneratePulse(windowQuads);
                return;
            }
            double halfSpan = Math.min(0.35, PULSE_HALF_LENGTH_BLOCKS / this.length);
            int count = PULSE_SAMPLES;
            double pulseWidth = this.coreHalfWidth * (1.90 + 0.50 * this.presence);
            float baseAlpha = this.style.pulseAlpha * (0.65F + 0.35F * this.presence) * this.flickerFactor;
            double endWeight = Math.exp(-4.0);
            for (int i = 0; i < count; i++) {
                double u = -1.0 + 2.0 * i / (count - 1);
                double t = clamp(progress + u * halfSpan, 0.0, 1.0);
                sampleCenter(t);
                this.pX[i] = this.point[0];
                this.pY[i] = this.point[1];
                this.pZ[i] = this.point[2];
                double weight = (Math.exp(-4.0 * u * u) - endWeight) / (1.0 - endWeight);
                // Brighter head toward the target and a softer tail behind, so even a still frame reads as travelling forward.
                double travel = 1.0 + 0.38 * u;
                this.pAlpha[i] = (float) (baseAlpha * weight * travel * edgeFade);
                this.pWidth[i] = (float) (pulseWidth * (0.72 + 0.28 * weight));
            }
            emitRibbon(count, UV_PULSE, this.pulseR, this.pulseG, this.pulseB);
        }

        private void emitDegeneratePulse(int windowQuads) {
            // Keeps the vertex count of a segment stable while a pulse is exactly at an endpoint (invisible anyway).
            for (int i = 0; i < windowQuads; i++) {
                emitQuad(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F,
                        UV_PULSE, this.pulseR, this.pulseG, this.pulseB, 0.0F, 0.0F);
            }
        }

        private void emitMote(int moteIndex, int motes) {
            double progress = moteProgress(this.time, this.length, this.seed, this.character, moteIndex);
            double pinch = Math.max(0.0, Math.sin(Math.PI * progress));
            double fade = Math.pow(pinch, 0.55);
            sampleCenter(progress);
            double orbitPhase = unit(this.seed, 200 + moteIndex * 13) * TWO_PI;
            double orbitAngle = angleAt(this.time, this.style.moteGlintSpeed * 0.35,
                    orbitPhase + TWO_PI * moteIndex / motes);
            double orbitRadius = this.coreHalfWidth * (0.75 + 0.45 * this.presence) * pinch;
            double orbitCos = Math.cos(orbitAngle) * orbitRadius;
            double orbitSin = Math.sin(orbitAngle) * orbitRadius;
            double cx = this.point[0] + this.frame[3] * orbitCos + this.frame[6] * orbitSin;
            double cy = this.point[1] + this.frame[4] * orbitCos + this.frame[7] * orbitSin;
            double cz = this.point[2] + this.frame[5] * orbitCos + this.frame[8] * orbitSin;

            double twinklePhase = unit(this.seed, 201 + moteIndex * 13) * TWO_PI;
            double wave = 0.5 + 0.5 * sinWave(this.time, this.style.moteGlintSpeed, twinklePhase);
            double twinkle = 0.35 + 0.65 * wave * wave;
            double halfSize = mix(MOTE_BASE_HALF_SIZE_MIN, MOTE_BASE_HALF_SIZE_MAX, this.presence)
                    * this.style.moteSize * (0.80 + 0.30 * twinkle) * (0.55 + 0.45 * fade);
            float alpha = (float) (mix(0.65F, 1.0F, this.presence) * fade * twinkle
                    * (this.character == Character.ERROR ? this.flickerFactor : 1.0F));
            emitBillboard(cx, cy, cz, halfSize, this.moteR, this.moteG, this.moteB, alpha, UV_STAR_OFFSET);
        }

        private void emitArrivalGlow(double toX, double toY, double toZ) {
            double breath = 0.85 + 0.15 * sinWave(this.time, 0.045, unit(this.seed, 50) * TWO_PI);
            double outerSize = mix(ARRIVAL_GLOW_HALF_SIZE_MIN, ARRIVAL_GLOW_HALF_SIZE_MAX, this.presence);
            float outerAlpha = (float) (mix(0.18F, 0.30F, this.presence) * breath * this.flickerFactor);
            float innerAlpha = (float) (mix(0.30F, 0.50F, this.presence) * breath * this.flickerFactor);
            emitBillboard(toX, toY, toZ, outerSize, this.glowR, this.glowG, this.glowB, outerAlpha, 0.0F);
            emitBillboard(toX, toY, toZ, outerSize * 0.45, this.coreR, this.coreG, this.coreB, innerAlpha, 0.0F);
        }

        private void emitRibbon(int count, float uvX, float r, float g, float b) {
            if (count < 2) {
                return;
            }
            double prevLeftX = 0.0;
            double prevLeftY = 0.0;
            double prevLeftZ = 0.0;
            double prevRightX = 0.0;
            double prevRightY = 0.0;
            double prevRightZ = 0.0;
            float prevAlpha = 0.0F;
            for (int i = 0; i < count; i++) {
                int prev = Math.max(i - 1, 0);
                int next = Math.min(i + 1, count - 1);
                double tx = this.pX[next] - this.pX[prev];
                double ty = this.pY[next] - this.pY[prev];
                double tz = this.pZ[next] - this.pZ[prev];
                double vx = this.camX - this.pX[i];
                double vy = this.camY - this.pY[i];
                double vz = this.camZ - this.pZ[i];
                double sx = ty * vz - tz * vy;
                double sy = tz * vx - tx * vz;
                double sz = tx * vy - ty * vx;
                double sl = Math.sqrt(sx * sx + sy * sy + sz * sz);
                if (sl < 1.0E-9) {
                    sx = this.frame[3];
                    sy = this.frame[4];
                    sz = this.frame[5];
                } else {
                    sx /= sl;
                    sy /= sl;
                    sz /= sl;
                }
                double width = this.pWidth[i];
                double ox = sx * width;
                double oy = sy * width;
                double oz = sz * width;
                double leftX = this.pX[i] - ox;
                double leftY = this.pY[i] - oy;
                double leftZ = this.pZ[i] - oz;
                double rightX = this.pX[i] + ox;
                double rightY = this.pY[i] + oy;
                double rightZ = this.pZ[i] + oz;
                float alpha = this.pAlpha[i];
                if (i > 0 && canAfford(1)) {
                    emitQuad(prevLeftX, prevLeftY, prevLeftZ, prevRightX, prevRightY, prevRightZ,
                            rightX, rightY, rightZ, leftX, leftY, leftZ,
                            uvX, r, g, b, prevAlpha, alpha);
                }
                prevLeftX = leftX;
                prevLeftY = leftY;
                prevLeftZ = leftZ;
                prevRightX = rightX;
                prevRightY = rightY;
                prevRightZ = rightZ;
                prevAlpha = alpha;
            }
        }

        private void emitBillboard(double cx, double cy, double cz, double halfSize, float r, float g, float b,
                                   float alpha, float shapeOffsetU) {
            if (!canAfford(1)) {
                return;
            }
            double vx = cx - this.camX;
            double vy = cy - this.camY;
            double vz = cz - this.camZ;
            double vl = Math.sqrt(vx * vx + vy * vy + vz * vz);
            if (vl < 1.0E-7) {
                vx = 0.0;
                vy = 0.0;
                vz = -1.0;
            } else {
                vx /= vl;
                vy /= vl;
                vz /= vl;
            }
            double rx = -vz;
            double rz = vx;
            double rl = Math.sqrt(rx * rx + rz * rz);
            if (rl < 1.0E-6) {
                rx = 1.0;
                rz = 0.0;
                rl = 1.0;
            }
            rx /= rl;
            rz /= rl;
            // right = normalize(cross(view, worldUp)) with y = 0, up = cross(right, view)
            double ux = -rz * vy;
            double uy = rz * vx - rx * vz;
            double uz = rx * vy;
            double ul = Math.sqrt(ux * ux + uy * uy + uz * uz);
            if (ul < 1.0E-6) {
                ux = 0.0;
                uy = 1.0;
                uz = 0.0;
                ul = 1.0;
            }
            ux /= ul;
            uy /= ul;
            uz /= ul;
            double rxH = rx * halfSize;
            double rzH = rz * halfSize;
            double uxH = ux * halfSize;
            double uyH = uy * halfSize;
            double uzH = uz * halfSize;
            float a = clampChannel(alpha);
            // corners: localX, localY = (-1,-1), (1,-1), (1,1), (-1,1)
            emitBillboardVertex(cx - rxH - uxH, cy - uyH, cz - rzH - uzH, shapeOffsetU - 1.0F, -1.0F, r, g, b, a);
            emitBillboardVertex(cx + rxH - uxH, cy - uyH, cz + rzH - uzH, shapeOffsetU + 1.0F, -1.0F, r, g, b, a);
            emitBillboardVertex(cx + rxH + uxH, cy + uyH, cz + rzH + uzH, shapeOffsetU + 1.0F, 1.0F, r, g, b, a);
            emitBillboardVertex(cx - rxH + uxH, cy + uyH, cz - rzH + uzH, shapeOffsetU - 1.0F, 1.0F, r, g, b, a);
            this.quadCount++;
        }

        private void emitBillboardVertex(double x, double y, double z, float u, float v,
                                         float r, float g, float b, float a) {
            ensureCapacity();
            int index = this.vertexCount * FLOATS_PER_VERTEX;
            float[] out = this.vertices;
            out[index] = (float) x;
            out[index + 1] = (float) y;
            out[index + 2] = (float) z;
            out[index + 3] = u;
            out[index + 4] = v;
            out[index + 5] = clampChannel(r);
            out[index + 6] = clampChannel(g);
            out[index + 7] = clampChannel(b);
            out[index + 8] = a;
            this.vertexCount++;
        }

        private void emitQuad(double lx0, double ly0, double lz0, double rx0, double ry0, double rz0,
                              double rx1, double ry1, double rz1, double lx1, double ly1, double lz1,
                              float uvX, float r, float g, float b, float alpha0, float alpha1) {
            if (!canAfford(1)) {
                return;
            }
            float cr = clampChannel(r);
            float cg = clampChannel(g);
            float cb = clampChannel(b);
            emitRibbonVertex(lx0, ly0, lz0, uvX, 0.0F, cr, cg, cb, clampChannel(alpha0));
            emitRibbonVertex(rx0, ry0, rz0, uvX, 1.0F, cr, cg, cb, clampChannel(alpha0));
            emitRibbonVertex(rx1, ry1, rz1, uvX, 1.0F, cr, cg, cb, clampChannel(alpha1));
            emitRibbonVertex(lx1, ly1, lz1, uvX, 0.0F, cr, cg, cb, clampChannel(alpha1));
            this.quadCount++;
        }

        private void emitRibbonVertex(double x, double y, double z, float u, float v,
                                      float r, float g, float b, float a) {
            ensureCapacity();
            int index = this.vertexCount * FLOATS_PER_VERTEX;
            float[] out = this.vertices;
            out[index] = (float) x;
            out[index + 1] = (float) y;
            out[index + 2] = (float) z;
            out[index + 3] = u;
            out[index + 4] = v;
            out[index + 5] = r;
            out[index + 6] = g;
            out[index + 7] = b;
            out[index + 8] = a;
            this.vertexCount++;
        }

        private void ensureCapacity() {
            int needed = (this.vertexCount + 1) * FLOATS_PER_VERTEX;
            if (needed <= this.vertices.length) {
                return;
            }
            int grown = Math.max(needed, this.vertices.length * 2);
            float[] next = new float[grown];
            System.arraycopy(this.vertices, 0, next, 0, this.vertexCount * FLOATS_PER_VERTEX);
            this.vertices = next;
        }
    }
}
