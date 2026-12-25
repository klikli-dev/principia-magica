// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftingJob;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.pathfinder.Path;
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
 * of its workshop, see {@link #claim}; the golem walks to the player and hands the items over, see {@link DeliveryRecords#handOver}.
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
     * The most blocks between a golem and its player for the golem to walk to the player.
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

    /** How often the walk is planned again, in ticks, while the golem is not yet at the player. */
    private static final int REPATH_TICKS = 10;

    private static final double WALK_SPEED = 1.0;

    /**
     * Where a run is. Walking brings the golem to the player; waiting holds the golem at the player while the inventory has no room.
     */
    private enum Phase {
        WALK,
        WAIT_ROOM
    }

    /**
     * One record on its way: the golem that carries it, the player it is for, and when the run began.
     */
    private static final class Run {
        private final UUID record;
        private final UUID workshop;
        private final UUID golem;
        private final UUID player;
        private final long started;
        private Phase phase = Phase.WALK;
        private long phaseStart;

        private Run(UUID record, UUID workshop, UUID golem, UUID player, long started) {
            this.record = record;
            this.workshop = workshop;
            this.golem = golem;
            this.player = player;
            this.started = started;
            this.phaseStart = started;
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

    private Couriers() {
    }

    /**
     * @return whether the golem is on a run: it takes no job while it is
     */
    public static boolean busy(GolemEntity golem) {
        return BY_GOLEM.containsKey(golem.getUUID());
    }

    /**
     * The one check of whether a player can receive items from a courier now. Extend here for more ways to be away.
     *
     * @return true if the player is alive, in the level, and in a loaded chunk
     */
    public static boolean reachable(ServerLevel level, ServerPlayer player) {
        return player.isAlive() && player.level() == level && level.isLoaded(player.blockPosition());
    }

    /**
     * Whether a complete record of a workshop is kept for a courier rather than emptied into the pickup chest: a courier may come for it now.
     */
    public static boolean keepsForCourier(ServerLevel level, Workshop workshop, DeliveryRecord record) {
        if (record.stage() != DeliveryRecord.Stage.WAITING_PICKUP || GIVEN_UP.contains(record.id())) {
            return false;
        }

        // A player beyond the walk, with no golem near enough to walk to them, gets no courier: the chest takes the record
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(record.player());
        return player != null && reachable(level, player)
                && OrderAccounting.craftingGolems(level, workshop).stream().anyMatch(golem -> golem.distanceTo(player) <= NEAR_BLOCKS);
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
        if (workshop.isEmpty()) {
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

            Path path = golem.getNavigation().createPath(player, 0);
            if (golem.distanceTo(player) > NEAR_BLOCKS || path == null || !path.canReach()) {
                continue;
            }

            data.putRecord(record.onTheWay(golem.getUUID()));
            Run run = new Run(record.id(), workshop.get().id(), golem.getUUID(), record.player(), now);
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
        GIVEN_UP.retainAll(present);
    }

    /**
     * Ends the runs and the waiting times: the server stopped, and the next world starts with none.
     */
    public static void onServerStopped(ServerStoppedEvent event) {
        RUNS.clear();
        BY_GOLEM.clear();
        GIVEN_UP.clear();
        WAITING_SINCE.clear();
    }

    private static void step(MinecraftServer server, Workshops data, Run run, long now) {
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
        if (player == null || !reachable(level, player) || now - run.started > RUN_LIMIT_TICKS) {
            // The player logged out, died, changed dimension, or their chunk unloaded, or the run took too long: the record falls back to pickup
            giveUp(data, run);
            return;
        }

        if (run.phase == Phase.WALK) {
            if (golem.distanceTo(player) > NEAR_BLOCKS) {
                // The player moved away on the way: the record waits again
                release(data, run);
                return;
            }

            golem.getLookControl().setLookAt(player);
            if (golem.distanceTo(player) <= HAND_BLOCKS) {
                hand(data, run, golem, player, level, now);
            } else if ((now - run.started) % REPATH_TICKS == 0 || golem.getNavigation().isDone()) {
                golem.getNavigation().moveTo(player, WALK_SPEED);
            }
        } else {
            golem.getLookControl().setLookAt(player);
            if (now - run.phaseStart >= ROOM_WAIT_TICKS) {
                hand(data, run, golem, player, level, now);
            }
        }
    }

    /**
     * The golem hands the record's items over, as many as the player's inventory takes. What is left waits for the retry, and after the retry it falls
     * back to pickup.
     */
    private static void hand(Workshops data, Run run, GolemEntity golem, ServerPlayer player, ServerLevel level, long now) {
        golem.swingWorkArm();
        level.playSound(null, golem.blockPosition(), SoundRegistry.GOLEM_PICKUP_ITEM.get(), SoundSource.NEUTRAL, 1.0F, 1.0F);
        switch (DeliveryRecords.handOver(level, player, run.record)) {
            case GIVEN_ALL, GONE -> end(run);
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
        end(run);
    }

    /**
     * Ends the run and puts its record back to waiting, for pickup: no courier is sent for it again this session.
     */
    private static void giveUp(Workshops data, Run run) {
        GIVEN_UP.add(run.record);
        release(data, run);
    }

    private static void end(Run run) {
        RUNS.remove(run.record);
        BY_GOLEM.remove(run.golem);
    }
}
