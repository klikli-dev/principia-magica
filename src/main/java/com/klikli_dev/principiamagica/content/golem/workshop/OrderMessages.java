// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.Config;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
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
 * orders of the workshop's list, see {@link StandingOrders}. An asleep workshop reports nothing, its states are not known, see {@link WorkshopSleep}.
 * <p>
 * Off when the {@link Config#ORDER_MESSAGES} switch is off.
 */
public final class OrderMessages {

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
        DONE,
        STUCK
    }

    /**
     * One message to send.
     *
     * @param kind   what happened
     * @param placer the player who placed the order, who alone gets the message
     * @param order  the order's id
     * @param result the item, a stack of one
     * @param amount how many the order asks for
     * @param state  the state it is stuck in, or {@link OrderAccounting.State#FINISHED} for a done order
     * @param missing for a wait for ingredients, the first ingredient the workshop lacks, a stack of one; empty otherwise
     * @param missingAmount how many of {@code missing} are lacking
     */
    public record Event(Kind kind, UUID placer, UUID order, ItemStack result, int amount, OrderAccounting.State state, ItemStack missing,
                        int missingAmount) {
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
            case NO_GOLEM, NO_STORAGE, NO_RECIPE, NO_TARGET, NO_ACCEPTOR, UNREACHABLE, NO_ROOM, NO_MACHINE, MACHINE_STUCK, WAITING_FUEL,
                 WAITING_INGREDIENTS -> true;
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
                            seen.missingAmount()));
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
                Order order = finished.order();
                deliver(server, new Event(Kind.DONE, order.placedBy().orElseThrow(), order.id(), order.result(), order.amount(),
                        OrderAccounting.State.FINISHED, ItemStack.EMPTY, 0));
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

        var missing = OrderAccounting.missing(lookups, workshop, order);
        if (missing.isEmpty()) {
            return new Seen(order, state);
        }
        return new Seen(order, state, missing.get(0).example().copyWithCount(1), missing.get(0).missing());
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
        data.addDigest(message.placer(), message.kind() == Kind.DONE ? 1 : 0, message.kind() == Kind.STUCK ? 1 : 0);
    }

    /**
     * The chat line of one message: the item and the amount, and for a stuck order the state, in the words the order board uses.
     */
    private static Component text(Event message) {
        Component item = message.result().getHoverName();
        if (message.kind() == Kind.DONE) {
            return Component.translatable("message.principiamagica.workshop.notice.done", item, message.amount());
        }
        if (message.state() == OrderAccounting.State.WAITING_INGREDIENTS && !message.missing().isEmpty()) {
            return Component.translatable("message.principiamagica.workshop.notice.missing", item, message.missing().getHoverName(), message.missingAmount());
        }
        return Component.translatable("message.principiamagica.workshop.notice.stuck", item, Component.translatable(OrderAccounting.reasonKey(message.state())));
    }

    /**
     * When a player logs in, the summed line of what they missed while logged out, if anything. The digest is taken, so it is told once.
     */
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!Config.ORDER_MESSAGES.get() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        Optional<Workshops.Digest> digest = Workshops.of(player.level().getServer().overworld()).takeDigest(player.getUUID());
        digest.filter(missed -> missed.done() > 0 || missed.stuck() > 0).ifPresent(missed ->
                player.sendSystemMessage(Component.translatable("message.principiamagica.workshop.notice.away", missed.done(), missed.stuck())));
    }
}
