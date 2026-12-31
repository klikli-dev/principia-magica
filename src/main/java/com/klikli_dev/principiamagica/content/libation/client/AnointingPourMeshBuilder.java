// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.magicparticleslib.extrusion.AffineTransform2D;
import com.klikli_dev.magicparticleslib.extrusion.Contour2D;
import com.klikli_dev.magicparticleslib.extrusion.ContourPoint;
import com.klikli_dev.magicparticleslib.extrusion.Extrusion;
import com.klikli_dev.magicparticleslib.extrusion.ExtrusionMesh;
import com.klikli_dev.magicparticleslib.extrusion.ExtrusionOptions;
import com.klikli_dev.magicparticleslib.extrusion.JoinStyle;
import com.klikli_dev.magicparticleslib.extrusion.NormalStyle;
import com.klikli_dev.magicparticleslib.extrusion.PathPoint;
import com.klikli_dev.magicparticleslib.extrusion.TextureCoordinateMode;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds the bespoke extruded laminar pouring veil for the 1×2 Anointing Basin using {@code magicparticleslib}'s
 * {@link Extrusion} engine. Unlike {@code EssentiaStreams}' flying tube, this mesh sweeps a fluted bell-veil contour
 * vertically down from the upper brass crane mouth, flares over the elevated item on the cradle, and tapers into the
 * catch-basin liquid surface below.
 */
public final class AnointingPourMeshBuilder {

    private static final int CONTOUR_SEGMENTS = 10;
    private static final int PATH_STEPS = 14;
    private static final double MOUTH_RADIUS = 0.048;
    private static final double VEIL_FLARE_RADIUS = 0.22;
    private static final double BASIN_RADIUS = 0.075;
    private static final double FLUTE_DEPTH = 0.14;
    private static final double RIPPLE_DEPTH = 0.08;
    private static final double TWIST_RATE_DEG = 26.0;
    /**
     * Minimum value of the brightest channel of the pour colour, so very dark chains such as Bitumen still show a visible veil.
     */
    private static final float MIN_BRIGHTNESS = 0.5F;

    private static final ExtrusionOptions OPTIONS = Extrusion.options()
            .joinStyle(JoinStyle.ANGLE)
            .normalStyle(NormalStyle.PATH_EDGE)
            .capEnds(false)
            .textureMode(TextureCoordinateMode.VERTEX_CYLINDER)
            .tubeSegments(CONTOUR_SEGMENTS)
            .build();

    private AnointingPourMeshBuilder() {
    }

    /**
     * Generates the mesh in local coordinates relative to the pour mouth {@code (0, 0, 0)}, sweeping downward to {@code (0, -height, 0)}.
     *
     * @param color   RGB color of the active Libation chain.
     * @param height  total vertical drop in blocks.
     * @param draping true while an item rests on the cradle so the veil flares out around it.
     * @param time    continuous animation time in ticks.
     * @param alpha   overall visibility multiplier (0..1) for smooth fade-in / fade-out.
     */
    public static ExtrusionMesh build(int color, float height, boolean draping, double time, float alpha) {
        if (height <= 0.05F || alpha <= 0.01F) {
            return ExtrusionMesh.EMPTY;
        }

        Contour2D contour = flutedRing(time);
        List<PathPoint> points = new ArrayList<>(PATH_STEPS + 1);
        int baseR = ARGB.red(color);
        int baseG = ARGB.green(color);
        int baseB = ARGB.blue(color);
        int brightest = Math.max(baseR, Math.max(baseG, baseB));
        if (brightest > 0 && brightest < MIN_BRIGHTNESS * 255.0F) {
            float lift = MIN_BRIGHTNESS * 255.0F / brightest;
            baseR = Math.min(255, Math.round(baseR * lift));
            baseG = Math.min(255, Math.round(baseG * lift));
            baseB = Math.min(255, Math.round(baseB * lift));
        }

        for (int i = 0; i <= PATH_STEPS; i++) {
            float t = i / (float) PATH_STEPS;
            double y = -height * t;
            double radius = radiusProfile(t, draping, time);
            double wobbleX = Math.sin(time * 0.22 + t * 5.0) * 0.008 * t;
            double wobbleZ = Math.cos(time * 0.19 + t * 4.5) * 0.008 * t;

            // Smooth end fade at top mouth and bottom splash so the veil blends naturally into the crane and pool.
            float edgeFade = Mth.clamp(t / 0.14F, 0.0F, 1.0F) * Mth.clamp((1.0F - t) / 0.18F, 0.0F, 1.0F);
            float shimmer = 0.88F + 0.12F * Mth.sin((float) (time * 0.35 - t * 6.0));
            int a = Mth.clamp(Mth.floor(alpha * edgeFade * 210.0F), 0, 255);
            int r = Mth.clamp(Mth.floor(baseR * shimmer), 0, 255);
            int g = Mth.clamp(Mth.floor(baseG * shimmer), 0, 255);
            int b = Mth.clamp(Mth.floor(baseB * shimmer), 0, 255);

            double twist = Math.sin(time * 0.05) * 15.0 + t * TWIST_RATE_DEG * Math.sin(time * 0.07);
            AffineTransform2D transform = AffineTransform2D.scale(radius, radius);
            points.add(PathPoint.of(new Vec3(wobbleX, y, wobbleZ))
                    .withColor(ARGB.color(a, r, g, b))
                    .withContourTransform(transform)
                    .withTwistDegrees(twist)
                    .withTextureV(t * 2.0 - time * 0.11));
        }

        return Extrusion.engine().extrude(contour, points, OPTIONS);
    }

    private static Contour2D flutedRing(double time) {
        List<ContourPoint> pts = new ArrayList<>(CONTOUR_SEGMENTS);
        for (int i = 0; i < CONTOUR_SEGMENTS; i++) {
            double angle = Math.PI * 2.0 * i / CONTOUR_SEGMENTS;
            double flute = 1.0 + FLUTE_DEPTH * Math.sin(angle * 4.0 + time * 0.12);
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            pts.add(ContourPoint.of(cos * flute, sin * flute, cos, sin));
        }
        return Contour2D.of(pts, true);
    }

    private static double radiusProfile(float t, boolean draping, double time) {
        double ripple = 1.0 + RIPPLE_DEPTH * Math.sin(time * 0.42 - t * 9.0);
        if (!draping) {
            return Mth.lerp(t, MOUTH_RADIUS, BASIN_RADIUS) * ripple;
        }
        // Laminar neck (0..0.48), flaring bell curtain around the elevated item (0.48..0.76), tapering into the pool (0.76..1.0).
        double r;
        if (t < 0.48F) {
            float k = t / 0.48F;
            r = Mth.lerp(k * k, MOUTH_RADIUS, MOUTH_RADIUS * 1.45);
        } else if (t < 0.72F) {
            float k = (t - 0.48F) / 0.24F;
            r = Mth.lerp(Mth.sin(k * Mth.HALF_PI), MOUTH_RADIUS * 1.45, VEIL_FLARE_RADIUS);
        } else {
            float k = (t - 0.72F) / 0.28F;
            r = Mth.lerp(k * k, VEIL_FLARE_RADIUS, BASIN_RADIUS);
        }
        return r * ripple;
    }
}
