// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.Config;
import com.klikli_dev.principiamagica.content.golem.entity.CourierDouble;
import com.klikli_dev.principiamagica.content.golem.entity.GolemAnimations;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftingJob;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.EndGatewayBlock;
import net.minecraft.world.level.block.EndPortalBlock;
import net.minecraft.world.level.block.MagmaBlock;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.PowderSnowBlock;
import net.minecraft.world.level.block.TripWireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The couriers: a golem brings a complete order to the player in person. A complete record that waits for pickup is claimed by an idle crafting golem
 * of its workshop, see {@link #claim}; the golem hands the items over, see {@link DeliveryRecords#handOver}.
 * <p>
 * Near, within {@link #NEAR_BLOCKS}, the golem walks to the player. Far, the golem is hidden for the run, and a {@link CourierDouble} of it stands at a
 * safe spot near the player: the double takes the hand over, and is gone when the run ends, and the golem with it.
 * <p>
 * The items never leave the record while the golem carries them: the golem carries nothing real. So a courier that dies, is picked up, unloads, or is
 * cut off by a crash can not lose or double an item: its record goes back to waiting, and the next golem goes, or the record falls to pickup.
 * <p>
 * The runs are kept in memory only. A save that holds a record on its way has no run after a load or a restart, and the sweep in {@link #onServerTick}
 * puts such a record back to waiting.
 */
public final class Couriers {

    /**
     * How long a complete record waits for an idle golem. After it, the next golem that ends its run goes before its own next job.
     */
    public static final int OVERDUE_TICKS = 1200;

    /**
     * The most blocks between a golem and its player for the golem to walk to the player. Beyond it the golem goes hidden, see {@link Reach#FAR}.
     */
    public static final double NEAR_BLOCKS = 32.0;

    /**
     * How close the golem comes to the player before it hands over.
     */
    public static final double HAND_BLOCKS = 2.0;

    /**
     * How long a hand over that gave less than all waits for room before the retry. A retry that gives less again falls back to pickup.
     */
    public static final int ROOM_WAIT_TICKS = 200;

    /**
     * The longest a run may last. A run that takes longer is given up, so a hidden golem is back within a minute.
     */
    public static final int RUN_LIMIT_TICKS = 1200;

    /**
     * How long a far double stands before the golem's hand over: it appears, then gives the items.
     */
    public static final int APPEAR_TICKS = 20;

    /**
     * How long a far double stays after its hand over, with empty hands, before it leaves: two seconds, so the player sees it stand there after the
     * items are given.
     */
    public static final int LEAVE_TICKS = 40;

    /**
     * How long a far double stands at all, counted from the start of the run: its appear, the wait for room, the retry after it, and the stay after the
     * hand over, with a margin. Then the record falls back to pickup.
     */
    public static final int DOUBLE_LIFE_TICKS = APPEAR_TICKS + 2 * ROOM_WAIT_TICKS + LEAVE_TICKS + 10;

    /**
     * How far the player may move from their double before the run ends, and the record waits again.
     */
    public static final double DOUBLE_REACH_BLOCKS = 8.0;

    /**
     * The nearest and the farthest ring of blocks around the player where a double may stand.
     */
    private static final int SAFE_MIN_BLOCKS = 2;
    private static final int SAFE_MAX_BLOCKS = 4;

    /** The heights searched for ground around the player, nearest first: a stair or a jump is about one block up or down. */
    private static final int[] HEIGHTS = {0, 1, -1, 2, -2, 3, -3};

    /** A double stands at least this many degrees from the player's view: in the line of the view, the player sees the double hide the thing they look at. */
    private static final double SIDE_MIN_DEGREES = 30.0;

    /** The side the double prefers: about a right angle to the view, the nearest to it is taken. */
    private static final double SIDE_DEGREES = 60.0;

    /** How long a complete record is kept for a courier that can not yet come, ten seconds, before it goes to the pickup chest. */
    public static final int NO_COURIER_TICKS = 200;

    /** The shortest time before a moving golem's or player's reach is computed again, see {@link #reachFor}. */
    public static final int REACH_TICKS = 20;

    /** The time before a reach of a golem and a player that stood still is computed again, see {@link #reachFor}. */
    public static final int REACH_STILL_TICKS = 600;

    /** How often an idle golem looks for a waiting record, see {@link #idleLook}. */
    public static final int IDLE_LOOK_TICKS = 20;

    /** A far delivery starts only when the player has stood still for this long: a second, see {@link #stillFor}. */
    public static final int STILL_TICKS = 20;

    /** A player who moves this many blocks from where they stood is moving again, see {@link #onServerTick}. */
    private static final double MOVED_BLOCKS = 1.0;

    /** How many runs of a record may be released before the record is given up for the session: a moving player gets no endless doubles. */
    public static final int MAX_TRIES = 3;

    /** How often the walk is planned again, in ticks, while the golem is not yet at the player. */
    private static final int REPATH_TICKS = 10;

    /** A walk that gets closer by less than this, in blocks, makes no progress. */
    private static final double PROGRESS_BLOCKS = 0.5;

    /** A walk without progress for this long, ten seconds, is given up for the double: the golem does not wait out the whole run. */
    public static final int STUCK_TICKS = 200;

    private static final double WALK_SPEED = 1.0;

    /**
     * How a golem reaches a player. Near: the golem walks there. Far: the golem is hidden and its double stands at a safe spot. None: no courier.
     */
    public enum Reach {
        NONE,
        NEAR,
        FAR
    }

    /**
     * Where a run is. Walking brings the golem to the player; appearing is a far double that is about to give; waiting holds the golem or double at the
     * player while the inventory has no room; leaving is a far double that has given everything and stays {@link #LEAVE_TICKS} with empty hands.
     */
    private enum Phase {
        WALK,
        APPEAR,
        WAIT_ROOM,
        LEAVE
    }

    /**
     * One record on its way: the golem that carries it, the player it is for, and when the run began.
     */
    private static final class Run {
        private final UUID record;
        private final UUID workshop;
        private final UUID golem;
        private final UUID player;
        /** The player object the run began with: a death and respawn, or a new login, makes a new object, and ends the run. */
        private final ServerPlayer playerObject;
        private final ServerLevel level;
        private final long started;
        private boolean far;
        private Phase phase;
        private long phaseStart;
        private UUID courier;
        /** The tick the double came, or the run started: the double's life counts from here, see {@link #DOUBLE_LIFE_TICKS}. */
        private long doubleSince;
        /** The closest the golem has come to the player on its walk, and the tick it last came closer, see {@link #STUCK_TICKS}. */
        private double bestDistance = Double.MAX_VALUE;
        private long progressAt;

        private Run(UUID record, UUID workshop, UUID golem, ServerPlayer playerObject, ServerLevel level, long started, boolean far) {
            this.record = record;
            this.workshop = workshop;
            this.golem = golem;
            this.player = playerObject.getUUID();
            this.playerObject = playerObject;
            this.level = level;
            this.started = started;
            this.far = far;
            this.phase = far ? Phase.APPEAR : Phase.WALK;
            this.phaseStart = started;
            this.doubleSince = started;
            this.progressAt = started;
        }
    }

    /** The runs, by the id of their record. */
    private static final Map<UUID, Run> RUNS = new HashMap<>();

    /** The runs, by the id of their golem: a golem with a run takes no other job. */
    private static final Map<UUID, Run> BY_GOLEM = new HashMap<>();

    /** The records that fell back to pickup for this session: no courier is sent for them again. */
    private static final Set<UUID> GIVEN_UP = new HashSet<>();

    /** The tick a complete record was first seen waiting for a golem. */
    private static final Map<UUID, Long> WAITING_SINCE = new HashMap<>();

    /** The tick a complete record first had no way to its player, see {@link #NO_COURIER_TICKS}. */
    private static final Map<UUID, Long> NO_COURIER_SINCE = new HashMap<>();

    /** The runs of each record that were released, see {@link #MAX_TRIES}. */
    private static final Map<UUID, Integer> RELEASES = new HashMap<>();

    /** Where each player last moved from, and the tick they came to stand there, see {@link #stillFor}. */
    private static final Map<UUID, Still> STILL = new HashMap<>();

    /** The reach of a golem to a record's player, see {@link #reachFor}. */
    private static final Map<ReachKey, CachedReach> REACH = new HashMap<>();

    /** The reach of one golem to the player of one record. */
    private record ReachKey(UUID record, UUID golem) {
    }

    /** How many reaches were computed from scratch: a path search, or a safe spot search, or both. See {@link #reachComputations}. */
    private static long reachComputations;

    /** A reach computed at a tick, with the block places of the golem and the player then. */
    private record CachedReach(long tick, Reach reach, BlockPos golemAt, BlockPos playerAt) {
    }

    /**
     * A player's place since the tick they came to stand at it.
     */
    private record Still(Vec3 at, long since) {
    }

    private Couriers() {
    }

    /**
     * A record that a new order joined gets a fresh try: a courier that gave it up for lack of room or of tries may come for the joined items now.
     *
     * @param record the waiting record the items joined
     */
    public static void joined(UUID record) {
        GIVEN_UP.remove(record);
        RELEASES.remove(record);
        NO_COURIER_SINCE.remove(record);
    }

    /**
     * @return whether the player has stood still for {@link #STILL_TICKS}: moved less than a block in the last second
     */
    public static boolean stillFor(ServerPlayer player, long now) {
        Still still = STILL.get(player.getUUID());
        return still != null && now - still.since() >= STILL_TICKS;
    }

    /**
     * @return whether the golem is on a run: it takes no job while it is
     */
    public static boolean busy(GolemEntity golem) {
        return BY_GOLEM.containsKey(golem.getUUID());
    }

    /**
     * The one check of whether a player can receive items from a courier now. Extend here for more ways to be away. A spectator can not receive items,
     * see {@link DeliveryRecords#handOver}, so no courier comes for one.
     *
     * @return true if the player is alive, not a spectator, in the level, and in a loaded chunk
     */
    public static boolean reachable(ServerLevel level, ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && player.level() == level && level.isLoaded(player.blockPosition());
    }

    /**
     * How the golem reaches the player: near on foot, far as a hidden golem with its double, or not at all.
     *
     * @return the reach, {@link Reach#NONE} if no courier can come
     */
    public static Reach reachOf(ServerLevel level, GolemEntity golem, ServerPlayer player) {
        if (golem.distanceTo(player) <= NEAR_BLOCKS) {
            Path path = golem.getNavigation().createPath(player, 0);
            if (path != null && path.canReach()) {
                return Reach.NEAR;
            }
        }

        // Beyond the walk, or with no walkable path (a tower, water, a sealed room): the double goes, if a safe spot exists
        return safeSpot(level, player).isPresent() ? Reach.FAR : Reach.NONE;
    }

    /**
     * The reach of a golem to a record's player, as {@link #reachOf}, but kept per record and golem. A path search is the costly part of a check. A
     * moving pair is looked at again after {@link #REACH_TICKS}; a pair where neither the golem nor the player moved to another block is looked at
     * again only after {@link #REACH_STILL_TICKS}, since nothing changes for it meanwhile except blocks placed or broken near it.
     */
    static Reach reachFor(ServerLevel level, GolemEntity golem, DeliveryRecord record, ServerPlayer player) {
        long now = level.getServer().getTickCount();
        ReachKey key = new ReachKey(record.id(), golem.getUUID());
        BlockPos golemAt = golem.blockPosition();
        BlockPos playerAt = player.blockPosition();
        CachedReach cached = REACH.get(key);
        if (cached != null) {
            long age = now - cached.tick();
            boolean still = cached.golemAt().equals(golemAt) && cached.playerAt().equals(playerAt);
            if (age < REACH_TICKS || still && age < REACH_STILL_TICKS) {
                return cached.reach();
            }
        }

        reachComputations++;
        Reach reach = reachOf(level, golem, player);
        REACH.put(key, new CachedReach(now, reach, golemAt, playerAt));
        return reach;
    }

    /**
     * The work the reach cache of {@link #reachFor} saves, counted rather than timed: each computed reach is one path search or one safe spot search.
     * A test compares the count per tick, so it does not depend on how loaded the machine is.
     *
     * @return the reaches computed from scratch since the server started
     */
    public static long reachComputations() {
        return reachComputations;
    }

    /**
     * Whether a complete record of a workshop is kept for a courier rather than emptied into the pickup chest: a courier may come for it now.
     */
    public static boolean keepsForCourier(ServerLevel level, Workshop workshop, DeliveryRecord record) {
        if (!Config.COURIERS.get() || record.stage() != DeliveryRecord.Stage.WAITING_PICKUP || GIVEN_UP.contains(record.id())) {
            return false;
        }

        ServerPlayer player = level.getServer().getPlayerList().getPlayer(record.player());
        if (player == null || !reachable(level, player)) {
            return false;
        }

        if (OrderAccounting.craftingGolems(level, workshop).stream().anyMatch(golem -> reachFor(level, golem, record, player) != Reach.NONE)) {
            NO_COURIER_SINCE.remove(record.id());
            return true;
        }

        // No way to the player now: the record is kept for a courier for ten seconds, and then goes to the pickup chest
        long now = level.getServer().getTickCount();
        return now - NO_COURIER_SINCE.computeIfAbsent(record.id(), id -> now) < NO_COURIER_TICKS;
    }

    /**
     * An idle golem looks for a waiting record every {@link #IDLE_LOOK_TICKS}, staggered by its id: the golem's job waits for its own scan, which may be
     * long, and a released or newly reachable record must not wait for that. The claim itself checks that the golem is idle.
     */
    public static void idleLook(ServerLevel level, GolemEntity golem) {
        if ((level.getGameTime() + golem.getId()) % IDLE_LOOK_TICKS == 0) {
            claim(level, golem, false);
        }
    }

    /**
     * Sends the golem to the first complete record of its workshop it may take, if the golem is idle: no job, no run, an empty pouch. The record goes on
     * its way, and the items stay in it.
     *
     * @param overdueOnly only records that waited {@link #OVERDUE_TICKS}: the golem's own next job goes first for the others
     * @return whether the golem was sent
     */
    public static boolean claim(ServerLevel level, GolemEntity golem, boolean overdueOnly) {
        if (busy(golem) || !golem.isAlive() || golem.isRemoved() || golem.getCraftRun() != null || !golem.getPouch().isEmpty()
                || golem.getJob().filter(job -> job instanceof CraftingJob).isEmpty()) {
            return false;
        }

        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        // No new delivery while the switch is off, or while the workshop sleeps: its board is not loaded, see WorkshopSleep
        if (workshop.isEmpty() || !Config.COURIERS.get() || WorkshopSleep.asleep(level, workshop.get())) {
            return false;
        }

        long now = level.getServer().getTickCount();
        Workshops data = Workshops.of(level);
        for (DeliveryRecord record : data.records()) {
            if (!record.workshop().equals(workshop.get().id()) || record.stage() != DeliveryRecord.Stage.WAITING_PICKUP
                    || GIVEN_UP.contains(record.id())) {
                continue;
            }

            long waited = now - WAITING_SINCE.getOrDefault(record.id(), now);
            if (overdueOnly && waited < OVERDUE_TICKS) {
                continue;
            }

            ServerPlayer player = level.getServer().getPlayerList().getPlayer(record.player());
            if (player == null || !reachable(level, player)) {
                continue;
            }

            Reach reach = reachFor(level, golem, record, player);
            if (reach == Reach.NONE || reach == Reach.FAR && !stillFor(player, now)) {
                // No way now, or a far way while the player moves: the double starts only when the player stands still
                continue;
            }

            Run run = new Run(record.id(), workshop.get().id(), golem.getUUID(), player, level, now, reach == Reach.FAR);
            if (reach == Reach.FAR) {
                // The double stands first: without one there is no run, and the golem stays in its place
                Optional<BlockPos> spot = safeSpot(level, player);
                Optional<CourierDouble> courier = spot.flatMap(pos -> spawnDouble(level, golem, pos, handedOf(record)));
                if (courier.isEmpty()) {
                    continue;
                }

                run.courier = courier.get().getUUID();
                golem.setCourierHidden(true);
            }

            data.putRecord(record.onTheWay(golem.getUUID()));
            RUNS.put(run.record, run);
            BY_GOLEM.put(run.golem, run);
            WAITING_SINCE.remove(record.id());
            return true;
        }
        return false;
    }

    /**
     * Ticks of the server: every run goes on, a record on its way without a run goes back to waiting, and the waiting records are timed.
     */
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Workshops data = Workshops.of(server.overworld());
        long now = server.getTickCount();
        trackStillness(server, now);
        for (Run run : List.copyOf(RUNS.values())) {
            step(server, data, run, now);
        }

        Set<UUID> present = new HashSet<>();
        for (DeliveryRecord record : data.records()) {
            present.add(record.id());
            if (record.stage() == DeliveryRecord.Stage.ON_THE_WAY && !RUNS.containsKey(record.id())) {
                data.putRecord(record.released());
            }
            if (record.stage() == DeliveryRecord.Stage.WAITING_PICKUP) {
                WAITING_SINCE.putIfAbsent(record.id(), now);
            }
        }
        WAITING_SINCE.keySet().retainAll(present);
        NO_COURIER_SINCE.keySet().retainAll(present);
        RELEASES.keySet().retainAll(present);
        GIVEN_UP.retainAll(present);
        REACH.keySet().removeIf(key -> !present.contains(key.record()));
    }

    /**
     * Each player's place is kept since the tick they last moved a block: a player who moves on keeps a new place each time.
     */
    private static void trackStillness(MinecraftServer server, long now) {
        Set<UUID> online = new HashSet<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            online.add(player.getUUID());
            STILL.compute(player.getUUID(), (id, still) -> still == null || player.position().distanceTo(still.at()) >= MOVED_BLOCKS
                    ? new Still(player.position(), now) : still);
        }
        STILL.keySet().retainAll(online);
    }

    /**
     * Ends the runs and the waiting times: the server stopped, and the next world starts with none.
     */
    public static void onServerStopped(ServerStoppedEvent event) {
        RUNS.clear();
        BY_GOLEM.clear();
        GIVEN_UP.clear();
        WAITING_SINCE.clear();
        NO_COURIER_SINCE.clear();
        RELEASES.clear();
        STILL.clear();
        REACH.clear();
    }

    /**
     * The safe spot for a double: a ring of blocks two to four blocks from the player, with a solid floor, two free blocks of air, no liquid, and in the
     * player's view. The nearest ring first.
     *
     * @return the block the double stands on, empty if no block of the rings is safe
     */
    public static Optional<BlockPos> safeSpot(ServerLevel level, ServerPlayer player) {
        BlockPos centre = player.blockPosition();
        Vec3 eye = player.getEyePosition();
        for (int ring = SAFE_MIN_BLOCKS; ring <= SAFE_MAX_BLOCKS; ring++) {
            // The heights nearest the player's first, so a stair's lower ground is found, and a jump's is not missed
            for (int dy : HEIGHTS) {
                Optional<BlockPos> best = Optional.empty();
                double bestDeviation = Double.MAX_VALUE;
                for (int dx = -ring; dx <= ring; dx++) {
                    for (int dz = -ring; dz <= ring; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                            continue;
                        }

                        BlockPos pos = centre.offset(dx, dy, dz);
                        double angle = angleFromView(player, pos);
                        if (angle < SIDE_MIN_DEGREES || !isSafe(level, player, pos, eye)) {
                            // In the line of the view, or not safe ground: the double stands at the side
                            continue;
                        }

                        double deviation = Math.abs(angle - SIDE_DEGREES);
                        if (deviation < bestDeviation) {
                            bestDeviation = deviation;
                            best = Optional.of(pos);
                        }
                    }
                }

                if (best.isPresent()) {
                    return best;
                }
            }
        }
        return Optional.empty();
    }

    /**
     * @return the angle in degrees between the player's horizontal view and the direction of the position from the player; 90 when the player looks
     * straight up or down, so every position is at the side
     */
    private static double angleFromView(ServerPlayer player, BlockPos pos) {
        Vec3 look = player.getLookAngle();
        double lookLength = Math.hypot(look.x, look.z);
        double dx = pos.getX() + 0.5 - player.getX();
        double dz = pos.getZ() + 0.5 - player.getZ();
        double toLength = Math.hypot(dx, dz);
        if (lookLength < 1e-6 || toLength < 1e-6) {
            return 90.0;
        }

        double cos = (look.x * dx + look.z * dz) / (lookLength * toLength);
        return Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, cos))));
    }

    /**
     * @return whether the block would hurt, or is odd to stand on: magma, a campfire, a cactus, powder snow, fire, a portal, a pressure plate, a tripwire
     */
    static boolean harmful(BlockState state) {
        Block block = state.getBlock();
        return block instanceof MagmaBlock || block instanceof CampfireBlock || block instanceof CactusBlock || block instanceof PowderSnowBlock
                || block instanceof BaseFireBlock || block instanceof NetherPortalBlock || block instanceof EndPortalBlock
                || block instanceof EndGatewayBlock || block instanceof BasePressurePlateBlock || block instanceof TripWireBlock;
    }

    private static boolean isSafe(ServerLevel level, ServerPlayer player, BlockPos pos, Vec3 eye) {
        if (!level.isLoaded(pos) || !level.isInsideBuildHeight(pos.getY()) || !level.isInsideBuildHeight(pos.getY() + 1)) {
            return false;
        }

        BlockPos below = pos.below();
        BlockState ground = level.getBlockState(below);
        if (!ground.isSolid() || !level.getFluidState(below).isEmpty() || harmful(ground)) {
            return false;
        }

        BlockPos above = pos.above();
        if (!level.getBlockState(pos).isAir() || !level.getBlockState(above).isAir()) {
            return false;
        }

        if (!level.getFluidState(pos).isEmpty() || !level.getFluidState(above).isEmpty()) {
            return false;
        }

        // In view: the head of the double is seen from the player's eyes, not behind a wall
        HitResult hit = level.clip(new ClipContext(eye, Vec3.atCenterOf(above), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS;
    }

    /**
     * @return the first item of the record: the one a double shows between its hands while it hands the record over
     */
    private static ItemStack handedOf(DeliveryRecord record) {
        return record.stacks().isEmpty() ? ItemStack.EMPTY : record.stacks().get(0);
    }

    private static Optional<CourierDouble> spawnDouble(ServerLevel level, GolemEntity golem, BlockPos spot, ItemStack handed) {
        CourierDouble courier = EntityTypeRegistry.COURIER_DOUBLE.get().create(level, EntitySpawnReason.TRIGGERED);
        if (courier == null) {
            return Optional.empty();
        }

        courier.setSpec(golem.getSpec());
        // The golem's max health includes its axiom bonuses, which the double does not get: the base value is the golem's whole max
        courier.getAttribute(Attributes.MAX_HEALTH).setBaseValue(golem.getMaxHealth());
        courier.setHealth(golem.getHealth());
        courier.setBackItem(golem.getBackItem());
        courier.setTool(golem.isHeldTool(golem.getHandItem()) ? golem.getHandItem() : ItemStack.EMPTY);
        courier.setCarried(handed);
        if (golem.hasCustomName()) {
            courier.setCustomName(golem.getCustomName());
            courier.setCustomNameVisible(true);
        }
        courier.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        if (!level.addFreshEntity(courier)) {
            return Optional.empty();
        }

        puff(courier);
        return Optional.of(courier);
    }

    /**
     * A small puff of smoke at the feet of the double where it appears or leaves, so the golem's coming and going is seen. Small and low, so it does not
     * cover the double the player is looking at.
     */
    private static void puff(Entity at) {
        if (at.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.POOF, at.getX(), at.getY() + 0.1, at.getZ(), 4, 0.12, 0.05, 0.12, 0.01);
        }
    }

    private static void step(MinecraftServer server, Workshops data, Run run, long now) {
        if (run.phase == Phase.LEAVE) {
            // The items are given and the record is gone: the double's stay is all that is left of the run
            stepLeave(run, now);
            return;
        }

        Optional<DeliveryRecord> found = data.record(run.record);
        if (found.isEmpty() || found.get().stage() != DeliveryRecord.Stage.ON_THE_WAY || !found.get().courier().equals(Optional.of(run.golem))) {
            // The record is gone or no longer on its way: the take at a board ended the run, there is nothing to put back
            end(run);
            return;
        }

        Optional<Workshop> workshop = data.get(run.workshop);
        ServerLevel level = workshop.map(found2 -> CraftableCounts.levelOf(server, found2)).orElse(null);
        // The workshop's level is where its board is, and the golem is in that level while it is loaded
        Entity entity = level == null ? null : level.getEntity(run.golem);
        if (!(entity instanceof GolemEntity golem) || !golem.isAlive() || golem.isRemoved()
                || golem.getJob().filter(job -> job instanceof CraftingJob).isEmpty()) {
            // The golem died, was picked up, unloaded, or took another job: its record waits again, and another golem may go
            release(data, run);
            return;
        }

        ServerPlayer player = server.getPlayerList().getPlayer(run.player);
        if (player == null || player != run.playerObject || !player.isAlive() || player.isSpectator() || player.level() != level
                || now - run.started > RUN_LIMIT_TICKS) {
            // The player logged out, died, changed dimension, or the run took too long: the record falls back to pickup for this session
            giveUp(data, run);
            return;
        }

        if (!level.isLoaded(player.blockPosition())) {
            // The player's chunk is not loaded, a teleport may load it a tick later: that is a try lost, not a give up
            release(data, run);
            return;
        }

        if (run.far) {
            stepFar(data, run, golem, player, level, now);
            return;
        }

        if (run.phase == Phase.WALK) {
            double distance = golem.distanceTo(player);
            if (distance > NEAR_BLOCKS) {
                // The player moved away on the way: the record waits again
                release(data, run);
                return;
            }

            golem.getLookControl().setLookAt(player);
            if (distance < run.bestDistance - PROGRESS_BLOCKS) {
                run.bestDistance = distance;
                run.progressAt = now;
            }

            if (distance <= HAND_BLOCKS) {
                hand(data, run, golem, player, level, now, golem.blockPosition());
            } else if (now - run.progressAt >= STUCK_TICKS && stillFor(player, now)) {
                // The walk is stuck, no path or no progress: the golem's double takes the order instead of waiting out the run
                toDouble(data, run, golem, player, level, now);
            } else if ((now - run.started) % REPATH_TICKS == 0 || golem.getNavigation().isDone()) {
                golem.getNavigation().moveTo(player, WALK_SPEED);
            }
        } else {
            golem.getLookControl().setLookAt(player);
            if (now - run.phaseStart >= ROOM_WAIT_TICKS) {
                hand(data, run, golem, player, level, now, golem.blockPosition());
            }
        }
    }

    /**
     * A far run: the hidden golem's double stands at the player's side, gives the items, and is gone with the run. The double stands ten seconds at most.
     */
    private static void stepFar(Workshops data, Run run, GolemEntity golem, ServerPlayer player, ServerLevel level, long now) {
        Optional<CourierDouble> courier = doubleOf(level, run);
        if (courier.isEmpty()) {
            // The double is gone, unloaded or removed: the record waits again
            release(data, run);
            return;
        }

        CourierDouble double_ = courier.get();
        if (double_.distanceTo(player) > DOUBLE_REACH_BLOCKS) {
            // The player walked off from the double: the record waits again
            release(data, run);
            return;
        }

        if (now - run.doubleSince >= DOUBLE_LIFE_TICKS) {
            giveUp(data, run);
            return;
        }

        double_.getLookControl().setLookAt(player);
        if (run.phase == Phase.APPEAR) {
            if (now - run.phaseStart >= APPEAR_TICKS) {
                hand(data, run, golem, player, level, now, double_.blockPosition());
            }
        } else if (now - run.phaseStart >= ROOM_WAIT_TICKS) {
            hand(data, run, golem, player, level, now, double_.blockPosition());
        }
    }

    /**
     * The far double after its hand over: it stands {@link #LEAVE_TICKS} with empty hands, then the run ends and the golem shows again. A double that is
     * gone before then ends the run at once.
     */
    private static void stepLeave(Run run, long now) {
        if (now - run.phaseStart >= LEAVE_TICKS || doubleOf(run.level, run).isEmpty()) {
            end(run);
        }
    }

    /**
     * A walk that is stuck becomes a far run: the golem goes hidden, and its double stands at a safe spot by the player, for the rest of the run. With no
     * safe spot the record waits again.
     */
    private static void toDouble(Workshops data, Run run, GolemEntity golem, ServerPlayer player, ServerLevel level, long now) {
        ItemStack handed = data.record(run.record).map(Couriers::handedOf).orElse(ItemStack.EMPTY);
        Optional<CourierDouble> courier = safeSpot(level, player).flatMap(pos -> spawnDouble(level, golem, pos, handed));
        if (courier.isEmpty()) {
            release(data, run);
            return;
        }

        golem.getNavigation().stop();
        golem.setCourierHidden(true);
        run.courier = courier.get().getUUID();
        run.far = true;
        run.phase = Phase.APPEAR;
        run.phaseStart = now;
        run.doubleSince = now;
    }

    private static Optional<CourierDouble> doubleOf(ServerLevel level, Run run) {
        if (run.courier == null) {
            return Optional.empty();
        }

        Entity entity = level.getEntity(run.courier);
        return entity instanceof CourierDouble courier && !courier.isRemoved() ? Optional.of(courier) : Optional.empty();
    }

    /**
     * The golem hands the record's items over, as many as the player's inventory takes. What is left waits for the retry, and after the retry it falls
     * back to pickup.
     *
     * @param near where the hand over happens: the golem's block when walking, the double's block when far
     */
    private static void hand(Workshops data, Run run, GolemEntity golem, ServerPlayer player, ServerLevel level, long now, BlockPos near) {
        golem.swingWorkArm();
        // A far hand over: the double reaches out its hand, as the golem does when it walks there
        doubleOf(level, run).ifPresent(courier -> courier.triggerAnim(GolemAnimations.WORK_CONTROLLER, GolemAnimations.REACH));
        level.playSound(null, near, SoundRegistry.GOLEM_PICKUP_ITEM.get(), SoundSource.NEUTRAL, 1.0F, 1.0F);
        int before = data.record(run.record).map(DeliveryRecord::count).orElse(0);
        DeliveryRecords.Result result = DeliveryRecords.handOver(level, player, run.record);
        // What this try handed over, for the message of a give-up: the record keeps the rest, or is gone with all of it
        DeliveryRecords.noteHandedOver(run.record, before - data.record(run.record).map(DeliveryRecord::count).orElse(0));
        switch (result) {
            case GIVEN_ALL -> {
                if (run.far) {
                    // A far double stays with empty hands for LEAVE_TICKS, so the player sees it after the items are given
                    doubleOf(level, run).ifPresent(courier -> courier.setCarried(ItemStack.EMPTY));
                    run.phase = Phase.LEAVE;
                    run.phaseStart = now;
                } else {
                    end(run);
                }
            }
            case GONE -> end(run);
            case GIVEN_PART, NOTHING_FITS -> {
                if (run.phase == Phase.WAIT_ROOM) {
                    giveUp(data, run);
                } else {
                    run.phase = Phase.WAIT_ROOM;
                    run.phaseStart = now;
                }
            }
            default -> giveUp(data, run);
        }
    }

    /**
     * Ends the run and puts its record back to waiting, so another golem may claim it.
     */
    private static void release(Workshops data, Run run) {
        data.record(run.record).ifPresent(record -> data.putRecord(record.released()));
        if (RELEASES.merge(run.record, 1, Integer::sum) >= MAX_TRIES) {
            // Three runs released: the player moves on, or the courier keeps failing. The record is given up for pickup
            GIVEN_UP.add(run.record);
        }
        end(run);
    }

    /**
     * Ends the run and puts its record back to waiting, for pickup: no courier is sent for it again this session.
     */
    private static void giveUp(Workshops data, Run run) {
        GIVEN_UP.add(run.record);
        release(data, run);
    }

    /**
     * Ends the run: the golem is no longer on it, and a hidden golem shows again, and its double is gone.
     */
    private static void end(Run run) {
        RUNS.remove(run.record);
        BY_GOLEM.remove(run.golem);
        if (run.far) {
            if (run.level.getEntity(run.golem) instanceof GolemEntity golem) {
                golem.setCourierHidden(false);
            }

            if (run.courier != null && run.level.getEntity(run.courier) instanceof CourierDouble courier) {
                puff(courier);
                courier.discard();
            }
        }
    }
}
