// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.Config;
import com.klikli_dev.principiamagica.content.Plurals;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Tells the player who placed an order when it is done, or when it is stuck, see {@link Tracker}. The message goes to that player only: in chat if they
 * are online, and as one summed line at their next login if they were not, see {@link Workshops.Digest}. A stuck order is reported once per state, and
 * only once the state has held for {@link #HOLD_TICKS}, so a state that passes at once does not report. Standing stock orders never report: they are not
 * orders of the workshop's list, see {@link WorkshopStock}. An asleep workshop reports nothing, its states are not known, see {@link WorkshopSleep}.
 * <p>
 * Off when the {@link Config#ORDER_MESSAGES} switch is off.
 */
public final class OrderMessages {

    private static final String AWAY = "message.principiamagica.workshop.notice.away";
    private static final String AWAY_DONE = "message.principiamagica.workshop.notice.away_done";
    private static final String AWAY_STUCK = "message.principiamagica.workshop.notice.away_stuck";
    private static final String AWAY_PICKUP = "message.principiamagica.workshop.notice.away_pickup";
    private static final String AWAY_GAVE_UP_BOARD = "message.principiamagica.workshop.notice.away_gave_up_board";
    private static final String AWAY_GAVE_UP_CHEST = "message.principiamagica.workshop.notice.away_gave_up_chest";
    private static final String AWAY_GAVE_UP_BOTH = "message.principiamagica.workshop.notice.away_gave_up_both";

    /**
     * How long a state must hold before a stuck order reports it: thirty seconds.
     */
    public static final long HOLD_TICKS = 600L;

    /**
     * How often the orders are checked: every five seconds. Each check evaluates the open orders, so it is not every tick.
     */
    public static final int CHECK_TICKS = 100;

    /**
     * Whether a workshop's orders are checked at the game tick. Each workshop has its own offset within the period, so the checks of the workshops are
     * spread over the period, and a server with many workshops does not evaluate them all in one tick.
     *
     * @param tick     the game tick
     * @param workshop the workshop
     * @return whether the workshop is checked at the tick: once in each period of {@link #CHECK_TICKS}
     */
    public static boolean dueAt(long tick, UUID workshop) {
        long offset = Math.floorMod(workshop.hashCode(), CHECK_TICKS);
        return Math.floorMod(tick + offset, (long) CHECK_TICKS) == 0;
    }

    /**
     * The largest count a digest keeps for one kind of message. Bounds the saved form.
     */
    public static final int MAX_COUNT = 999;

    private OrderMessages() {
    }

    /**
     * What a message says: an order is done, or it is stuck in a state.
     */
    public enum Kind {
        /** The order is done, and its items go to the pickup chest or wait at a board, see {@link Event#pickup}. */
        DONE,
        /**
         * An order to the player is done and a golem brings the items: they are promised to a courier, see {@link DeliveryRecords#promiseCourier}.
         */
        COURIER,
        /**
         * A promised order whose courier gave up: the items went to the pickup chest, or some of them wait at an order board, or both. Told once, with
         * where they are, see {@link #gaveUp}.
         */
        GAVE_UP,
        STUCK,
        /** The items of a complete delivery record wait for the player: they are not in the pickup chest, see {@link DeliveryRecords}. */
        PICKUP,
        /** An order was stopped because its machine took longer than the tablet's time limit, see {@link #interrupted}. */
        INTERRUPTED
    }

    /**
     * One message to send.
     *
     * @param kind   what happened
     * @param placer the player who placed the order, who alone gets the message
     * @param order  the order's id, or the record's id for a pickup
     * @param result the item, a stack of one
     * @param amount how many the order asks for, or how many items wait in the record for a pickup
     * @param state  the state it is stuck in, or {@link OrderAccounting.State#FINISHED} for a done or interrupted order
     * @param missing for a wait for ingredients, the first ingredient the workshop lacks, a stack of one; for an interruption, the machine item
     * @param missingAmount how many of {@code missing} are lacking; for an interruption, the time limit in seconds
     * @param toPlayer whether the order is one to the player, whose items are in a delivery record
     * @param pickup   for an order to the player that is done, the pickup chest its items go to; empty if they wait at the order boards
     * @param waiting  for a give-up, how many of the items still wait in the record at an order board; zero otherwise
     */
    public record Event(Kind kind, UUID placer, UUID order, ItemStack result, int amount, OrderAccounting.State state, ItemStack missing,
                        int missingAmount, boolean toPlayer, Optional<BlockPos> pickup, int waiting, int given, boolean full) {

        /** An event without a full inventory, the common case. */
        public Event(Kind kind, UUID placer, UUID order, ItemStack result, int amount, OrderAccounting.State state, ItemStack missing,
                     int missingAmount, boolean toPlayer, Optional<BlockPos> pickup, int waiting, int given) {
            this(kind, placer, order, result, amount, state, missing, missingAmount, toPlayer, pickup, waiting, given, false);
        }
    }

    /**
     * An open order and its state now, as the check sees it.
     *
     * @param order         the order
     * @param state         its state now
     * @param missing       for a wait for ingredients, the first ingredient the workshop lacks, a stack of one; empty otherwise
     * @param missingAmount how many of {@code missing} are lacking
     */
    public record Seen(Order order, OrderAccounting.State state, ItemStack missing, int missingAmount) {
        public Seen(Order order, OrderAccounting.State state) {
            this(order, state, ItemStack.EMPTY, 0);
        }
    }

    /**
     * @return whether a state means the order is stuck, and its report is due once the state held: it needs the player, or it waits for an ingredient
     * the workshop lacks, rather than for a golem, a machine or a free slot that comes by itself
     */
    public static boolean stuck(OrderAccounting.State state) {
        return switch (state) {
            case NO_GOLEM, NO_STORAGE, NO_RECIPE, NO_TARGET, NO_ACCEPTOR, UNREACHABLE, NO_ROOM, NO_MACHINE,
                 WAITING_INGREDIENTS, UNREACHABLE_MAT, UNREACHABLE_MACHINE, UNREACHABLE_ARCHIVE, UNREACHABLE_CONTAINER, NEEDS_MAT,
                 NEEDS_ARCHIVE, WAITING_ARCHIVE_SPACE, PLAN_TOO_LARGE -> true;
            default -> false;
        };
    }

    /**
     * What one order was seen to be doing, kept between the checks.
     *
     * @param state    the state it was last seen in
     * @param since    the game time it entered the state
     * @param reported the stuck states a message was already sent for, for this order, whatever the order went through since
     * @param placer   the player who placed it
     * @param result   the item
     * @param amount   how many it asks for
     */
    private record Track(OrderAccounting.State state, long since, EnumSet<OrderAccounting.State> reported, UUID placer, ItemStack result, int amount) {
    }

    /**
     * The checks' memory and their rules, without the world: given what each open order is in now, it says what to send. Kept per workshop, so a
     * workshop that is not checked keeps its orders.
     */
    public static final class Tracker {
        private final Map<UUID, Map<UUID, Track>> tracks = new HashMap<>();

        /**
         * Observes one workshop: its open orders in their states now. A stuck order reports once its state held for {@link #HOLD_TICKS}. An order that
         * leaves the open list is forgotten here: a finished one is reported where it finishes, see {@link Workshops#drainFinished}, so only a cancel is
         * left to notice, and that is silent.
         *
         * @param now      the game time
         * @param workshop the workshop
         * @param open     its open orders that were placed by a player, with their states
         * @return the messages to send, in order
         */
        public List<Event> observe(long now, UUID workshop, List<Seen> open) {
            Map<UUID, Track> known = this.tracks.computeIfAbsent(workshop, id -> new HashMap<>());
            List<Event> events = new ArrayList<>();
            Set<UUID> stillOpen = new HashSet<>();

            for (Seen seen : open) {
                Order order = seen.order();
                if (order.placedBy().isEmpty()) {
                    continue;
                }

                stillOpen.add(order.id());
                Track track = known.get(order.id());
                if (track == null) {
                    track = new Track(seen.state(), now, EnumSet.noneOf(OrderAccounting.State.class), order.placedBy().get(), order.result(), order.amount());
                } else if (track.state() != seen.state()) {
                    // The states already reported stay reported: a state that comes back is not told again for this order
                    track = new Track(seen.state(), now, track.reported(), track.placer(), track.result(), track.amount());
                }
                if (stuck(track.state()) && now - track.since() >= HOLD_TICKS && track.reported().add(track.state())) {
                    events.add(new Event(Kind.STUCK, track.placer(), order.id(), track.result(), track.amount(), track.state(), seen.missing(),
                            seen.missingAmount(), false, Optional.empty(), 0, 0));
                }
                known.put(order.id(), track);
            }

            known.keySet().retainAll(stillOpen);
            return events;
        }

        /**
         * Forgets the workshops that are gone, so their orders are not kept.
         *
         * @param present the ids of the workshops that exist
         */
        public void retain(Set<UUID> present) {
            this.tracks.keySet().retainAll(present);
        }

        /**
         * @return how many orders are tracked in the workshop, for the tests
         */
        public int tracked(UUID workshop) {
            return this.tracks.getOrDefault(workshop, Map.of()).size();
        }
    }

    private static final Tracker TRACKER = new Tracker();

    /**
     * The server tick hook: every {@link #CHECK_TICKS}, each loaded workshop's open orders are checked and the messages they give are sent.
     */
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        boolean enabled = Config.ORDER_MESSAGES.get();
        // A finished order is told at once, every tick, from the queue the workshop filled where it finished
        for (Workshops.Finished finished : Workshops.of(server.overworld()).drainFinished()) {
            if (enabled) {
                deliver(server, done(server, finished));
            }
        }

        if (!enabled) {
            return;
        }

        List<Workshop> workshops = Workshops.of(server.overworld()).all();
        TRACKER.retain(workshops.stream().map(Workshop::id).collect(Collectors.toUnmodifiableSet()));
        for (Workshop workshop : workshops) {
            if (!dueAt(server.getTickCount(), workshop.id())) {
                continue;
            }

            ServerLevel level = CraftableCounts.levelOf(server, workshop);
            if (level == null || WorkshopSleep.asleep(level, workshop)) {
                // Not loaded: the states are not known, so nothing is said, and what was tracked is kept
                continue;
            }

            WorkshopLookups lookups = new WorkshopLookups(level);
            List<Seen> open = workshop.orders().stream().limit(WorkshopSnapshot.MAX_ACTIVE).map(order -> seen(lookups, workshop, order)).toList();
            for (Event message : TRACKER.observe(level.getGameTime(), workshop.id(), open)) {
                deliver(server, message);
            }
        }
    }

    /**
     * An open order with its state now, and for a wait for ingredients the first ingredient the workshop lacks.
     */
    private static Seen seen(WorkshopLookups lookups, Workshop workshop, Order order) {
        OrderAccounting.State state = OrderAccounting.stateOf(lookups, workshop, order);
        if (state != OrderAccounting.State.WAITING_INGREDIENTS) {
            return new Seen(order, state);
        }

        var missing = OrderAccounting.shortage(lookups, workshop, order);
        if (missing.isEmpty()) {
            return new Seen(order, state);
        }
        return new Seen(order, state, missing.get(0).example().copyWithCount(1), missing.get(0).missing());
    }

    /** The most interruption notices a player's offline digest keeps; the oldest is dropped first. */
    public static final int MAX_INTERRUPTIONS = 16;

    /**
     * One interrupted order waiting in a player's offline digest, so the player gets the same notice on login.
     */
    public record Interruption(ItemStack result, ItemStack machine, int seconds) {
        public static final Codec<Interruption> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ItemStack.CODEC.fieldOf("result").forGetter(Interruption::result),
                ItemStack.CODEC.fieldOf("machine").forGetter(Interruption::machine),
                Codec.intRange(0, MachineRecipe.MAX_TIME_LIMIT).fieldOf("seconds").forGetter(Interruption::seconds)
        ).apply(instance, Interruption::new));
    }

    /**
     * The most records whose pickup notices are counted. Bounds the memory; the oldest is dropped first.
     */
    public static final int MAX_PICKUP_NOTICES = 256;

    /** How many interruption notices were sent for each order, for the tests: once per interrupted order. */
    private static final Map<UUID, Integer> INTERRUPTION_NOTICES = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, Integer> eldest) {
            return this.size() > MAX_PICKUP_NOTICES;
        }
    };

    /**
     * @return how many interruption notices were sent for the order, for the tests
     */
    public static int interruptionNoticesOf(UUID order) {
        return INTERRUPTION_NOTICES.getOrDefault(order, 0);
    }

    /**
     * The event of an order stopped by a machine's time limit: the item, the machine and the limit in seconds.
     */
    public static Event interruptionEvent(Order order, ItemStack machine, int seconds) {
        UUID placer = order.placedBy().orElse(UUID.randomUUID());
        return new Event(Kind.INTERRUPTED, placer, order.id(), order.result(), order.amount(), OrderAccounting.State.FINISHED, machine, seconds,
                order.toPlayer(), Optional.empty(), 0, 0);
    }

    /**
     * Tells the order's player once, through the existing notices, that the order was stopped because its machine took longer than the time limit.
     */
    public static void interrupted(MinecraftServer server, Order order, ItemStack machine, int seconds) {
        if (!Config.ORDER_MESSAGES.get() || order.placedBy().isEmpty()) {
            return;
        }

        INTERRUPTION_NOTICES.merge(order.id(), 1, Integer::sum);
        deliver(server, interruptionEvent(order, machine, seconds));
    }

    /** How many pickup notices each record was sent, for the tests: a notice is sent once per record, and never when the chest took everything. */
    private static final Map<UUID, Integer> PICKUP_NOTICES = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, Integer> eldest) {
            return this.size() > MAX_PICKUP_NOTICES;
        }
    };

    /**
     * @return how many pickup notices were sent for the record, for the tests
     */
    public static int pickupNoticesOf(UUID record) {
        return PICKUP_NOTICES.getOrDefault(record, 0);
    }

    /** How many give-up notices were sent for each record, for the tests: once per record, see {@link #gaveUp}. */
    private static final Map<UUID, Integer> GIVE_UP_NOTICES = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, Integer> eldest) {
            return this.size() > MAX_PICKUP_NOTICES;
        }
    };

    /**
     * @return how many give-up notices were sent for the record, for the tests
     */
    public static int giveUpNoticesOf(UUID record) {
        return GIVE_UP_NOTICES.getOrDefault(record, 0);
    }

    /**
     * The message of a finished order: a golem brings it when a courier is promised for the items, else the items go to the pickup chest or wait at a
     * board, as the workshop says. The promise is made here, once, when the order finishes, see {@link DeliveryRecords#promiseCourier}.
     */
    private static Event done(MinecraftServer server, Workshops.Finished finished) {
        Order order = finished.order();
        UUID placer = order.placedBy().orElseThrow();
        Optional<Workshop> workshop = Workshops.of(server.overworld()).get(finished.workshop());
        if (order.toPlayer() && workshop.isPresent()) {
            ServerLevel level = CraftableCounts.levelOf(server, workshop.get());
            if (level != null && DeliveryRecords.promiseCourier(level, workshop.get(), placer)) {
                return new Event(Kind.COURIER, placer, order.id(), order.result(), order.amount(), OrderAccounting.State.FINISHED, ItemStack.EMPTY, 0,
                        true, Optional.empty(), 0, 0);
            }
        }

        Optional<BlockPos> pickup = order.toPlayer() ? workshop.map(DeliveryRecords::pickupOf).orElse(Optional.empty()) : Optional.empty();
        return new Event(Kind.DONE, placer, order.id(), order.result(), order.amount(), OrderAccounting.State.FINISHED, ItemStack.EMPTY, 0,
                order.toPlayer(), pickup, 0, 0);
    }

    /**
     * Tells the player of a promised order whose courier gave up where the items are: in the pickup chest, waiting at an order board, or both, in one
     * message. Sent once per record, see {@link DeliveryRecords#emptyIntoPickup}.
     *
     * @param server the server
     * @param gaveUp the record, with where its items went
     */
    public static void gaveUp(MinecraftServer server, DeliveryRecords.GaveUp gaveUp) {
        if (!Config.ORDER_MESSAGES.get()) {
            return;
        }

        GIVE_UP_NOTICES.merge(gaveUp.record(), 1, Integer::sum);
        deliver(server, new Event(Kind.GAVE_UP, gaveUp.player(), gaveUp.record(), gaveUp.item(), gaveUp.total(), OrderAccounting.State.FINISHED,
                ItemStack.EMPTY, 0, true, gaveUp.chest(), gaveUp.waiting(), gaveUp.given(), gaveUp.full()));
    }

    /**
     * Tells the player of a complete delivery record that its items wait for them, see {@link DeliveryRecords}. The caller sends it once per record,
     * and only when the pickup chest did not take everything.
     *
     * @param server the server
     * @param record the record, with the items that still wait in it
     */
    public static void pickupWaiting(MinecraftServer server, DeliveryRecord record) {
        if (!Config.ORDER_MESSAGES.get() || record.stacks().isEmpty()) {
            return;
        }

        PICKUP_NOTICES.merge(record.id(), 1, Integer::sum);
        ItemStack first = record.stacks().get(0).copyWithCount(1);
        deliver(server, new Event(Kind.PICKUP, record.player(), record.id(), first, record.count(), OrderAccounting.State.WAITING_PICKUP,
                ItemStack.EMPTY, 0, true, Optional.empty(), 0, 0));
    }

    /**
     * Sends a message to the player who placed the order: in chat when they are online, and into their digest when they are not.
     */
    private static void deliver(MinecraftServer server, Event message) {
        ServerPlayer player = server.getPlayerList().getPlayer(message.placer());
        if (player != null) {
            player.sendSystemMessage(text(message));
            return;
        }

        Workshops data = Workshops.of(server.overworld());
        if (message.kind() == Kind.INTERRUPTED) {
            data.addInterruption(message.placer(), new Interruption(message.result(), message.missing(), message.missingAmount()));
            return;
        }
        boolean done = message.kind() == Kind.DONE || message.kind() == Kind.COURIER;
        boolean gaveUp = message.kind() == Kind.GAVE_UP;
        // A give-up whose items wait at a board counts as a record waiting for pickup too, so the digest names the board
        int pickup = message.kind() == Kind.PICKUP || gaveUp && message.waiting() > 0 ? 1 : 0;
        data.addDigest(message.placer(), done ? 1 : 0, message.kind() == Kind.STUCK ? 1 : 0, pickup, gaveUp ? 1 : 0,
                gaveUp ? message.pickup() : Optional.empty());
    }

    /**
     * The chat line of one interruption, also used for an interruption kept in the offline digest.
     */
    public static Component interruptionText(Interruption notice) {
        return Component.translatable("message.principiamagica.workshop.notice.interrupted", notice.result().getHoverName(),
                notice.machine().getHoverName(), notice.seconds());
    }

    /**
     * The chat line of one message: the item and the amount, and for a stuck order the state, in the words the order board uses.
     */
    public static Component text(Event message) {
        Component item = message.result().getHoverName();
        if (message.kind() == Kind.PICKUP) {
            return Component.translatable("message.principiamagica.workshop.notice.pickup", item, message.amount());
        }
        if (message.kind() == Kind.COURIER) {
            return Component.translatable("message.principiamagica.workshop.notice.done_courier", item, message.amount());
        }
        if (message.kind() == Kind.GAVE_UP) {
            Component text = giveUpText(message, item);
            return message.full() ? Component.translatable("message.principiamagica.workshop.notice.inventory_full", text) : text;
        }
        if (message.kind() == Kind.INTERRUPTED) {
            return interruptionText(new Interruption(message.result(), message.missing(), message.missingAmount()));
        }
        if (message.kind() == Kind.DONE && message.toPlayer()) {
            // The items of an order to the player wait in its record: say where they go, or that the player takes them at a board
            if (message.pickup().isPresent()) {
                BlockPos chest = message.pickup().get();
                return Component.translatable("message.principiamagica.workshop.notice.done_chest", item, message.amount(), chest.getX(), chest.getY(),
                        chest.getZ());
            }
            return Component.translatable("message.principiamagica.workshop.notice.done_board", item, message.amount());
        }
        if (message.kind() == Kind.DONE) {
            return Component.translatable("message.principiamagica.workshop.notice.done", item, message.amount());
        }
        if (message.state() == OrderAccounting.State.WAITING_INGREDIENTS && !message.missing().isEmpty()) {
            return Component.translatable("message.principiamagica.workshop.notice.missing", item, message.missing().getHoverName(), message.missingAmount());
        }
        return Component.translatable("message.principiamagica.workshop.notice.stuck", item, Component.translatable(OrderAccounting.reasonKey(message.state())));
    }

    /**
     * The chat line of a give-up: the chest the items went to, the board they wait at, or both in one line, see {@link #gaveUp}.
     */
    private static Component giveUpText(Event message, Component item) {
        // The amount is what the record still held, so the chest holds the rest of it that is not waiting at a board
        int inChest = message.pickup().isEmpty() ? 0 : message.amount() - message.waiting();
        if (message.given() > 0) {
            // Some went into the player's inventory on an earlier try: the message says so, and where the rest is
            if (message.pickup().isEmpty()) {
                return Component.translatable("message.principiamagica.workshop.notice.gave_up_given_board", item, message.given(), message.waiting());
            }
            BlockPos chest = message.pickup().get();
            if (message.waiting() == 0) {
                return Component.translatable("message.principiamagica.workshop.notice.gave_up_given_chest", item, message.given(), inChest,
                        chest.getX(), chest.getY(), chest.getZ());
            }
            return Component.translatable("message.principiamagica.workshop.notice.gave_up_given_both", item, message.given(), inChest, chest.getX(),
                    chest.getY(), chest.getZ(), message.waiting());
        }

        if (message.pickup().isEmpty()) {
            return Component.translatable("message.principiamagica.workshop.notice.gave_up_board", item, message.amount());
        }

        BlockPos chest = message.pickup().get();
        if (message.waiting() == 0) {
            return Component.translatable("message.principiamagica.workshop.notice.gave_up_chest", item, message.amount(), chest.getX(), chest.getY(),
                    chest.getZ());
        }
        return Component.translatable("message.principiamagica.workshop.notice.gave_up_both", item, message.amount(), inChest, chest.getX(),
                chest.getY(), chest.getZ(), message.waiting());
    }

    /**
     * The summed line of the give-ups a player missed while logged out, where their items are: the last chest they went to, and the board if any
     * waits for the player, as one line.
     */
    public static Component giveUpAway(Workshops.Digest missed) {
        if (missed.chest().isEmpty()) {
            return Plurals.of(AWAY_GAVE_UP_BOARD, missed.gaveUp());
        }

        BlockPos chest = missed.chest().get();
        if (missed.pickup() == 0) {
            return Plurals.of(AWAY_GAVE_UP_CHEST, missed.gaveUp(), chest.getX(), chest.getY(), chest.getZ());
        }
        return Plurals.of(AWAY_GAVE_UP_BOTH, missed.gaveUp(), chest.getX(), chest.getY(), chest.getZ());
    }

    /**
     * When a player logs in, the summed line of what they missed while logged out, if anything. The digest is taken, so it is told once.
     */
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!Config.ORDER_MESSAGES.get() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        Optional<Workshops.Digest> digest = Workshops.of(player.level().getServer().overworld()).takeDigest(player.getUUID());
        digest.ifPresent(missed -> missed.interrupted().forEach(notice -> player.sendSystemMessage(interruptionText(notice))));
        digest.filter(missed -> missed.done() > 0 || missed.stuck() > 0).ifPresent(missed -> player.sendSystemMessage(awayText(missed)));
        digest.filter(missed -> missed.gaveUp() > 0).ifPresent(missed -> player.sendSystemMessage(giveUpAway(missed)));
        // The records waiting at a board that a give-up names are told by that line, so the pickup line is for the others only
        digest.filter(missed -> missed.gaveUp() == 0 && missed.pickup() > 0).ifPresent(missed -> player.sendSystemMessage(awayPickupText(missed)));
    }

    /**
     * The summed line of what a player missed while logged out: the orders that finished, and the ones that got stuck, each counted in its own form.
     */
    public static Component awayText(Workshops.Digest missed) {
        return Component.translatable(AWAY, Plurals.of(AWAY_DONE, missed.done()), Plurals.of(AWAY_STUCK, missed.stuck()));
    }

    /**
     * The line of the records that wait for the player at an order board, when no give-up names them.
     */
    public static Component awayPickupText(Workshops.Digest missed) {
        return Plurals.of(AWAY_PICKUP, missed.pickup());
    }
}
