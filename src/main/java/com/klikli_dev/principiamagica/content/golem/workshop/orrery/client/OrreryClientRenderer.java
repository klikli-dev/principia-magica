// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.orrery.client;

import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceGeometry;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.OrreryAnimation;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.OrreryCapacity;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.OrreryPlacement;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.ScribalOrreryBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.WaterClockBlock;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.SequencedMap;

/**
 * Draws the translucent placement ghosts of the held water clock or astrolabe ring, with the aimed one emphasised and mirror ghosts in gold,
 * and the faint sparse threads and motes from active water clocks to their orrery. Nothing here talks to the server; it only draws the client
 * state.
 */
public final class OrreryClientRenderer {

    private static final int BUFFER_SIZE = 65536;
    private static final int EFFECT_REFRESH_TICKS = 10;
    private static final int MAX_EFFECT_PAIRS = 24;
    private static final double EFFECT_RANGE_SQR = 32.0 * 32.0;
    private static final int MIRROR_RGB = 0xFFD36B;
    private static final int SUGGESTED_RGB = 0xCFE8FF;
    private static final int AIM_COLOR = 0xFFFFFF;
    private static final RenderType GHOST_RENDER_TYPE = RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);

    private final RandomSource random = RandomSource.createThreadLocalInstance(0L);
    private final List<BlockStateModelPart> parts = new ArrayList<>();
    private final QuadInstance quadInstance = new QuadInstance();
    private final List<LitPair> litPairs = new ArrayList<>();
    private long lastEffectRefresh = Long.MIN_VALUE;
    private MultiBufferSource.@Nullable BufferSource ghostBuffers;
    private MultiBufferSource.@Nullable BufferSource geometryBuffers;

    private record LitPair(BlockPos clock, BlockPos orrery) {
    }

    public void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        if (level == null || player == null) {
            this.litPairs.clear();
            this.lastEffectRefresh = Long.MIN_VALUE;
            return;
        }
        long now = level.getGameTime();
        if (this.lastEffectRefresh != Long.MIN_VALUE && now >= this.lastEffectRefresh
                && now - this.lastEffectRefresh < EFFECT_REFRESH_TICKS) {
            return;
        }
        this.lastEffectRefresh = now;
        this.refreshEffects(level, player);
    }

    private void refreshEffects(ClientLevel level, LocalPlayer player) {
        this.litPairs.clear();
        ChunkPos center = player.chunkPosition();
        for (int cx = center.x() - 2; cx <= center.x() + 2; cx++) {
            for (int cz = center.z() - 2; cz <= center.z() + 2; cz++) {
                ChunkAccess chunk = level.getChunk(cx, cz, ChunkStatus.FULL, false);
                if (!(chunk instanceof LevelChunk levelChunk)) {
                    continue;
                }
                for (BlockEntity blockEntity : levelChunk.getBlockEntities().values()) {
                    if (!(blockEntity instanceof ScribalOrreryBlockEntity)) {
                        continue;
                    }
                    BlockPos orreryPos = blockEntity.getBlockPos();
                    if (Vec3.atCenterOf(orreryPos).distanceToSqr(player.position()) > EFFECT_RANGE_SQR) {
                        continue;
                    }
                    OrreryCapacity.Scan scan = OrreryCapacity.scan(level, orreryPos);
                    for (BlockPos clockPos : scan.clockPositions()) {
                        if (this.litPairs.size() >= MAX_EFFECT_PAIRS) {
                            return;
                        }
                        if (!level.isLoaded(clockPos)) {
                            continue;
                        }
                        BlockState state = level.getBlockState(clockPos);
                        if (state.getBlock() instanceof WaterClockBlock && state.getValue(WaterClockBlock.TRACKING)) {
                            this.litPairs.add(new LitPair(clockPos.immutable(), orreryPos.immutable()));
                        }
                    }
                }
            }
        }
    }

    public void onRenderLevelStage(RenderLevelStageEvent.AfterTranslucentParticles event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        if (level == null || player == null || minecraft.options.hideGui) {
            return;
        }
        Vec3 camera = minecraft.gameRenderer.getMainCamera().position();
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double time = level.getGameTime() + partialTick;
        boolean hasGhosts = OrreryPlacementClient.isActive() && !OrreryPlacementClient.ghosts().isEmpty();
        boolean hasEffects = !this.litPairs.isEmpty();
        if (!hasGhosts && !hasEffects) {
            return;
        }
        PoseStack poseStack = event.getPoseStack();
        WorkplaceGeometry geometry = null;
        if (hasGhosts) {
            this.renderGhosts(poseStack, camera, time);
        }
        if (hasEffects || hasGhosts && OrreryPlacementClient.aimed() != null) {
            geometry = new WorkplaceGeometry(this.geometryBuffers(), poseStack.last(), camera);
            if (hasEffects) {
                this.renderEffects(geometry, camera, time);
            }
            this.renderAimedOutline(geometry);
        }
        if (hasGhosts && this.ghostBuffers != null) {
            this.ghostBuffers.endBatch();
        }
        if (geometry != null && this.geometryBuffers != null) {
            this.geometryBuffers.endBatch();
        }
    }

    private void renderGhosts(PoseStack poseStack, Vec3 camera, double time) {
        OrreryCapacity.Part held = OrreryPlacementClient.heldPart();
        if (held == null) {
            return;
        }
        boolean clock = held == OrreryCapacity.Part.CLOCK;
        OrreryPlacement.Ghost aimed = OrreryPlacementClient.aimed();
        VertexConsumer consumer = this.ghostBuffers().getBuffer(GHOST_RENDER_TYPE);
        for (OrreryPlacement.Ghost ghost : OrreryPlacementClient.ghosts()) {
            boolean isAimed = ghost.equals(aimed);
            boolean mirror = ghost.kind() == OrreryPlacement.GhostKind.MIRROR;
            int rgb = isAimed ? (mirror ? MIRROR_RGB : AIM_COLOR) : (mirror ? MIRROR_RGB : SUGGESTED_RGB);
            float pulse = WorkplaceGeometry.pulse(time, 0.15, 0.8F);
            float alpha = isAimed ? 0.72F : (mirror ? 0.48F : 0.30F) * pulse;
            int color = WorkplaceGeometry.argb(rgb, alpha);
            float facingDegrees = OrreryRenderHelper.facingDegrees(ghost.facing());
            if (clock) {
                this.renderGhostModel(OrreryStandaloneModels.WATER_CLOCK_BODY, ghost.pos(), facingDegrees, color, poseStack, camera, consumer);
                this.renderGhostModel(OrreryStandaloneModels.WATER_CLOCK_FLOAT, ghost.pos(), facingDegrees, color, poseStack, camera, consumer);
                this.renderGhostModel(OrreryStandaloneModels.WATER_CLOCK_GEAR, ghost.pos(), facingDegrees, color, poseStack, camera, consumer);
            } else {
                this.renderGhostModel(OrreryStandaloneModels.RING_MAIN, ghost.pos(), facingDegrees, color, poseStack, camera, consumer);
                this.renderGhostModel(OrreryStandaloneModels.RING_BEAD, ghost.pos(), facingDegrees, color, poseStack, camera, consumer);
            }
        }
    }

    private void renderGhostModel(StandaloneModelKey<BlockStateModel> key, BlockPos pos, float facingDegrees, int color,
                                  PoseStack poseStack, Vec3 camera, VertexConsumer consumer) {
        BlockStateModel model = OrreryStandaloneModels.model(key);
        if (model == null) {
            return;
        }
        this.parts.clear();
        model.collectParts(this.random, this.parts);
        if (this.parts.isEmpty()) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(facingDegrees));
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        this.quadInstance.setColor(color);
        this.quadInstance.setLightCoords(LightCoordsUtil.FULL_BRIGHT);
        this.quadInstance.setOverlayCoords(OverlayTexture.NO_OVERLAY);
        for (BlockStateModelPart part : this.parts) {
            for (Direction direction : Direction.values()) {
                for (var quad : part.getQuads(direction)) {
                    consumer.putBakedQuad(poseStack.last(), quad, this.quadInstance);
                }
            }
            for (var quad : part.getQuads(null)) {
                consumer.putBakedQuad(poseStack.last(), quad, this.quadInstance);
            }
        }
        poseStack.popPose();
    }

    private void renderEffects(WorkplaceGeometry geometry, Vec3 camera, double time) {
        float pulse = WorkplaceGeometry.pulse(time, 0.15, 0.45F);
        for (LitPair pair : this.litPairs) {
            Vec3 clockCentre = Vec3.atCenterOf(pair.clock()).add(0.0, 0.55, 0.0);
            Vec3 orreryCentre = Vec3.atCenterOf(pair.orrery()).add(0.0, 0.35, 0.0);
            if (!WorkplaceGeometry.isWithin(clockCentre, camera, EFFECT_RANGE_SQR)) {
                continue;
            }
            geometry.glowRibbon(clockCentre, orreryCentre, WorkplaceGeometry.argb(MIRROR_RGB, 0.10F * pulse));
            double phase = OrreryAnimation.phase(pair.clock());
            double along = Math.floorMod((long) ((time * 0.04 + phase) * 1000.0), 1000) / 1000.0;
            Vec3 mote = clockCentre.lerp(orreryCentre, along);
            geometry.cornerNode(mote, 0.10F, WorkplaceGeometry.argb(MIRROR_RGB, 0.38F * pulse));
        }
    }

    private void renderAimedOutline(WorkplaceGeometry geometry) {
        OrreryPlacement.Ghost aimed = OrreryPlacementClient.aimed();
        if (aimed == null) {
            return;
        }
        int rgb = aimed.kind() == OrreryPlacement.GhostKind.MIRROR ? MIRROR_RGB : AIM_COLOR;
        geometry.glowBoxEdges(new AABB(aimed.pos()).inflate(0.02), WorkplaceGeometry.argb(rgb, 0.85F), 1.5F);
    }

    private MultiBufferSource.BufferSource ghostBuffers() {
        if (this.ghostBuffers == null) {
            SequencedMap<RenderType, ByteBufferBuilder> fixed = new LinkedHashMap<>();
            fixed.put(GHOST_RENDER_TYPE, new ByteBufferBuilder(BUFFER_SIZE));
            this.ghostBuffers = MultiBufferSource.immediateWithBuffers(fixed, new ByteBufferBuilder(BUFFER_SIZE));
        }
        return this.ghostBuffers;
    }

    private MultiBufferSource.BufferSource geometryBuffers() {
        if (this.geometryBuffers == null) {
            this.geometryBuffers = WorkplaceGeometry.newBufferSource();
        }
        return this.geometryBuffers;
    }
}
