// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.meridian.ray.MeridianRayGeometry;
import com.klikli_dev.principiamagica.content.meridian.ray.MeridianRayGeometry.Character;
import com.klikli_dev.principiamagica.content.meridian.ray.MeridianRayGeometry.Detail;
import com.klikli_dev.principiamagica.content.meridian.ray.MeridianRayGeometry.Mesh;
import com.klikli_dev.principiamagica.content.meridian.ray.MeridianRayGeometry.ParticleLevel;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;

/**
 * Gametests of the client-free Meridian ray geometry: endpoints stay pinned, degenerate segments stay finite, vertex
 * counts stay bounded, motion is continuous and deterministic at large game times and pulses travel from the source
 * towards the target.
 */
public class MeridianRayGeometryGameTests {

    private static final int SOLAR_RGB = 0xFFD973;
    private static final int CHAIN_RGB = 0x59A69A;
    private static final int ERROR_RGB = 0xE05A3A;
    private static final double EPSILON = 1.0E-4;

    public static void endpointsPinned(GameTestHelper helper) {
        double fromX = 1.25;
        double fromY = 2.5;
        double fromZ = -3.0;
        double toX = 5.0;
        double toY = 9.0;
        double toZ = 6.5;
        double[] times = {0.0, 37.25, 100_000_000.75, 123_456_789_012.5};
        for (Character character : Character.values()) {
            for (double time : times) {
                Vec3 start = MeridianRayGeometry.centerline(fromX, fromY, fromZ, toX, toY, toZ, 0.0, time, character);
                Vec3 end = MeridianRayGeometry.centerline(fromX, fromY, fromZ, toX, toY, toZ, 1.0, time, character);
                helper.assertTrue(new Vec3(fromX, fromY, fromZ).distanceTo(start) < 1.0E-9,
                        character + " at t=" + time + " should pin the start, got " + start);
                helper.assertTrue(new Vec3(toX, toY, toZ).distanceTo(end) < 1.0E-9,
                        character + " at t=" + time + " should pin the end, got " + end);
                Vec3 middle = MeridianRayGeometry.centerline(fromX, fromY, fromZ, toX, toY, toZ, 0.5, time, character);
                Vec3 straight = new Vec3(fromX + (toX - fromX) * 0.5, fromY + (toY - fromY) * 0.5, fromZ + (toZ - fromZ) * 0.5);
                helper.assertTrue(Double.isFinite(middle.x) && Double.isFinite(middle.y) && Double.isFinite(middle.z),
                        character + " at t=" + time + " produced a non-finite middle point");
                helper.assertTrue(middle.distanceTo(straight) <= MeridianRayGeometry.SWAY_MAX_BLOCKS * 1.2 + EPSILON,
                        character + " at t=" + time + " swayed too far from the traced line by " + middle.distanceTo(straight));
            }
        }

        Mesh mesh = buildSingle(37.25, 14.0, 15.0, 16.0, ParticleLevel.ALL, fromX, fromY, fromZ, toX, toY, toZ,
                SOLAR_RGB, Character.SOLAR, 1.0F, true);
        int coreVertices = countLayer(mesh, MeridianRayGeometry.UV_CORE);
        helper.assertTrue(coreVertices >= 8, "The core ribbon should exist, it has " + coreVertices + " vertices");
        assertMidpoint(helper, mesh, 0, 1, new Vec3(fromX, fromY, fromZ), 1.0E-3, "core start");
        assertMidpoint(helper, mesh, coreVertices - 2, coreVertices - 1, new Vec3(toX, toY, toZ), 1.0E-3, "core end");
        helper.succeed();
    }

    public static void finiteForDegenerateSegments(GameTestHelper helper) {
        double[][] cases = {
                {1, 2, 3, 1, 2, 3},                  // zero length
                {1, 2, 3, 1, 2, 3.00005},            // below the minimum length
                {0, 0, 0, 0, 7, 0},                  // vertical
                {0, 0, 0, 0, 0, 0.01},               // very short
                {0, 0, 0, 0, 0.01, 0},               // very short vertical
                {3, 4, 5, 3.5, 4.5, 5.5}             // short diagonal
        };
        for (Character character : Character.values()) {
            for (double[] c : cases) {
                for (ParticleLevel particles : ParticleLevel.values()) {
                    Mesh mesh = new Mesh();
                    // Camera on the line for some runs to hit the camera-facing fallback as well.
                    mesh.begin(12.5, c[0], c[1], c[2], particles);
                    mesh.addRay(c[0], c[1], c[2], c[3], c[4], c[5], SOLAR_RGB, character, 1.0F, true);
                    String label = character + " " + particles + " " + c[3] + "," + c[4] + "," + c[5];
                    assertAllFinite(helper, mesh, label);
                    double length = Math.sqrt(Math.pow(c[3] - c[0], 2) + Math.pow(c[4] - c[1], 2) + Math.pow(c[5] - c[2], 2));
                    if (length <= 1.0E-4) {
                        helper.assertTrue(mesh.vertexCount() == 0, label + " should emit no geometry, got " + mesh.vertexCount());
                    } else {
                        helper.assertTrue(mesh.vertexCount() > 0, label + " should emit geometry");
                    }
                }
            }
        }
        helper.succeed();
    }

    public static void boundedVertices(GameTestHelper helper) {
        double fx = 0;
        double fy = 0;
        double fz = 0;
        double tx = 0;
        double ty = 0;
        double tz = 16;
        Mesh near = buildSingle(12.5, 8.0, 3.0, 8.0, ParticleLevel.ALL, fx, fy, fz, tx, ty, tz, SOLAR_RGB,
                Character.SOLAR, 1.5F, true);
        helper.assertTrue(near.vertexCount() > 0, "The near ray should emit geometry");
        helper.assertTrue(near.vertexCount() <= MeridianRayGeometry.MAX_VERTICES_PER_SEGMENT,
                "One segment emitted " + near.vertexCount() + " vertices, above the bound "
                        + MeridianRayGeometry.MAX_VERTICES_PER_SEGMENT);

        Mesh nearNoArrival = buildSingle(12.5, 8.0, 3.0, 8.0, ParticleLevel.ALL, fx, fy, fz, tx, ty, tz, SOLAR_RGB,
                Character.SOLAR, 1.5F, false);
        helper.assertTrue(near.vertexCount() > nearNoArrival.vertexCount(),
                "An arriving ray should add arrival glow vertices, got " + near.vertexCount() + " and " + nearNoArrival.vertexCount());

        Mesh far = buildSingle(12.5, 1000.0, 1000.0, 1000.0, ParticleLevel.ALL, fx, fy, fz, tx, ty, tz, SOLAR_RGB,
                Character.SOLAR, 1.5F, true);
        helper.assertTrue(far.vertexCount() > 0 && far.vertexCount() < near.vertexCount(),
                "A far ray should be lighter than a near ray, got " + far.vertexCount() + " and " + near.vertexCount());
        assertOnlyLayers(helper, far, "far ray", MeridianRayGeometry.UV_CORE, MeridianRayGeometry.UV_PULSE);
        helper.assertTrue(countLayer(far, MeridianRayGeometry.UV_CORE) > 0, "The far ray must keep its core");

        Mesh minimal = buildSingle(12.5, 8.0, 3.0, 8.0, ParticleLevel.MINIMAL, fx, fy, fz, tx, ty, tz, SOLAR_RGB,
                Character.SOLAR, 1.5F, true);
        assertOnlyLayers(helper, minimal, "minimal particle ray", MeridianRayGeometry.UV_CORE, MeridianRayGeometry.UV_PULSE);
        helper.assertTrue(minimal.vertexCount() <= far.vertexCount(),
                "Minimal particles should not add detail, got " + minimal.vertexCount() + " versus far " + far.vertexCount());

        // A large court must stay within the total budget while every ray keeps at least one core quad.
        int rays = 500;
        Mesh court = new Mesh();
        court.begin(12.5, 8.0, 3.0, 8.0, ParticleLevel.ALL, rays);
        for (int i = 0; i < rays; i++) {
            court.addRay(i * 0.01, 0, i * 0.01, i * 0.01, 6, i * 0.01 + 16, SOLAR_RGB, Character.SOLAR, 1.5F, true);
        }
        helper.assertTrue(court.quadCount() <= MeridianRayGeometry.MAX_QUADS_PER_DAIS,
                "The court used " + court.quadCount() + " quads, above the budget " + MeridianRayGeometry.MAX_QUADS_PER_DAIS);
        int coreQuads = countLayer(court, MeridianRayGeometry.UV_CORE) / 4;
        helper.assertTrue(coreQuads >= rays,
                "Every one of the " + rays + " rays should keep a core quad, only " + coreQuads + " core quads were emitted");
        assertAllFinite(helper, court, "court");
        helper.succeed();
    }

    public static void motionContinuous(GameTestHelper helper) {
        double fromX = 1.0;
        double fromY = 2.0;
        double fromZ = 3.0;
        double toX = 9.0;
        double toY = 4.0;
        double toZ = 6.0;
        Vec3 before = MeridianRayGeometry.centerline(fromX, fromY, fromZ, toX, toY, toZ, 0.5, 100.0, Character.SOLAR);
        Vec3 after = MeridianRayGeometry.centerline(fromX, fromY, fromZ, toX, toY, toZ, 0.5, 100.25, Character.SOLAR);
        Vec3 largeBefore = MeridianRayGeometry.centerline(fromX, fromY, fromZ, toX, toY, toZ, 0.5, 100_000_000.25, Character.SOLAR);
        Vec3 largeAfter = MeridianRayGeometry.centerline(fromX, fromY, fromZ, toX, toY, toZ, 0.5, 100_000_000.5, Character.SOLAR);
        double step = before.distanceTo(after);
        double largeStep = largeBefore.distanceTo(largeAfter);
        helper.assertTrue(step > 0.0 && step < 0.05, "A quarter tick should move the centerline smoothly, moved " + step);
        helper.assertTrue(largeStep > 0.0 && largeStep < 0.05,
                "A quarter tick at a large game time should still move smoothly, moved " + largeStep);
        helper.assertTrue(Double.isFinite(largeBefore.x) && Double.isFinite(largeAfter.x),
                "Large game time produced a non-finite centerline");

        Mesh first = buildSingle(100.0, 10.0, 12.0, 13.0, ParticleLevel.ALL, fromX, fromY, fromZ, toX, toY, toZ,
                SOLAR_RGB, Character.SOLAR, 1.0F, true);
        Mesh second = buildSingle(100.25, 10.0, 12.0, 13.0, ParticleLevel.ALL, fromX, fromY, fromZ, toX, toY, toZ,
                SOLAR_RGB, Character.SOLAR, 1.0F, true);
        Mesh largeFirst = buildSingle(100_000_000.25, 10.0, 12.0, 13.0, ParticleLevel.ALL, fromX, fromY, fromZ, toX, toY, toZ,
                SOLAR_RGB, Character.SOLAR, 1.0F, true);
        Mesh largeSecond = buildSingle(100_000_000.5, 10.0, 12.0, 13.0, ParticleLevel.ALL, fromX, fromY, fromZ, toX, toY, toZ,
                SOLAR_RGB, Character.SOLAR, 1.0F, true);
        double coreStep = maxLayerStep(first, second, MeridianRayGeometry.UV_CORE);
        double largeCoreStep = maxLayerStep(largeFirst, largeSecond, MeridianRayGeometry.UV_CORE);
        helper.assertTrue(coreStep > 0.0 && coreStep < 0.02,
                "The core ribbon should move continuously, max vertex step " + coreStep);
        helper.assertTrue(largeCoreStep > 0.0 && largeCoreStep < 0.02,
                "The core ribbon should move continuously at a large game time, max vertex step " + largeCoreStep);

        // A segment's geometry does not depend on other segments.
        Mesh alone = buildSingle(33.0, 7.0, 8.0, 9.0, ParticleLevel.ALL, fromX, fromY, fromZ, toX, toY, toZ,
                SOLAR_RGB, Character.SOLAR, 1.0F, true);
        Mesh withOtherFirst = new Mesh();
        withOtherFirst.begin(33.0, 7.0, 8.0, 9.0, ParticleLevel.ALL);
        withOtherFirst.addRay(-5, 1, -2, -1, 4, 8, CHAIN_RGB, Character.CHAIN, 0.4F, false);
        int otherVertices = withOtherFirst.vertexCount();
        withOtherFirst.addRay(fromX, fromY, fromZ, toX, toY, toZ, SOLAR_RGB, Character.SOLAR, 1.0F, true);
        helper.assertTrue(withOtherFirst.vertexCount() - otherVertices == alone.vertexCount(),
                "Adding an unrelated ray should not change the vertex count of this ray");
        float[] a = alone.vertices();
        float[] b = withOtherFirst.vertices();
        int start = otherVertices * MeridianRayGeometry.FLOATS_PER_VERTEX;
        int count = alone.vertexCount() * MeridianRayGeometry.FLOATS_PER_VERTEX;
        for (int i = 0; i < count; i++) {
            helper.assertTrue(a[i] == b[start + i], "Adding an unrelated ray changed this ray at float " + i);
        }
        helper.succeed();
    }

    public static void pulsesTravelFromTo(GameTestHelper helper) {
        double fromX = 0;
        double fromY = 0;
        double fromZ = 0;
        double toX = 8;
        double toY = 0;
        double toZ = 0;
        for (Character character : Character.values()) {
            double startTime = findTimeWithoutWrap(fromX, fromY, fromZ, toX, toY, toZ, character);
            double p0 = MeridianRayGeometry.pulseProgress(fromX, fromY, fromZ, toX, toY, toZ, startTime, character, 0);
            double p1 = MeridianRayGeometry.pulseProgress(fromX, fromY, fromZ, toX, toY, toZ, startTime + 2.0, character, 0);
            double m0 = MeridianRayGeometry.moteProgress(fromX, fromY, fromZ, toX, toY, toZ, startTime, character, 0);
            double m1 = MeridianRayGeometry.moteProgress(fromX, fromY, fromZ, toX, toY, toZ, startTime + 2.0, character, 0);
            helper.assertTrue(p1 > p0, character + " pulse should move towards the target, went from " + p0 + " to " + p1);
            helper.assertTrue(m1 > m0, character + " mote should move towards the target, went from " + m0 + " to " + m1);
        }

        double startTime = findTimeWithoutWrap(fromX, fromY, fromZ, toX, toY, toZ, Character.SOLAR);
        Mesh first = buildSingle(startTime, 4.0, 3.0, 4.0, ParticleLevel.ALL, fromX, fromY, fromZ, toX, toY, toZ,
                SOLAR_RGB, Character.SOLAR, 1.0F, false);
        Mesh second = buildSingle(startTime + 2.0, 4.0, 3.0, 4.0, ParticleLevel.ALL, fromX, fromY, fromZ, toX, toY, toZ,
                SOLAR_RGB, Character.SOLAR, 1.0F, false);
        double firstPulseX = averageLayerX(helper, first, MeridianRayGeometry.UV_PULSE, "first pulse");
        double secondPulseX = averageLayerX(helper, second, MeridianRayGeometry.UV_PULSE, "second pulse");
        helper.assertTrue(secondPulseX > firstPulseX,
                "The pulse quad should move along +X towards the target, went from " + firstPulseX + " to " + secondPulseX);
        helper.succeed();
    }

    public static void intensityDrivesWidthAndBrightness(GameTestHelper helper) {
        Mesh weak = buildSingle(12.5, 4.0, 3.0, 4.0, ParticleLevel.ALL, 0, 0, 0, 0, 0, 8, SOLAR_RGB,
                Character.SOLAR, 0.05F, false);
        Mesh strong = buildSingle(12.5, 4.0, 3.0, 4.0, ParticleLevel.ALL, 0, 0, 0, 0, 0, 8, SOLAR_RGB,
                Character.SOLAR, 1.5F, false);
        float[] weakVertices = weak.vertices();
        float[] strongVertices = strong.vertices();
        helper.assertTrue(weak.vertexCount() >= 4 && strong.vertexCount() >= 4, "Both rays should emit a core");
        double weakWidth = distance(weakVertices, 0, 1);
        double strongWidth = distance(strongVertices, 0, 1);
        float weakAlpha = weakVertices[8];
        float strongAlpha = strongVertices[8];
        helper.assertTrue(strongWidth > weakWidth * 1.5,
                "Intensity should widen the core visibly, weak " + weakWidth + " strong " + strongWidth);
        helper.assertTrue(strongAlpha > weakAlpha + 0.1F,
                "Intensity should brighten the core visibly, weak " + weakAlpha + " strong " + strongAlpha);
        helper.assertTrue(weakWidth > 0.02 && weakAlpha > 0.35F,
                "A weak ray should stay visible, width " + weakWidth + " alpha " + weakAlpha);
        helper.succeed();
    }

    public static void errorFlickerNotOnlyColour(GameTestHelper helper) {
        float minAlpha = Float.MAX_VALUE;
        float maxAlpha = -Float.MAX_VALUE;
        double minWidth = Double.MAX_VALUE;
        double maxWidth = -Double.MAX_VALUE;
        float solarMin = Float.MAX_VALUE;
        float solarMax = -Float.MAX_VALUE;
        for (int i = 0; i < 30; i++) {
            double time = 100.0 + i * 5.0;
            Mesh error = buildSingle(time, 4.0, 3.0, 4.0, ParticleLevel.ALL, 0, 0, 0, 0, 0, 8, ERROR_RGB,
                    Character.ERROR, 1.0F, false);
            Mesh solar = buildSingle(time, 4.0, 3.0, 4.0, ParticleLevel.ALL, 0, 0, 0, 0, 0, 8, SOLAR_RGB,
                    Character.SOLAR, 1.0F, false);
            float[] errorVertices = error.vertices();
            float[] solarVertices = solar.vertices();
            float errorAlpha = errorVertices[8];
            float solarAlpha = solarVertices[8];
            minAlpha = Math.min(minAlpha, errorAlpha);
            maxAlpha = Math.max(maxAlpha, errorAlpha);
            solarMin = Math.min(solarMin, solarAlpha);
            solarMax = Math.max(solarMax, solarAlpha);
            double width = distance(errorVertices, 0, 1);
            minWidth = Math.min(minWidth, width);
            maxWidth = Math.max(maxWidth, width);
        }
        helper.assertTrue(maxAlpha - minAlpha > 0.15F,
                "Error rays should flicker in brightness without relying on colour, range " + minAlpha + " to " + maxAlpha);
        helper.assertTrue(maxWidth - minWidth > 0.001,
                "Error rays should also vary their width, range " + minWidth + " to " + maxWidth);
        helper.assertTrue(minAlpha > 0.3F, "An error ray core should stay visible during the flicker, minimum " + minAlpha);
        helper.assertTrue(solarMax - solarMin < 1.0E-4F,
                "A solar core should stay steady instead of flickering, range " + solarMin + " to " + solarMax);
        helper.succeed();
    }

    private static double findTimeWithoutWrap(double fx, double fy, double fz, double tx, double ty, double tz, Character character) {
        for (double time = 0.0; time < 1000.0; time += 0.5) {
            double p0 = MeridianRayGeometry.pulseProgress(fx, fy, fz, tx, ty, tz, time, character, 0);
            double p1 = MeridianRayGeometry.pulseProgress(fx, fy, fz, tx, ty, tz, time + 2.0, character, 0);
            if (p0 > 0.15 && p0 < 0.45 && p1 > p0) {
                return time;
            }
        }
        return 0.0;
    }

    private static Mesh buildSingle(double time, double camX, double camY, double camZ, ParticleLevel particles,
                                    double fx, double fy, double fz, double tx, double ty, double tz,
                                    int rgb, Character character, float intensity, boolean arrival) {
        Mesh mesh = new Mesh();
        mesh.begin(time, camX, camY, camZ, particles);
        mesh.addRay(fx, fy, fz, tx, ty, tz, rgb, character, intensity, arrival);
        return mesh;
    }

    private static void assertAllFinite(GameTestHelper helper, Mesh mesh, String label) {
        float[] vertices = mesh.vertices();
        int floats = mesh.vertexCount() * MeridianRayGeometry.FLOATS_PER_VERTEX;
        for (int i = 0; i < floats; i++) {
            helper.assertTrue(Float.isFinite(vertices[i]), label + " had a non-finite value at " + i);
        }
    }

    private static int countLayer(Mesh mesh, float uvX) {
        float[] vertices = mesh.vertices();
        int count = 0;
        for (int vertex = 0; vertex < mesh.vertexCount(); vertex++) {
            if (Math.abs(vertices[vertex * MeridianRayGeometry.FLOATS_PER_VERTEX + 3] - uvX) < 1.0E-3F) {
                count++;
            }
        }
        return count;
    }

    private static void assertOnlyLayers(GameTestHelper helper, Mesh mesh, String label, float... allowed) {
        float[] vertices = mesh.vertices();
        for (int vertex = 0; vertex < mesh.vertexCount(); vertex++) {
            float uvX = vertices[vertex * MeridianRayGeometry.FLOATS_PER_VERTEX + 3];
            boolean ok = false;
            for (float layer : allowed) {
                if (Math.abs(uvX - layer) < 1.0E-3F) {
                    ok = true;
                    break;
                }
            }
            helper.assertTrue(ok, label + " emitted unexpected layer uv " + uvX);
        }
    }

    private static void assertMidpoint(GameTestHelper helper, Mesh mesh, int vertexA, int vertexB,
                                       Vec3 expected, double tolerance, String label) {
        float[] v = mesh.vertices();
        int a = vertexA * MeridianRayGeometry.FLOATS_PER_VERTEX;
        int b = vertexB * MeridianRayGeometry.FLOATS_PER_VERTEX;
        Vec3 midpoint = new Vec3((v[a] + v[b]) * 0.5, (v[a + 1] + v[b + 1]) * 0.5, (v[a + 2] + v[b + 2]) * 0.5);
        helper.assertTrue(midpoint.distanceTo(expected) < tolerance,
                label + " midpoint should be " + expected + ", it is " + midpoint);
    }

    private static double distance(float[] vertices, int a, int b) {
        int offsetA = a * MeridianRayGeometry.FLOATS_PER_VERTEX;
        int offsetB = b * MeridianRayGeometry.FLOATS_PER_VERTEX;
        double dx = vertices[offsetA] - vertices[offsetB];
        double dy = vertices[offsetA + 1] - vertices[offsetB + 1];
        double dz = vertices[offsetA + 2] - vertices[offsetB + 2];
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static double maxLayerStep(Mesh first, Mesh second, float uvX) {
        float[] a = first.vertices();
        float[] b = second.vertices();
        int count = Math.min(first.vertexCount(), second.vertexCount());
        double max = 0.0;
        for (int vertex = 0; vertex < count; vertex++) {
            int offset = vertex * MeridianRayGeometry.FLOATS_PER_VERTEX;
            if (Math.abs(a[offset + 3] - uvX) >= 1.0E-3F || Math.abs(b[offset + 3] - uvX) >= 1.0E-3F) {
                continue;
            }
            double dx = a[offset] - b[offset];
            double dy = a[offset + 1] - b[offset + 1];
            double dz = a[offset + 2] - b[offset + 2];
            max = Math.max(max, Math.sqrt(dx * dx + dy * dy + dz * dz));
        }
        return max;
    }

    private static double averageLayerX(GameTestHelper helper, Mesh mesh, float uvX, String label) {
        float[] vertices = mesh.vertices();
        double sum = 0.0;
        int count = 0;
        for (int vertex = 0; vertex < mesh.vertexCount(); vertex++) {
            int offset = vertex * MeridianRayGeometry.FLOATS_PER_VERTEX;
            if (Math.abs(vertices[offset + 3] - uvX) < 1.0E-3F) {
                sum += vertices[offset];
                count++;
            }
        }
        helper.assertTrue(count > 0, label + " should emit pulse vertices");
        return sum / count;
    }
}
