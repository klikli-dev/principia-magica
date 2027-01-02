// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.client;

import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Builds the procedural channel ray meshes for the Casting Stylus lenses and their endpoint effects. Positions are in
 * camera-relative world coordinates, the camera sits at the origin. Output uses the same interleaved layout and UV
 * encoding as {@code MeridianRayGeometry} so it renders through the existing {@code MeridianRenderTypes.RAY} shader:
 * x >= 7.5 ribbons (y across), 2.5..5.5 star motes, otherwise soft glow billboards.
 * <p>
 * Widths scale with distance to the camera so first-person rays stay slender while never becoming invisible at range.
 * Scratch buffers are reused; nothing is allocated per vertex.
 */
public final class StylusChannelGeometry {

    public static final int DETAIL_ALL = 0;
    public static final int DETAIL_DECREASED = 1;
    public static final int DETAIL_MINIMAL = 2;

    public enum Style {
        CLEAVING_SOLAR,
        CLEAVING_LUNAR,
        SEARING_SOLAR,
        MENDING_VITAL,
        MENDING_WITHER,
        SIPHON
    }

    private static final float UV_CORE = 10.0F;
    private static final float UV_HALO = 9.5F;
    private static final float UV_STRAND = 9.0F;
    private static final float UV_PULSE = 8.5F;
    private static final float UV_STAR = 4.0F;
    private static final float UV_GLOW = 0.0F;

    public static final double MAX_FLAME_LICK_LENGTH = 0.24;

    private static final int MAX_SAMPLES = 32;
    private static final double TWO_PI = Math.PI * 2.0;

    private final Mesh mesh;
    private final double[] pX = new double[MAX_SAMPLES];
    private final double[] pY = new double[MAX_SAMPLES];
    private final double[] pZ = new double[MAX_SAMPLES];
    private final float[] pWidth = new float[MAX_SAMPLES];
    private final float[] pAlpha = new float[MAX_SAMPLES];
    private final double[] frame = new double[9];
    private final double[] point = new double[3];

    private double time;
    private int detail = DETAIL_ALL;
    private double fromX;
    private double fromY;
    private double fromZ;
    private double length;
    private long seed;

    private float coreR;
    private float coreG;
    private float coreB;
    private float haloR;
    private float haloG;
    private float haloB;
    private float bodyR;
    private float bodyG;
    private float bodyB;
    private float strandR;
    private float strandG;
    private float strandB;
    private float pulseR;
    private float pulseG;
    private float pulseB;
    private float moteR;
    private float moteG;
    private float moteB;

    public StylusChannelGeometry(Mesh mesh) {
        this.mesh = mesh;
    }

    public void begin(double timeTicks, int particleDetail) {
        this.time = timeTicks;
        this.detail = particleDetail;
        this.mesh.reset();
    }

    public Mesh mesh() {
        return this.mesh;
    }

    public void addRay(double fromX, double fromY, double fromZ, double toX, double toY, double toZ,
                       int rgb, Style style, float strength, boolean starved, boolean selfTarget,
                       boolean reverseFlow) {
        double dx = toX - fromX;
        double dy = toY - fromY;
        double dz = toZ - fromZ;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (!(len > 1.0E-4) || !Double.isFinite(len)) {
            return;
        }
        this.fromX = fromX;
        this.fromY = fromY;
        this.fromZ = fromZ;
        this.length = len;
        this.seed = seedFor(fromX, fromY, fromZ, toX, toY, toZ);
        frame(this.frame, dx / len, dy / len, dz / len);

        float intensity = clamp01(strength);
        if (starved) {
            intensity *= 0.50F;
        }
        boolean weak = strength < 0.7F;
        float presence = (float) Math.sqrt(Mth.clamp(intensity, 0.0F, 1.0F));

        int baseRgb = rgb & 0xFFFFFF;
        int solar = StylusLightMode.SOLAR.color();
        int solarHigh = StylusLightMode.SOLAR.highlightColor();
        int lunar = StylusLightMode.LUNAR.color();
        int lunarHigh = StylusLightMode.LUNAR.highlightColor();
        float haloAngular;
        float bodyAngular;
        float coreAngular;
        float strandAngular;
        float haloAlpha;
        float bodyAlpha;
        float coreAlpha;
        int strands = 0;
        int pulses = 0;
        int motes = 0;
        double swayAmplitude = 0.004 + len * 0.0014;
        double pulseSpeed = 0.55;
        double moteSpeed = 0.40;
        double strandTurns = clamp(len * 0.18, 0.7, 2.2);
        float strandRadiusFactor = 2.4F;
        float strandWidthFactor = 0.30F;
        boolean motesReverse = false;
        boolean pulseReverse = false;
        boolean softRibbons = false;
        boolean flameLicks = false;
        int licks = 0;
        float arrivalGlow = 0.0F;

        switch (style) {
            case CLEAVING_SOLAR -> {
                this.coreRgb(mix(solarHigh, 0xFFFFFF, 0.45F));
                this.haloRgb(mix(solar, 0xFFB347, 0.25F));
                this.bodyRgb(mix(solar, solarHigh, 0.35F));
                this.strandRgb(mix(solarHigh, 0xFFFFFF, 0.55F));
                this.pulseRgb(0xFFF4CC);
                this.moteRgb(0xFFE58A);
                haloAngular = 0.0140F;
                bodyAngular = 0.0058F;
                coreAngular = 0.0023F;
                strandAngular = 0.0032F;
                haloAlpha = 0.55F;
                bodyAlpha = 0.90F;
                coreAlpha = 1.0F;
                strands = 2;
                pulses = clampInt((int) Math.round(len / 1.8), 2, 6);
                motes = 3;
                pulseSpeed = 0.68;
                moteSpeed = 0.42;
                strandRadiusFactor = 5.2F;
                strandWidthFactor = 0.28F;
                strandTurns = clamp(len * 0.42, 1.0, 3.0);
                arrivalGlow = 0.55F;
            }
            case CLEAVING_LUNAR -> {
                this.coreRgb(mix(lunarHigh, 0xFFFFFF, 0.30F));
                this.haloRgb(mix(lunar, 0x8FB8FF, 0.3F));
                this.bodyRgb(mix(lunar, lunarHigh, 0.45F));
                this.strandRgb(lunarHigh);
                this.pulseRgb(0xE6F1FF);
                this.moteRgb(mix(lunarHigh, 0xCDE2FF, 0.4F));
                haloAngular = 0.0130F;
                bodyAngular = 0.0054F;
                coreAngular = 0.0021F;
                strandAngular = 0.0028F;
                haloAlpha = 0.45F;
                bodyAlpha = 0.80F;
                coreAlpha = 1.0F;
                strands = 2;
                pulses = clampInt((int) Math.round(len / 3.2), 1, 4);
                motes = 2;
                pulseSpeed = 0.27;
                moteSpeed = 0.22;
                strandTurns = clamp(len * 0.12, 0.5, 1.6);
                strandRadiusFactor = 4.6F;
                strandWidthFactor = 0.26F;
                strandTurns = clamp(len * 0.26, 0.7, 2.2F);
                arrivalGlow = 0.42F;
            }
            case SEARING_SOLAR -> {
                this.coreRgb(mix(0xFFFBE6, 0xFFFFFF, 0.85F));
                this.haloRgb(0xFF6A14);
                this.bodyRgb(0xFFAA3B);
                this.strandRgb(0xFFD27A);
                this.pulseRgb(0xFFF5CC);
                this.moteRgb(0xFFBB55);
                haloAngular = 0.0235F;
                bodyAngular = 0.0105F;
                coreAngular = 0.0040F;
                strandAngular = 0.0032F;
                haloAlpha = 0.76F;
                bodyAlpha = 1.0F;
                coreAlpha = 1.0F;
                strands = 0;
                pulses = clampInt((int) Math.round(len / 4.2), 2, 5);
                motes = clampInt((int) Math.round(len / 1.8), 3, 10);
                pulseSpeed = 1.15;
                moteSpeed = 0.95;
                swayAmplitude = 0.012 + len * 0.0025;
                flameLicks = true;
                licks = clampInt((int) Math.round(len / 1.1), 5, 10);
                arrivalGlow = 0.72F;
            }
            case MENDING_VITAL -> {
                this.coreRgb(mix(solarHigh, 0xEFFFF0, 0.35F));
                this.haloRgb(mix(solar, 0xB8F5C8, 0.38F));
                this.bodyRgb(mix(solar, 0xD6F0B4, 0.42F));
                this.strandRgb(0xFFFDE6);
                this.pulseRgb(0xFFF6D8);
                this.moteRgb(mix(0xFFF3C0, 0xC8FFD8, 0.35F));
                haloAngular = 0.0180F;
                bodyAngular = 0.0100F;
                coreAngular = 0.0023F;
                strandAngular = 0.0100F;
                haloAlpha = 0.55F;
                bodyAlpha = 0.88F;
                coreAlpha = 1.0F;
                strands = 2;
                pulses = clampInt((int) Math.round(len / 5.0), 1, 2);
                motes = clampInt((int) Math.round(len / 1.5), 3, 8);
                pulseSpeed = 0.24;
                moteSpeed = 0.34;
                swayAmplitude = 0.030 + len * 0.007;
                strandTurns = clamp(len * 0.20, 0.8, 2.4);
                strandRadiusFactor = 3.0F;
                strandWidthFactor = 0.62F;
                softRibbons = true;
                arrivalGlow = 0.72F;
            }
            case MENDING_WITHER -> {
                this.coreRgb(mix(lunarHigh, 0xD8C0FF, 0.38F));
                this.haloRgb(0x7452C8);
                this.bodyRgb(0x8A65DA);
                this.strandRgb(0xB395FF);
                this.pulseRgb(0xD4C2FF);
                this.moteRgb(0xB89AFF);
                haloAngular = 0.0165F;
                bodyAngular = 0.0090F;
                coreAngular = 0.0022F;
                strandAngular = 0.0090F;
                haloAlpha = 0.58F;
                bodyAlpha = 0.88F;
                coreAlpha = 0.98F;
                strands = 2;
                pulses = 0;
                motes = clampInt((int) Math.round(len / 2.4), 2, 6);
                pulseSpeed = 0.22;
                moteSpeed = 0.36;
                swayAmplitude = 0.026 + len * 0.006;
                strandTurns = clamp(len * 0.16, 0.7, 2.0);
                strandRadiusFactor = 2.7F;
                strandWidthFactor = 0.52F;
                softRibbons = true;
                motesReverse = true;
                arrivalGlow = 0.52F;
            }
            case SIPHON -> {
                this.coreRgb(mix(lighten(baseRgb, 0.55F), 0xFFFFFF, 0.25F));
                this.haloRgb(baseRgb);
                this.bodyRgb(mix(baseRgb, lighten(baseRgb, 0.45F), 0.55F));
                this.strandRgb(lighten(baseRgb, 0.40F));
                this.pulseRgb(lighten(baseRgb, 0.60F));
                this.moteRgb(lighten(baseRgb, 0.50F));
                haloAngular = 0.0150F;
                bodyAngular = 0.0070F;
                coreAngular = 0.0021F;
                strandAngular = 0.0070F;
                haloAlpha = 0.55F;
                bodyAlpha = 0.88F;
                coreAlpha = 1.0F;
                strands = 1;
                pulses = 0;
                motes = 4;
                moteSpeed = 0.42;
                swayAmplitude = 0.018 + len * 0.004;
                strandTurns = 1.0;
                strandRadiusFactor = 2.2F;
                strandWidthFactor = 0.45F;
                softRibbons = true;
                motesReverse = true;
                arrivalGlow = 0.38F;
            }
            default -> {
                return;
            }
        }
        if (reverseFlow) {
            motesReverse = true;
            pulseReverse = true;
        }
        if (weak) {
            intensity *= 0.72F;
            haloAlpha *= 0.55F;
            bodyAlpha *= 0.65F;
            coreAlpha *= 0.78F;
            motes = Math.max(1, motes / 2);
            pulses = Math.max(0, pulses - 1);
            arrivalGlow *= 0.4F;
        }
        if (starved) {
            haloAlpha *= 0.35F;
            bodyAlpha *= 0.45F;
            coreAlpha *= 0.55F;
            strands = 0;
            pulses = 0;
            motes = detail == DETAIL_ALL ? 1 : 0;
            flameLicks = false;
            arrivalGlow = 0.0F;
        }
        if (detail >= DETAIL_DECREASED) {
            motes = Math.max(0, motes / 2);
            pulses = Math.max(0, pulses - 1);
            licks = Math.max(1, licks / 2);
        }
        if (detail >= DETAIL_MINIMAL) {
            motes = 0;
            pulses = 0;
            licks = 0;
            strands = 0;
            flameLicks = false;
            arrivalGlow = 0.0F;
        }
        if (!this.mesh.canAfford(4096)) {
            return;
        }

        double flicker = starved
                ? 0.45 + 0.30 * sinWave(this.time, 1.35, unit(this.seed, 77) * TWO_PI)
                + 0.15 * sinWave(this.time, 2.15, unit(this.seed, 78) * TWO_PI)
                : 1.0;
        if (starved) {
            flicker = clamp(flicker, 0.18, 0.85);
        }
        float flickerF = (float) flicker;
        float widthScale = starved ? 0.68F : (weak ? 0.78F : 1.0F);
        float alphaScale = presence * flickerF;
        if (style == Style.SEARING_SOLAR && !starved) {
            // Live flame flicker: dual-frequency pulse so the lance crackles with orange-white heat instead of
            // sitting steady like the golden Cleaving ray.
            double phase = unit(this.seed, 71) * TWO_PI;
            double rapid = 0.65 * sinWave(this.time, 1.9, phase) + 0.35 * sinWave(this.time, 4.3, phase + 1.7);
            double swell = 0.70 * sinWave(this.time, 2.6, phase + 0.9) + 0.30 * sinWave(this.time, 5.1, phase + 2.4);
            alphaScale *= (float) (0.84 + 0.16 * rapid);
            widthScale *= (float) (0.90 + 0.16 * swell);
        }


        // Core, body and halo ribbons share one centerline.
        int segments = clampInt((int) Math.ceil(len * 1.1), 4, detail >= DETAIL_MINIMAL ? 8 : 16);
        this.fillCenterline(segments, len, swayAmplitude, style);
        // Halo
        this.applyWidths(segments, haloAngular, 0.003F, 0.10F, widthScale);
        this.fillAlpha(segments, haloAlpha * alphaScale, style, true);
        this.emitCenterlineRibbon(segments, UV_HALO, this.haloR, this.haloG, this.haloB);
        // Body
        this.applyWidths(segments, bodyAngular, 0.0022F, 0.045F, widthScale);
        this.fillAlpha(segments, bodyAlpha * alphaScale, style, false);
        this.emitCenterlineRibbon(segments, UV_PULSE, this.bodyR, this.bodyG, this.bodyB);
        // Bright core
        this.applyWidths(segments, coreAngular, 0.0017F, 0.016F, widthScale);
        this.fillAlpha(segments, coreAlpha * alphaScale, style, false);
        this.emitCenterlineRibbon(segments, UV_CORE, this.coreR, this.coreG, this.coreB);

        if (flameLicks && licks > 0) {
            this.emitFlameLicks(licks, len, widthScale, alphaScale);
        }

        if (pulses > 0) {
            for (int p = 0; p < pulses; p++) {
                double progress = wrap01(this.time * (pulseSpeed / len) + unit(this.seed, 30) + (double) p / pulses);
                if (pulseReverse) {
                    progress = 1.0 - progress;
                }
                this.emitPulse(progress, len, swayAmplitude, style, starved ? 0.45F : 1.0F, alphaScale);
            }
        }
        if (strands > 0) {
            for (int strand = 0; strand < strands; strand++) {
                this.emitStrand(strand, strands, len, style, softRibbons, strandAngular, strandWidthFactor,
                        strandRadiusFactor, strandTurns, alphaScale, starved);
            }
        }

        if (motes > 0) {
            for (int m = 0; m < motes; m++) {
                double progress = wrap01(this.time * (moteSpeed / len) + unit(this.seed, 40) + (double) m / motes);
                if (motesReverse) {
                    progress = 1.0 - progress;
                }
                this.emitMote(progress, len, swayAmplitude, style, m, alphaScale, widthScale);
            }
        }

        if (starved && detail == DETAIL_ALL) {
            // A couple of dying sputter flecks near the emitter.
            double sputter = wrap01(this.time * 0.75 + unit(this.seed, 91));
            this.sampleCenter(sputter * Math.min(1.0, 2.0 / Math.max(len, 0.1)), len, swayAmplitude, style);
            float size = 0.035F;
            this.mesh.addBillboard(this.point[0], this.point[1], this.point[2], size,
                    this.moteR, this.moteG, this.moteB, 0.45F * flickerF, UV_STAR);
        }

        if (arrivalGlow > 0.0F) {
            double endX = this.fromX + frame[0] * len;
            double endY = this.fromY + frame[1] * len;
            double endZ = this.fromZ + frame[2] * len;
            double endDistance = distanceToCamera(endX, endY, endZ);
            // Never draw the arrival glow on a self-target ray or right against the camera: it would hang across
            // the caster's own face when the ray ends at the body, the camera or in empty air at point blank.
            if (!selfTarget && endDistance > 0.85) {
                float size = (float) clamp((float) (endDistance * 0.022), 0.045F, 0.16F)
                        * (0.75F + 0.5F * presence);
                this.mesh.addBillboard(endX, endY, endZ, size * 1.55F, this.haloR, this.haloG, this.haloB,
                        arrivalGlow * 0.55F * alphaScale, UV_GLOW);
                this.mesh.addBillboard(endX, endY, endZ, size * 0.75F, this.coreR, this.coreG, this.coreB,
                        arrivalGlow * 0.90F * alphaScale, UV_GLOW);
            }
        }
    }

    private void fillCenterline(int segments, double len, double swayAmplitude, Style style) {
        for (int i = 0; i <= segments; i++) {
            double t = (double) i / segments;
            this.sampleCenter(t, len, swayAmplitude, style);
            this.pX[i] = this.point[0];
            this.pY[i] = this.point[1];
            this.pZ[i] = this.point[2];
        }
    }

    private void applyWidths(int segments, float angular, float min, float max, float widthScale) {
        for (int i = 0; i <= segments; i++) {
            double dist = distanceToCamera(this.pX[i], this.pY[i], this.pZ[i]);
            this.pWidth[i] = Mth.clamp((float) (dist * angular), min, max) * widthScale;
        }
    }

    private void fillAlpha(int segments, float baseAlpha, Style style, boolean halo) {
        for (int i = 0; i <= segments; i++) {
            double t = (double) i / segments;
            float startFade = (float) smoothstep(0.0, 0.015, t);
            float endFade = (float) smoothstep(0.0, 0.045, 1.0 - t);
            this.pAlpha[i] = baseAlpha * startFade * endFade;
        }
    }

    private void emitCenterlineRibbon(int segments, float uvX, float r, float g, float b) {
        this.emitRibbonFromScratch(segments + 1, uvX, r, g, b);
    }

    private void emitStrand(int strandIndex, int strands, double len, Style style, boolean softRibbons,
                            float strandAngular, float strandWidthFactor, float radiusFactor, double turns,
                            float alphaScale, boolean starved) {
        int segments = clampInt((int) Math.ceil(len * 1.0), 3, this.detail >= DETAIL_MINIMAL ? 6 : 14);
        double basePhase = unit(this.seed, 100) * TWO_PI + strandIndex * Math.PI;
        double spin = this.time * (softRibbons ? 0.05 : 0.14) + basePhase;
        for (int i = 0; i <= segments; i++) {
            double t = (double) i / segments;
            this.sampleCenter(t, len, this.swayAmplitudeFor(style), style);
            double pinch = Math.max(0.0, Math.sin(Math.PI * t));
            double envelope = Math.pow(pinch, softRibbons ? 0.8 : 1.15);
            double radiusBase = Mth.clamp((float) (distanceToCamera(this.point[0], this.point[1], this.point[2])
                    * 0.0075), 0.004F, 0.050F);
            double angle = spin + TWO_PI * turns * t + (softRibbons ? 0.4 : 0.9)
                    * Math.sin(TWO_PI * (t * 0.7) + basePhase);
            double radius = radiusBase * radiusFactor * envelope;
            double cos = Math.cos(angle) * radius;
            double sin = Math.sin(angle) * radius;
            this.pX[i] = this.point[0] + this.frame[3] * cos + this.frame[6] * sin;
            this.pY[i] = this.point[1] + this.frame[4] * cos + this.frame[7] * sin;
            this.pZ[i] = this.point[2] + this.frame[5] * cos + this.frame[8] * sin;
            double dist = distanceToCamera(this.pX[i], this.pY[i], this.pZ[i]);
            this.pWidth[i] = Math.max(0.0030F, Mth.clamp((float) (dist * strandAngular), 0.0040F, 0.100F));
            double fade = Math.pow(pinch, 0.65) * (0.45 + 0.55 * (0.5 + 0.5 * sinWave(this.time,
                    softRibbons ? 0.25 : 0.55, basePhase - TWO_PI * t)));
            this.pAlpha[i] = (float) ((softRibbons ? 0.70F : 1.0F) * fade * alphaScale);
        }
        float r = this.strandR;
        float g = this.strandG;
        float b = this.strandB;
        if (style == Style.MENDING_VITAL) {
            r = this.bodyR;
            g = this.bodyG;
            b = this.bodyB;
        }
        this.emitRibbonFromScratch(segments + 1, UV_STRAND, r, g, b);
    }

    /**
     * Bounded flame-lick length for the Searing Solar Lance: always in {@code [0, MAX_FLAME_LICK_LENGTH]} and scaled
     * down for very short rays so licks never overshoot past the endpoint.
     */
    public static double flameLickLength(double randUnit, double flick, double rayLen) {
        if (!(rayLen > 0.0) || !Double.isFinite(rayLen)) {
            return 0.0;
        }
        double u = clamp(randUnit, 0.0, 1.0);
        double f = clamp(flick, 0.0, 1.0);
        double raw = (0.10 + 0.10 * u) * (0.55 + 0.60 * f);
        return Math.min(MAX_FLAME_LICK_LENGTH, Math.min(raw, rayLen * 0.45));
    }

    /** Distance along the ray tangent for a flame-lick sample at {@code s} in {@code [0, 1]}. */
    public static double flameLickAlong(double lickLen, double s) {
        double t = clamp(s, 0.0, 1.0);
        return lickLen * 0.9 * t;
    }

    /** Radial outward curl for a flame-lick sample at {@code s} in {@code [0, 1]}. */
    public static double flameLickOutward(double lickLen, double s) {
        double t = clamp(s, 0.0, 1.0);
        return lickLen * (0.08 + 0.20 * t) * t;
    }

    /** Gentle upward heat lift for a flame-lick sample at {@code s} in {@code [0, 1]}. */
    public static double flameLickLift(double lickLen, double s) {
        double t = clamp(s, 0.0, 1.0);
        return lickLen * 0.08 * t * t;
    }

    private void emitFlameLicks(int count, double len, float widthScale, float alphaScale) {
        // Short flame tongues hugging the lance: never longer than a quarter block and curling only slightly away
        // from the ray, so they read as heat shimmer instead of long stray lines.
        for (int l = 0; l < count; l++) {
            double cycle = this.time * 0.42 + unit(this.seed, 300 + l * 23);
            double t = 0.05 + 0.90 * wrap01(cycle + (double) l / count);
            this.sampleCenter(t, len, this.swayAmplitudeFor(Style.SEARING_SOLAR), Style.SEARING_SOLAR);
            double bx = this.point[0];
            double by = this.point[1];
            double bz = this.point[2];
            double flick = 0.40 + 0.60 * (0.5 + 0.5 * sinWave(this.time * 1.9, 1.1, unit(this.seed, 310 + l * 23) * TWO_PI));
            double angle = unit(this.seed, 320 + l * 23) * TWO_PI + this.time * 0.25;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            double ox = this.frame[3] * cos + this.frame[6] * sin;
            double oy = this.frame[4] * cos + this.frame[7] * sin;
            double oz = this.frame[5] * cos + this.frame[8] * sin;
            double lickLen = flameLickLength(unit(this.seed, 330 + l * 23), flick, len);
            if (lickLen <= 1.0E-4) {
                continue;
            }
            double tx = this.frame[0];
            double ty = this.frame[1];
            double tz = this.frame[2];
            int samples = 5;
            for (int i = 0; i < samples; i++) {
                double s = (double) i / (samples - 1);
                double along = flameLickAlong(lickLen, s);
                // Hug the ray: only a small outward curl, plus a tiny lift so the tongue licks upward.
                double out = flameLickOutward(lickLen, s);
                double lift = flameLickLift(lickLen, s);
                double px = bx + tx * along + ox * out;
                double py = by + ty * along + oy * out + lift;
                double pz = bz + tz * along + oz * out;
                this.pX[i] = px;
                this.pY[i] = py;
                this.pZ[i] = pz;
                double dist = distanceToCamera(px, py, pz);
                double taper = Math.sin(Math.PI * s);
                this.pWidth[i] = Math.max(0.0030F, Mth.clamp((float) (dist * 0.0090), 0.0050F, 0.070F)
                        * (float) taper * widthScale);
                this.pAlpha[i] = (float) (Math.pow(Math.max(0.0, taper), 1.05) * 1.0 * flick * alphaScale);
            }
            this.emitRibbonFromScratch(samples, UV_STRAND, 1.0F, 0.56F, 0.18F);
            double dist = distanceToCamera(bx, by, bz);
            float glow = Mth.clamp((float) (dist * 0.0050), 0.008F, 0.042F);
            this.mesh.addBillboard(bx + ox * lickLen * 0.18, by + oy * lickLen * 0.18 + lickLen * 0.04,
                    bz + oz * lickLen * 0.18, glow, 1.0F, 0.45F, 0.12F,
                    (float) (0.32 * flick * alphaScale), UV_GLOW);
        }
    }

    private void emitPulse(double progress, double len, double swayAmplitude, Style style, float alphaScale, float flicker) {
        double edge = smoothstep(0.0, 0.08, progress) * smoothstep(0.0, 0.08, 1.0 - progress);
        if (edge <= 1.0E-5) {
            return;
        }
        int samples = 5;
        double halfSpan = Math.min(0.35, (style == Style.SEARING_SOLAR ? 0.65 : 0.38) / len);
        for (int i = 0; i < samples; i++) {
            double u = -1.0 + 2.0 * i / (samples - 1);
            double t = clamp(progress + u * halfSpan, 0.0, 1.0);
            this.sampleCenter(t, len, swayAmplitude, style);
            this.pX[i] = this.point[0];
            this.pY[i] = this.point[1];
            this.pZ[i] = this.point[2];
            double weight = Math.exp(-4.0 * u * u) - Math.exp(-4.0);
            double travel = 1.0 + 0.35 * u;
            double dist = distanceToCamera(this.pX[i], this.pY[i], this.pZ[i]);
            this.pWidth[i] = Math.max(0.006F, Mth.clamp((float) (dist * 0.0090), 0.006F, 0.115F))
                    * (float) (0.65 + 0.35 * weight);
            this.pAlpha[i] = (float) (1.0 * weight * travel * edge * alphaScale * flicker);
        }
        this.emitRibbonFromScratch(samples, UV_PULSE, this.pulseR, this.pulseG, this.pulseB);
    }

    private void emitMote(double progress, double len, double swayAmplitude, Style style, int index,
                          float alphaScale, float widthScale) {
        double pinch = Math.max(0.0, Math.sin(Math.PI * progress));
        double fade = Math.pow(pinch, 0.5);
        this.sampleCenter(progress, len, swayAmplitude, style);
        double orbit = (style == Style.SEARING_SOLAR ? 0.5 : 0.35)
                * Math.sin(this.time * 0.45 + unit(this.seed, 200 + index * 13) * TWO_PI)
                * distanceToCamera(this.point[0], this.point[1], this.point[2]) * 0.01;
        double cx = this.point[0] + this.frame[3] * orbit + this.frame[6] * orbit * 0.6;
        double cy = this.point[1] + this.frame[4] * orbit + this.frame[7] * orbit * 0.6;
        double cz = this.point[2] + this.frame[5] * orbit + this.frame[8] * orbit * 0.6;
        double twinkle = 0.35 + 0.65 * (0.5 + 0.5 * sinWave(this.time, style == Style.SEARING_SOLAR ? 1.1 : 0.5,
                unit(this.seed, 201 + index * 13) * TWO_PI));
        double dist = distanceToCamera(cx, cy, cz);
        float angular = switch (style) {
            case SEARING_SOLAR -> 0.0080F;
            case MENDING_VITAL -> 0.0090F;
            case MENDING_WITHER -> 0.0082F;
            case CLEAVING_SOLAR -> 0.0068F;
            case CLEAVING_LUNAR -> 0.0062F;
            default -> 0.0068F;
        };
        float halfSize = Mth.clamp((float) (dist * angular), 0.030F, 0.130F)
                * (0.80F + 0.35F * (float) twinkle) * widthScale;
        this.mesh.addBillboard(cx, cy, cz, halfSize, this.moteR, this.moteG, this.moteB,
                (float) (1.0 * fade * twinkle * alphaScale), UV_STAR);
    }

    private double swayAmplitudeFor(Style style) {
        return switch (style) {
            case SEARING_SOLAR -> 0.010 + this.length * 0.0022;
            case MENDING_VITAL, MENDING_WITHER -> 0.030 + this.length * 0.006;
            case SIPHON -> 0.018 + this.length * 0.004;
            default -> 0.004 + this.length * 0.0014;
        };
    }

    private void sampleCenter(double t, double len, double swayAmplitude, Style style) {
        double baseX = this.fromX + this.frame[0] * len * t;
        double baseY = this.fromY + this.frame[1] * len * t;
        double baseZ = this.fromZ + this.frame[2] * len * t;
        double envelope = Math.sin(Math.PI * t);
        envelope *= envelope;
        double phaseA = unit(this.seed, 11) * TWO_PI;
        double phaseB = unit(this.seed, 12) * TWO_PI;
        double speed = style == Style.MENDING_VITAL || style == Style.MENDING_WITHER
                || style == Style.SIPHON ? 0.07 : 0.13;
        double offSide = swayAmplitude * envelope * sinWave(this.time, speed, phaseA);
        double offUp = swayAmplitude * envelope * 0.45 * cosWave(this.time, speed * 0.73, phaseB);
        this.point[0] = baseX + this.frame[3] * offSide + this.frame[6] * offUp;
        this.point[1] = baseY + this.frame[4] * offSide + this.frame[7] * offUp;
        this.point[2] = baseZ + this.frame[5] * offSide + this.frame[8] * offUp;
    }

    private void emitRibbonFromScratch(int count, float uvX, float r, float g, float b) {
        if (count < 2) {
            return;
        }
        double prevLX = 0.0;
        double prevLY = 0.0;
        double prevLZ = 0.0;
        double prevRX = 0.0;
        double prevRY = 0.0;
        double prevRZ = 0.0;
        float prevA = 0.0F;
        for (int i = 0; i < count; i++) {
            int prev = Math.max(i - 1, 0);
            int next = Math.min(i + 1, count - 1);
            double tx = this.pX[next] - this.pX[prev];
            double ty = this.pY[next] - this.pY[prev];
            double tz = this.pZ[next] - this.pZ[prev];
            double vx = -this.pX[i];
            double vy = -this.pY[i];
            double vz = -this.pZ[i];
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
            double w = this.pWidth[i];
            double lx = this.pX[i] - sx * w;
            double ly = this.pY[i] - sy * w;
            double lz = this.pZ[i] - sz * w;
            double rx = this.pX[i] + sx * w;
            double ry = this.pY[i] + sy * w;
            double rz = this.pZ[i] + sz * w;
            float a = this.pAlpha[i];
            if (i > 0) {
                this.mesh.addRibbonQuad(prevLX, prevLY, prevLZ, prevRX, prevRY, prevRZ, rx, ry, rz, lx, ly, lz,
                        uvX, r, g, b, prevA, a);
            }
            prevLX = lx;
            prevLY = ly;
            prevLZ = lz;
            prevRX = rx;
            prevRY = ry;
            prevRZ = rz;
            prevA = a;
        }
    }

    /**
     * Soft camera-facing impact glow, optionally a four-point star spark.
     */
    public void addImpactGlow(double cx, double cy, double cz, float size, int rgb, float alpha, boolean star) {
        float r = channel(rgb, 16);
        float g = channel(rgb, 8);
        float b = channel(rgb, 0);
        this.mesh.addBillboard(cx, cy, cz, size * 1.35F, r, g, b, alpha * 0.34F, UV_GLOW);
        this.mesh.addBillboard(cx, cy, cz, size * 0.72F, mix(r, 1.0F, 0.55F), mix(g, 1.0F, 0.55F),
                mix(b, 1.0F, 0.55F), alpha * 0.80F, UV_GLOW);
        if (star) {
            this.mesh.addBillboard(cx, cy, cz, size * 0.95F, 1.0F, 0.96F, 0.82F, alpha, UV_STAR);
        }
    }

    /**
     * Glowing smudge on a block face, oriented to the face plane; uses the radial glow UV profile.
     */
    public void addFaceGlow(Vec3 centre, Vec3 axisU, Vec3 axisV, float halfU, float halfV, int rgb, float alpha) {
        float r = channel(rgb, 16);
        float g = channel(rgb, 8);
        float b = channel(rgb, 0);
        this.mesh.addOrientedQuad(centre, axisU, axisV, halfU, halfV, r, g, b, alpha);
    }

    /**
     * Thin glowing line lying on a block face, growing from {@code start} to {@code end}.
     */
    public void addFaceLine(Vec3 start, Vec3 end, Vec3 normal, float halfWidth, int rgb, float alpha, boolean bright) {
        Vec3 dir = end.subtract(start);
        if (dir.lengthSqr() < 1.0E-8) {
            return;
        }
        Vec3 n = normal.normalize();
        Vec3 side = n.cross(dir).normalize().scale(halfWidth);
        float r = channel(rgb, 16);
        float g = channel(rgb, 8);
        float b = channel(rgb, 0);
        if (bright) {
            r = mix(r, 1.0F, 0.5F);
            g = mix(g, 1.0F, 0.5F);
            b = mix(b, 1.0F, 0.5F);
        }
        Vec3 a = start.subtract(side);
        Vec3 bb = start.add(side);
        Vec3 c = end.add(side);
        Vec3 d = end.subtract(side);
        this.mesh.addRibbonQuad(a.x, a.y, a.z, bb.x, bb.y, bb.z, c.x, c.y, c.z, d.x, d.y, d.z,
                bright ? UV_CORE : UV_STRAND, r, g, b, alpha, alpha);
    }

    public void addSpark(double x, double y, double z, float size, int rgb, float alpha) {
        this.mesh.addBillboard(x, y, z, size, channel(rgb, 16), channel(rgb, 8), channel(rgb, 0), alpha, UV_STAR);
    }

    public void addGlow(double x, double y, double z, float size, int rgb, float alpha) {
        this.mesh.addBillboard(x, y, z, size, channel(rgb, 16), channel(rgb, 8), channel(rgb, 0), alpha, UV_GLOW);
    }

    private void coreRgb(int rgb) {
        this.coreR = channel(rgb, 16);
        this.coreG = channel(rgb, 8);
        this.coreB = channel(rgb, 0);
    }

    private void haloRgb(int rgb) {
        this.haloR = channel(rgb, 16);
        this.haloG = channel(rgb, 8);
        this.haloB = channel(rgb, 0);
    }

    private void bodyRgb(int rgb) {
        this.bodyR = channel(rgb, 16);
        this.bodyG = channel(rgb, 8);
        this.bodyB = channel(rgb, 0);
    }

    private void strandRgb(int rgb) {
        this.strandR = channel(rgb, 16);
        this.strandG = channel(rgb, 8);
        this.strandB = channel(rgb, 0);
    }

    private void pulseRgb(int rgb) {
        this.pulseR = channel(rgb, 16);
        this.pulseG = channel(rgb, 8);
        this.pulseB = channel(rgb, 0);
    }

    private void moteRgb(int rgb) {
        this.moteR = channel(rgb, 16);
        this.moteG = channel(rgb, 8);
        this.moteB = channel(rgb, 0);
    }

    private static double distanceToCamera(double x, double y, double z) {
        return Math.sqrt(x * x + y * y + z * z);
    }

    private static long seedFor(double fx, double fy, double fz, double tx, double ty, double tz) {
        long hash = 0x9E3779B97F4A7C15L;
        hash = mixSeed(hash, Double.doubleToLongBits(fx));
        hash = mixSeed(hash, Double.doubleToLongBits(fy));
        hash = mixSeed(hash, Double.doubleToLongBits(fz));
        hash = mixSeed(hash, Double.doubleToLongBits(tx));
        hash = mixSeed(hash, Double.doubleToLongBits(ty));
        hash = mixSeed(hash, Double.doubleToLongBits(tz));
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

    private static double sinWave(double time, double radiansPerTick, double phase) {
        double cycles = time * (radiansPerTick / TWO_PI) + phase / TWO_PI;
        return Math.sin((cycles - Math.floor(cycles)) * TWO_PI);
    }

    private static double cosWave(double time, double radiansPerTick, double phase) {
        double cycles = time * (radiansPerTick / TWO_PI) + phase / TWO_PI;
        return Math.cos((cycles - Math.floor(cycles)) * TWO_PI);
    }

    private static double wrap01(double value) {
        return value - Math.floor(value);
    }

    private static double smoothstep(double edge0, double edge1, double x) {
        if (edge1 <= edge0) {
            return x >= edge1 ? 1.0 : 0.0;
        }
        double t = clamp01((float) ((x - edge0) / (edge1 - edge0)));
        return t * t * (3.0 - 2.0 * t);
    }

    private static double clamp(double v, double min, double max) {
        return v < min ? min : Math.min(v, max);
    }

    private static float clamp01(float v) {
        return v < 0.0F ? 0.0F : Math.min(v, 1.0F);
    }

    private static int clampInt(int v, int min, int max) {
        return v < min ? min : Math.min(v, max);
    }

    private static float channel(int rgb, int shift) {
        return ((rgb >> shift) & 0xFF) / 255.0F;
    }

    private static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static int mix(int rgbA, int rgbB, float t) {
        float f = clamp01(t);
        int r = Math.round(Mth.lerp(f, (rgbA >> 16) & 0xFF, (rgbB >> 16) & 0xFF));
        int g = Math.round(Mth.lerp(f, (rgbA >> 8) & 0xFF, (rgbB >> 8) & 0xFF));
        int b = Math.round(Mth.lerp(f, rgbA & 0xFF, rgbB & 0xFF));
        return (r << 16) | (g << 8) | b;
    }

    private static int lighten(int rgb, float amount) {
        return mix(rgb, 0xFFFFFF, amount);
    }

    /**
     * Reusable vertex mesh in the exact layout expected by the RAY shader.
     */
    public static final class Mesh {
        public static final int FLOATS_PER_VERTEX = 9;
        private float[] vertices = new float[4096 * FLOATS_PER_VERTEX];
        private int vertexCount;
        private int quadCount;
        private int quadBudget = 8192;

        public void reset() {
            this.vertexCount = 0;
            this.quadCount = 0;
            this.quadBudget = 8192;
        }

        public int vertexCount() {
            return this.vertexCount;
        }

        public int quadCount() {
            return this.quadCount;
        }

        public float[] vertices() {
            return this.vertices;
        }

        private boolean canAfford(int quads) {
            return this.quadCount + quads <= this.quadBudget;
        }

        public void addRibbonQuad(double lx0, double ly0, double lz0, double rx0, double ry0, double rz0,
                                  double rx1, double ry1, double rz1, double lx1, double ly1, double lz1,
                                  float uvX, float r, float g, float b, float alpha0, float alpha1) {
            if (!this.canAfford(1)) {
                return;
            }
            this.emitRibbonVertex(lx0, ly0, lz0, uvX, 0.0F, r, g, b, alpha0);
            this.emitRibbonVertex(rx0, ry0, rz0, uvX, 1.0F, r, g, b, alpha0);
            this.emitRibbonVertex(rx1, ry1, rz1, uvX, 1.0F, r, g, b, alpha1);
            this.emitRibbonVertex(lx1, ly1, lz1, uvX, 0.0F, r, g, b, alpha1);
            this.quadCount++;
        }

        public void addBillboard(double cx, double cy, double cz, float halfSize, float r, float g, float b,
                                 float alpha, float shapeOffsetU) {
            if (!this.canAfford(1)) {
                return;
            }
            double vx = cx;
            double vy = cy;
            double vz = cz;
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
            float a = clamp01(alpha);
            this.emitBillboardVertex(cx - rxH - uxH, cy - uyH, cz - rzH - uzH, shapeOffsetU - 1.0F, -1.0F, r, g, b, a);
            this.emitBillboardVertex(cx + rxH - uxH, cy - uyH, cz + rzH - uzH, shapeOffsetU + 1.0F, -1.0F, r, g, b, a);
            this.emitBillboardVertex(cx + rxH + uxH, cy + uyH, cz + rzH + uzH, shapeOffsetU + 1.0F, 1.0F, r, g, b, a);
            this.emitBillboardVertex(cx - rxH + uxH, cy + uyH, cz - rzH + uzH, shapeOffsetU - 1.0F, 1.0F, r, g, b, a);
            this.quadCount++;
        }

        public void addOrientedQuad(Vec3 centre, Vec3 axisU, Vec3 axisV, float halfU, float halfV,
                                    float r, float g, float b, float alpha) {
            if (!this.canAfford(1)) {
                return;
            }
            Vec3 u = axisU.scale(halfU);
            Vec3 v = axisV.scale(halfV);
            Vec3 c = centre;
            float a = clamp01(alpha);
            this.emitBillboardVertex(c.x - u.x - v.x, c.y - u.y - v.y, c.z - u.z - v.z, -1.0F, -1.0F, r, g, b, a);
            this.emitBillboardVertex(c.x + u.x - v.x, c.y + u.y - v.y, c.z + u.z - v.z, 1.0F, -1.0F, r, g, b, a);
            this.emitBillboardVertex(c.x + u.x + v.x, c.y + u.y + v.y, c.z + u.z + v.z, 1.0F, 1.0F, r, g, b, a);
            this.emitBillboardVertex(c.x - u.x + v.x, c.y - u.y + v.y, c.z - u.z + v.z, -1.0F, 1.0F, r, g, b, a);
            this.quadCount++;
        }

        private void emitBillboardVertex(double x, double y, double z, float u, float v,
                                         float r, float g, float b, float a) {
            this.ensureCapacity();
            int index = this.vertexCount * FLOATS_PER_VERTEX;
            float[] out = this.vertices;
            out[index] = (float) x;
            out[index + 1] = (float) y;
            out[index + 2] = (float) z;
            out[index + 3] = u;
            out[index + 4] = v;
            out[index + 5] = clamp01(r);
            out[index + 6] = clamp01(g);
            out[index + 7] = clamp01(b);
            out[index + 8] = clamp01(a);
            this.vertexCount++;
        }

        private void emitRibbonVertex(double x, double y, double z, float u, float v,
                                      float r, float g, float b, float a) {
            this.ensureCapacity();
            int index = this.vertexCount * FLOATS_PER_VERTEX;
            float[] out = this.vertices;
            out[index] = (float) x;
            out[index + 1] = (float) y;
            out[index + 2] = (float) z;
            out[index + 3] = u;
            out[index + 4] = v;
            out[index + 5] = clamp01(r);
            out[index + 6] = clamp01(g);
            out[index + 7] = clamp01(b);
            out[index + 8] = clamp01(a);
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
