// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.client;

import com.klikli_dev.principiamagica.content.meridian.client.MeridianRenderTypes;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Renders transient translucent light beams sent by the server for Casting Stylus spells and siphoning. The local
 * caster sees a beam starting at the first-person stylus lens (derived from hand, FOV, bobbing and use pose); every
 * other viewer keeps the server-provided origin. Beams keep the mode colour in a slim soft profile, scale their width
 * with camera distance so they stay slender near the camera, and fade softly at the target end.
 */
public final class StylusBeamRenderer {

    private static final float GLOW_ANGULAR_HALF_WIDTH = 0.020F;
    private static final float BODY_ANGULAR_HALF_WIDTH = 0.0105F;
    private static final float CORE_ANGULAR_HALF_WIDTH = 0.0036F;
    private static final float RAY_PROFILE_GLOW = 9.3F;
    private static final float RAY_PROFILE_BODY = 9.0F;
    private static final float RAY_PROFILE_CORE = 9.8F;

    private static final class ActiveBeam {
        final UUID source;
        final Vec3 from;
        final Vec3 to;
        final int rgb;
        final long startTick;
        final int duration;
        final boolean stylusAtEnd;

        ActiveBeam(UUID source, Vec3 from, Vec3 to, int rgb, long startTick, int duration, boolean stylusAtEnd) {
            this.source = source;
            this.from = from;
            this.to = to;
            this.rgb = rgb;
            this.startTick = startTick;
            this.duration = Math.max(1, duration);
            this.stylusAtEnd = stylusAtEnd;
        }
    }

    private static final List<ActiveBeam> BEAMS = new ArrayList<>();
    private static final List<ActiveBeam> SNAPSHOT = new ArrayList<>();
    private static MultiBufferSource.@Nullable BufferSource buffers;

    private StylusBeamRenderer() {
    }

    public static void addBeam(UUID source, Vec3 from, Vec3 to, int rgb, int durationTicks, boolean stylusAtEnd) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        synchronized (BEAMS) {
            BEAMS.add(new ActiveBeam(source, from, to, rgb, minecraft.level.getGameTime(), durationTicks, stylusAtEnd));
        }
    }

    public static void reset() {
        synchronized (BEAMS) {
            BEAMS.clear();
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

    public static void onRenderLevelStage(RenderLevelStageEvent.AfterTranslucentParticles event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        long gameTime = minecraft.level.getGameTime();
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float now = gameTime + partialTick;

        synchronized (BEAMS) {
            if (BEAMS.isEmpty()) {
                return;
            }
            Iterator<ActiveBeam> it = BEAMS.iterator();
            while (it.hasNext()) {
                ActiveBeam beam = it.next();
                if (gameTime - beam.startTick > beam.duration) {
                    it.remove();
                }
            }
            if (BEAMS.isEmpty()) {
                return;
            }
            SNAPSHOT.clear();
            SNAPSHOT.addAll(BEAMS);
        }

        if (buffers == null) {
            buffers = MeridianRenderTypes.newBufferSource();
        }

        LocalPlayer localPlayer = minecraft.player;
        boolean firstPerson = minecraft.options.getCameraType().isFirstPerson();
        Vec3 camera = minecraft.gameRenderer.getMainCamera().position();
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(-camera.x, -camera.y, -camera.z);
        PoseStack.Pose pose = poseStack.last();
        VertexConsumer consumer = buffers.getBuffer(MeridianRenderTypes.RAY);

        try {
            for (ActiveBeam beam : SNAPSHOT) {
                float age = Math.clamp((now - beam.startTick) / beam.duration, 0.0F, 1.0F);
                float durationAlpha = smooth(0.0F, 0.35F, 1.0F - age);
                if (durationAlpha <= 0.001F) {
                    continue;
                }
                Vec3 start = beam.from;
                Vec3 end = beam.to;
                boolean stylusAtStart = !beam.stylusAtEnd;
                if (firstPerson && localPlayer != null && beam.source.equals(localPlayer.getUUID())) {
                    Vec3 lens = firstPersonLensOrigin(minecraft, localPlayer, partialTick);
                    if (beam.stylusAtEnd) {
                        // Siphon beams arrive as container -> stylus tip; from the local lens they run lens -> container.
                        start = lens;
                        end = beam.from;
                    } else {
                        start = lens;
                        end = beam.to;
                    }
                    stylusAtStart = true;
                }
                drawBeam(consumer, pose, start, end, camera, beam.rgb, durationAlpha, stylusAtStart);
            }
        } finally {
            SNAPSHOT.clear();
            poseStack.popPose();
        }
        buffers.endBatch();
    }

    /**
     * The local first-person lens position in world space: a screen-space anchor for the held hand is unprojected with
     * the current FOV and aspect at a short depth in front of the camera. The camera basis already includes the view
     * bobbing, so the beam follows the hand while walking without reading the smoothed rotation fields.
     */
    private static Vec3 firstPersonLensOrigin(Minecraft minecraft, LocalPlayer player, float partialTick) {
        boolean usingStylus = player.isUsingItem() && player.getUsedItemHand() != null
                && player.getItemInHand(player.getUsedItemHand()).getItem() instanceof CastingStylusItem;
        boolean mainHand = player.getMainHandItem().getItem() instanceof CastingStylusItem;
        boolean offHand = player.getOffhandItem().getItem() instanceof CastingStylusItem;
        InteractionHand heldHand = usingStylus ? player.getUsedItemHand()
                : (mainHand || !offHand ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
        if (mainHand || offHand) {
            Vec3 tracked = StylusLensTracker.firstPersonLensRelative(player, heldHand);
            if (tracked != null) {
                return minecraft.gameRenderer.getMainCamera().position().add(tracked);
            }
        }
        HumanoidArm arm = heldHand == InteractionHand.MAIN_HAND
                ? player.getMainArm()
                : player.getMainArm().getOpposite();
        float side = arm == HumanoidArm.LEFT ? -1.0F : 1.0F;
        // Screen-space anchor of the stylus lens (normalized device coordinates) for the first-person item pose.
        float ndcX;
        float ndcY;
        if (usingStylus) {
            // The bow-style use pose moves the lens up and toward the centre while the draw reaches full power.
            float timeHeld = player.getUseItem().getUseDuration(player)
                    - (player.getUseItemRemainingTicks() - partialTick + 1.0F);
            float draw = Mth.clamp(timeHeld / 20.0F, 0.0F, 1.0F);
            float power = Mth.clamp((draw * draw + 2.0F * draw) / 3.0F, 0.0F, 1.0F);
            ndcX = side * Mth.lerp(power, 0.51F, 0.69F);
            ndcY = Mth.lerp(power, 0.0F, 0.42F);
            if (player.isCrouching()) {
                // Sneaking lowers the first-person held item; keep the beam on the shifted lens.
                ndcX -= side * 0.04F;
                ndcY -= 1.12F;
            }
        } else {
            ndcX = side * 0.88F;
            ndcY = 0.06F;
            if (player.isCrouching()) {
                ndcX -= side * 0.03F;
                ndcY -= 0.10F;
            }
            float swing = player.getAttackAnim(partialTick);
            if (swing > 0.0F) {
                // Matches the vanilla swing curve (sqrt attack) and its slightly bowed arc.
                float swingCurve = Mth.sin(Mth.sqrt(swing) * (float) Math.PI);
                float arc = swingCurve * (1.0F - swingCurve);
                ndcX -= side * (0.86F * swingCurve + 0.24F * arc);
                ndcY -= 0.71F * swingCurve + 0.18F * arc;
            }
        }

        Camera camera = minecraft.gameRenderer.getMainCamera();
        Vec3 camPos = camera.position();
        var cameraForward = camera.forwardVector();
        Vec3 forward = new Vec3(cameraForward.x(), cameraForward.y(), cameraForward.z());
        if (forward.lengthSqr() < 1.0E-8) {
            forward = player.getViewVector(partialTick);
            if (forward.lengthSqr() < 1.0E-8) {
                forward = new Vec3(0.0, 0.0, 1.0);
            } else {
                forward = forward.normalize();
            }
        } else {
            forward = forward.normalize();
        }
        var cameraLeft = camera.leftVector();
        Vec3 right = new Vec3(-cameraLeft.x(), -cameraLeft.y(), -cameraLeft.z());
        if (right.lengthSqr() < 1.0E-6) {
            right = forward.cross(new Vec3(0.0, 1.0, 0.0));
            if (right.lengthSqr() < 1.0E-6) {
                right = new Vec3(1.0, 0.0, 0.0);
            } else {
                right = right.normalize();
            }
        } else {
            right = right.normalize();
        }
        var cameraUp = camera.upVector();
        Vec3 up = new Vec3(cameraUp.x(), cameraUp.y(), cameraUp.z());
        if (up.lengthSqr() < 1.0E-8) {
            up = right.cross(forward).normalize();
        } else {
            up = up.normalize();
        }

        double fovRadians = Math.toRadians(minecraft.options.fov().get());
        double tanHalfFov = Math.tan(fovRadians * 0.5);
        double aspect = (double) minecraft.getWindow().getScreenWidth()
                / Math.max(1, minecraft.getWindow().getScreenHeight());
        double depth = 0.65;
        return camPos
                .add(forward.scale(depth))
                .add(right.scale(ndcX * aspect * tanHalfFov * depth))
                .add(up.scale(ndcY * tanHalfFov * depth));
    }

    private static void drawBeam(VertexConsumer consumer, PoseStack.Pose pose, Vec3 start, Vec3 end, Vec3 camera,
                                 int rgb, float durationAlpha, boolean stylusAtStart) {
        Vec3 delta = end.subtract(start);
        double length = delta.length();
        if (length < 1.0E-4) {
            return;
        }
        int segments = Mth.clamp((int) Math.ceil(length / 1.25), 5, 28);
        int lightCore = lighten(rgb, 0.62F);
        drawLayer(consumer, pose, start, delta, camera, segments, GLOW_ANGULAR_HALF_WIDTH, RAY_PROFILE_GLOW,
                rgb, 0.30F, durationAlpha, stylusAtStart);
        drawLayer(consumer, pose, start, delta, camera, segments, BODY_ANGULAR_HALF_WIDTH, RAY_PROFILE_BODY,
                rgb, 0.78F, durationAlpha, stylusAtStart);
        drawLayer(consumer, pose, start, delta, camera, segments, CORE_ANGULAR_HALF_WIDTH, RAY_PROFILE_CORE,
                lightCore, 0.85F, durationAlpha, stylusAtStart);
    }

    private static void drawLayer(VertexConsumer consumer, PoseStack.Pose pose, Vec3 start, Vec3 delta, Vec3 camera,
                                  int segments, float angularHalfWidth, float profile, int color, float alpha,
                                  float durationAlpha, boolean stylusAtStart) {
        for (int i = 0; i < segments; i++) {
            float t0 = i / (float) segments;
            float t1 = (i + 1) / (float) segments;
            Vec3 p0 = start.add(delta.scale(t0));
            Vec3 p1 = start.add(delta.scale(t1));
            Vec3 midpoint = p0.add(p1).scale(0.5);
            Vec3 direction = p1.subtract(p0);
            if (direction.lengthSqr() < 1.0E-8) {
                continue;
            }
            Vec3 unit = direction.normalize();
            Vec3 side = unit.cross(camera.subtract(midpoint));
            if (side.lengthSqr() < 1.0E-8) {
                side = unit.cross(new Vec3(0.0, 1.0, 0.0));
            }
            if (side.lengthSqr() < 1.0E-8) {
                side = new Vec3(1.0, 0.0, 0.0);
            }
            side = side.normalize();
            float half0 = Mth.clamp((float) (p0.distanceTo(camera) * angularHalfWidth), 0.0025F, 0.22F);
            float half1 = Mth.clamp((float) (p1.distanceTo(camera) * angularHalfWidth), 0.0025F, 0.22F);
            float a0 = durationAlpha * alongFade(t0, stylusAtStart);
            float a1 = durationAlpha * alongFade(t1, stylusAtStart);
            int c0 = MeridianRenderTypes.argb(color, alpha * a0);
            int c1 = MeridianRenderTypes.argb(color, alpha * a1);
            Vec3 v00 = p0.subtract(side.scale(half0));
            Vec3 v01 = p0.add(side.scale(half0));
            Vec3 v11 = p1.add(side.scale(half1));
            Vec3 v10 = p1.subtract(side.scale(half1));
            addRayVertex(consumer, pose, v00, profile, 0.0F, c0);
            addRayVertex(consumer, pose, v01, profile, 1.0F, c0);
            addRayVertex(consumer, pose, v11, profile, 1.0F, c1);
            addRayVertex(consumer, pose, v10, profile, 0.0F, c1);
        }
    }

    private static float alongFade(float t, boolean stylusAtStart) {
        float fromStylus = stylusAtStart ? t : 1.0F - t;
        float startFade = smooth(0.0F, 0.025F, fromStylus);
        float endFade = smooth(0.0F, 0.28F, 1.0F - fromStylus);
        return startFade * endFade;
    }

    private static void addRayVertex(VertexConsumer consumer, PoseStack.Pose pose, Vec3 position, float profile,
                                     float across, int color) {
        consumer.addVertex(pose, (float) position.x, (float) position.y, (float) position.z)
                .setColor(color)
                .setUv(profile, across);
    }

    private static float smooth(float edge0, float edge1, float value) {
        float t = Math.clamp((value - edge0) / (edge1 - edge0), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    private static int lighten(int rgb, float amount) {
        float clamped = Math.clamp(amount, 0.0F, 1.0F);
        int r = Math.round(((rgb >> 16) & 0xFF) + (255 - ((rgb >> 16) & 0xFF)) * clamped);
        int g = Math.round(((rgb >> 8) & 0xFF) + (255 - ((rgb >> 8) & 0xFF)) * clamped);
        int b = Math.round((rgb & 0xFF) + (255 - (rgb & 0xFF)) * clamped);
        return (r << 16) | (g << 8) | b;
    }
}
