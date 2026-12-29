// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.ai.behaviour;

import com.klikli_dev.principiamagica.content.golem.ai.sensor.WorkTargetSensor;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemTask;
import com.klikli_dev.principiamagica.content.golem.job.GolemJob;
import com.klikli_dev.principiamagica.content.golem.spec.AxiomEffects;
import com.klikli_dev.principiamagica.content.golem.workplace.WorkReservations;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionStall;
import com.klikli_dev.principiamagica.registry.AttributeRegistry;
import com.klikli_dev.principiamagica.registry.MemoryModuleTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Walks to a target block, then performs one interaction once the work delay has elapsed.
 * <p>
 * Handles reservations (so golems do not share targets), unreachable tracking (failed paths are blacklisted
 * for a while), interaction range and the work speed delay. Subclasses provide the target search, the validity
 * check and the interaction itself. The behaviour ends after a single interaction.
 */
public abstract class MoveToAndInteract extends Behavior<GolemEntity> {
    public static final int UNREACHABLE_TICKS = 600;
    public static final int RESERVATION_TICKS = 200;
    /**
     * The duration vanilla's Behavior is constructed with. It is never enforced, see {@link #timedOut(long)}.
     */
    private static final int VANILLA_DURATION_TICKS = 60;
    /**
     * A walk may take this many ticks plus {@link #TRAVEL_TICKS_PER_BLOCK} for every block of distance to the stand cell. A golem at work
     * speed walks about 0.08 blocks per tick, so 32 blocks take about 420 ticks, and a detour around a wall needs more time than that.
     * A golem that is actually stuck is caught earlier, by {@link #hasStalled}.
     */
    private static final int MIN_TRAVEL_TICKS = 400;
    private static final int TRAVEL_BASE_TICKS = 200;
    private static final int TRAVEL_TICKS_PER_BLOCK = 24;
    private static final int PATH_GRACE_TICKS = 20;
    /**
     * How often a golem looks for work that is costly to find, see {@link #looks}, and checks a costly target.
     */
    public static final int LOOK_TICKS = 10;
    private static final double HORIZONTAL_REACH = 1.5;
    private static final double VERTICAL_REACH = 2.5;
    /** Horizontal radius around a block's centre within which a golem counts as standing on it when {@link #mustStandOn} is true. */
    public static final double ON_BLOCK_RADIUS = 0.2;
    private static final double ON_BLOCK_RADIUS_SQR = ON_BLOCK_RADIUS * ON_BLOCK_RADIUS;
    private static final double ON_BLOCK_VERTICAL = 0.5;
    private static final double SETTLE_SPEED_FACTOR = 0.6;
    private static final int BASE_WORK_TICKS = 20;
    private static final int HIT_SOUND_INTERVAL_TICKS = 5;
    private static final int SWING_INTERVAL_TICKS = 10;
    private static final int STUCK_TICKS = 40;
    private static final double STUCK_DISTANCE_SQR = 0.04;

    protected final float speed;
    private @Nullable BlockPos target;
    private @Nullable BlockPos approach;
    private @Nullable Object checkedKey;
    private long checkedAt;
    private long lookedAt = -1;
    private long nextLook;
    private @Nullable BlockPos reservedPos;
    private @Nullable BlockPos interactionPos;
    private @Nullable BlockPos breakPos;
    private int breakStage = -1;
    private int travelTicks;
    private int travelLimit;
    private int stillTicks;
    private Vec3 progressPos = Vec3.ZERO;
    private int workTicks;
    private int workDelay;

    protected MoveToAndInteract(Map<MemoryModuleType<?>, MemoryStatus> conditions, float speed) {
        super(conditions, VANILLA_DURATION_TICKS);
        this.speed = speed;
    }

    /**
     * @return a target that is currently valid and available, or empty if none is found
     */
    protected abstract Optional<BlockPos> findTarget(ServerLevel level, GolemEntity golem);

    protected abstract boolean isTargetValid(ServerLevel level, GolemEntity golem, BlockPos pos);

    /**
     * Performs the actual work at the target once the golem is in range and the work delay has elapsed.
     */
    protected abstract void interact(ServerLevel level, GolemEntity golem, BlockPos pos);

    /**
     * @return the kind of work this behaviour does, shown in the golem GUI while it runs
     */
    protected GolemTask.TaskType taskType() {
        return GolemTask.TaskType.IDLE;
    }

    /**
     * @return the task the golem shows while it walks to or works on target. Behaviours can override it to name the work.
     */
    protected GolemTask currentTask(ServerLevel level, GolemEntity golem, BlockPos target) {
        return new GolemTask(this.taskType(), Optional.of(target), this.displayItem(level, golem, target));
    }

    /**
     * @return the item that names the work at target for the GUI, e.g. the crop, the seed or the container. Empty if there is none.
     */
    protected ItemStack displayItem(ServerLevel level, GolemEntity golem, BlockPos target) {
        return ItemStack.EMPTY;
    }

    /**
     * @return the item of the block at pos, e.g. the crop or the container. Empty for blocks without an item.
     */
    protected static ItemStack blockItem(ServerLevel level, BlockPos pos) {
        return new ItemStack(level.getBlockState(pos).getBlock().asItem());
    }

    protected void onNoTarget(ServerLevel level, GolemEntity golem) {
    }

    protected void startInteraction(ServerLevel level, GolemEntity golem, BlockPos pos) {
    }

    protected void stopInteraction(ServerLevel level, GolemEntity golem, BlockPos pos) {
    }

    /**
     * @return whether the golem has to stand on target itself to interact with it, rather than within reach of it.
     * Ash reach does not extend this.
     */
    protected boolean mustStandOn(ServerLevel level, GolemEntity golem, BlockPos target) {
        return false;
    }

    /**
     * @return a position for the golem to look toward while interacting with pos, or null to look at pos itself.
     * Useful when the golem stands directly on pos, where looking at pos would point straight down beneath its feet.
     */
    protected @Nullable Vec3 seatLookPos(ServerLevel level, GolemEntity golem, BlockPos pos) {
        return null;
    }

    /**
     * @return whether the golem sits down while interacting with target
     */
    protected boolean sitsAt(ServerLevel level, GolemEntity golem, BlockPos target) {
        return false;
    }

    /**
     * @return whether the golem keeps its seated pose after stopping, because the next craft starts at the same place right away
     */
    protected boolean keepsSeatOnStop(ServerLevel level, GolemEntity golem, BlockPos pos) {
        return false;
    }

    /**
     * @return whether the target block should be reserved so other golems do not target it
     */
    protected boolean reserveTarget() {
        return true;
    }

    protected int baseWorkTicks() {
        return BASE_WORK_TICKS;
    }

    /**
     * @return the block that is being broken by the interaction at target, which shows the crack overlay and plays the
     * hit sounds while the golem works on it. null if the interaction does not break a block.
     */
    protected @Nullable BlockPos breakingPos(ServerLevel level, GolemEntity golem, BlockPos target) {
        return null;
    }

    /**
     * @return the ticks needed at full work speed to complete the interaction at target.
     */
    protected int breakTicks(ServerLevel level, GolemEntity golem, BlockPos target) {
        return this.baseWorkTicks();
    }

    /**
     * @return the block the golem walks to while it is not yet in reach of target. Defaults to target itself, a behaviour
     * can return a cell next to it if the golem has to stand elsewhere to reach it.
     */
    protected BlockPos approachPos(ServerLevel level, GolemEntity golem, BlockPos target) {
        return target;
    }

    protected int workDelayTicks(ServerLevel level, GolemEntity golem, BlockPos target) {
        double workSpeed = Math.max(0.1, golem.getAttributeValue(AttributeRegistry.GOLEM_WORK_SPEED));
        return Math.max(1, (int) Math.ceil(this.breakTicks(level, golem, target) / workSpeed));
    }

    /**
     * @return true if the position is not blacklisted as unreachable for this golem and not reserved by another golem.
     */
    public static boolean isAvailable(ServerLevel level, GolemEntity golem, BlockPos pos) {
        return !isUnreachable(golem, pos) && !WorkReservations.isReservedByOther(level, pos, golem.getUUID());
    }

    /**
     * @return whether the golem gave up the position and still leaves it alone
     */
    public static boolean isUnreachable(GolemEntity golem, BlockPos pos) {
        Map<BlockPos, Long> until = golem.getBrain().getMemory(MemoryModuleTypeRegistry.UNREACHABLE_TARGETS.value()).orElse(Map.of());
        return until.getOrDefault(pos, 0L) > golem.level().getGameTime();
    }

    /**
     * A golem holding its job tool can stow it on an empty back once the sensor has had a chance to scan and no immediate
     * work candidate is waiting for the tool, so it finishes tilling/harvesting/felling before switching to restocking or
     * stray item pickup. Note that Brain erases empty lists, so an absent WORK_CANDIDATES memory means no candidates.
     */
    protected static boolean canStowTool(ServerLevel level, GolemEntity golem, GolemJob job) {
        if (golem.tickCount < WorkTargetSensor.SCAN_RATE
                || !golem.isTool(golem.getHandItem())
                || !golem.getBackItem().isEmpty()) {
            return false;
        }

        return golem.getBrain().getMemory(MemoryModuleTypeRegistry.WORK_CANDIDATES.value())
                .map(candidates -> candidates.stream()
                        .noneMatch(pos -> isAvailable(level, golem, pos) && job.targetFinder().isTarget(level, golem, pos)))
                .orElse(true);
    }

    /**
     * Leaves the position alone for {@link #UNREACHABLE_TICKS}. Each position has its own time.
     */
    public static void markUnreachable(GolemEntity golem, BlockPos pos) {
        long now = golem.level().getGameTime();
        Map<BlockPos, Long> until = new HashMap<>(golem.getBrain().getMemory(MemoryModuleTypeRegistry.UNREACHABLE_TARGETS.value()).orElse(Map.of()));
        until.values().removeIf(end -> end <= now);
        until.put(pos.immutable(), now + UNREACHABLE_TICKS);
        golem.getBrain().setMemory(MemoryModuleTypeRegistry.UNREACHABLE_TARGETS.value(), until);
    }

    /**
     * Player-like reach: close horizontally and within reach above or below the golem's feet, so a golem on the ground
     * can harvest the top of a 3-tall plant. The axiom's Ash strength extends both reaches, see {@link AxiomEffects#ashReach}.
     */
    public static boolean isInReach(GolemEntity golem, BlockPos pos) {
        double reach = AxiomEffects.ashReach(golem.getSpec());
        double horizontal = HORIZONTAL_REACH + reach;
        double vertical = VERTICAL_REACH + reach;
        double dx = pos.getX() + 0.5 - golem.getX();
        double dy = pos.getY() + 0.5 - golem.getY();
        double dz = pos.getZ() + 0.5 - golem.getZ();
        return dx * dx + dz * dz <= horizontal * horizontal && Math.abs(dy) <= vertical;
    }

    /**
     * @return whether the golem stands on the given block, near its centre horizontally and on the same vertical level.
     * Not extended by Ash reach.
     */
    public static boolean isOnBlock(GolemEntity golem, BlockPos pos) {
        double dx = pos.getX() + 0.5 - golem.getX();
        double dz = pos.getZ() + 0.5 - golem.getZ();
        double dy = golem.getY() - pos.getY();
        return dx * dx + dz * dz <= ON_BLOCK_RADIUS_SQR && dy >= -ON_BLOCK_VERTICAL && dy <= ON_BLOCK_VERTICAL;
    }

    private boolean canInteract(ServerLevel level, GolemEntity golem, BlockPos pos) {
        return this.mustStandOn(level, golem, pos) ? isOnBlock(golem, pos) : isInReach(golem, pos);
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, GolemEntity golem) {
        Optional<BlockPos> found = this.findTarget(level, golem);
        if (found.isEmpty()) {
            this.onNoTarget(level, golem);
            return false;
        }

        this.target = found.get();
        return true;
    }

    @Override
    protected void start(ServerLevel level, GolemEntity golem, long timestamp) {
        this.travelTicks = 0;
        this.stillTicks = 0;
        this.checkedAt = timestamp;
        this.checkedKey = this.checkKey(level, golem);
        this.progressPos = golem.position();
        this.workTicks = 0;
        this.interactionPos = null;
        this.approach = this.target == null ? null : this.approachPos(level, golem, this.target);
        Vec3 stand = this.approach != null ? Vec3.atCenterOf(this.approach) : golem.position();
        this.travelLimit = Math.max(MIN_TRAVEL_TICKS, TRAVEL_BASE_TICKS + (int) (golem.position().distanceTo(stand) * TRAVEL_TICKS_PER_BLOCK));
        if (this.target != null && this.reserveTarget() && WorkReservations.tryReserve(level, this.target, golem.getUUID(), RESERVATION_TICKS)) {
            this.reservedPos = this.target;
        }

        if (this.target != null) {
            golem.setTask(this.currentTask(level, golem, this.target));
            golem.getBrain().setMemory(MemoryModuleTypeRegistry.WORK_TARGET.value(), this.target);
            if (this.sitsAt(level, golem, this.target) && this.canInteract(level, golem, this.target)) {
                golem.keepSeated();
            } else {
                golem.standUp();
            }
        }
    }

    /**
     * Vanilla would end the behaviour after its default duration. Walks and work instead run until they finish or
     * their target becomes invalid, so the timeout is disabled.
     */
    @Override
    protected boolean timedOut(long timestamp) {
        return false;
    }

    @Override
    protected boolean canStillUse(ServerLevel level, GolemEntity golem, long timestamp) {
        if (this.target == null) {
            return false;
        }
        if (this.checkTicks() <= 1) {
            return this.isTargetValid(level, golem, this.target);
        }

        Object key = this.checkKey(level, golem);
        if (key == this.checkedKey && timestamp - this.checkedAt < this.checkTicks()) {
            return true;
        }
        this.checkedKey = key;
        this.checkedAt = timestamp;
        return this.isTargetValid(level, golem, this.target);
    }

    /**
     * @return how often a walking or working golem asks whether its target is still valid, see {@link #isTargetValid}; one for every tick. A
     * behaviour whose answer is costly asks less often, and is asked once more before it interacts
     */
    protected int checkTicks() {
        return 1;
    }

    /**
     * @return what the target depends on and is cheap to ask: a new object has the target checked at once
     */
    protected @Nullable Object checkKey(ServerLevel level, GolemEntity golem) {
        return null;
    }

    /**
     * Asked by a behaviour whose search is costly, when the golem is free for it. A golem that just finished something, or never looked, looks at
     * once, so the search keeps its place before the behaviours that come after it. A golem that stays idle looks every {@link #LOOK_TICKS}, and
     * golems take turns.
     *
     * @return whether the golem looks in this tick
     */
    protected boolean looks(ServerLevel level, GolemEntity golem) {
        long now = level.getGameTime();
        if (now < this.nextLook && golem.lastWorked() < this.lookedAt) {
            return false;
        }
        this.lookedAt = now;
        this.nextLook = now + LOOK_TICKS - Math.floorMod(now + golem.getId(), LOOK_TICKS);
        return true;
    }

    @Override
    protected void tick(ServerLevel level, GolemEntity golem, long timestamp) {
        BlockPos pos = this.target;
        if (pos == null) {
            return;
        }

        if (this.reservedPos != null) {
            WorkReservations.tryReserve(level, this.reservedPos, golem.getUUID(), RESERVATION_TICKS);
        }

        if (this.canInteract(level, golem, pos)) {
            this.tickInteraction(level, golem, pos);
        } else {
            this.tickTravel(level, golem, pos);
        }
    }

    private void tickInteraction(ServerLevel level, GolemEntity golem, BlockPos pos) {
        if (this.interactionPos == null) {
            this.beginInteraction(level, golem, pos);
        }

        if (this.sitsAt(level, golem, pos)) {
            golem.keepSeated();
        } else {
            golem.standUp();
        }

        Vec3 look = this.seatLookPos(level, golem, pos);
        golem.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, look != null ? new BlockPosTracker(look) : new BlockPosTracker(pos));
        if (look != null) {
            golem.getLookControl().setLookAt(look);
        }
        this.workTicks++;
        if (this.workTicks >= this.workDelay) {
            this.completeInteraction(level, golem, pos);
        } else {
            this.updateBreakProgress(level, golem);
        }
    }

    private void beginInteraction(ServerLevel level, GolemEntity golem, BlockPos pos) {
        this.interactionPos = pos;
        golem.getNavigation().stop();
        golem.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        if (this.mustStandOn(level, golem, pos)) {
            Vec3 delta = golem.getDeltaMovement();
            golem.setDeltaMovement(0.0, delta.y, 0.0);
        }
        this.startInteraction(level, golem, pos);
        this.breakPos = this.breakingPos(level, golem, pos);
        this.workDelay = this.workDelayTicks(level, golem, pos);
    }

    private void completeInteraction(ServerLevel level, GolemEntity golem, BlockPos pos) {
        this.clearBreakProgress(level, golem);
        // What was last checked may be old: the target is asked once more before anything is done to it
        if (this.checkTicks() > 1 && !this.isTargetValid(level, golem, pos)) {
            this.target = null;
            return;
        }
        golem.swingWorkArm();
        golem.worked();
        ProductionStall.reached(golem, pos);
        this.interact(level, golem, pos);
        this.target = null;
    }

    private void tickTravel(ServerLevel level, GolemEntity golem, BlockPos pos) {
        this.travelTicks++;
        BlockPos stand = this.approach != null ? this.approach : pos;
        boolean mustStandOn = this.mustStandOn(level, golem, pos);
        boolean settling = mustStandOn && golem.blockPosition().equals(stand)
                && Math.abs(golem.getY() - stand.getY()) <= ON_BLOCK_VERTICAL;
        if ((settling ? this.travelTicks > this.travelLimit : this.hasRunOutOfTime(golem, stand)) || this.hasStalled(golem)) {
            this.giveUp(golem, stand);
            return;
        }

        if (settling) {
            // Navigation stops at the edge of a block once maxDistanceToWaypoint is reached: steer the last fraction directly to the centre
            golem.getNavigation().stop();
            golem.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            golem.getMoveControl().setWantedPosition(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, this.speed * SETTLE_SPEED_FACTOR);
        } else if (stand.equals(pos) && !mustStandOn) {
            BehaviorUtils.setWalkAndLookTargetMemories(golem, pos, this.speed, 1);
        } else {
            BehaviorUtils.setWalkAndLookTargetMemories(golem, stand, this.speed, 0);
        }
    }

    /**
     * The navigation drops its path a few blocks early, before the golem reaches the stand cell, while the path itself is still valid.
     * When that happens, a new path is planned from where the golem is now. Only a walk that finds no path at all counts as failed.
     *
     * @return true if the walk took longer than its limit, or no path to the stand cell can be planned
     */
    private boolean hasRunOutOfTime(GolemEntity golem, BlockPos stand) {
        if (this.travelTicks > this.travelLimit) {
            return true;
        }

        if (this.travelTicks > PATH_GRACE_TICKS && golem.getNavigation().isDone()) {
            return !golem.getNavigation().moveTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, this.speed);
        }

        return false;
    }

    /**
     * Counts the ticks the golem has not moved noticeably.
     *
     * @return true if the golem has not moved for longer than STUCK_TICKS
     */
    private boolean hasStalled(GolemEntity golem) {
        if (golem.position().distanceToSqr(this.progressPos) > STUCK_DISTANCE_SQR) {
            this.progressPos = golem.position();
            this.stillTicks = 0;
            return false;
        }

        return ++this.stillTicks > STUCK_TICKS;
    }

    /**
     * Blacklists the stand cell as unreachable and drops the target, so the next start picks another one.
     */
    private void giveUp(GolemEntity golem, BlockPos stand) {
        markUnreachable(golem, stand);
        // No free side was left to try: the target itself is out of reach
        if (stand.equals(this.target)) {
            ProductionStall.failed(golem, stand);
        }
        this.target = null;
    }

    private void updateBreakProgress(ServerLevel level, GolemEntity golem) {
        if (this.breakPos == null) {
            return;
        }

        int stage = Math.min(9, this.workTicks * 10 / this.workDelay);
        if (stage != this.breakStage) {
            this.breakStage = stage;
            level.destroyBlockProgress(golem.getId(), this.breakPos, stage);
        }

        if (this.workTicks % HIT_SOUND_INTERVAL_TICKS == 0) {
            BlockState state = level.getBlockState(this.breakPos);
            SoundType sound = state.getSoundType();
            level.playSound(null, this.breakPos, sound.getHitSound(), SoundSource.BLOCKS, (sound.getVolume() + 1.0F) / 8.0F, sound.getPitch() * 0.5F);
        }

        if (this.workTicks % SWING_INTERVAL_TICKS == 0) {
            golem.swingWorkArm();
        }
    }

    private void clearBreakProgress(ServerLevel level, GolemEntity golem) {
        if (this.breakPos != null) {
            level.destroyBlockProgress(golem.getId(), this.breakPos, -1);
        }

        this.breakPos = null;
        this.breakStage = -1;
    }

    @Override
    protected void stop(ServerLevel level, GolemEntity golem, long timestamp) {
        golem.worked();
        this.clearBreakProgress(level, golem);
        if (this.interactionPos != null) {
            if (!this.keepsSeatOnStop(level, golem, this.interactionPos)) {
                golem.standUp();
            }
            this.stopInteraction(level, golem, this.interactionPos);
        }

        if (this.reservedPos != null) {
            WorkReservations.release(level, this.reservedPos, golem.getUUID());
        }

        golem.getNavigation().stop();
        golem.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        golem.getBrain().eraseMemory(MemoryModuleTypeRegistry.WORK_TARGET.value());
        golem.setTask(GolemTask.IDLE);
        this.target = null;
        this.approach = null;
        this.reservedPos = null;
        this.interactionPos = null;
        this.travelTicks = 0;
        this.workTicks = 0;
        this.workDelay = 0;
    }
}
