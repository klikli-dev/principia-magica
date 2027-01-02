// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.client;

import com.klikli_dev.principiamagica.content.meridian.MeridianApertureAnimation;
import com.klikli_dev.principiamagica.content.meridian.block.MeridianDaisBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticNode;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticalNetwork;
import com.klikli_dev.principiamagica.content.meridian.optics.SkyLightKind;
import com.klikli_dev.principiamagica.content.meridian.ray.MeridianRayGeometry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Renders the Meridian Dais centerpiece item, rotating aperture ring (which tilts and jitters as Isfet rises),
 * geometric caustic mandala on the dais floor, and all synced Solar/Lunar/Libation optical beams.
 * Ray geometry is built by the client-free {@link MeridianRayGeometry}; this renderer only decides colour, character
 * and whether a segment really arrives on an optic.
 */
public class MeridianDaisRenderer implements BlockEntityRenderer<MeridianDaisBlockEntity, MeridianDaisRenderer.State> {

    private static final int SOLAR_COLOR = 0xFFD973;
    private static final int LUNAR_COLOR = 0x9BD0F5;
    private static final int BRASS_COLOR = 0xA08347;
    private static final int ELECTRUM_COLOR = 0xF2E08A;
    private static final int FAIENCE_COLOR = 0x46B19E;
    private static final int ISFET_COLOR = 0xE05A3A;
    private static final double RAY_BOUNDS_MARGIN = 1.0;
    private static final double OPTICAL_CENTER_EPSILON_SQR = 1.0E-4;
    private static final float GREAT_WORK_MAX_GLOW_TILT = 0.08F;
    private static final float GREAT_WORK_ITEM_SCALE = 0.48F;
    private static final float ITEM_SCALE = 0.55F;
    private static final float BLADE_HINGE_HEIGHT = 5.5F / 16.0F;

    private final ItemModelResolver itemModelResolver;
    private final MeridianRayGeometry.Mesh rayMesh = new MeridianRayGeometry.Mesh();
    private final BlockPos.MutableBlockPos scratchPos = new BlockPos.MutableBlockPos();

    public MeridianDaisRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public AABB getRenderBoundingBox(MeridianDaisBlockEntity blockEntity) {
        AABB base = new AABB(blockEntity.getBlockPos()).inflate(1.5);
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
    public void extractRenderState(MeridianDaisBlockEntity be, State state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTicks, cameraPosition, breakProgress);
        state.pos = be.getBlockPos();
        state.cameraRelative = cameraPosition.subtract(Vec3.atLowerCornerOf(state.pos));
        long gameTime = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        state.time = gameTime + partialTicks;
        // Ray motion is computed in double so it stays smooth at large game times where float loses the partial tick.
        state.rayTime = gameTime + (double) partialTicks;
        state.level = be.getLevel();
        state.running = be.isRunning();
        state.isfet = be.isfetGauge();
        state.sky = be.syncedSky();
        state.beams = be.syncedBeams();
        state.status = be.status();
        state.greatWork = be.isGreatWork();
        be.setAperturePaused(Minecraft.getInstance().isPaused());
        if (state.greatWork) {
            MeridianStandaloneModels.populate(state.ring, MeridianStandaloneModels.APERTURE);
            MeridianStandaloneModels.populate(state.blade, MeridianStandaloneModels.APERTURE_BLADE);
            state.apertureYaw = be.apertureYawDegrees(partialTicks);
            state.apertureSwing = be.apertureSwingDegrees(partialTicks);
        } else {
            state.ring.clear();
            state.blade.clear();
            state.apertureYaw = 0.0F;
            state.apertureSwing = MeridianApertureAnimation.IDLE_SWING_DEGREES;
        }
        this.itemModelResolver.updateForTopItem(state.item, be.getItem(), ItemDisplayContext.FIXED, be.getLevel(), null, (int) state.pos.asLong());
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        float bob = Mth.sin(state.time * (state.running ? 0.14F : 0.06F)) * 0.06F;

        // 1. Hovering centerpiece item
        if (!state.item.isEmpty()) {
            float itemScale = state.greatWork ? GREAT_WORK_ITEM_SCALE : ITEM_SCALE;
            poseStack.pushPose();
            poseStack.translate(0.5, 1.38 + bob, 0.5);
            poseStack.mulPose(Axis.YP.rotationDegrees(state.time * (state.running ? 2.8F : 0.9F)));
            poseStack.scale(itemScale, itemScale, itemScale);
            state.item.submit(poseStack, submitNodeCollector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }

        // 1b. Floating electrum aperture ring and its seven blades on a Great Work dais
        if (state.greatWork) {
            poseStack.pushPose();
            poseStack.translate(0.5, 1.38 + bob, 0.5);
            poseStack.mulPose(Axis.YP.rotationDegrees(state.apertureYaw));
            poseStack.pushPose();
            poseStack.translate(-0.5F, -0.5F, -0.5F);
            state.ring.submit(poseStack, submitNodeCollector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
            for (int i = -3; i <= 3; i++) {
                poseStack.pushPose();
                poseStack.mulPose(Axis.ZP.rotationDegrees(45.0F * i));
                poseStack.translate(0.0F, BLADE_HINGE_HEIGHT, 0.0F);
                poseStack.mulPose(Axis.ZP.rotationDegrees(state.apertureSwing));
                poseStack.translate(0.0F, -BLADE_HINGE_HEIGHT, 0.0F);
                poseStack.translate(-0.5F, -0.5F, -0.5F);
                state.blade.submit(poseStack, submitNodeCollector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                poseStack.popPose();
            }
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
            float causticSize = state.running ? (state.greatWork ? 2.35F : 1.9F) : (state.greatWork ? 1.65F : 1.35F);
            float causticSpin = state.time * (state.running ? 0.025F : 0.008F);
            int causticColor = scaleRgb(primaryColor, causticBrightness);
            submitNodeCollector.submitCustomGeometry(poseStack, MeridianRenderTypes.CAUSTIC, (pose, consumer) ->
                    MeridianRenderTypes.flatQuad(consumer, pose, 0.5F, 0.03F, 0.5F, causticSize, causticSpin,
                            MeridianRenderTypes.argb(causticColor, 1.0F)));
        }

        float tiltX = Mth.sin(state.time * (0.04F + isfetRatio * 0.35F)) * (0.05F + isfetRatio * 0.28F);
        float tiltZ = Mth.cos(state.time * (0.035F + isfetRatio * 0.29F)) * (0.05F + isfetRatio * 0.28F);
        if (state.greatWork) {
            // Keep the glow rings close to horizontal so they do not slice through the electrum horns.
            float tiltMagnitude = Mth.sqrt(tiltX * tiltX + tiltZ * tiltZ);
            if (tiltMagnitude > GREAT_WORK_MAX_GLOW_TILT) {
                float tiltScale = GREAT_WORK_MAX_GLOW_TILT / tiltMagnitude;
                tiltX *= tiltScale;
                tiltZ *= tiltScale;
            }
        }
        float glowTiltX = tiltX;
        float glowTiltZ = tiltZ;
        float ringAlpha = state.running ? 0.85F : (hasBeams ? 0.55F : 0.25F);
        if (state.greatWork) {
            int outerColor = state.status == MeridianDaisBlockEntity.Status.STALLED_MISALIGNED ? ISFET_COLOR : ELECTRUM_COLOR;
            submitNodeCollector.submitCustomGeometry(poseStack, MeridianRenderTypes.GLOW, (pose, consumer) -> {
                MeridianRenderTypes.ringLoop(consumer, pose, 0.5F, 1.38F, 0.5F, 0.78F, 0.050F, 32, glowTiltX, glowTiltZ,
                        MeridianRenderTypes.argb(outerColor, Math.min(1.0F, ringAlpha + 0.10F)));
                MeridianRenderTypes.ringLoop(consumer, pose, 0.5F, 1.38F, 0.5F, 0.54F, 0.036F, 24, -glowTiltX * 1.3F, -glowTiltZ * 1.3F,
                        MeridianRenderTypes.argb(FAIENCE_COLOR, ringAlpha));
            });
        } else {
            submitNodeCollector.submitCustomGeometry(poseStack, MeridianRenderTypes.GLOW, (pose, consumer) ->
                    MeridianRenderTypes.ringLoop(consumer, pose, 0.5F, 1.38F, 0.5F, 0.62F, 0.045F, 24, glowTiltX, glowTiltZ,
                            MeridianRenderTypes.argb(ringColor, ringAlpha)));
        }

        // 3. Optical beam network segments converging on this dais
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
                    int rgb = beamRgb(seg);
                    MeridianRayGeometry.Character character = beamCharacter(seg);
                    boolean arrives = this.arrivesAtOptic(state.level, seg.to());
                    mesh.addRay(seg.from().x - originX, seg.from().y - originY, seg.from().z - originZ,
                            seg.to().x - originX, seg.to().y - originY, seg.to().z - originZ,
                            rgb, character, seg.intensity(), arrives);
                }
                MeridianRenderTypes.emitRay(consumer, pose, mesh);
            });
        }
    }

    /**
     * A segment counts as arriving on an optic only when its end is within a tiny distance of the optical centre of a
     * block entity implementing {@link OpticNode}. Segments that stop on a solid block or end in air get no arrival glow.
     */
    private boolean arrivesAtOptic(@Nullable Level level, Vec3 to) {
        if (level == null) {
            return false;
        }
        BlockPos.MutableBlockPos pos = this.scratchPos;
        pos.set(Mth.floor(to.x), Mth.floor(to.y), Mth.floor(to.z));
        if (isOpticCenter(level, pos, to)) {
            return true;
        }
        // The dais optical centre sits above its block (1.35), the others at 0.85, so check the block below as well.
        pos.setY(pos.getY() - 1);
        return isOpticCenter(level, pos, to);
    }

    private static boolean isOpticCenter(Level level, BlockPos pos, Vec3 to) {
        return level.getBlockEntity(pos) instanceof OpticNode node
                && node.opticalCenter().distanceToSqr(to) < OPTICAL_CENTER_EPSILON_SQR;
    }

    private static int beamRgb(OpticalNetwork.BeamSegment seg) {
        if (seg.error()) {
            return ISFET_COLOR;
        }
        if (seg.hasChain()) {
            return seg.chainColor();
        }
        return seg.skyKind() == SkyLightKind.LUNAR ? LUNAR_COLOR : SOLAR_COLOR;
    }

    private static MeridianRayGeometry.Character beamCharacter(OpticalNetwork.BeamSegment seg) {
        if (seg.error()) {
            return MeridianRayGeometry.Character.ERROR;
        }
        if (seg.hasChain()) {
            return MeridianRayGeometry.Character.CHAIN;
        }
        return seg.skyKind() == SkyLightKind.LUNAR ? MeridianRayGeometry.Character.LUNAR : MeridianRayGeometry.Character.SOLAR;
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

    private static int scaleRgb(int rgb, float factor) {
        int r = Math.round(((rgb >> 16) & 0xFF) * factor);
        int g = Math.round(((rgb >> 8) & 0xFF) * factor);
        int b = Math.round((rgb & 0xFF) * factor);
        return (Mth.clamp(r, 0, 255) << 16) | (Mth.clamp(g, 0, 255) << 8) | Mth.clamp(b, 0, 255);
    }

    public static final class State extends BlockEntityRenderState {
        public final ItemStackRenderState item = new ItemStackRenderState();
        public final BlockModelRenderState ring = new BlockModelRenderState();
        public final BlockModelRenderState blade = new BlockModelRenderState();
        public BlockPos pos = BlockPos.ZERO;
        public Vec3 cameraRelative = Vec3.ZERO;
        public float time;
        public double rayTime;
        public @Nullable Level level;
        public boolean running;
        public boolean greatWork;
        public float apertureYaw;
        public float apertureSwing;
        public float isfet;
        public SkyLightKind sky = SkyLightKind.NONE;
        public List<OpticalNetwork.BeamSegment> beams = List.of();
        public MeridianDaisBlockEntity.Status status = MeridianDaisBlockEntity.Status.IDLE;
    }
}
