// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.content.libation.vessel.BeamVesselBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.client.MeridianRenderTypes;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticalNetwork;
import com.klikli_dev.principiamagica.content.meridian.optics.SkyLightKind;
import com.klikli_dev.principiamagica.content.meridian.ray.MeridianRayGeometry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Renders the liquid of a {@link BeamVesselBlockEntity}, a subtle Solar/Lunar halo ring when powered by a directed
 * beam, and any synced incoming beams when no nearby Meridian Dais is already drawing them.
 */
public class BeamVesselRenderer implements BlockEntityRenderer<BeamVesselBlockEntity, BeamVesselRenderer.State> {

    private static final int SOLAR_COLOR = 0xFFD973;
    private static final int LUNAR_COLOR = 0x9BD0F5;
    private static final double RAY_BOUNDS_MARGIN = 1.0;

    private final SpriteGetter sprites;
    private final MeridianRayGeometry.Mesh rayMesh = new MeridianRayGeometry.Mesh();

    public BeamVesselRenderer(BlockEntityRendererProvider.Context context) {
        this.sprites = context.sprites();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public AABB getRenderBoundingBox(BeamVesselBlockEntity blockEntity) {
        AABB base = new AABB(blockEntity.getBlockPos()).inflate(0.5);
        double minX = base.minX;
        double minY = base.minY;
        double minZ = base.minZ;
        double maxX = base.maxX;
        double maxY = base.maxY;
        double maxZ = base.maxZ;
        for (OpticalNetwork.BeamSegment segment : blockEntity.syncedBeams()) {
            Vec3 from = segment.from();
            Vec3 to = segment.to();
            minX = Math.min(minX, Math.min(from.x, to.x) - RAY_BOUNDS_MARGIN);
            minY = Math.min(minY, Math.min(from.y, to.y) - RAY_BOUNDS_MARGIN);
            minZ = Math.min(minZ, Math.min(from.z, to.z) - RAY_BOUNDS_MARGIN);
            maxX = Math.max(maxX, Math.max(from.x, to.x) + RAY_BOUNDS_MARGIN);
            maxY = Math.max(maxY, Math.max(from.y, to.y) + RAY_BOUNDS_MARGIN);
            maxZ = Math.max(maxZ, Math.max(from.z, to.z) + RAY_BOUNDS_MARGIN);
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    @Override
    public void extractRenderState(BeamVesselBlockEntity be, State state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTicks, cameraPosition, breakProgress);
        long gameTime = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        LiquidRenderer.extract(state, be.properties().liquid(),
                be.getDisplayedVolume(gameTime, partialTicks),
                ChainColors.colorAt(be.getLibation().chain(), gameTime, partialTicks));
        state.pos = be.getBlockPos();
        state.cameraRelative = cameraPosition.subtract(Vec3.atLowerCornerOf(state.pos));
        state.time = gameTime + partialTicks;
        state.rayTime = gameTime + (double) partialTicks;
        state.powered = be.isBeamPowered();
        state.requiredSky = be.requiredSky();
        state.beams = be.syncedBeams();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        LiquidRenderer.submit(state, poseStack, submitNodeCollector, this.sprites);

        if (state.powered) {
            int haloColor = state.requiredSky == SkyLightKind.LUNAR ? LUNAR_COLOR : SOLAR_COLOR;
            float pulse = 0.55F + 0.15F * Mth.sin(state.time * 0.12F);
            float tiltX = Mth.sin(state.time * 0.05F) * 0.06F;
            float tiltZ = Mth.cos(state.time * 0.04F) * 0.06F;
            submitNodeCollector.submitCustomGeometry(poseStack, MeridianRenderTypes.GLOW, (pose, consumer) ->
                    MeridianRenderTypes.ringLoop(consumer, pose, 0.5F, 0.80F, 0.5F, 0.34F, 0.025F, 20, tiltX, tiltZ,
                            MeridianRenderTypes.argb(haloColor, pulse)));
        }

        if (!state.beams.isEmpty()) {
            Vec3 origin = Vec3.atLowerCornerOf(state.pos);
            double originX = origin.x;
            double originY = origin.y;
            double originZ = origin.z;
            double cameraX = state.cameraRelative.x;
            double cameraY = state.cameraRelative.y;
            double cameraZ = state.cameraRelative.z;
            MeridianRayGeometry.ParticleLevel particleLevel = particleLevel();
            submitNodeCollector.submitCustomGeometry(poseStack, MeridianRenderTypes.RAY, (pose, consumer) -> {
                MeridianRayGeometry.Mesh mesh = this.rayMesh;
                mesh.begin(state.rayTime, cameraX, cameraY, cameraZ, particleLevel, state.beams.size());
                for (OpticalNetwork.BeamSegment seg : state.beams) {
                    int rgb = seg.skyKind() == SkyLightKind.LUNAR ? LUNAR_COLOR : SOLAR_COLOR;
                    MeridianRayGeometry.Character character = seg.skyKind() == SkyLightKind.LUNAR
                            ? MeridianRayGeometry.Character.LUNAR
                            : MeridianRayGeometry.Character.SOLAR;
                    boolean arrives = seg.to().distanceToSqr(origin.x + 0.5, origin.y + 0.75, origin.z + 0.5) < 0.01;
                    mesh.addRay(seg.from().x - originX, seg.from().y - originY, seg.from().z - originZ,
                            seg.to().x - originX, seg.to().y - originY, seg.to().z - originZ,
                            rgb, character, seg.intensity(), arrives);
                }
                MeridianRenderTypes.emitRay(consumer, pose, mesh);
            });
        }
    }

    private static MeridianRayGeometry.ParticleLevel particleLevel() {
        Minecraft minecraft = Minecraft.getInstance();
        ParticleStatus status = minecraft.options == null ? ParticleStatus.ALL : minecraft.options.particles().get();
        return switch (status) {
            case MINIMAL -> MeridianRayGeometry.ParticleLevel.MINIMAL;
            case DECREASED -> MeridianRayGeometry.ParticleLevel.DECREASED;
            default -> MeridianRayGeometry.ParticleLevel.ALL;
        };
    }

    public static final class State extends LiquidRenderState {
        public BlockPos pos = BlockPos.ZERO;
        public Vec3 cameraRelative = Vec3.ZERO;
        public float time;
        public double rayTime;
        public boolean powered;
        public SkyLightKind requiredSky = SkyLightKind.SOLAR;
        public List<OpticalNetwork.BeamSegment> beams = List.of();
    }
}
