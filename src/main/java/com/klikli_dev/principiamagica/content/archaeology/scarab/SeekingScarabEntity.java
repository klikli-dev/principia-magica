// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.scarab;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;
import com.klikli_dev.magicparticleslib.premade.particle.glow.GlowParticleOptions;
import com.klikli_dev.principiamagica.ClientConfig;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageScarabFeedback;
import com.klikli_dev.principiamagica.network.messages.MessageScarabFeedback.Feedback;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * Spectral golden scarab released by the {@link SeekingScarabItem}. Drops to the floor in front of the player,
 * walks 1-2 blocks in the player's look direction, turns toward the nearest unvisited ruin, and flies away
 * (or dives straight down when close) leaving a slow-drifting, lingering Gleam trail.
 * <p>
 * Released underwater, the scarab does not drop to the floor: it swims out ahead of the owner for the same time and
 * distance as the land walk-ahead, turns (SWIM_AHEAD, SWIM_SCAN, SWIM_TURN) and then swims toward the target.
 * On land, it swims instead whenever it enters water, or when the destination lies in a water column (ocean ruins).
 * The swim paddles toward the seabed-level goal in short bursts and is leashed to its owner, waiting when the owner
 * falls more than {@link #LEASH_RADIUS} blocks behind and returning when they fall more than
 * {@link #LEASH_RETURN_DISTANCE} behind. A destination on land or above the water is cruised toward just under the
 * surface, and the scarab breaks the surface and flies the rest of the way.
 * <p>
 * Every phase is subject to the lifetime cap ({@link #LAND_LIFETIME_TICKS} or {@link #WATER_LIFETIME_TICKS}), the owner
 * going missing, and the stuck check. Phase changes are one-way: a water phase never returns to a land phase, and flight
 * is terminal, so the scarab cannot flip between swimming and walking at a shoreline.
 */
public class SeekingScarabEntity extends Entity implements GeoEntity {

    public enum Phase {
        FALL,
        WALK,
        SCAN,
        TURN,
        FLY,
        /**
         * Swims to the target, and walks out onto land when it beaches. Together with the water phases below this was
         * appended last, so that saved phase ordinals stay valid.
         */
        SWIM,
        /** Water counterpart of {@link #WALK}: swims out ahead of the owner. */
        SWIM_AHEAD,
        /** Water counterpart of {@link #SCAN}: holds still in the water until the destination is known. */
        SWIM_SCAN,
        /** Water counterpart of {@link #TURN}: decelerates while rotating toward the destination. */
        SWIM_TURN;

        public static Phase byOrdinal(int ordinal) {
            Phase[] values = values();
            if (ordinal < 0 || ordinal >= values.length) {
                return FALL;
            }
            return values[ordinal];
        }
    }

    /** Which animation the scarab plays, derived from its phase and the medium it is actually in. */
    public enum MoveAnim {
        IDLE,
        WALK,
        FLY,
        SWIM
    }

    private static final EntityDataAccessor<Integer> DATA_TARGET = SynchedEntityData.defineId(SeekingScarabEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_CLOSE = SynchedEntityData.defineId(SeekingScarabEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_PHASE = SynchedEntityData.defineId(SeekingScarabEntity.class, EntityDataSerializers.INT);
    /** Entity id of the owning player, or -1, so that clients can tell whether the scarab is theirs. */
    private static final EntityDataAccessor<Integer> DATA_OWNER_ID = SynchedEntityData.defineId(SeekingScarabEntity.class, EntityDataSerializers.INT);

    private static final RawAnimation IDLE_ANIM = RawAnimation.begin().thenLoop("animation.seeking_scarab.idle");
    private static final RawAnimation WALK_ANIM = RawAnimation.begin().thenLoop("animation.seeking_scarab.walk");
    private static final RawAnimation FLY_ANIM = RawAnimation.begin()
            .thenPlay("animation.seeking_scarab.takeoff")
            .thenLoop("animation.seeking_scarab.fly");
    private static final RawAnimation SWIM_ANIM = RawAnimation.begin().thenLoop("animation.seeking_scarab.swim");
    private static final byte DISSOLVE_EVENT = 10;

    private static final int MAX_FALL_TICKS = 24;
    private static final int WALK_TICKS = 22;
    private static final double WALK_SPEED = 0.072;
    private static final int TURN_TICKS = 16;

    private static final int FAR_FLIGHT_TICKS = 110;
    private static final int CLOSE_FLIGHT_TICKS = 115;
    private static final double FAR_FLIGHT_DISTANCE = 18.0;
    private static final double CLOSE_DIRECT_THRESHOLD = 22.0;
    private static final int GLEAM_COLOR = 0xEEC348;

    private static final double SWIM_SPEED = 0.14;
    private static final double SWIM_GLIDE_FACTOR = 0.25;
    private static final int SWIM_PADDLE_PERIOD = 24;
    private static final int SWIM_PADDLE_TICKS = 10;
    private static final double SWIM_MAX_VERTICAL = 0.10;
    private static final double SWIM_CLIMB = 0.12;
    private static final double SWIM_HOP = 1.0;
    private static final double SWIM_ARRIVE_HORIZONTAL = 2.5;
    private static final double SWIM_ARRIVE_VERTICAL = 3.0;
    /** Gentle sink per tick while swimming away from the owner underwater, before the scarab turns. */
    private static final double SWIM_AHEAD_SINK = 0.01;
    /** The scarab never rises closer than this to the water surface, so it does not leap out of the water. */
    private static final double SURFACE_MARGIN = 0.3;
    /**
     * Total lifetime of a trip, counted from launch, after which the scarab dissolves. A land trip (fall, walk, turn and
     * flight) takes about 10 s, so 60 s leaves room for a slow search. A trip that has been in water gets 90 s, which covers
     * a long swim across a lake and the flight out.
     */
    private static final int LAND_LIFETIME_TICKS = 20 * 60;
    private static final int WATER_LIFETIME_TICKS = 20 * 90;
    private static final int OWNER_LOST_MAX_TICKS = 100;
    /** Ticks without getting {@link #STUCK_PROGRESS} blocks closer to the destination before the scarab gives up. */
    private static final int STUCK_TICKS = 20 * 10;
    private static final double STUCK_PROGRESS = 1.0;
    /** Depth below the surface at which the scarab cruises toward a destination on land or above the water. */
    private static final double CRUISE_DEPTH = 0.75;
    /** Within this depth of the surface, a scarab bound for land or above the water breaks the surface and flies. */
    private static final double SURFACE_EXIT_DEPTH = 1.0;
    /** The scarab never advances further than this from its owner. */
    private static final double LEASH_RADIUS = 8.0;
    /** Beyond this distance the scarab turns back toward its owner until it is within {@link #LEASH_RADIUS} again. */
    private static final double LEASH_RETURN_DISTANCE = 20.0;
    /** Water blocks between the surface and the seabed at which a column counts as underwater. */
    private static final int WATER_COLUMN_MIN_DEPTH = 3;
    /** Height above the seabed at which the scarab hovers while swimming to an underwater target. */
    private static final double SEABED_HOVER = 1.0;

    /** Client only: a soft ring of glints around the scarab every this many ticks. */
    private static final int PULSE_PERIOD = 30;
    private static final int PULSE_PARTICLES = 6;
    private static final double PULSE_RADIUS = 0.3;
    private static final int PULSE_AGE = 24;
    /** Client only: the owner gets a glint halo when the scarab is out of their line of sight, within this range. */
    private static final double HALO_RANGE = 24.0;
    private static final int HALO_PARTICLES = 8;
    private static final int HALO_AGE = 18;
    private static final int HALO_COOLDOWN = 40;

    private static final long SEARCH_TIME_BUDGET_NANOS = 1_500_000L;
    private static final int SEARCH_MAX_UNCACHED_PER_TICK = 4;

    private final AnimatableInstanceCache animatableInstanceCache = GeckoLibUtil.createInstanceCache(this);

    private Vec3 lookDir = new Vec3(0.0, 0.0, 1.0);
    private float lookYaw;
    private float targetYaw;
    private Vec3 rawDestination = Vec3.ZERO;

    private boolean hasDestination = true;
    private ScarabLocator.@Nullable SearchSession searchSession;
    private @Nullable UUID ownerUuid;
    private InteractionHand launchHand = InteractionHand.MAIN_HAND;
    private boolean refundOnFail;

    private Vec3 flightStartPos = Vec3.ZERO;
    private Vec3 flightTargetPos = Vec3.ZERO;
    private boolean directDive;
    private int phaseTicks;
    private int flightMaxTicks = FAR_FLIGHT_TICKS;

    private boolean swimReturning;
    private int ownerLostTicks;
    /** Ticks since launch, counted against the lifetime cap of the trip. */
    private int lifeTicks;
    /** Whether the trip has been in water. Water trips get the longer lifetime cap. */
    private boolean waterTrip;
    /** Set while swimming when the leash holds the scarab back. Read by the stuck check on the next tick. */
    private boolean leashHolding;
    /** Closest horizontal distance to the destination so far, or -1 before the first check. */
    private double bestDistance = -1.0;
    /** Ticks since the scarab last got {@link #STUCK_PROGRESS} blocks closer to the destination. */
    private int stuckTicks;
    /** Client only: ticks until the owner's out-of-sight halo may flare again. */
    private int haloCooldown;

    public SeekingScarabEntity(EntityType<? extends SeekingScarabEntity> type, Level level) {
        super(type, level);
        this.noPhysics = false;
    }

    public SeekingScarabEntity(Level level, double x, double y, double z) {
        this(EntityTypeRegistry.SEEKING_SCARAB.get(), level);
        this.setPos(x, y, z);
    }

    public void launch(Vec3 origin, Vec3 lookDir, Vec3 destination, ScarabTarget target, boolean close) {
        this.initLaunchBase(origin, lookDir, target, close);
        this.hasDestination = true;
        this.searchSession = null;
        this.ownerUuid = null;
        this.refundOnFail = false;
        this.rawDestination = destination;
        this.targetYaw = yawTowards(origin, destination, this.lookYaw);
    }

    public void launchSearching(
            Vec3 origin,
            Vec3 lookDir,
            ScarabTarget target,
            ScarabLocator.SearchSession session,
            @Nullable UUID ownerUuid,
            InteractionHand hand,
            boolean refundOnFail
    ) {
        this.initLaunchBase(origin, lookDir, target, false);
        this.hasDestination = false;
        this.searchSession = session;
        this.ownerUuid = ownerUuid;
        this.launchHand = hand;
        this.refundOnFail = refundOnFail;
        this.rawDestination = origin;
        this.targetYaw = this.lookYaw;
    }

    private void initLaunchBase(Vec3 origin, Vec3 lookDir, ScarabTarget target, boolean close) {
        this.setPos(origin);
        this.entityData.set(DATA_TARGET, target.ordinal());
        this.entityData.set(DATA_CLOSE, close);
        // Released underwater: skip the drop and swim out ahead of the owner, like the land walk-ahead.
        boolean underwater = this.level().getFluidState(BlockPos.containing(origin)).is(FluidTags.WATER);
        this.lifeTicks = 0;
        this.bestDistance = -1.0;
        this.stuckTicks = 0;
        this.waterTrip = underwater;
        this.setPhase(underwater ? Phase.SWIM_AHEAD : Phase.FALL);
        this.phaseTicks = 0;
        this.noPhysics = false;

        Vec3 flatLook = new Vec3(lookDir.x, 0.0, lookDir.z);
        if (flatLook.lengthSqr() > 1.0E-6) {
            flatLook = flatLook.normalize();
        } else {
            flatLook = new Vec3(0.0, 0.0, 1.0);
        }
        this.lookDir = flatLook;
        this.lookYaw = yawFor(flatLook.x, flatLook.z);

        this.setDeltaMovement(flatLook.x * 0.08, 0.02, flatLook.z * 0.08);
        this.setYRot(this.lookYaw);
        this.yRotO = this.lookYaw;
        this.setXRot(0.0F);
        this.xRotO = 0.0F;
    }

    public ScarabTarget getTarget() {
        return ScarabTarget.byOrdinal(this.entityData.get(DATA_TARGET));
    }

    public boolean isCloseMode() {
        return this.entityData.get(DATA_CLOSE);
    }

    /**
     * Sets the player the scarab is leashed to while swimming. Launches reset the owner, so set it after launching.
     */
    public void setOwner(@Nullable UUID ownerUuid) {
        this.ownerUuid = ownerUuid;
    }

    public Phase getPhase() {
        return Phase.byOrdinal(this.entityData.get(DATA_PHASE));
    }

    private void setPhase(Phase phase) {
        this.entityData.set(DATA_PHASE, phase.ordinal());
        if (isWaterPhase(phase)) {
            this.waterTrip = true;
        }
    }

    private static boolean isWaterPhase(Phase phase) {
        return switch (phase) {
            case SWIM, SWIM_AHEAD, SWIM_SCAN, SWIM_TURN -> true;
            default -> false;
        };
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {
        entityData.define(DATA_TARGET, ScarabTarget.DESERT.ordinal());
        entityData.define(DATA_CLOSE, false);
        entityData.define(DATA_PHASE, Phase.FALL.ordinal());
        entityData.define(DATA_OWNER_ID, -1);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 prevPos = this.position();

        if (!this.level().isClientSide() && this.level() instanceof ServerLevel serverLevel) {
            if (!this.hasDestination) {
                this.stepSearch(serverLevel);
                if (this.isRemoved()) {
                    return;
                }
            }
            this.syncOwnerId(serverLevel);
            this.lifeTicks++;
            if (this.checkDespawn(serverLevel)) {
                return;
            }
            this.phaseTicks++;
            switch (this.getPhase()) {
                case FALL -> this.tickFall();
                case WALK -> this.tickWalk();
                case SCAN -> this.tickScan();
                case TURN -> this.tickTurn(serverLevel);
                case FLY -> this.tickFly(prevPos);
                case SWIM -> this.tickSwim(serverLevel, prevPos);
                case SWIM_AHEAD -> this.tickSwimAhead(serverLevel);
                case SWIM_SCAN -> this.tickSwimScan();
                case SWIM_TURN -> this.tickSwimTurn(serverLevel);
            }
        } else {
            this.spawnTrailParticles(prevPos, this.position());
            this.spawnAmbientParticles();
            this.tickOwnerLineOfSightHalo();
        }
    }

    private void syncOwnerId(ServerLevel serverLevel) {
        Player owner = this.findOwner(serverLevel);
        int id = owner == null ? -1 : owner.getId();
        if (this.entityData.get(DATA_OWNER_ID) != id) {
            this.entityData.set(DATA_OWNER_ID, id);
        }
    }

    private void tickFall() {
        this.noPhysics = false;
        Vec3 vel = this.getDeltaMovement().scale(0.92).add(0.0, -0.055, 0.0);
        this.move(MoverType.SELF, vel);
        this.setDeltaMovement(vel);
        this.setYRot(this.lookYaw);
        this.setXRot(0.0F);

        if (this.onGround() || this.isInWater() || this.phaseTicks >= MAX_FALL_TICKS) {
            if (this.isInWater()) {
                this.setPhase(Phase.SWIM_AHEAD);
                this.phaseTicks = 0;
                return;
            }
            this.setDeltaMovement(Vec3.ZERO);
            this.setPhase(Phase.WALK);
            this.phaseTicks = 0;
        }
    }

    private void tickWalk() {
        this.noPhysics = false;
        Vec3 step = new Vec3(this.lookDir.x * WALK_SPEED, -0.08, this.lookDir.z * WALK_SPEED);
        this.move(MoverType.SELF, step);
        this.setDeltaMovement(step);
        this.setYRot(this.lookYaw);
        this.setXRot(0.0F);

        if (this.isInWater()) {
            // Walked into water: the walk-ahead carries on as a swim, keeping its progress.
            this.setPhase(Phase.SWIM_AHEAD);
            return;
        }

        if (this.phaseTicks >= WALK_TICKS || (this.horizontalCollision && this.phaseTicks >= 6)) {
            this.setDeltaMovement(Vec3.ZERO);
            if (this.hasDestination) {
                this.targetYaw = yawTowards(this.position(), this.rawDestination, this.lookYaw);
                this.setPhase(Phase.TURN);
            } else {
                this.setPhase(Phase.SCAN);
            }
            this.phaseTicks = 0;
        }
    }

    private void tickScan() {
        this.noPhysics = false;
        if (this.isInWater()) {
            this.setPhase(Phase.SWIM_SCAN);
            return;
        }
        this.settleOnGround();
        this.setYRot(this.lookYaw);
        this.setXRot(0.0F);

        if (this.hasDestination) {
            this.targetYaw = yawTowards(this.position(), this.rawDestination, this.lookYaw);
            this.setPhase(Phase.TURN);
            this.phaseTicks = 0;
        }
    }

    /** Falls onto the floor if it is in the air, otherwise stays put. */
    private void settleOnGround() {
        Vec3 vel = this.onGround() ? Vec3.ZERO : new Vec3(0.0, this.getDeltaMovement().y * 0.98 - 0.055, 0.0);
        this.move(MoverType.SELF, vel);
        this.setDeltaMovement(vel);
    }

    private void stepSearch(ServerLevel serverLevel) {
        if (this.searchSession == null) {
            this.failAndDiscard(serverLevel);
            return;
        }
        if (!this.searchSession.isDone()) {
            this.searchSession.step(serverLevel, SEARCH_TIME_BUDGET_NANOS, SEARCH_MAX_UNCACHED_PER_TICK);
        }
        if (this.searchSession.isDone()) {
            var found = this.searchSession.result();
            this.searchSession = null;
            if (found.isPresent()) {
                ScarabLocator.LocateResult res = found.get();
                this.rawDestination = Vec3.atCenterOf(res.targetPos());
                this.entityData.set(DATA_CLOSE, res.close());
                this.targetYaw = yawTowards(this.position(), this.rawDestination, this.lookYaw);
                this.hasDestination = true;
            } else {
                this.failAndDiscard(serverLevel);
            }
        }
    }

    private void failAndDiscard(ServerLevel serverLevel) {
        serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundRegistry.SCARAB_FAIL.get(), SoundSource.NEUTRAL, 0.8F, 1.0F);
        if (this.ownerUuid != null) {
            ServerPlayer owner = serverLevel.getPlayerByUUID(this.ownerUuid) instanceof ServerPlayer sp
                    ? sp
                    : serverLevel.getServer().getPlayerList().getPlayer(this.ownerUuid);
            if (owner != null) {
                if (this.refundOnFail) {
                    refundChargeToPlayer(owner, this.launchHand);
                }
                if (SeekingScarabItem.hasClientChannel(owner)) {
                    Networking.sendTo(owner, new MessageScarabFeedback(this.launchHand, Feedback.NONE_IN_RANGE, this.getTarget()));
                }
                owner.sendOverlayMessage(Component.translatable("message.principiamagica.seeking_scarab.none_in_range",
                        this.getTarget().displayName()));
            }
        }
        serverLevel.broadcastEntityEvent(this, DISSOLVE_EVENT);
        this.discard();
    }

    private static void refundChargeToPlayer(ServerPlayer player, InteractionHand preferredHand) {
        ItemStack preferred = player.getItemInHand(preferredHand);
        if (tryRefundStack(preferred)) {
            return;
        }
        InteractionHand otherHand = preferredHand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        if (tryRefundStack(player.getItemInHand(otherHand))) {
            return;
        }
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (tryRefundStack(inventory.getItem(i))) {
                return;
            }
        }
    }

    private static boolean tryRefundStack(ItemStack stack) {
        if (!(stack.getItem() instanceof SeekingScarabItem)) {
            return false;
        }
        ScarabData data = SeekingScarabItem.getData(stack);
        if (data.charges() >= ScarabData.MAX_CHARGES) {
            return false;
        }
        SeekingScarabItem.setData(stack, data.withCharges(data.charges() + 1));
        return true;
    }

    private void tickTurn(ServerLevel serverLevel) {
        this.noPhysics = false;
        if (this.isInWater()) {
            this.setPhase(Phase.SWIM_TURN);
            return;
        }
        float t = Mth.clamp(this.phaseTicks / (float) TURN_TICKS, 0.0F, 1.0F);
        float smooth = t * t * (3.0F - 2.0F * t);
        float yaw = this.lookYaw + Mth.wrapDegrees(this.targetYaw - this.lookYaw) * smooth;
        this.setYRot(yaw);
        this.setXRot(0.0F);

        if (this.phaseTicks >= TURN_TICKS) {
            if (this.shouldSwim(serverLevel)) {
                this.beginSwim();
                serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(),
                        SoundRegistry.SCARAB_LAUNCH.get(), SoundSource.NEUTRAL, 0.9F, 1.0F);
            } else {
                this.beginFlight();
            }
        }
    }

    /**
     * Swims instead of flying when the scarab is already in water, or when its destination lies in a water column.
     */
    private boolean shouldSwim(ServerLevel serverLevel) {
        return this.isInWater() || isWaterColumn(serverLevel, Mth.floor(this.rawDestination.x), Mth.floor(this.rawDestination.z));
    }

    private void beginSwim() {
        this.setPhase(Phase.SWIM);
        this.phaseTicks = 0;
        this.swimReturning = false;
        this.ownerLostTicks = 0;
        this.setDeltaMovement(Vec3.ZERO);
    }

    /**
     * Released underwater, the scarab swims out ahead of its owner for the same time and distance as the land walk-ahead,
     * then turns toward the destination. Leaves the water into a walk, and never rises above the surface.
     */
    private void tickSwimAhead(ServerLevel serverLevel) {
        this.noPhysics = false;
        if (this.hasDestination && this.hasArrived(serverLevel)) {
            this.dissolve(serverLevel);
            return;
        }
        // Water phases never hand back to a land phase: at the shore the walk-ahead keeps going on foot, so the phase cannot flip-flop.
        Vec3 before = this.position();
        Vec3 horiz = new Vec3(this.lookDir.x * WALK_SPEED, 0.0, this.lookDir.z * WALK_SPEED);
        this.move(MoverType.SELF, new Vec3(horiz.x, this.swimDrift(before), horiz.z));
        this.setDeltaMovement(this.position().subtract(before));
        this.setYRot(this.lookYaw);
        this.setXRot(0.0F);

        if (this.phaseTicks >= WALK_TICKS || (this.horizontalCollision && this.phaseTicks >= 6)) {
            this.setDeltaMovement(Vec3.ZERO);
            if (this.hasDestination) {
                this.targetYaw = yawTowards(this.position(), this.rawDestination, this.lookYaw);
                this.setPhase(Phase.SWIM_TURN);
            } else {
                this.setPhase(Phase.SWIM_SCAN);
            }
            this.phaseTicks = 0;
        }
    }

    /** Holds position in the water until the destination is known, like {@link #tickScan()} does on land. */
    private void tickSwimScan() {
        this.noPhysics = false;
        // Holds still in the water, or settles on the floor if it has beached, but stays in this phase.
        if (this.isInWater()) {
            this.setDeltaMovement(Vec3.ZERO);
        } else {
            this.settleOnGround();
        }
        this.setYRot(this.lookYaw);
        this.setXRot(0.0F);

        if (this.hasDestination) {
            this.targetYaw = yawTowards(this.position(), this.rawDestination, this.lookYaw);
            this.setPhase(Phase.SWIM_TURN);
            this.phaseTicks = 0;
        }
    }

    /**
     * Water counterpart of {@link #tickTurn}: the same rotation curve, but the scarab decelerates to a stop while it turns.
     */
    private void tickSwimTurn(ServerLevel serverLevel) {
        this.noPhysics = false;
        if (this.hasDestination && this.hasArrived(serverLevel)) {
            this.dissolve(serverLevel);
            return;
        }

        float t = Mth.clamp(this.phaseTicks / (float) TURN_TICKS, 0.0F, 1.0F);
        float smooth = t * t * (3.0F - 2.0F * t);
        float yaw = this.lookYaw + Mth.wrapDegrees(this.targetYaw - this.lookYaw) * smooth;
        this.setYRot(yaw);
        this.setXRot(0.0F);

        // Drift along the current facing, slowing down as the turn completes.
        double rad = Math.toRadians(yaw);
        double speed = WALK_SPEED * (1.0 - t);
        Vec3 horiz = new Vec3(-Math.sin(rad) * speed, 0.0, Math.cos(rad) * speed);
        Vec3 before = this.position();
        this.move(MoverType.SELF, new Vec3(horiz.x, this.swimDrift(before), horiz.z));
        this.setDeltaMovement(this.position().subtract(before));

        if (this.phaseTicks >= TURN_TICKS) {
            this.beginSwim();
        }
    }

    /**
     * Vertical velocity for the water-start phases. In water it sinks only gently and never rises above the surface.
     * Out of the water it falls, and rests when it is on the ground.
     */
    private double swimDrift(Vec3 pos) {
        if (this.onGround()) {
            return 0.0;
        }
        if (!this.isInWater()) {
            return this.getDeltaMovement().y * 0.98 - 0.055;
        }
        double ceiling = this.level().getHeight(Heightmap.Types.WORLD_SURFACE, Mth.floor(pos.x), Mth.floor(pos.z)) - SURFACE_MARGIN;
        double vy = -SWIM_AHEAD_SINK + Math.sin(this.phaseTicks * 0.2) * 0.01;
        if (pos.y + vy > ceiling) {
            vy = ceiling - pos.y;
        }
        return vy;
    }

    private boolean hasArrived(ServerLevel level) {
        Vec3 pos = this.position();
        Vec3 goal = this.swimGoal(level);
        return Math.hypot(goal.x - pos.x, goal.z - pos.z) <= SWIM_ARRIVE_HORIZONTAL
                && Math.abs(goal.y - pos.y) <= SWIM_ARRIVE_VERTICAL;
    }

    private static boolean isWaterColumn(ServerLevel level, int x, int z) {
        int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
        return surface - floor >= WATER_COLUMN_MIN_DEPTH;
    }

    /**
     * The point the scarab swims to: a hover just above the seabed for underwater destinations, otherwise the destination itself.
     */
    private Vec3 swimGoal(ServerLevel level) {
        Vec3 dest = this.rawDestination;
        int x = Mth.floor(dest.x);
        int z = Mth.floor(dest.z);
        if (!this.destinationUnderwater(level)) {
            return dest;
        }
        int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
        return new Vec3(dest.x, floor + SEABED_HOVER, dest.z);
    }

    @Nullable
    private Player findOwner(ServerLevel level) {
        return this.ownerUuid == null ? null : level.getPlayerByUUID(this.ownerUuid);
    }

    /**
     * Buoyant swimming toward the goal in paddling bursts, leashed to the owner. A destination on land or above the water
     * makes the scarab take off once it is at the surface or has beached. An underwater destination keeps swimming, and
     * walks when it is out of the water, so it can wade to an underwater ruin from the shore.
     */
    private void tickSwim(ServerLevel serverLevel, Vec3 prevPos) {
        this.noPhysics = false;
        if (this.hasArrived(serverLevel)) {
            this.dissolve(serverLevel);
            return;
        }

        Vec3 pos = this.position();
        boolean wet = this.isInWater();
        boolean underwater = this.destinationUnderwater(serverLevel);
        double surface = waterSurfaceAt(serverLevel, Mth.floor(pos.x), Mth.floor(pos.z));
        // A destination on land, or above the water, is never swum to. Once the scarab is at the surface, or has beached,
        // it takes off and flies the rest of the way. NaN means the column under the scarab is dry, i.e. the shore.
        boolean atSurface = Double.isNaN(surface) || pos.y >= surface - SURFACE_EXIT_DEPTH;
        if (!underwater && (!wet || atSurface)) {
            this.takeOff(serverLevel);
            return;
        }

        Vec3 goal = this.swimGoal(serverLevel);
        Player owner = this.findOwner(serverLevel);
        Vec3 aim = goal;
        boolean hold = false;
        if (owner != null) {
            Vec3 ownerPos = owner.position();
            double dist = pos.distanceTo(ownerPos);
            if (dist > LEASH_RETURN_DISTANCE) {
                this.swimReturning = true;
            } else if (dist <= LEASH_RADIUS) {
                this.swimReturning = false;
            }
            if (this.swimReturning) {
                aim = ownerPos;
            } else if (dist > LEASH_RADIUS) {
                hold = true;
            }
        }

        Vec3 toAim = new Vec3(aim.x - pos.x, 0.0, aim.z - pos.z);
        double horizLength = toAim.length();
        Vec3 dir = horizLength > 1.0E-4 ? toAim.scale(1.0 / horizLength) : Vec3.ZERO;

        int cycle = this.phaseTicks % SWIM_PADDLE_PERIOD;
        boolean paddling = cycle < SWIM_PADDLE_TICKS;
        double speed = !wet ? WALK_SPEED : paddling ? SWIM_SPEED : SWIM_SPEED * SWIM_GLIDE_FACTOR;
        Vec3 horiz = hold ? Vec3.ZERO : dir.scale(speed);
        if (!hold && owner != null && !this.swimReturning
                && pos.add(horiz.x, 0.0, horiz.z).distanceTo(owner.position()) > LEASH_RADIUS) {
            horiz = Vec3.ZERO;
            hold = true;
        }
        // Read by the stuck check on the next tick: a leash hold is not a lack of progress.
        this.leashHolding = hold || this.swimReturning;

        double vy;
        if (wet) {
            // Underwater destinations keep the seabed goal, others are cruised just under the surface.
            double targetY;
            if (hold) {
                targetY = pos.y;
            } else if (underwater || Double.isNaN(surface)) {
                targetY = goal.y;
            } else {
                targetY = surface - CRUISE_DEPTH;
            }
            vy = Mth.clamp((targetY - pos.y) * 0.06, -SWIM_MAX_VERTICAL, SWIM_MAX_VERTICAL);
            vy += Math.sin(this.phaseTicks * 0.2) * 0.01;
            if (cycle == 0 && !hold) {
                vy += 0.03;
            }
            // Never rises above the surface while swimming: leaving the water is the takeoff's job.
            if (!Double.isNaN(surface)) {
                double ceiling = surface - SURFACE_MARGIN;
                if (pos.y + vy > ceiling) {
                    vy = ceiling - pos.y;
                }
            }
        } else if (this.onGround()) {
            vy = 0.0;
        } else {
            vy = this.getDeltaMovement().y * 0.98 - 0.055;
        }

        this.move(MoverType.SELF, new Vec3(horiz.x, vy, horiz.z));
        // Climb over ruin walls in water, and hop one-block steps on land, so the scarab does not stall at the shore.
        if (this.horizontalCollision && (wet || this.onGround())) {
            this.move(MoverType.SELF, new Vec3(0.0, wet ? SWIM_CLIMB : SWIM_HOP, 0.0));
        }

        Vec3 moved = this.position().subtract(prevPos);
        this.setDeltaMovement(moved);
        this.updateRotationFromVelocity(moved);
    }

    /**
     * Breaks the surface with a small splash and flies the rest of the way, the same flight a land launch makes. Flight is
     * terminal, so the scarab never returns to the water from here.
     */
    private void takeOff(ServerLevel serverLevel) {
        serverLevel.sendParticles(ParticleTypes.SPLASH, this.getX(), this.getY(), this.getZ(), 14, 0.3, 0.05, 0.3, 0.05);
        serverLevel.sendParticles(ParticleTypes.BUBBLE, this.getX(), this.getY(), this.getZ(), 6, 0.2, 0.02, 0.2, 0.02);
        serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.PLAYER_SPLASH, SoundSource.NEUTRAL, 0.6F, 1.1F);
        this.beginFlight();
    }

    /**
     * Checks that apply to every phase, before the phase ticks run: the total lifetime cap, the owner going missing, and
     * the stuck check. Returns true if the scarab was removed.
     */
    private boolean checkDespawn(ServerLevel serverLevel) {
        if (this.lifeTicks >= this.lifetimeCap()) {
            this.abandon(serverLevel);
            return true;
        }

        if (this.ownerUuid != null && this.findOwner(serverLevel) == null) {
            if (++this.ownerLostTicks >= OWNER_LOST_MAX_TICKS) {
                this.abandon(serverLevel);
                return true;
            }
        } else {
            this.ownerLostTicks = 0;
        }

        // Stuck: no progress toward the destination for a while. The leash holds the scarab back on purpose, so that does
        // not count, and the flight is time-limited by itself.
        boolean holding = this.leashHolding;
        this.leashHolding = false;
        if (this.hasDestination && this.getPhase() != Phase.FLY && !holding) {
            double dist = Math.hypot(this.rawDestination.x - this.getX(), this.rawDestination.z - this.getZ());
            if (this.bestDistance < 0.0 || dist <= this.bestDistance - STUCK_PROGRESS) {
                this.bestDistance = dist;
                this.stuckTicks = 0;
            } else if (++this.stuckTicks >= STUCK_TICKS) {
                this.dissolve(serverLevel);
                return true;
            }
        }
        return false;
    }

    private int lifetimeCap() {
        return this.waterTrip ? WATER_LIFETIME_TICKS : LAND_LIFETIME_TICKS;
    }

    /**
     * Gives up on the trip. A trip still searching has not found anything, so it fails and refunds the charge to an online
     * owner. A trip with a destination dissolves and keeps its charge, as the trip was launched and paid for.
     */
    private void abandon(ServerLevel serverLevel) {
        if (this.hasDestination) {
            this.dissolve(serverLevel);
        } else {
            this.failAndDiscard(serverLevel);
        }
    }

    /**
     * True if the destination is in a water column and more than {@link #SURFACE_EXIT_DEPTH} below its surface. Only these keep
     * the seabed goal. Anything else, on land or above the water, is cruised toward and flown to.
     */
    private boolean destinationUnderwater(ServerLevel level) {
        int x = Mth.floor(this.rawDestination.x);
        int z = Mth.floor(this.rawDestination.z);
        if (!isWaterColumn(level, x, z)) {
            return false;
        }
        double surface = waterSurfaceAt(level, x, z);
        return !Double.isNaN(surface) && this.rawDestination.y < surface - SURFACE_EXIT_DEPTH;
    }

    /** The water surface above a column, or NaN when the column has no water at its top. */
    private static double waterSurfaceAt(ServerLevel level, int x, int z) {
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        return level.getFluidState(new BlockPos(x, top - 1, z)).is(FluidTags.WATER) ? top : Double.NaN;
    }

    private void dissolve(ServerLevel serverLevel) {
        serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundRegistry.SCARAB_DISSOLVE.get(), SoundSource.NEUTRAL, 0.7F, 1.0F);
        serverLevel.broadcastEntityEvent(this, DISSOLVE_EVENT);
        this.discard();
    }

    private void beginFlight() {
        this.noPhysics = true;
        this.flightStartPos = this.position();

        Vec3 delta = this.rawDestination.subtract(this.flightStartPos);
        double horizDist = Math.hypot(delta.x, delta.z);
        Vec3 dir = horizDist > 1.0E-4
                ? new Vec3(delta.x / horizDist, 0.0, delta.z / horizDist)
                : this.lookDir;

        if (this.isCloseMode() && horizDist <= CLOSE_DIRECT_THRESHOLD) {
            this.directDive = true;
            this.flightTargetPos = this.rawDestination;
            this.flightMaxTicks = CLOSE_FLIGHT_TICKS;
        } else if (this.isCloseMode()) {
            this.directDive = false;
            double dist = Math.min(FAR_FLIGHT_DISTANCE, horizDist);
            this.flightTargetPos = new Vec3(
                    this.flightStartPos.x + dir.x * dist,
                    this.rawDestination.y,
                    this.flightStartPos.z + dir.z * dist
            );
            this.flightMaxTicks = CLOSE_FLIGHT_TICKS;
        } else {
            this.directDive = false;
            this.flightTargetPos = new Vec3(
                    this.flightStartPos.x + dir.x * FAR_FLIGHT_DISTANCE,
                    this.flightStartPos.y + 3.2,
                    this.flightStartPos.z + dir.z * FAR_FLIGHT_DISTANCE
            );
            this.flightMaxTicks = FAR_FLIGHT_TICKS;
        }

        this.setPhase(Phase.FLY);
        this.phaseTicks = 0;
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundRegistry.SCARAB_LAUNCH.get(), SoundSource.NEUTRAL, 0.9F, 1.0F);
    }

    private void tickFly(Vec3 prevPos) {
        this.noPhysics = true;
        Vec3 nextPos = this.computeFlightPosition(this.phaseTicks);
        Vec3 velocity = nextPos.subtract(prevPos);
        this.setDeltaMovement(velocity);
        this.updateRotationFromVelocity(velocity);
        this.setPos(nextPos);

        if (this.phaseTicks >= this.flightMaxTicks) {
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundRegistry.SCARAB_DISSOLVE.get(), SoundSource.NEUTRAL, 0.7F, 1.0F);
            this.level().broadcastEntityEvent(this, DISSOLVE_EVENT);
            this.discard();
        }
    }

    private Vec3 computeFlightPosition(int tick) {
        float t = Mth.clamp(tick / (float) this.flightMaxTicks, 0.0F, 1.0F);

        if (this.isCloseMode()) {
            if (this.directDive) {
                if (t < 0.68F) {
                    float f = t / 0.68F;
                    float ease = f * f * (3.0F - 2.0F * f);
                    double x = Mth.lerp(ease, this.flightStartPos.x, this.flightTargetPos.x);
                    double z = Mth.lerp(ease, this.flightStartPos.z, this.flightTargetPos.z);
                    double hoverY = this.flightTargetPos.y + 3.0;
                    double arc = Math.sin(f * Math.PI) * 1.4;
                    double y = Mth.lerp(ease, this.flightStartPos.y, hoverY) + arc;
                    return new Vec3(x, y, z);
                } else {
                    float f = (t - 0.68F) / 0.32F;
                    float dive = f * f;
                    double y = Mth.lerp(dive, this.flightTargetPos.y + 3.0, this.flightTargetPos.y);
                    return new Vec3(this.flightTargetPos.x, y, this.flightTargetPos.z);
                }
            } else {
                if (t < 0.74F) {
                    float f = t / 0.74F;
                    float ease = f * f * (3.0F - 2.0F * f);
                    double x = Mth.lerp(ease, this.flightStartPos.x, this.flightTargetPos.x);
                    double z = Mth.lerp(ease, this.flightStartPos.z, this.flightTargetPos.z);
                    double y = Mth.lerp(ease, this.flightStartPos.y, this.flightStartPos.y + 1.6) + Math.sin(tick * 0.16) * 0.1;
                    return new Vec3(x, y, z);
                } else {
                    float f = (t - 0.74F) / 0.26F;
                    float dive = f * f;
                    double y = Mth.lerp(dive, this.flightStartPos.y + 1.6, Math.min(this.flightStartPos.y - 4.0, this.flightTargetPos.y));
                    return new Vec3(this.flightTargetPos.x, y, this.flightTargetPos.z);
                }
            }
        }

        // Far mode: smooth rise over first ~24 ticks, then steady slow cruise across 18 blocks
        float ease = t * t * (3.0F - 2.0F * t) * 0.35F + t * 0.65F;
        double x = Mth.lerp(ease, this.flightStartPos.x, this.flightTargetPos.x);
        double z = Mth.lerp(ease, this.flightStartPos.z, this.flightTargetPos.z);
        float riseT = Mth.clamp(tick / 24.0F, 0.0F, 1.0F);
        float riseEase = 1.0F - (1.0F - riseT) * (1.0F - riseT);
        double y = Mth.lerp(riseEase, this.flightStartPos.y, this.flightTargetPos.y) + Math.sin(tick * 0.16) * 0.12;
        return new Vec3(x, y, z);
    }

    private void updateRotationFromVelocity(Vec3 velocity) {
        double horiz = Math.hypot(velocity.x, velocity.z);
        if (horiz > 1.0E-4 || Math.abs(velocity.y) > 1.0E-4) {
            if (horiz > 1.0E-4) {
                this.setYRot(yawFor(velocity.x, velocity.z));
            }
            this.setXRot((float) (-Mth.atan2(velocity.y, Math.max(1.0E-4, horiz)) * Mth.RAD_TO_DEG));
        }
    }

    private static float yawFor(double dx, double dz) {
        return (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG);
    }

    private static float yawTowards(Vec3 from, Vec3 to, float fallbackYaw) {
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        if (dx * dx + dz * dz < 1.0E-6) {
            return fallbackYaw;
        }
        return yawFor(dx, dz);
    }

    private void spawnTrailParticles(Vec3 prevPos, Vec3 curPos) {
        Phase phase = this.getPhase();
        int color = blendRibbonColor(this.getTarget().tintColor());
        RandomSource random = this.random;

        if (phase == Phase.FLY) {
            for (int i = 0; i < 2; i++) {
                double f = i == 0 ? 0.25 : 0.75;
                double px = Mth.lerp(f, prevPos.x, curPos.x) + (random.nextDouble() - 0.5) * 0.04;
                double py = Mth.lerp(f, prevPos.y, curPos.y) + 0.06 + (random.nextDouble() - 0.5) * 0.04;
                double pz = Mth.lerp(f, prevPos.z, curPos.z) + (random.nextDouble() - 0.5) * 0.04;
                this.level().addParticle(
                        GlowParticleOptions.of(0xFF000000 | color).size(0.07F).age(90),
                        px, py, pz,
                        (random.nextDouble() - 0.5) * 0.0012,
                        0.0006,
                        (random.nextDouble() - 0.5) * 0.0012
                );
            }
            return;
        }

        if (this.tickCount % 2 == 0) {
            int age = phase == Phase.FALL ? 45 : 65;
            float size = phase == Phase.FALL ? 0.05F : 0.055F;
            this.level().addParticle(
                    GlowParticleOptions.of(0xFF000000 | color).size(size).age(age),
                    curPos.x + (random.nextDouble() - 0.5) * 0.05,
                    curPos.y + 0.05,
                    curPos.z + (random.nextDouble() - 0.5) * 0.05,
                    (random.nextDouble() - 0.5) * 0.001,
                    0.0005,
                    (random.nextDouble() - 0.5) * 0.001
            );
        }
    }

    /**
     * Client only. Bubbles while in water, and a soft periodic ring of glints so the scarab reads as lit in any light.
     */
    private void spawnAmbientParticles() {
        RandomSource random = this.random;
        int color = blendRibbonColor(this.getTarget().tintColor());

        if (this.isInWater() && this.tickCount % 3 == 0) {
            this.level().addParticle(
                    ParticleTypes.BUBBLE,
                    this.getX() + (random.nextDouble() - 0.5) * 0.12,
                    this.getY() + 0.12,
                    this.getZ() + (random.nextDouble() - 0.5) * 0.12,
                    0.0, 0.05, 0.0
            );
        }

        if (this.tickCount % PULSE_PERIOD == 0) {
            for (int i = 0; i < PULSE_PARTICLES; i++) {
                double angle = Math.PI * 2.0 * i / PULSE_PARTICLES;
                this.level().addParticle(
                        GlowParticleOptions.of(0xFF000000 | color).size(0.045F).age(PULSE_AGE),
                        this.getX() + Math.cos(angle) * PULSE_RADIUS,
                        this.getY() + 0.15,
                        this.getZ() + Math.sin(angle) * PULSE_RADIUS,
                        0.0, 0.002, 0.0
                );
            }
        }
    }

    /**
     * Client only. When the owner cannot see the scarab (behind a wall, around a corner), a brief ring of glints flares around it.
     * Only the owner's client spawns it, and only while {@code ClientConfig.SCARAB_LINE_OF_SIGHT_HALO} is on.
     */
    private void tickOwnerLineOfSightHalo() {
        if (this.haloCooldown > 0) {
            this.haloCooldown--;
            return;
        }
        if (this.tickCount % 5 != 0 || !ClientConfig.SCARAB_LINE_OF_SIGHT_HALO.get()) {
            return;
        }
        if (!(this.level().getEntity(this.entityData.get(DATA_OWNER_ID)) instanceof Player owner) || !owner.isLocalPlayer()) {
            return;
        }
        if (owner.position().distanceToSqr(this.position()) > HALO_RANGE * HALO_RANGE) {
            return;
        }

        Vec3 eye = owner.getEyePosition();
        Vec3 target = this.position().add(0.0, 0.1, 0.0);
        BlockHitResult hit = this.level().clip(new ClipContext(eye, target, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, owner));
        if (hit.getType() == HitResult.Type.MISS) {
            return;
        }

        int color = blendRibbonColor(this.getTarget().tintColor());
        for (int i = 0; i < HALO_PARTICLES; i++) {
            double angle = Math.PI * 2.0 * i / HALO_PARTICLES;
            this.level().addParticle(
                    GlowParticleOptions.of(0xFF000000 | color).size(0.05F).age(HALO_AGE),
                    this.getX() + Math.cos(angle) * 0.42,
                    this.getY() + 0.2,
                    this.getZ() + Math.sin(angle) * 0.42,
                    0.0, 0.0, 0.0
            );
        }
        this.haloCooldown = HALO_COOLDOWN;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == DISSOLVE_EVENT && this.level().isClientSide()) {
            int color = blendRibbonColor(this.getTarget().tintColor());
            RandomSource random = this.random;
            for (int i = 0; i < 16; i++) {
                double angle = (Math.PI * 2.0 * i) / 16.0 + random.nextDouble() * 0.3;
                double speed = 0.015 + random.nextDouble() * 0.015;
                this.level().addParticle(
                        GlowParticleOptions.of(0xFF000000 | color).size(0.075F).age(50),
                        this.getX(), this.getY() + 0.08, this.getZ(),
                        Math.cos(angle) * speed,
                        0.01 + random.nextDouble() * 0.01,
                        Math.sin(angle) * speed
                );
            }
            return;
        }
        super.handleEntityEvent(id);
    }

    private static int blendRibbonColor(int targetTint) {
        int r = (int) Mth.lerp(0.25F, (GLEAM_COLOR >> 16) & 0xFF, (targetTint >> 16) & 0xFF);
        int g = (int) Mth.lerp(0.25F, (GLEAM_COLOR >> 8) & 0xFF, (targetTint >> 8) & 0xFF);
        int b = (int) Mth.lerp(0.25F, GLEAM_COLOR & 0xFF, targetTint & 0xFF);
        return (r << 16) | (g << 8) | b;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0 * 96.0;
    }

    @Override
    public boolean isNoGravity() {
        return this.getPhase() == Phase.FLY;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.entityData.set(DATA_TARGET, input.getIntOr("Target", 0));
        this.entityData.set(DATA_CLOSE, input.getBooleanOr("Close", false));
        this.setPhase(Phase.byOrdinal(input.getIntOr("Phase", 0)));
        this.phaseTicks = input.getIntOr("PhaseTicks", 0);
        this.lookDir = new Vec3(input.getDoubleOr("LookX", 0.0), 0.0, input.getDoubleOr("LookZ", 1.0));
        this.lookYaw = input.getFloatOr("LookYaw", 0.0F);
        this.targetYaw = input.getFloatOr("TargetYaw", 0.0F);
        this.rawDestination = new Vec3(input.getDoubleOr("RawDestX", 0.0), input.getDoubleOr("RawDestY", 0.0), input.getDoubleOr("RawDestZ", 0.0));
        this.hasDestination = input.getBooleanOr("HasDestination", true);
        this.refundOnFail = input.getBooleanOr("RefundOnFail", false);
        this.directDive = input.getBooleanOr("DirectDive", false);
        this.flightMaxTicks = input.getIntOr("FlightMaxTicks", FAR_FLIGHT_TICKS);
        this.flightStartPos = new Vec3(input.getDoubleOr("StartX", this.getX()), input.getDoubleOr("StartY", this.getY()), input.getDoubleOr("StartZ", this.getZ()));
        this.flightTargetPos = new Vec3(input.getDoubleOr("TargetX", this.getX()), input.getDoubleOr("TargetY", this.getY()), input.getDoubleOr("TargetZ", this.getZ()));
        this.lifeTicks = input.getIntOr("LifeTicks", 0);
        this.waterTrip = input.getBooleanOr("WaterTrip", false);
        this.bestDistance = input.getDoubleOr("BestDistance", -1.0);
        this.stuckTicks = input.getIntOr("StuckTicks", 0);
        this.ownerUuid = parseUuid(input.getStringOr("Owner", ""));
        this.noPhysics = this.getPhase() == Phase.FLY;
    }

    private static @Nullable UUID parseUuid(String value) {
        if (value.isEmpty()) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("Target", this.entityData.get(DATA_TARGET));
        output.putBoolean("Close", this.entityData.get(DATA_CLOSE));
        output.putInt("Phase", this.getPhase().ordinal());
        output.putInt("PhaseTicks", this.phaseTicks);
        output.putDouble("LookX", this.lookDir.x);
        output.putDouble("LookZ", this.lookDir.z);
        output.putFloat("LookYaw", this.lookYaw);
        output.putFloat("TargetYaw", this.targetYaw);
        output.putDouble("RawDestX", this.rawDestination.x);
        output.putDouble("RawDestY", this.rawDestination.y);
        output.putDouble("RawDestZ", this.rawDestination.z);
        output.putBoolean("HasDestination", this.hasDestination);
        output.putBoolean("RefundOnFail", this.refundOnFail);
        output.putBoolean("DirectDive", this.directDive);
        output.putInt("FlightMaxTicks", this.flightMaxTicks);
        output.putDouble("StartX", this.flightStartPos.x);
        output.putDouble("StartY", this.flightStartPos.y);
        output.putDouble("StartZ", this.flightStartPos.z);
        output.putDouble("TargetX", this.flightTargetPos.x);
        output.putDouble("TargetY", this.flightTargetPos.y);
        output.putDouble("TargetZ", this.flightTargetPos.z);
        output.putInt("LifeTicks", this.lifeTicks);
        output.putBoolean("WaterTrip", this.waterTrip);
        output.putDouble("BestDistance", this.bestDistance);
        output.putInt("StuckTicks", this.stuckTicks);
        if (this.ownerUuid != null) {
            output.putString("Owner", this.ownerUuid.toString());
        }
    }

    /**
     * The animation for the current phase, chosen by the medium the scarab is actually in.
     */
    public MoveAnim moveAnim() {
        return switch (this.getPhase()) {
            case FALL, SCAN -> MoveAnim.IDLE;
            case WALK, TURN -> MoveAnim.WALK;
            case FLY -> MoveAnim.FLY;
            // Paddling while in water; walking gait when the scarab wades out onto land.
            case SWIM, SWIM_AHEAD, SWIM_TURN -> this.isInWater() ? MoveAnim.SWIM : MoveAnim.WALK;
            case SWIM_SCAN -> this.isInWater() ? MoveAnim.SWIM : MoveAnim.IDLE;
        };
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<SeekingScarabEntity>("move", 2, test -> {
            RawAnimation anim = switch (test.animatable().moveAnim()) {
                case IDLE -> IDLE_ANIM;
                case WALK -> WALK_ANIM;
                case FLY -> FLY_ANIM;
                case SWIM -> SWIM_ANIM;
            };
            return test.setAndContinue(anim);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animatableInstanceCache;
    }
}
