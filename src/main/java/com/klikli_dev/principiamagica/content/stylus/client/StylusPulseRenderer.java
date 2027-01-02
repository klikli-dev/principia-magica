// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.client;

import com.klikli_dev.magicparticleslib.premade.particle.glow.GlowParticleOptions;
import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceGeometry;
import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import com.klikli_dev.principiamagica.content.stylus.item.StylusVfxKind;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Draws the transient Casting Stylus effects: soft translucent pulse rings, the seal mark around a freshly sealed
 * block and the Seal of Ma'at relief on a warded block's hit face. The ward seal is drawn on the full 1x1x1 block
 * cube face for the hit direction, centred with a single soft ripple from the hit point and a faint full-face
 * outline, all in lunar silver-blue.
 */
public final class StylusPulseRenderer {

    private static final int WARD_HIT_DURATION_TICKS = 14;
    private static final float WARD_HIT_FADE_TICKS = 6.0F;
    private static final double DECAL_OFFSET = WardFaceGeometry.DECAL_OFFSET;
    private static final double OUTLINE_OFFSET = WardFaceGeometry.OUTLINE_OFFSET;
    private static final double RIPPLE_OFFSET = WardFaceGeometry.RIPPLE_OFFSET;
    private static final double FACE_INSET = WardFaceGeometry.FACE_INSET;
    private static final float RIPPLE_MAX_WIDTH = (float) (2.0 * 0.008 - 0.002);

    private static final class ActivePulse {
        final Vec3 center;
        final float radius;
        final int rgb;
        final long startTick;
        final int duration;
        final StylusVfxKind kind;

        ActivePulse(Vec3 center, float radius, int rgb, long startTick, int duration, StylusVfxKind kind) {
            this.center = center;
            this.radius = Math.max(0.05F, radius);
            this.rgb = rgb;
            this.startTick = startTick;
            this.duration = Math.max(1, duration);
            this.kind = kind;
        }
    }

    private static final class ActiveWardHit {
        final BlockPos pos;
        final Direction face;
        final float localX;
        final float localY;
        final float localZ;
        final long startTick;
        final long expireTick;

        ActiveWardHit(BlockPos pos, Direction face, float localX, float localY, float localZ, long startTick,
                      long expireTick) {
            this.pos = pos;
            this.face = face;
            this.localX = localX;
            this.localY = localY;
            this.localZ = localZ;
            this.startTick = startTick;
            this.expireTick = expireTick;
        }

        ActiveWardHit refresh(Direction face, float localX, float localY, float localZ, long now) {
            return new ActiveWardHit(this.pos, face, localX, localY, localZ, this.startTick,
                    Math.max(this.expireTick, now + WARD_HIT_DURATION_TICKS));
        }
    }

    private static final List<ActivePulse> PULSES = new ArrayList<>();
    private static final List<ActiveWardHit> WARD_HITS = new ArrayList<>();
    private static MultiBufferSource.@Nullable BufferSource buffers;

    private StylusPulseRenderer() {
    }

    public static void addPulse(Vec3 center, float radius, int rgb, int durationTicks, StylusVfxKind kind) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        synchronized (PULSES) {
            PULSES.add(new ActivePulse(center, radius, rgb, minecraft.level.getGameTime(), durationTicks, kind));
        }
    }

    public static void addWardHit(BlockPos pos, Direction face, float localX, float localY, float localZ) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }
        float clampedX = Mth.clamp(localX, 0.0F, 1.0F);
        float clampedY = Mth.clamp(localY, 0.0F, 1.0F);
        float clampedZ = Mth.clamp(localZ, 0.0F, 1.0F);
        Vec3 normal = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
        Vec3 hitPoint = new Vec3(
                pos.getX() + clampedX,
                pos.getY() + clampedY,
                pos.getZ() + clampedZ
        ).add(normal.scale(0.015));
        long gameTime = level.getGameTime();
        boolean created = false;
        synchronized (WARD_HITS) {
            // One active seal per block: a hit refreshes the running effect instead of restarting or stacking it.
            boolean refreshed = false;
            for (int i = 0; i < WARD_HITS.size(); i++) {
                ActiveWardHit hit = WARD_HITS.get(i);
                if (hit.pos.equals(pos)) {
                    WARD_HITS.set(i, hit.refresh(face, clampedX, clampedY, clampedZ, gameTime));
                    refreshed = true;
                    break;
                }
            }
            if (!refreshed) {
                WARD_HITS.add(new ActiveWardHit(pos.immutable(), face, clampedX, clampedY, clampedZ, gameTime,
                        gameTime + WARD_HIT_DURATION_TICKS));
                created = true;
            }
        }
        if (created) {
            spawnWardMotes(level, hitPoint, normal);
            level.playLocalSound(hitPoint.x, hitPoint.y, hitPoint.z, SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.BLOCKS, 0.35F, 1.45F, false);
        }
    }

    private static void spawnWardMotes(ClientLevel level, Vec3 hitPoint, Vec3 normal) {
        RandomSource random = level.getRandom();
        int highlight = StylusLightMode.LUNAR.highlightColor();
        for (int i = 0; i < 4; i++) {
            double ox = (random.nextDouble() - 0.5) * 0.22;
            double oy = (random.nextDouble() - 0.5) * 0.22;
            double oz = (random.nextDouble() - 0.5) * 0.22;
            double drift = 0.004 + random.nextDouble() * 0.006;
            level.addParticle(GlowParticleOptions.of(0xFF000000 | highlight)
                            .size(0.035F + random.nextFloat() * 0.015F)
                            .age(10 + random.nextInt(5)),
                    hitPoint.x + ox, hitPoint.y + oy, hitPoint.z + oz,
                    normal.x * drift, normal.y * drift, normal.z * drift);
        }
    }

    public static void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        reset();
    }

    public static void onClone(ClientPlayerNetworkEvent.Clone event) {
        reset();
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        reset();
    }

    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            reset();
        }
    }

    private static void reset() {
        synchronized (PULSES) {
            PULSES.clear();
        }
        synchronized (WARD_HITS) {
            WARD_HITS.clear();
        }
    }

    public static void onRenderLevelStage(RenderLevelStageEvent.AfterTranslucentParticles event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        long gameTime = minecraft.level.getGameTime();
        List<ActivePulse> pulseSnapshot;
        List<ActiveWardHit> hitSnapshot;
        synchronized (PULSES) {
            Iterator<ActivePulse> it = PULSES.iterator();
            while (it.hasNext()) {
                ActivePulse pulse = it.next();
                if (gameTime - pulse.startTick > pulse.duration) {
                    it.remove();
                }
            }
            pulseSnapshot = new ArrayList<>(PULSES);
        }
        synchronized (WARD_HITS) {
            Iterator<ActiveWardHit> it = WARD_HITS.iterator();
            while (it.hasNext()) {
                ActiveWardHit hit = it.next();
                if (gameTime > hit.expireTick) {
                    it.remove();
                }
            }
            hitSnapshot = new ArrayList<>(WARD_HITS);
        }
        if (pulseSnapshot.isEmpty() && hitSnapshot.isEmpty()) {
            return;
        }

        if (buffers == null) {
            buffers = WorkplaceGeometry.newBufferSource();
        }
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float now = gameTime + partialTick;
        Vec3 camera = minecraft.gameRenderer.getMainCamera().position();
        WorkplaceGeometry geometry = new WorkplaceGeometry(buffers, event.getPoseStack().last(), camera);

        for (ActivePulse pulse : pulseSnapshot) {
            float age = Math.clamp((now - pulse.startTick) / pulse.duration, 0.0F, 1.0F);
            switch (pulse.kind) {
                case RING -> drawRing(geometry, pulse, age, now);
                case SEAL_MARK -> drawSealMark(geometry, pulse, age, now);
                case SLICE -> drawSlice(geometry, pulse, age, now);
            }
        }
        for (ActiveWardHit hit : hitSnapshot) {
            drawWardHit(minecraft, geometry, hit, now);
        }
        buffers.endBatch();
    }

    private static void drawRing(WorkplaceGeometry geometry, ActivePulse pulse, float age, float now) {
        float envelope = smooth(0.0F, 0.12F, age) * smooth(0.0F, 0.55F, 1.0F - age);
        if (envelope <= 0.002F) {
            return;
        }
        float eased = 1.0F - (1.0F - age) * (1.0F - age);
        double radius = pulse.radius * eased;
        Vec3 center = pulse.center.add(0.0, 0.12, 0.0);
        geometry.glowRing(center, radius, now * 0.08, 44, WorkplaceGeometry.argb(pulse.rgb, envelope * 0.62F));
        if (radius > 0.3) {
            geometry.glowRing(center, radius * 0.72, -now * 0.05, 32,
                    WorkplaceGeometry.argb(pulse.rgb, envelope * 0.30F));
        }
    }

    private static void drawSlice(WorkplaceGeometry geometry, ActivePulse pulse, float age, float now) {
        float envelope = smooth(0.0F, 0.06F, age) * smooth(0.0F, 0.5F, 1.0F - age);
        if (envelope <= 0.002F) {
            return;
        }
        Vec3 centre = pulse.center;
        Vec3 toCamera = geometry.camera().subtract(centre);
        if (toCamera.lengthSqr() < 1.0E-6) {
            toCamera = new Vec3(0.0, 0.0, 1.0);
        }
        toCamera = toCamera.normalize();
        Vec3 right = toCamera.cross(new Vec3(0.0, 1.0, 0.0));
        if (right.lengthSqr() < 1.0E-6) {
            right = new Vec3(1.0, 0.0, 0.0);
        }
        right = right.normalize();
        Vec3 up = right.cross(toCamera).normalize();
        float eased = 1.0F - (1.0F - age) * (1.0F - age);
        double length = pulse.radius * (0.75 + 0.35 * eased);
        int highlight = mixRgb(pulse.rgb, 0xFFFFFF, 0.55F);
        for (int slash = 0; slash < 2; slash++) {
            double tilt = slash == 0 ? 0.55 : -0.55;
            Vec3 axis = right.scale(Math.cos(tilt)).add(up.scale(Math.sin(tilt)));
            Vec3 normal = right.scale(-Math.sin(tilt)).add(up.scale(Math.cos(tilt)));
            int segments = 8;
            for (int i = 0; i < segments; i++) {
                double t0 = -1.0 + 2.0 * i / segments;
                double t1 = -1.0 + 2.0 * (i + 1) / segments;
                double bow0 = (1.0 - t0 * t0) * 0.10 * pulse.radius;
                double bow1 = (1.0 - t1 * t1) * 0.10 * pulse.radius;
                Vec3 p0 = centre.add(axis.scale(t0 * length)).add(normal.scale(bow0));
                Vec3 p1 = centre.add(axis.scale(t1 * length)).add(normal.scale(bow1));
                double taper = Math.sin((t0 + 1.0) * Math.PI * 0.5) * 0.5 + 0.5;
                float alpha = envelope * (slash == 0 ? 0.80F : 0.45F) * (float) taper;
                geometry.glowRibbon(p0, p1, WorkplaceGeometry.argb(highlight, alpha * 0.55F));
                geometry.ribbon(p0, p1, WorkplaceGeometry.argb(pulse.rgb, alpha * 0.5F));
            }
        }
        geometry.glowRibbon(centre.add(right.scale(-length * 0.4)), centre.add(right.scale(length * 0.4)),
                WorkplaceGeometry.argb(highlight, envelope * 0.55F));
    }

    private static void drawSealMark(WorkplaceGeometry geometry, ActivePulse pulse, float age, float now) {
        float envelope = smooth(0.0F, 0.14F, age) * smooth(0.0F, 0.60F, 1.0F - age);
        if (envelope <= 0.002F) {
            return;
        }
        float pulseAlpha = WorkplaceGeometry.pulse(now, 0.35, 0.65F);
        int base = pulse.rgb;
        int highlight = lighten(base, 0.55F);
        int rgb = mixRgb(highlight, base, smooth(0.0F, 0.20F, age));
        double half = 0.488;
        Vec3 center = pulse.center;
        AABB box = new AABB(center.x - half, center.y - half, center.z - half,
                center.x + half, center.y + half, center.z + half);
        geometry.glowBoxEdges(box, WorkplaceGeometry.argb(rgb, envelope * 0.42F * pulseAlpha), 0.8F);
        geometry.glowRing(new Vec3(center.x, center.y - half, center.z), 0.36, now * 0.10, 30,
                WorkplaceGeometry.argb(rgb, envelope * 0.38F * pulseAlpha));
        geometry.wardSealBillboard(center.add(0.0, 0.02, 0.0), 0.52F, WorkplaceGeometry.argb(rgb, envelope * 0.90F));
    }

    private static void drawWardHit(Minecraft minecraft, WorkplaceGeometry geometry, ActiveWardHit hit, float now) {
        float remaining = (float) (hit.expireTick - now);
        if (remaining <= 0.0F) {
            return;
        }
        BlockState state = minecraft.level.getBlockState(hit.pos);
        if (state.isAir()) {
            return;
        }
        WardFaceGeometry.FacePatch patch = WardFaceGeometry.fullFacePatch(hit.pos, hit.face);
        float age = (float) (now - hit.startTick);
        float envelopeIn = smooth(0.0F, 2.5F, age);
        float envelopeOut = smooth(0.0F, WARD_HIT_FADE_TICKS, remaining);
        float envelope = envelopeIn * envelopeOut;
        if (envelope <= 0.002F) {
            return;
        }

        int base = StylusLightMode.LUNAR.color();
        int highlight = StylusLightMode.LUNAR.highlightColor();
        // Highlight only during the first few ticks; the rest of the seal is lunar silver-blue.
        int rgb = mixRgb(highlight, base, smooth(0.0F, 3.5F, age));

        // Quick scale-in from 0.8 to 1.0, then hold with a gentle pulse while the attack keeps refreshing it.
        float scale = Mth.lerp(smooth(0.0F, 3.0F, age), 0.8F, 1.0F);
        float pulseWave = 0.5F + 0.5F * (float) Math.sin(now * 0.40F);
        float pulse = 0.92F + 0.08F * pulseWave;
        float pulseScale = 1.0F + 0.012F * (0.5F + 0.5F * (float) Math.sin(now * 0.40F + 1.0F));
        // The pulse may shrink the seal slightly, but it never grows past the face at its peak.
        float fit = Math.min(1.0F, scale * pulseScale);
        Vec3 decalCentre = patch.centre().add(patch.normal().scale(DECAL_OFFSET));
        geometry.wardSeal(decalCentre, patch.uAxis(), patch.vAxis(), patch.halfU() * fit,
                patch.halfV() * fit, WorkplaceGeometry.argb(rgb, 0.90F * envelope * pulse));

        // ONE soft ripple from the hit point, clipped to the full cube face rectangle.
        float rippleProgress = Mth.clamp(age / 10.0F, 0.0F, 1.0F);
        float rippleEnvelope = smooth(0.0F, 1.5F, age) * (1.0F - rippleProgress) * envelopeOut;
        if (rippleEnvelope > 0.002F) {
            double maxRadius = 0.52 * Math.min(patch.maxU() - patch.minU(), patch.maxV() - patch.minV());
            double eased = 1.0F - (1.0F - rippleProgress) * (1.0F - rippleProgress);
            double radius = 0.04 + maxRadius * eased;
            Vec3 hitLocal = new Vec3(hit.localX, hit.localY, hit.localZ);
            double centreU = Mth.clamp(hitLocal.dot(patch.uAxis()), patch.minU() + 0.02, patch.maxU() - 0.02);
            double centreV = Mth.clamp(hitLocal.dot(patch.vAxis()), patch.minV() + 0.02, patch.maxV() - 0.02);
            int rippleColor = WorkplaceGeometry.argb(rgb, rippleEnvelope * 0.55F);
            double minU = patch.minU() + 0.008;
            double maxU = patch.maxU() - 0.008;
            double minV = patch.minV() + 0.008;
            double maxV = patch.maxV() - 0.008;
            int segments = 40;
            for (int i = 0; i < segments; i++) {
                double a0 = Math.PI * 2.0 * i / segments;
                double a1 = Math.PI * 2.0 * (i + 1) / segments;
                double x0 = centreU + Math.cos(a0) * radius;
                double y0 = centreV + Math.sin(a0) * radius;
                double x1 = centreU + Math.cos(a1) * radius;
                double y1 = centreV + Math.sin(a1) * radius;
                double[] clipped = clipToRect(x0, y0, x1, y1, minU, maxU, minV, maxV);
                if (clipped == null) {
                    continue;
                }
                geometry.glowRibbon(
                        patchPoint(patch, clipped[0], clipped[1], RIPPLE_OFFSET),
                        patchPoint(patch, clipped[2], clipped[3], RIPPLE_OFFSET),
                        rippleColor, RIPPLE_MAX_WIDTH);
            }
        }

        // Faint outline of the full cube face, inset so it stays inside the face bounds.
        int outlineColor = WorkplaceGeometry.argb(base, envelope * 0.30F);
        double minU = patch.minU() + FACE_INSET;
        double maxU = patch.maxU() - FACE_INSET;
        double minV = patch.minV() + FACE_INSET;
        double maxV = patch.maxV() - FACE_INSET;
        if (minU < maxU && minV < maxV) {
            Vec3 p00 = patchPoint(patch, minU, minV, OUTLINE_OFFSET);
            Vec3 p10 = patchPoint(patch, maxU, minV, OUTLINE_OFFSET);
            Vec3 p11 = patchPoint(patch, maxU, maxV, OUTLINE_OFFSET);
            Vec3 p01 = patchPoint(patch, minU, maxV, OUTLINE_OFFSET);
            geometry.glowRibbon(p00, p10, outlineColor, WardFaceGeometry.OUTLINE_MAX_WIDTH);
            geometry.glowRibbon(p10, p11, outlineColor, WardFaceGeometry.OUTLINE_MAX_WIDTH);
            geometry.glowRibbon(p11, p01, outlineColor, WardFaceGeometry.OUTLINE_MAX_WIDTH);
            geometry.glowRibbon(p01, p00, outlineColor, WardFaceGeometry.OUTLINE_MAX_WIDTH);
        }
    }

    private static Vec3 patchPoint(WardFaceGeometry.FacePatch patch, double u, double v, double offset) {
        return WardFaceGeometry.patchPoint(patch, u, v, offset);
    }

    /**
     * Clips a 2D segment to the rectangle [minU, maxU] x [minV, maxV], returning the clipped endpoints or null.
     */
    private static double @Nullable [] clipToRect(double x0, double y0, double x1, double y1,
                                                  double minU, double maxU, double minV, double maxV) {
        double dx = x1 - x0;
        double dy = y1 - y0;
        double t0 = 0.0;
        double t1 = 1.0;
        if (Math.abs(dx) < 1.0E-9) {
            if (x0 < minU || x0 > maxU) {
                return null;
            }
        } else {
            double a = (minU - x0) / dx;
            double b = (maxU - x0) / dx;
            if (a > b) {
                double swap = a;
                a = b;
                b = swap;
            }
            t0 = Math.max(t0, a);
            t1 = Math.min(t1, b);
            if (t0 > t1) {
                return null;
            }
        }
        if (Math.abs(dy) < 1.0E-9) {
            if (y0 < minV || y0 > maxV) {
                return null;
            }
        } else {
            double a = (minV - y0) / dy;
            double b = (maxV - y0) / dy;
            if (a > b) {
                double swap = a;
                a = b;
                b = swap;
            }
            t0 = Math.max(t0, a);
            t1 = Math.min(t1, b);
            if (t0 > t1) {
                return null;
            }
        }
        return new double[]{x0 + dx * t0, y0 + dy * t0, x0 + dx * t1, y0 + dy * t1};
    }

    private static float smooth(float edge0, float edge1, float value) {
        float t = Math.clamp((value - edge0) / (edge1 - edge0), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    private static int mixRgb(int from, int to, float t) {
        float clamped = Math.clamp(t, 0.0F, 1.0F);
        int r = Math.round(((from >> 16) & 0xFF) * (1.0F - clamped) + ((to >> 16) & 0xFF) * clamped);
        int g = Math.round(((from >> 8) & 0xFF) * (1.0F - clamped) + ((to >> 8) & 0xFF) * clamped);
        int b = Math.round((from & 0xFF) * (1.0F - clamped) + (to & 0xFF) * clamped);
        return (r << 16) | (g << 8) | b;
    }

    private static int lighten(int rgb, float amount) {
        return mixRgb(rgb, 0xFFFFFF, amount);
    }
}
