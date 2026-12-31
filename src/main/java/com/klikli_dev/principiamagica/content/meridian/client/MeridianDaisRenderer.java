// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.client;

import com.klikli_dev.principiamagica.content.meridian.block.MeridianDaisBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticalNetwork;
import com.klikli_dev.principiamagica.content.meridian.optics.SkyLightKind;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Renders the Meridian Dais centerpiece item, rotating aperture ring (which tilts and jitters as Isfet rises),
 * geometric caustic mandala on the dais floor, and all synced Solar/Lunar/Libation optical beams.
 */
public class MeridianDaisRenderer implements BlockEntityRenderer<MeridianDaisBlockEntity, MeridianDaisRenderer.State> {

    private static final int SOLAR_COLOR = 0xFFD973;
    private static final int LUNAR_COLOR = 0x9BD0F5;
    private static final int BRASS_COLOR = 0xA08347;
    private static final int ISFET_COLOR = 0xE05A3A;

    private final ItemModelResolver itemModelResolver;

    public MeridianDaisRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public AABB getRenderBoundingBox(MeridianDaisBlockEntity blockEntity) {
        return new AABB(blockEntity.getBlockPos()).inflate(20.0);
    }

    @Override
    public void extractRenderState(MeridianDaisBlockEntity be, State state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTicks, cameraPosition, breakProgress);
        state.pos = be.getBlockPos();
        state.cameraRelative = cameraPosition.subtract(Vec3.atLowerCornerOf(state.pos));
        long gameTime = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        state.time = gameTime + partialTicks;
        state.running = be.isRunning();
        state.isfet = be.isfetGauge();
        state.sky = be.syncedSky();
        state.beams = be.syncedBeams();
        state.status = be.status();
        this.itemModelResolver.updateForTopItem(state.item, be.getItem(), ItemDisplayContext.FIXED, be.getLevel(), null, (int) state.pos.asLong());
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        // 1. Hovering centerpiece item
        if (!state.item.isEmpty()) {
            float bob = Mth.sin(state.time * (state.running ? 0.14F : 0.06F)) * 0.06F;
            poseStack.pushPose();
            poseStack.translate(0.5, 1.38 + bob, 0.5);
            poseStack.mulPose(Axis.YP.rotationDegrees(state.time * (state.running ? 2.8F : 0.9F)));
            poseStack.scale(0.55F, 0.55F, 0.55F);
            state.item.submit(poseStack, submitNodeCollector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }

        // 2. Floor caustic mandala + rotating aperture ring
        boolean hasBeams = !state.beams.isEmpty();
        int primaryColor = switch (state.sky) {
            case SOLAR -> SOLAR_COLOR;
            case LUNAR -> LUNAR_COLOR;
            case NONE -> BRASS_COLOR;
        };
        float isfetRatio = Mth.clamp(state.isfet / 100.0F, 0.0F, 1.0F);
        int ringColor = state.status == MeridianDaisBlockEntity.Status.STALLED_MISALIGNED ? ISFET_COLOR : primaryColor;

        if (hasBeams || state.running) {
            // The caustic pipeline is additive, so alpha does not attenuate it; scale the RGB channels to keep the mandala subtle.
            float causticBrightness = state.running ? 0.55F : 0.20F;
            float causticSize = state.running ? 1.9F : 1.35F;
            float causticSpin = state.time * (state.running ? 0.025F : 0.008F);
            int causticColor = scaleRgb(primaryColor, causticBrightness);
            submitNodeCollector.submitCustomGeometry(poseStack, MeridianRenderTypes.CAUSTIC, (pose, consumer) ->
                    MeridianRenderTypes.flatQuad(consumer, pose, 0.5F, 0.03F, 0.5F, causticSize, causticSpin,
                            MeridianRenderTypes.argb(causticColor, 1.0F)));
        }

        float tiltX = Mth.sin(state.time * (0.04F + isfetRatio * 0.35F)) * (0.05F + isfetRatio * 0.28F);
        float tiltZ = Mth.cos(state.time * (0.035F + isfetRatio * 0.29F)) * (0.05F + isfetRatio * 0.28F);
        float ringAlpha = state.running ? 0.85F : (hasBeams ? 0.55F : 0.25F);
        submitNodeCollector.submitCustomGeometry(poseStack, MeridianRenderTypes.GLOW, (pose, consumer) ->
                MeridianRenderTypes.ringLoop(consumer, pose, 0.5F, 1.38F, 0.5F, 0.62F, 0.045F, 24, tiltX, tiltZ,
                        MeridianRenderTypes.argb(ringColor, ringAlpha)));

        // 3. Optical beam network segments converging on this dais
        if (!state.beams.isEmpty()) {
            Vec3 origin = Vec3.atLowerCornerOf(state.pos);
            submitNodeCollector.submitCustomGeometry(poseStack, MeridianRenderTypes.BEAM, (pose, consumer) -> {
                for (OpticalNetwork.BeamSegment seg : state.beams) {
                    Vec3 localFrom = seg.from().subtract(origin);
                    Vec3 localTo = seg.to().subtract(origin);
                    int rgb = seg.error() ? ISFET_COLOR
                            : (seg.hasChain() ? seg.chainColor() : (seg.skyKind() == SkyLightKind.LUNAR ? LUNAR_COLOR : SOLAR_COLOR));
                    float alpha = seg.error() ? 0.92F : Mth.clamp(0.45F + seg.intensity() * 0.45F, 0.35F, 0.92F);
                    float width = 0.045F + Math.min(0.035F, seg.intensity() * 0.02F);
                    MeridianRenderTypes.beamSegment(consumer, pose, localFrom, localTo, state.cameraRelative, width,
                            MeridianRenderTypes.argb(rgb, alpha), 1.5F);
                }
            });
        }
    }

    private static int scaleRgb(int rgb, float factor) {
        int r = Math.round(((rgb >> 16) & 0xFF) * factor);
        int g = Math.round(((rgb >> 8) & 0xFF) * factor);
        int b = Math.round((rgb & 0xFF) * factor);
        return (Mth.clamp(r, 0, 255) << 16) | (Mth.clamp(g, 0, 255) << 8) | Mth.clamp(b, 0, 255);
    }

    public static final class State extends BlockEntityRenderState {
        public final ItemStackRenderState item = new ItemStackRenderState();
        public BlockPos pos = BlockPos.ZERO;
        public Vec3 cameraRelative = Vec3.ZERO;
        public float time;
        public boolean running;
        public float isfet;
        public SkyLightKind sky = SkyLightKind.NONE;
        public List<OpticalNetwork.BeamSegment> beams = List.of();
        public MeridianDaisBlockEntity.Status status = MeridianDaisBlockEntity.Status.IDLE;
    }
}
