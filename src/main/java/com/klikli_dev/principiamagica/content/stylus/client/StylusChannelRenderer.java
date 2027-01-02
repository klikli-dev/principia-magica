// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.client;

import com.klikli_dev.magicparticleslib.premade.particle.glow.GlowParticleOptions;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.meridian.client.MeridianRenderTypes;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusData;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusItem;
import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import com.klikli_dev.principiamagica.content.stylus.lens.StylusLensBalance;
import com.klikli_dev.principiamagica.content.stylus.lens.StylusLensKind;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Renders the continuous Casting Stylus channels from the synced use state of every player (local and remote): the
 * Cleaving cutting ray, the Searing Solar Lance, the Mending vital/withering rays and siphon streams. One-off world
 * effects (cut progress and siphon targets) arrive by message; rays and their endpoints are computed every frame from
 * the player's look vector with partial ticks so there are no gaps and no lagging endpoint.
 */
public final class StylusChannelRenderer {

    private static final int TARGET_NONE = 0;
    private static final int TARGET_BLOCK = 1;
    private static final int TARGET_ENTITY = 2;
    private static final int TARGET_SELF = 3;
    private static final int TARGET_SIPHON = 4;

    private static final double SCORCH_FADE_TICKS = 30.0;
    private static final int CUT_STALE_TICKS = 400;
    private static final int CUT_LINES = 6;

    private record SiphonTarget(Vec3 target, int rgb) {
    }

    private record CutState(BlockPos pos, int stage, long updatedTick) {
    }

    private static final class PlayerFxState {
        int targetKind = TARGET_NONE;
        double endX;
        double endY;
        double endZ;
        double hitX;
        double hitY;
        double hitZ;
        @Nullable BlockPos hitPos;
        @Nullable Direction hitFace;
        @Nullable LivingEntity hitEntity;
        boolean targetNeed;
        double nextParticleTime;
    }

    private static final class ScorchState {
        BlockPos pos;
        Direction face;
        double hitX;
        double hitY;
        double hitZ;
        double lastSeen;

        ScorchState(BlockPos pos, Direction face, double hitX, double hitY, double hitZ, double lastSeen) {
            this.pos = pos;
            this.face = face;
            this.hitX = hitX;
            this.hitY = hitY;
            this.hitZ = hitZ;
            this.lastSeen = lastSeen;
        }

        void update(BlockPos pos, Direction face, double hitX, double hitY, double hitZ, double now) {
            this.pos = pos;
            this.face = face;
            this.hitX = hitX;
            this.hitY = hitY;
            this.hitZ = hitZ;
            this.lastSeen = now;
        }
    }

    private static final Map<UUID, SiphonTarget> SIPHON_TARGETS = new ConcurrentHashMap<>();
    private static final Map<UUID, CutState> CUT_STATES = new ConcurrentHashMap<>();
    private static final Map<UUID, PlayerFxState> PLAYER_STATES = new HashMap<>();
    private static final Map<UUID, ScorchState> SCORCH_STATES = new HashMap<>();
    private static final StylusChannelGeometry.Mesh MESH = new StylusChannelGeometry.Mesh();
    private static final StylusChannelGeometry GEOMETRY = new StylusChannelGeometry(MESH);
    private static final double[] HIT_LOCATION = new double[3];
    private static final PoseStack IDENTITY_POSE = new PoseStack();
    private static MultiBufferSource.@Nullable BufferSource buffers;

    private StylusChannelRenderer() {
    }

    public static void setSiphonTarget(UUID source, Vec3 target, int rgb) {
        SIPHON_TARGETS.put(source, new SiphonTarget(target, rgb));
    }

    public static void clearSiphonTarget(UUID source) {
        SIPHON_TARGETS.remove(source);
    }

    public static void setCut(UUID source, BlockPos pos, int stage) {
        Minecraft minecraft = Minecraft.getInstance();
        long gameTime = minecraft.level == null ? 0L : minecraft.level.getGameTime();
        CUT_STATES.put(source, new CutState(pos, stage, gameTime));
    }

    public static void clearCut(UUID source, BlockPos pos) {
        CutState state = CUT_STATES.get(source);
        if (state != null && state.pos.equals(pos)) {
            CUT_STATES.remove(source);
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
        SIPHON_TARGETS.clear();
        CUT_STATES.clear();
        PLAYER_STATES.clear();
        SCORCH_STATES.clear();
        MESH.reset();
        StylusLensTracker.reset();
        buffers = null;
    }

    public static void onRenderLevelStage(RenderLevelStageEvent.AfterTranslucentParticles event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }
        Camera camera = minecraft.gameRenderer.getMainCamera();
        Vec3 camPos = camera.position();
        long gameTime = level.getGameTime();
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double now = gameTime + partialTick;
        int detail = particleDetail(minecraft);
        GEOMETRY.begin(now, detail);

        LocalPlayer localPlayer = minecraft.player;
        boolean localHandOverlay = localPlayer != null && minecraft.options.getCameraType().isFirstPerson()
                && !minecraft.options.hideGui && !localPlayer.isSleeping()
                && minecraft.gameMode != null && minecraft.gameMode.getPlayerMode() != GameType.SPECTATOR;
        for (AbstractClientPlayer player : level.players()) {
            if (player.isSpectator() || !player.isUsingItem()) {
                continue;
            }
            ItemStack useStack = player.getUseItem();
            if (!(useStack.getItem() instanceof CastingStylusItem)) {
                continue;
            }
            InteractionHand hand = player.getUsedItemHand();
            if (hand == null) {
                continue;
            }
            PlayerFxState fx = stateFor(player.getUUID());
            SiphonTarget siphon = SIPHON_TARGETS.get(player.getUUID());
            if (siphon != null) {
                fx.targetKind = TARGET_SIPHON;
                fx.endX = siphon.target().x;
                fx.endY = siphon.target().y;
                fx.endZ = siphon.target().z;
                fx.hitPos = null;
                fx.hitFace = null;
                fx.hitEntity = null;
                fx.targetNeed = true;
                renderChannel(minecraft, level, player, useStack, hand, camera, camPos, partialTick, now, detail, fx,
                        siphon.rgb(), null, !(localHandOverlay && player == localPlayer), true);
                continue;
            }
            Optional<StylusLensKind> lensOpt = CastingStylusData.activeLens(useStack);
            if (lensOpt.isEmpty()) {
                continue;
            }
            StylusLensKind lens = lensOpt.get();
            StylusLightMode mode = CastingStylusData.activeMode(useStack);
            if (!StylusLensBalance.usesRay(lens, mode)) {
                continue;
            }
            traceChannel(level, player, useStack, lens, mode, partialTick, fx);
            renderChannel(minecraft, level, player, useStack, hand, camera, camPos, partialTick, now, detail, fx,
                    mode.color(), lens, !(localHandOverlay && player == localPlayer), true);
        }

        renderScorches(GEOMETRY, camPos, now, detail);
        cleanupCutStates(gameTime);

        if (MESH.vertexCount() > 0) {
            if (buffers == null) {
                buffers = MeridianRenderTypes.newBufferSource();
            }
            PoseStack poseStack = event.getPoseStack();
            poseStack.pushPose();
            VertexConsumer consumer = buffers.getBuffer(MeridianRenderTypes.RAY);
            emitMesh(consumer, poseStack.last());
            poseStack.popPose();
            buffers.endBatch();
        }
    }

    /**
     * Draws only the local first-person channel ray for the current frame, using the just-captured item lens origin.
     * Endpoint effects and particles were already built in the world pass.
     */
    public static void renderFirstPersonHandOverlay(LocalPlayer player, float partialTick, SubmitNodeCollector collector) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || !player.isUsingItem()) {
            return;
        }
        ItemStack useStack = player.getUseItem();
        if (!(useStack.getItem() instanceof CastingStylusItem)) {
            return;
        }
        InteractionHand hand = player.getUsedItemHand();
        if (hand == null) {
            return;
        }
        UUID id = player.getUUID();
        PlayerFxState fx = stateFor(id);
        SiphonTarget siphon = SIPHON_TARGETS.get(id);
        StylusLensKind lens = null;
        int rgb;
        if (siphon != null) {
            fx.targetKind = TARGET_SIPHON;
            fx.endX = siphon.target().x;
            fx.endY = siphon.target().y;
            fx.endZ = siphon.target().z;
            fx.hitPos = null;
            fx.hitFace = null;
            fx.hitEntity = null;
            fx.targetNeed = true;
            rgb = siphon.rgb();
        } else {
            Optional<StylusLensKind> lensOpt = CastingStylusData.activeLens(useStack);
            if (lensOpt.isEmpty()) {
                return;
            }
            lens = lensOpt.get();
            StylusLightMode mode = CastingStylusData.activeMode(useStack);
            if (!StylusLensBalance.usesRay(lens, mode)) {
                return;
            }
            traceChannel(level, player, useStack, lens, mode, partialTick, fx);
            rgb = mode.color();
        }
        Camera camera = minecraft.gameRenderer.getMainCamera();
        Vec3 camPos = camera.position();
        long gameTime = level.getGameTime();
        double now = gameTime + partialTick;
        int detail = particleDetail(minecraft);
        GEOMETRY.begin(now, detail);
        renderChannel(minecraft, level, player, useStack, hand, camera, camPos, partialTick, now, detail, fx,
                rgb, lens, true, false);
        if (MESH.vertexCount() == 0) {
            return;
        }
        collector.submitCustomGeometry(IDENTITY_POSE, MeridianRenderTypes.RAY, (pose, consumer) -> emitMesh(consumer, pose));
        minecraft.gameRenderer.getFeatureRenderDispatcher().renderAllFeatures();
        minecraft.renderBuffers().bufferSource().endBatch();
    }

    private static void emitMesh(VertexConsumer consumer, PoseStack.Pose pose) {
        float[] vertices = MESH.vertices();
        int count = MESH.vertexCount();
        int index = 0;
        for (int i = 0; i < count; i++) {
            consumer.addVertex(pose, vertices[index], vertices[index + 1], vertices[index + 2])
                    .setColor(vertices[index + 5], vertices[index + 6], vertices[index + 7], vertices[index + 8])
                    .setUv(vertices[index + 3], vertices[index + 4]);
            index += StylusChannelGeometry.Mesh.FLOATS_PER_VERTEX;
        }
    }

    private static PlayerFxState stateFor(UUID id) {
        PlayerFxState state = PLAYER_STATES.get(id);
        if (state == null) {
            state = new PlayerFxState();
            PLAYER_STATES.put(id, state);
        }
        return state;
    }

    private static int particleDetail(Minecraft minecraft) {
        ParticleStatus status = minecraft.options == null ? ParticleStatus.ALL : minecraft.options.particles().get();
        return switch (status) {
            case MINIMAL -> StylusChannelGeometry.DETAIL_MINIMAL;
            case DECREASED -> StylusChannelGeometry.DETAIL_DECREASED;
            default -> StylusChannelGeometry.DETAIL_ALL;
        };
    }

    private static void traceChannel(ClientLevel level, AbstractClientPlayer player, ItemStack useStack,
                                     StylusLensKind lens, StylusLightMode mode, float partialTick, PlayerFxState fx) {
        fx.targetKind = TARGET_NONE;
        fx.hitPos = null;
        fx.hitFace = null;
        fx.hitEntity = null;
        fx.targetNeed = false;
        Vec3 eye = player.getEyePosition(partialTick);
        Vec3 look = player.getViewVector(partialTick);
        if (look.lengthSqr() < 1.0E-8) {
            look = new Vec3(0.0, 0.0, 1.0);
        } else {
            look = look.normalize();
        }
        double range = StylusLensBalance.range(useStack, lens, mode);
        Vec3 maxEnd = eye.add(look.scale(range));
        switch (lens) {
            case CLEAVING -> {
                BlockHitResult hit = level.clip(new ClipContext(eye, maxEnd, ClipContext.Block.OUTLINE,
                        ClipContext.Fluid.NONE, player));
                if (hit.getType() == HitResult.Type.BLOCK) {
                    fx.targetKind = TARGET_BLOCK;
                    fx.hitPos = hit.getBlockPos().immutable();
                    fx.hitFace = hit.getDirection();
                    setHitAndEnd(fx, hit.getLocation());
                } else {
                    setEnd(fx, maxEnd);
                }
            }
            case SEARING -> traceSearing(level, player, eye, look, maxEnd, fx);
            case MENDING -> {
                if (mode == StylusLightMode.SOLAR && player.isCrouching()) {
                    fx.targetKind = TARGET_SELF;
                    Vec3 pos = player.getPosition(partialTick);
                    Vec3 body = pos.add(0.0, player.getBbHeight() * 0.55, 0.0);
                    setEnd(fx, body);
                    fx.targetNeed = StylusLensBalance.needsVital(player);
                    return;
                }
                traceMending(level, player, eye, maxEnd, mode, fx);
            }
            default -> setEnd(fx, maxEnd);
        }
    }

    private static void traceSearing(ClientLevel level, AbstractClientPlayer player, Vec3 eye, Vec3 look,
                                     Vec3 maxEnd, PlayerFxState fx) {
        BlockHitResult blockHit = level.clip(new ClipContext(eye, maxEnd, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        Vec3 clippedEnd = blockHit.getType() == HitResult.Type.BLOCK ? blockHit.getLocation() : maxEnd;
        LivingEntity best = findEntity(level, player, eye, clippedEnd, 0.35, StylusLensKind.SEARING,
                StylusLightMode.SOLAR, null);
        if (best != null) {
            fx.targetKind = TARGET_ENTITY;
            fx.hitEntity = best;
            Vec3 loc = new Vec3(HIT_LOCATION[0], HIT_LOCATION[1], HIT_LOCATION[2]);
            setHitAndEnd(fx, loc);
            return;
        }
        if (blockHit.getType() == HitResult.Type.BLOCK) {
            fx.targetKind = TARGET_BLOCK;
            fx.hitPos = blockHit.getBlockPos().immutable();
            fx.hitFace = blockHit.getDirection();
            setHitAndEnd(fx, blockHit.getLocation());
        } else {
            setEnd(fx, maxEnd);
        }
    }

    private static void traceMending(ClientLevel level, AbstractClientPlayer player, Vec3 eye, Vec3 maxEnd,
                                     StylusLightMode mode, PlayerFxState fx) {
        BlockHitResult blockHit = level.clip(new ClipContext(eye, maxEnd, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        Vec3 clippedEnd = blockHit.getType() == HitResult.Type.BLOCK ? blockHit.getLocation() : maxEnd;
        LivingEntity best = findEntity(level, player, eye, clippedEnd, 0.4, StylusLensKind.MENDING, mode, null);
        if (best != null) {
            fx.targetKind = TARGET_ENTITY;
            fx.hitEntity = best;
            Vec3 loc = new Vec3(HIT_LOCATION[0], HIT_LOCATION[1], HIT_LOCATION[2]);
            setHitAndEnd(fx, loc);
            fx.targetNeed = mode == StylusLightMode.SOLAR ? StylusLensBalance.needsVital(best) : true;
            return;
        }
        if (blockHit.getType() == HitResult.Type.BLOCK) {
            fx.targetKind = TARGET_BLOCK;
            fx.hitPos = blockHit.getBlockPos().immutable();
            fx.hitFace = blockHit.getDirection();
            setHitAndEnd(fx, blockHit.getLocation());
        } else {
            setEnd(fx, maxEnd);
        }
    }

    private static @Nullable LivingEntity findEntity(ClientLevel level, AbstractClientPlayer player, Vec3 from,
                                                     Vec3 clippedEnd, double inflate, StylusLensKind lens,
                                                     StylusLightMode mode, @Nullable Direction unused) {
        AABB search = new AABB(from, clippedEnd).inflate(inflate + 0.5);
        List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, search,
                living -> matchesTarget(player, living, lens, mode));
        LivingEntity best = null;
        double bestDistSqr = from.distanceToSqr(clippedEnd);
        double bestX = 0.0;
        double bestY = 0.0;
        double bestZ = 0.0;
        for (LivingEntity living : candidates) {
            if (!living.isAlive()) {
                continue;
            }
            AABB box = living.getBoundingBox().inflate(inflate);
            var hit = box.clip(from, clippedEnd);
            if (hit.isPresent()) {
                double dist = from.distanceToSqr(hit.get());
                if (dist < bestDistSqr) {
                    bestDistSqr = dist;
                    best = living;
                    bestX = hit.get().x;
                    bestY = hit.get().y;
                    bestZ = hit.get().z;
                }
            }
        }
        if (best != null) {
            HIT_LOCATION[0] = bestX;
            HIT_LOCATION[1] = bestY;
            HIT_LOCATION[2] = bestZ;
        }
        return best;
    }

    private static boolean matchesTarget(AbstractClientPlayer caster, LivingEntity living, StylusLensKind lens,
                                         StylusLightMode mode) {
        if (living == caster) {
            return false;
        }
        if (lens == StylusLensKind.SEARING) {
            return !(living instanceof GolemEntity golem && caster.getUUID().equals(golem.getOwnerUUID()));
        }
        if (lens == StylusLensKind.MENDING) {
            if (mode == StylusLightMode.SOLAR) {
                if (!living.isAlive() || living.isSpectator()) {
                    return false;
                }
                if (living instanceof Player) {
                    return true;
                }
                if (living instanceof GolemEntity golem) {
                    return golem.getOwnerUUID() == null || caster.getUUID().equals(golem.getOwnerUUID()) || caster.isCreative();
                }
                if (living instanceof TamableAnimal pet) {
                    return pet.isTame();
                }
                return living instanceof Villager;
            }
            return true;
        }
        return false;
    }

    private static void setEnd(PlayerFxState fx, Vec3 end) {
        fx.endX = end.x;
        fx.endY = end.y;
        fx.endZ = end.z;
    }

    private static void setHitAndEnd(PlayerFxState fx, Vec3 hit) {
        setEnd(fx, hit);
        fx.hitX = hit.x;
        fx.hitY = hit.y;
        fx.hitZ = hit.z;
    }

    private static void renderChannel(Minecraft minecraft, ClientLevel level, AbstractClientPlayer player,
                                      ItemStack useStack, InteractionHand hand, Camera camera, Vec3 camPos,
                                      float partialTick, double now, int detail, PlayerFxState fx, int rgb,
                                      @Nullable StylusLensKind lens, boolean drawRay, boolean drawEffects) {
        StylusLightMode mode = CastingStylusData.activeMode(useStack);
        boolean local = player == minecraft.player;
        boolean firstPerson = local && minecraft.options.getCameraType().isFirstPerson();
        boolean leftArm = hand == InteractionHand.MAIN_HAND
                ? player.getMainArm() == HumanoidArm.LEFT
                : player.getMainArm() != HumanoidArm.LEFT;
        Vec3 origin = firstPerson
                ? StylusLensTracker.firstPersonLensRelative(player, hand)
                : StylusLensTracker.thirdPersonLensRelative(player.getId(), leftArm);
        if (origin == null) {
            origin = CastingStylusItem.stylusTip(player, hand).subtract(camPos);
        } else if (firstPerson && origin.lengthSqr() > 1.0E-4) {
            // First person only: start just in front of the held item along the view ray so the ray draws over the
            // lens instead of being depth-clipped by it. Third person keeps the exact captured item tip.
            double bias = 0.30;
            origin = origin.scale(Math.max(0.35, 1.0 - bias / origin.length()));
        }
        double ex = fx.endX - camPos.x;
        double ey = fx.endY - camPos.y;
        double ez = fx.endZ - camPos.z;
        boolean localFirstPersonSelf = firstPerson && fx.targetKind == TARGET_SELF;
        if (localFirstPersonSelf) {
            Vec3 look = player.getViewVector(partialTick);
            if (look.lengthSqr() < 1.0E-8) {
                look = new Vec3(0.0, 0.0, 1.0);
            } else {
                look = look.normalize();
            }
            ex = look.x * 1.15;
            ey = look.y * 1.15 - 0.34;
            ez = look.z * 1.15;
        }

        boolean siphon = fx.targetKind == TARGET_SIPHON;
        StylusChannelGeometry.Style style;
        if (siphon) {
            style = StylusChannelGeometry.Style.SIPHON;
        } else if (lens == null) {
            return;
        } else {
            style = switch (lens) {
                case CLEAVING -> mode == StylusLightMode.SOLAR
                        ? StylusChannelGeometry.Style.CLEAVING_SOLAR
                        : StylusChannelGeometry.Style.CLEAVING_LUNAR;
                case SEARING -> StylusChannelGeometry.Style.SEARING_SOLAR;
                case MENDING -> mode == StylusLightMode.SOLAR
                        ? StylusChannelGeometry.Style.MENDING_VITAL
                        : StylusChannelGeometry.Style.MENDING_WITHER;
                default -> StylusChannelGeometry.Style.CLEAVING_SOLAR;
            };
        }
        boolean starved = false;
        float strength = 1.0F;
        if (!siphon && lens != null) {
            boolean creative = local && player.isCreative();
            starved = StylusLensBalance.isStarved(useStack, lens, mode, creative);
            if (lens == StylusLensKind.MENDING) {
                if (!fx.targetNeed) {
                    starved = false;
                    strength = 0.85F;
                }
            }
        }
        boolean selfTarget = fx.targetKind == TARGET_SELF;
        if (drawRay) {
            GEOMETRY.addRay(origin.x, origin.y, origin.z, ex, ey, ez, rgb, style, strength, starved, selfTarget,
                    localFirstPersonSelf);
        }

        if (!drawEffects || starved || siphon || lens == null) {
            return;
        }
        switch (lens) {
            case CLEAVING -> renderCleavingEffects(level, player.getUUID(), fx, ex, ey, ez, camPos, now, detail,
                    mode, strength);
            case SEARING -> renderSearingEffects(level, player.getUUID(), fx, ex, ey, ez, camPos, now, detail);
            case MENDING -> renderMendingEffects(level, player, fx, origin, now, detail, mode, strength);
            default -> {
            }
        }
    }

    private static void renderCleavingEffects(ClientLevel level, UUID source, PlayerFxState fx,
                                              double ex, double ey, double ez, Vec3 camPos, double now,
                                              int detail, StylusLightMode mode, float strength) {
        if (fx.targetKind != TARGET_BLOCK || fx.hitPos == null || fx.hitFace == null) {
            return;
        }
        int color = mode == StylusLightMode.SOLAR ? StylusLightMode.SOLAR.highlightColor()
                : StylusLightMode.LUNAR.highlightColor();
        int baseColor = mode.color();
        double hx = fx.hitX - camPos.x;
        double hy = fx.hitY - camPos.y;
        double hz = fx.hitZ - camPos.z;
        double dist = Math.sqrt(hx * hx + hy * hy + hz * hz);
        float pulse = 0.72F + 0.28F * (float) Math.sin(now * 0.85);
        float pointSize = Mth.clamp((float) (dist * 0.024), 0.04F, 0.16F) * strength;
        Vec3 hitNormal = new Vec3(fx.hitFace.getStepX(), fx.hitFace.getStepY(), fx.hitFace.getStepZ());
        GEOMETRY.addFaceGlow(new Vec3(hx, hy, hz).add(hitNormal.scale(0.02)),
                faceAxisU(fx.hitFace), faceAxisV(fx.hitFace), pointSize * 2.1F, pointSize * 2.1F,
                baseColor, 0.62F * pulse * strength);
        Vec3 impact = new Vec3(hx, hy, hz).add(hitNormal.scale(0.045));
        GEOMETRY.addImpactGlow(impact.x, impact.y, impact.z, pointSize, color, 0.92F * pulse * strength, true);

        CutState cut = CUT_STATES.get(source);
        float progress = 0.08F;
        if (cut != null && cut.pos.equals(fx.hitPos)) {
            progress = Mth.clamp((cut.stage + 1) / 10.0F, 0.06F, 1.0F);
        }
        Vec3 normal = new Vec3(fx.hitFace.getStepX(), fx.hitFace.getStepY(), fx.hitFace.getStepZ());
        Vec3 uAxis = faceAxisU(fx.hitFace);
        Vec3 vAxis = faceAxisV(fx.hitFace);
        Vec3 centre = new Vec3(hx, hy, hz).add(normal.scale(0.008));
        float lineHalfWidth = Mth.clamp((float) (dist * 0.0030), 0.0045F, 0.020F) * (0.65F + 0.55F * progress);
        long seed = fx.hitPos.asLong() * 0x9E3779B97F4A7C15L;
        for (int i = 0; i < CUT_LINES; i++) {
            double angle = (i + 0.35 * ((seed >>> (i * 7)) & 7)) * (Math.PI * 2.0 / CUT_LINES);
            double len = (0.11 + 0.70 * progress) * (i < 3 ? 1.0 : 0.68);
            Vec3 dir = uAxis.scale(Math.cos(angle)).add(vAxis.scale(Math.sin(angle)));
            Vec3 start = centre.add(dir.scale(0.018 + 0.05 * progress));
            Vec3 end = centre.add(dir.scale(0.035 + len));
            float alpha = (0.55F + 0.35F * progress) * strength;
            GEOMETRY.addFaceLine(start, end, normal, lineHalfWidth, i % 2 == 0 ? color : baseColor, alpha, i < 2);
        }
        // Thin crack ring opening with the break progress.
        double ringRadius = 0.09 + 0.50 * progress;
        int ringSegments = 18;
        for (int i = 0; i < ringSegments; i++) {
            double a0 = (Math.PI * 2.0 * i) / ringSegments;
            double a1 = (Math.PI * 2.0 * (i + 1)) / ringSegments;
            Vec3 p0 = centre.add(uAxis.scale(Math.cos(a0) * ringRadius)).add(vAxis.scale(Math.sin(a0) * ringRadius));
            Vec3 p1 = centre.add(uAxis.scale(Math.cos(a1) * ringRadius)).add(vAxis.scale(Math.sin(a1) * ringRadius));
            GEOMETRY.addFaceLine(p0, p1, normal, lineHalfWidth * 0.55F, baseColor,
                    0.22F * progress * strength, false);
        }

        if (detail < StylusChannelGeometry.DETAIL_MINIMAL && now >= fx.nextParticleTime) {
            fx.nextParticleTime = now + (detail == StylusChannelGeometry.DETAIL_ALL ? 2.5 : 7.0);
            BlockState state = level.getBlockState(fx.hitPos);
            Vec3 vel = normal.scale(0.12);
            if (!state.isAir()) {
                BlockParticleOption chip = new BlockParticleOption(ParticleTypes.BLOCK, state);
                level.addParticle(chip,
                        fx.hitX - normal.x * 0.02, fx.hitY - normal.y * 0.02, fx.hitZ - normal.z * 0.02,
                        vel.x + level.getRandom().nextGaussian() * 0.045,
                        vel.y + Math.abs(level.getRandom().nextGaussian()) * 0.05,
                        vel.z + level.getRandom().nextGaussian() * 0.045);
                if (detail == StylusChannelGeometry.DETAIL_ALL && level.getRandom().nextFloat() < 0.45F) {
                    level.addParticle(chip, fx.hitX, fx.hitY, fx.hitZ,
                            vel.x * 1.4, vel.y + 0.06, vel.z * 1.4);
                }
            }
            int sparkColor = 0xFF000000 | color;
            level.addParticle(GlowParticleOptions.of(sparkColor).size(0.035F + level.getRandom().nextFloat() * 0.02F).age(7),
                    fx.hitX + normal.x * 0.03, fx.hitY + normal.y * 0.03, fx.hitZ + normal.z * 0.03,
                    normal.x * 0.22 + level.getRandom().nextGaussian() * 0.05,
                    normal.y * 0.22 + Math.abs(level.getRandom().nextGaussian()) * 0.08,
                    normal.z * 0.22 + level.getRandom().nextGaussian() * 0.05);
        }
    }

    private static void renderSearingEffects(ClientLevel level, UUID source, PlayerFxState fx,
                                             double ex, double ey, double ez, Vec3 camPos, double now, int detail) {
        if (fx.targetKind != TARGET_BLOCK && fx.targetKind != TARGET_ENTITY) {
            return;
        }
        float flicker = 0.72F + 0.28F * (float) Math.sin(now * 1.15);
        double lenSqr = ex * ex + ey * ey + ez * ez;
        if (fx.targetKind == TARGET_ENTITY && lenSqr > 1.0E-4) {
            double invLen = -0.05 / Math.sqrt(lenSqr);
            ex += ex * invLen;
            ey += ey * invLen;
            ez += ez * invLen;
        } else if (fx.hitFace != null) {
            ex += fx.hitFace.getStepX() * 0.045;
            ey += fx.hitFace.getStepY() * 0.045;
            ez += fx.hitFace.getStepZ() * 0.045;
        }
        double dist = Math.sqrt(ex * ex + ey * ey + ez * ez);
        float size = Mth.clamp((float) (dist * 0.032), 0.07F, 0.22F) * flicker;
        int hot = 0xFFE7A0;
        int deep = 0xFF8A30;
        GEOMETRY.addImpactGlow(ex, ey, ez, size, hot, 1.0F * flicker, true);
        GEOMETRY.addGlow(ex, ey, ez, size * 2.4F, deep, 0.55F * flicker);
        for (int i = 0; i < 5; i++) {
            double a = now * 0.5 + i * 2.094;
            double r = size * (0.55 + 0.4 * (i & 1));
            double ox = Math.cos(a) * r;
            double oy = Math.sin(a * 1.3) * r * 0.8 + size * 0.3;
            double oz = Math.sin(a) * r;
            GEOMETRY.addSpark(ex + ox, ey + oy, ez + oz, size * 0.35F, hot, 0.55F * flicker);
        }
        if (fx.targetKind == TARGET_BLOCK && fx.hitPos != null && fx.hitFace != null) {
            ScorchState scorch = SCORCH_STATES.get(source);
            if (scorch == null) {
                SCORCH_STATES.put(source, new ScorchState(fx.hitPos, fx.hitFace, fx.hitX, fx.hitY, fx.hitZ, now));
            } else {
                scorch.update(fx.hitPos, fx.hitFace, fx.hitX, fx.hitY, fx.hitZ, now);
            }
        }
        if (detail < StylusChannelGeometry.DETAIL_MINIMAL && now >= fx.nextParticleTime) {
            fx.nextParticleTime = now + (detail == StylusChannelGeometry.DETAIL_ALL ? 2.5 : 7.0);
            double vx = level.getRandom().nextGaussian() * 0.03;
            double vy = 0.05 + level.getRandom().nextDouble() * 0.06;
            double vz = level.getRandom().nextGaussian() * 0.03;
            level.addParticle(GlowParticleOptions.of(0xFFFF9A40).size(0.04F + level.getRandom().nextFloat() * 0.03F).age(10),
                    fx.endX + vx, fx.endY + 0.02, fx.endZ + vz, vx, vy, vz);
            if (detail == StylusChannelGeometry.DETAIL_ALL) {
                level.addParticle(ParticleTypes.SMALL_FLAME, fx.endX + vx * 0.5, fx.endY + 0.03, fx.endZ + vz * 0.5,
                        vx * 0.5, vy * 0.7, vz * 0.5);
            }
        }
    }

    private static void renderMendingEffects(ClientLevel level, AbstractClientPlayer player, PlayerFxState fx,
                                             Vec3 origin, double now, int detail, StylusLightMode mode,
                                             float strength) {
        if (fx.targetKind == TARGET_SELF && !fx.targetNeed && detail < StylusChannelGeometry.DETAIL_MINIMAL
                && now >= fx.nextParticleTime) {
            fx.nextParticleTime = now + (detail == StylusChannelGeometry.DETAIL_ALL ? 5.0 : 12.0);
            double angle = now * 0.35;
            double radius = 0.55;
            Vec3 pos = player.getPosition(1.0F);
            double px = pos.x + Math.cos(angle) * radius;
            double pz = pos.z + Math.sin(angle) * radius;
            double py = pos.y + 0.7 + 0.35 * Math.sin(angle * 1.3);
            level.addParticle(GlowParticleOptions.of(0xFF000000 | StylusLightMode.SOLAR.highlightColor())
                            .size(0.06F).age(14),
                    px, py, pz, 0.0, 0.03, 0.0);
        }
    }

    private static void renderScorches(StylusChannelGeometry geometry, Vec3 camPos, double now, int detail) {
        if (SCORCH_STATES.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, ScorchState>> iterator = SCORCH_STATES.entrySet().iterator();
        while (iterator.hasNext()) {
            ScorchState scorch = iterator.next().getValue();
            double age = now - scorch.lastSeen;
            if (age > SCORCH_FADE_TICKS) {
                iterator.remove();
                continue;
            }
            float fade = (float) Mth.clamp(1.0 - age / SCORCH_FADE_TICKS, 0.0, 1.0);
            fade = fade * fade;
            Vec3 normal = new Vec3(scorch.face.getStepX(), scorch.face.getStepY(), scorch.face.getStepZ());
            Vec3 centre = new Vec3(scorch.hitX - camPos.x, scorch.hitY - camPos.y, scorch.hitZ - camPos.z)
                    .add(normal.scale(0.007));
            Vec3 uAxis = faceAxisU(scorch.face);
            Vec3 vAxis = faceAxisV(scorch.face);
            float outer = 0.28F + 0.14F * (1.0F - fade);
            geometry.addFaceGlow(centre, uAxis, vAxis, outer * 1.35F, outer * 1.35F, 0x6A2C10, 0.62F * fade);
            geometry.addFaceGlow(centre, uAxis, vAxis, outer * 0.82F, outer * 0.82F, 0xFF8A32, 0.58F * fade);
            if (detail == StylusChannelGeometry.DETAIL_ALL) {
                for (int i = 0; i < 3; i++) {
                    double a = i * 2.3 + scorch.pos.getX() * 0.7;
                    Vec3 ember = centre.add(uAxis.scale(Math.cos(a) * outer * 0.35))
                            .add(vAxis.scale(Math.sin(a) * outer * 0.35));
                    geometry.addSpark(ember.x, ember.y, ember.z, 0.018F + 0.008F * fade, 0xFFB060, 0.75F * fade);
                }
            }
        }
    }

    private static void cleanupCutStates(long gameTime) {
        if (CUT_STATES.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, CutState>> iterator = CUT_STATES.entrySet().iterator();
        while (iterator.hasNext()) {
            CutState state = iterator.next().getValue();
            if (gameTime - state.updatedTick > CUT_STALE_TICKS) {
                iterator.remove();
            }
        }
    }

    private static Vec3 faceAxisU(Direction face) {
        return switch (face) {
            case UP, DOWN, NORTH, SOUTH -> new Vec3(1.0, 0.0, 0.0);
            case EAST, WEST -> new Vec3(0.0, 0.0, 1.0);
        };
    }

    private static Vec3 faceAxisV(Direction face) {
        return switch (face) {
            case UP, DOWN -> new Vec3(0.0, 0.0, 1.0);
            case NORTH, SOUTH, EAST, WEST -> new Vec3(0.0, 1.0, 0.0);
        };
    }
}
