// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import java.nio.charset.StandardCharsets;

/**
 * The Minecraft-free math behind {@link ChainColors}: a looping colour curve for the links of a chain.
 * <p>
 * Each link holds its colour for {@link #HOLD_FRACTION} of its dwell, then smoothstep-blends (in OKLab) into the colour of the next link,
 * wrapping from the last link back to the first. The dwell of a link is a base dwell of 24 to 48 ticks, derived from a hash of the chain, multiplied by the
 * multiplicity of the link. The phase offset is also derived from that hash, so different chains do not pulse in lockstep.
 * <p>
 * The seed is computed from the principle ids and multiplicities only, never from {@code hashCode} of game objects, so it is stable across runs.
 */
public final class ChainColorCurve {

    /**
     * The fraction of a link's dwell during which its colour is held. The rest of the dwell is the blend into the next link.
     */
    public static final double HOLD_FRACTION = 0.6;

    private static final int MIN_BASE_DWELL = 24;
    private static final int BASE_DWELL_RANGE = 25;

    private static final long FNV_OFFSET = 0xcbf29ce484222325L;
    private static final long FNV_PRIME = 0x100000001b3L;

    private final int[] colors;
    private final double[][] lab;
    private final long[] dwells;
    private final long[] starts;
    private final long period;
    private final long phase;

    /**
     * Where a time falls within the cycle.
     *
     * @param link     the index of the link that is current.
     * @param progress the position within the dwell of that link, in {@code [0, 1)}. Holding for values below {@link #HOLD_FRACTION}, blending above.
     */
    public record Position(int link, double progress) {
    }

    private ChainColorCurve(int[] colors, long[] dwells, long seed) {
        this.colors = colors.clone();
        this.lab = new double[colors.length][];
        for (int index = 0; index < colors.length; index++) {
            this.lab[index] = toOkLab(colors[index]);
        }

        this.dwells = dwells;
        this.starts = new long[dwells.length];
        long total = 0;
        for (int index = 0; index < dwells.length; index++) {
            this.starts[index] = total;
            total += dwells[index];
        }
        this.period = total;

        // The low bits of the seed pick the base dwell, the high bits pick the phase.
        this.phase = (seed >>> 32) % this.period;
    }

    /**
     * Creates the curve for a chain.
     *
     * @param ids            the registry id of each principle, in chain order. Must not be empty.
     * @param multiplicities the multiplicity of each link, same length as {@code ids}, each at least 1.
     * @param colors         the RGB colour of each link, same length as {@code ids}.
     * @return the curve.
     */
    public static ChainColorCurve of(String[] ids, int[] multiplicities, int[] colors) {
        if (ids.length == 0 || ids.length != multiplicities.length || ids.length != colors.length) {
            throw new IllegalArgumentException("Chain curves need at least one link and equally sized id, multiplicity and colour arrays.");
        }

        long seed = seed(ids, multiplicities);
        long baseDwell = MIN_BASE_DWELL + Long.remainderUnsigned(seed, BASE_DWELL_RANGE);

        long[] dwells = new long[ids.length];
        for (int index = 0; index < ids.length; index++) {
            if (multiplicities[index] < 1) {
                throw new IllegalArgumentException("Multiplicity must be at least 1, was " + multiplicities[index]);
            }
            dwells[index] = baseDwell * multiplicities[index];
        }

        return new ChainColorCurve(colors, dwells, seed);
    }

    /**
     * @return the number of links in the curve.
     */
    public int linkCount() {
        return this.colors.length;
    }

    /**
     * @return the length of one full cycle, in ticks.
     */
    public long period() {
        return this.period;
    }

    /**
     * @return the offset of the cycle, in ticks. Added to the time before the cycle is located.
     */
    public long phase() {
        return this.phase;
    }

    /**
     * @return the colour at the given time, as RGB without alpha.
     */
    public int colorAt(double time) {
        if (this.colors.length == 1) {
            return this.colors[0];
        }

        Position position = positionAt(time);
        int link = position.link();
        double progress = position.progress();
        if (progress < HOLD_FRACTION) {
            return this.colors[link];
        }

        double blend = (progress - HOLD_FRACTION) / (1.0 - HOLD_FRACTION);
        double smooth = blend * blend * (3.0 - 2.0 * blend);
        int next = (link + 1) % this.colors.length;
        return fromOkLab(mix(this.lab[link], this.lab[next], smooth));
    }

    /**
     * Quantises the slide of a ticker into whole steps. The ticker holds while the colour holds, then moves one step at a time while the colour blends.
     * The steps are equally wide, and the last one ends exactly at {@code steps}, so a slide that finishes ends on the next icon,
     * and the wrap to the next link starts there without a jump.
     *
     * @param progress the progress through the dwell of the current link, see {@link Position#progress()}.
     * @param steps    the number of whole steps of the slide, the offset in steps once the slide is complete.
     * @return 0 while holding, otherwise the step of the slide: 0 at its start, {@code steps} at its end.
     */
    public static int slideStep(double progress, int steps) {
        if (progress < HOLD_FRACTION) {
            return 0;
        }
        double blend = (progress - HOLD_FRACTION) / (1.0 - HOLD_FRACTION);
        return Math.min(steps, (int) Math.floor(blend * (steps + 1)));
    }

    /**
     * @return the link that is current at the given time, and the progress through its dwell.
     */
    public Position positionAt(double time) {
        double local = (time + this.phase) % this.period;
        if (local < 0) {
            local += this.period;
        }

        for (int index = 0; index < this.dwells.length; index++) {
            long start = this.starts[index];
            long end = start + this.dwells[index];
            if (local < end) {
                double progress = (local - start) / (double) this.dwells[index];
                return new Position(index, Math.min(progress, Math.nextDown(1.0)));
            }
        }

        // Unreachable for a finite local time, the last link covers up to the period.
        return new Position(this.dwells.length - 1, 0.0);
    }

    /**
     * Derives a 64-bit seed from the ordered principle ids and multiplicities, using FNV-1a with a murmur3 finalizer.
     */
    static long seed(String[] ids, int[] multiplicities) {
        long hash = FNV_OFFSET;
        for (int index = 0; index < ids.length; index++) {
            for (byte value : ids[index].getBytes(StandardCharsets.UTF_8)) {
                hash = (hash ^ (value & 0xFF)) * FNV_PRIME;
            }
            hash = (hash ^ 0x1F) * FNV_PRIME;
            hash = (hash ^ (multiplicities[index] & 0xFFFFFFFFL)) * FNV_PRIME;
            hash = (hash ^ 0x1E) * FNV_PRIME;
        }

        hash ^= hash >>> 33;
        hash *= 0xff51afd7ed558ccdL;
        hash ^= hash >>> 33;
        hash *= 0xc4ceb9fe1a85ec53L;
        hash ^= hash >>> 33;
        return hash;
    }

    private static double[] mix(double[] from, double[] to, double amount) {
        return new double[]{
                from[0] + (to[0] - from[0]) * amount,
                from[1] + (to[1] - from[1]) * amount,
                from[2] + (to[2] - from[2]) * amount
        };
    }

    /**
     * Converts an RGB colour to OKLab, see https://bottosson.github.io/posts/oklab/.
     */
    static double[] toOkLab(int rgb) {
        double red = srgbToLinear(((rgb >> 16) & 0xFF) / 255.0);
        double green = srgbToLinear(((rgb >> 8) & 0xFF) / 255.0);
        double blue = srgbToLinear((rgb & 0xFF) / 255.0);

        double l = Math.cbrt(0.4122214708 * red + 0.5363325363 * green + 0.0514459929 * blue);
        double m = Math.cbrt(0.2119034982 * red + 0.6806995451 * green + 0.1073969566 * blue);
        double s = Math.cbrt(0.0883024619 * red + 0.2817188376 * green + 0.6299787005 * blue);

        return new double[]{
                0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
                1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
                0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
        };
    }

    /**
     * Converts OKLab back to RGB, clamping each channel to the displayable range.
     */
    static int fromOkLab(double[] oklab) {
        double l = oklab[0] + 0.3963377774 * oklab[1] + 0.2158037573 * oklab[2];
        double m = oklab[0] - 0.1055613458 * oklab[1] - 0.0638541728 * oklab[2];
        double s = oklab[0] - 0.0894841775 * oklab[1] - 1.2914855480 * oklab[2];

        l = l * l * l;
        m = m * m * m;
        s = s * s * s;

        double red = 4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s;
        double green = -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s;
        double blue = -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s;

        return (linearToSrgb(red) << 16) | (linearToSrgb(green) << 8) | linearToSrgb(blue);
    }

    private static double srgbToLinear(double channel) {
        return channel <= 0.04045 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4);
    }

    private static int linearToSrgb(double linear) {
        double clamped = Math.max(0.0, Math.min(1.0, linear));
        double srgb = clamped <= 0.0031308 ? 12.92 * clamped : 1.055 * Math.pow(clamped, 1.0 / 2.4) - 0.055;
        return (int) Math.round(Math.max(0.0, Math.min(1.0, srgb)) * 255.0);
    }
}
