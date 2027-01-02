// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.client;

import com.klikli_dev.principiamagica.content.meridian.client.MeridianRenderTypes;
import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import com.klikli_dev.principiamagica.content.stylus.lens.LunarCrescentProjectile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;

/**
 * Renders the piercing {@link LunarCrescentProjectile} as a smooth silver-blue crescent blade of about one block width.
 * The blade starts small at the stylus, grows to full size over the first two to three blocks of flight, tapers
 * softly to both tips and fades out through a continuous trail of progressively smaller echo crescents. All layers
 * use the procedural ray shader profiles, so the silhouette stays soft with no visible quad edges.
 */
public class LunarCrescentRenderer extends EntityRenderer<LunarCrescentProjectile, LunarCrescentRenderer.CrescentState> {

    private static final int LUNAR_COLOR = StylusLightMode.LUNAR.color();
    private static final int LUNAR_HIGHLIGHT = StylusLightMode.LUNAR.highlightColor();
    private static final int HALO_COLOR = 0xFF000000 | LUNAR_COLOR;
    private static final int BODY_COLOR = 0xFF000000 | mix(LUNAR_COLOR, LUNAR_HIGHLIGHT, 0.45F);
    private static final int CORE_COLOR = 0xFF000000 | LUNAR_HIGHLIGHT;

    // Procedural ray shader profiles (see meridian_ray.fsh): halo is soft and broad, strand is bright with a hot
    // centre, core is narrow and white-hot.
    private static final float PROFILE_HALO = 9.5F;
    private static final float PROFILE_BODY = 9.0F;
    private static final float PROFILE_CORE = 10.0F;

    private static final int SEGMENTS = 28;
    private static final int TRAIL_SLICES = 8;

    public static class CrescentState extends EntityRenderState {
        public float yRot;
        public float xRot;
        public float spin;
        public float traveled;
    }

    public LunarCrescentRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public CrescentState createRenderState() {
        return new CrescentState();
    }

    @Override
    public void extractRenderState(LunarCrescentProjectile entity, CrescentState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.yRot = entity.getYRot(partialTick);
        state.xRot = entity.getXRot(partialTick);
        state.spin = state.ageInTicks;
        state.traveled = (float) (entity.getTraveled() + Math.min(partialTick, 1.0F) * entity.getDeltaMovement().length());
    }

    @Override
    public void submit(CrescentState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        // Start small at the stylus and reach full size after about 2.5 blocks of flight, fading gently in so it
        // does not flash harshly in the shooter's face right after firing.
        float scale = LunarCrescentProjectile.bladeScale(state.traveled);
        float launchFade = 0.50F + 0.50F * smoothstep(0.0F, LunarCrescentProjectile.GROW_DISTANCE, state.traveled);

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(state.yRot));
        poseStack.mulPose(Axis.XP.rotationDegrees(-state.xRot));
        poseStack.mulPose(Axis.ZP.rotationDegrees(-10.0F + Mth.sin(state.spin * 0.18F) * 4.0F));

        collector.submitCustomGeometry(poseStack, MeridianRenderTypes.RAY, (pose, consumer) -> {
            // Continuous trail of softly fading echo crescents behind the blade (local -Z is backward along the flight).
            for (int i = TRAIL_SLICES - 1; i >= 1; i--) {
                float k = i / (float) TRAIL_SLICES;
                float fade = 1.0F - k;
                float trailAlpha = 0.30F * fade * fade * launchFade;
                float trailScale = scale * (1.0F - 0.30F * k);
                float z = -0.52F * k * scale;
                drawCrescent(consumer, pose, trailScale, z, 0.17F, PROFILE_HALO, HALO_COLOR, trailAlpha * 0.85F);
                drawCrescent(consumer, pose, trailScale, z, 0.075F, PROFILE_BODY, BODY_COLOR, trailAlpha * 1.15F);
            }
            drawCrescent(consumer, pose, scale, 0.0F, 0.17F, PROFILE_HALO, HALO_COLOR, 0.42F * launchFade);
            drawCrescent(consumer, pose, scale, 0.0F, 0.085F, PROFILE_BODY, BODY_COLOR, 0.92F * launchFade);
        });
        collector.submitCustomGeometry(poseStack, MeridianRenderTypes.RAY, (pose, consumer) -> {
            drawCrescent(consumer, pose, scale, 0.0F, 0.030F, PROFILE_CORE, CORE_COLOR, launchFade);
            drawCrescent(consumer, pose, scale * 0.96F, 0.002F, 0.013F, PROFILE_CORE, 0xFFFFFFFF, 0.85F * launchFade);
        });

        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    private static void drawCrescent(VertexConsumer consumer, PoseStack.Pose pose, float scale, float zOffset,
                                     float halfWidth, float profile, int color, float alpha) {
        float radius = LunarCrescentProjectile.BLADE_RADIUS * scale;
        float centerY = -radius * (1.0F + Mth.cos(LunarCrescentProjectile.ARC_HALF_ANGLE)) * 0.5F;
        float prevLeftX = 0.0F;
        float prevLeftY = 0.0F;
        float prevRightX = 0.0F;
        float prevRightY = 0.0F;
        int prevAlpha = 0;
        for (int i = 0; i <= SEGMENTS; i++) {
            float t = (float) i / SEGMENTS;
            float angle = Mth.lerp(t, -LunarCrescentProjectile.ARC_HALF_ANGLE, LunarCrescentProjectile.ARC_HALF_ANGLE);
            float sin = Mth.sin(angle);
            float cos = Mth.cos(angle);
            float cx = sin * radius;
            float cy = cos * radius + centerY;
            // Both the blade width and the opacity taper smoothly to zero at the tips.
            float taper = Mth.sin(Mth.PI * t);
            float widthProfile = (float) Math.pow(taper, 1.05D);
            float endFade = smoothstep(0.02F, 0.30F, t) * smoothstep(0.02F, 0.30F, 1.0F - t);
            float half = halfWidth * scale * widthProfile;
            float lx = cx - sin * half;
            float ly = cy - cos * half;
            float rx = cx + sin * half;
            float ry = cy + cos * half;
            int argb = (Mth.clamp(Math.round(alpha * endFade * 255.0F), 0, 255) << 24) | (color & 0xFFFFFF);
            if (i > 0) {
                consumer.addVertex(pose, prevLeftX, prevLeftY, zOffset).setColor(prevAlpha).setUv(profile, 0.0F);
                consumer.addVertex(pose, prevRightX, prevRightY, zOffset).setColor(prevAlpha).setUv(profile, 1.0F);
                consumer.addVertex(pose, rx, ry, zOffset).setColor(argb).setUv(profile, 1.0F);
                consumer.addVertex(pose, lx, ly, zOffset).setColor(argb).setUv(profile, 0.0F);
            }
            prevLeftX = lx;
            prevLeftY = ly;
            prevRightX = rx;
            prevRightY = ry;
            prevAlpha = argb;
        }
    }

    private static float smoothstep(float edge0, float edge1, float value) {
        float t = Mth.clamp((value - edge0) / (edge1 - edge0), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    private static int mix(int rgbA, int rgbB, float t) {
        float f = Mth.clamp(t, 0.0F, 1.0F);
        int r = Math.round(Mth.lerp(f, (rgbA >> 16) & 0xFF, (rgbB >> 16) & 0xFF));
        int g = Math.round(Mth.lerp(f, (rgbA >> 8) & 0xFF, (rgbB >> 8) & 0xFF));
        int b = Math.round(Mth.lerp(f, rgbA & 0xFF, rgbB & 0xFF));
        return (r << 16) | (g << 8) | b;
    }
}
