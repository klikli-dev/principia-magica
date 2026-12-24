// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board;

import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopLookups;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot.OrderRow;
import io.netty.buffer.Unpooled;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The server's shared copies of the order boards' snapshots. Every viewer of a workshop gets the same copy.
 * <p>
 * Evaluating an order scans the workshop's storage, so the order states are kept between builds. While a board of the workshop is open, one order
 * is re-checked per game tick, in turn, see {@link #recheckOne}. A new order is evaluated at once, when the snapshot is built. A build only
 * assembles the snapshot from the kept states, and it is encoded only if something changed since the last build; otherwise the last copy is
 * returned. Nothing runs for a workshop while no board of it is open, see {@link #forget}.
 */
public final class BoardSnapshots {

    /**
     * A built snapshot, and its encoded form, which the viewers compare.
     *
     * @param snapshot the snapshot
     * @param encoded  the snapshot as the network encodes it
     */
    public record Built(WorkshopSnapshot snapshot, byte[] encoded) {
    }

    private record Known(OrderAccounting.State state, List<ItemStack> missing) {
    }

    /**
     * What a workshop's open boards remember between the ticks and builds.
     */
    private static final class Memory {
        private final Map<UUID, Known> known = new HashMap<>();
        private List<WorkshopSnapshot.StandingRow> standing = List.of();
        private int cursor;
        /**
         * The game tick of the last re-check, so a workshop has at most one re-check per tick, however many boards of it are open.
         */
        private long checkedTick = -1;
        /**
         * Whether the kept state or the workshop changed since the last build.
         */
        private boolean dirty = true;
        /**
         * Set by an action on a board: the next build is not held back by the interval, so the change shows at once.
         */
        private boolean forced = true;
        private long builtTick = Long.MIN_VALUE;
        private Built built;
    }

    private static final Map<UUID, Memory> MEMORY = new HashMap<>();

    private BoardSnapshots() {
    }

    /**
     * @return the workshop's snapshot: the last copy if nothing changed, or if it changed within the last {@link OrderBoardMenu#SNAPSHOT_INTERVAL}
     * ticks and was not an action; otherwise a fresh build
     */
    public static Built current(ServerLevel level, Workshop workshop) {
        Memory memory = MEMORY.computeIfAbsent(workshop.id(), id -> new Memory());
        long now = level.getGameTime();
        boolean held = !memory.forced && now >= memory.builtTick && now - memory.builtTick < OrderBoardMenu.SNAPSHOT_INTERVAL;
        if (memory.built != null && (!memory.dirty || held)) {
            return memory.built;
        }
        return rebuild(level, workshop);
    }

    /**
     * Builds the workshop's snapshot from the kept states, unless nothing changed since the last build: then the last copy is returned.
     */
    public static Built rebuild(ServerLevel level, Workshop workshop) {
        Memory memory = MEMORY.computeIfAbsent(workshop.id(), id -> new Memory());
        if (memory.built != null && !memory.dirty) {
            return memory.built;
        }

        WorkshopSnapshot snapshot = WorkshopSnapshot.build(level, workshop, activeRows(level, workshop, memory), memory.standing);
        memory.standing = snapshot.standing();
        byte[] encoded = encode(level, snapshot);
        // The encoded bytes decide whether the viewers see a change: an equal build keeps the copy they already have
        if (memory.built == null || !Arrays.equals(encoded, memory.built.encoded())) {
            memory.built = new Built(snapshot, encoded);
        }
        memory.dirty = false;
        memory.forced = false;
        memory.builtTick = level.getGameTime();
        return memory.built;
    }

    /**
     * Marks the workshop changed, so the next build is fresh. Called when the workshop itself changed: orders, settings, links or deliveries.
     */
    public static void markChanged(UUID workshop) {
        Memory memory = MEMORY.get(workshop);
        if (memory != null) {
            memory.dirty = true;
        }
    }

    /**
     * Marks the workshop changed by an action on a board: the next build is fresh and not held back by the interval.
     */
    public static void invalidate(UUID workshop) {
        Memory memory = MEMORY.get(workshop);
        if (memory != null) {
            memory.dirty = true;
            memory.forced = true;
        }
    }

    /**
     * Re-checks one open order of the workshop, the next in turn, and marks the snapshot changed if its state changed. Does nothing if no board of
     * the workshop is open, or if the workshop was already re-checked on this tick.
     */
    public static void recheckOne(ServerLevel level, Workshop workshop) {
        Memory memory = MEMORY.get(workshop.id());
        long now = level.getGameTime();
        if (memory == null || memory.checkedTick == now) {
            return;
        }
        memory.checkedTick = now;

        List<Order> open = openOrders(workshop);
        if (open.isEmpty()) {
            memory.cursor = 0;
            return;
        }
        memory.cursor %= open.size();
        Order order = open.get(memory.cursor);
        memory.cursor = (memory.cursor + 1) % open.size();

        Known before = memory.known.get(order.id());
        Known after = evaluate(workshop, order, new WorkshopLookups(level));
        memory.known.put(order.id(), after);
        if (before == null || !sameKnown(before, after)) {
            memory.dirty = true;
        }
    }

    /**
     * Drops everything kept for the workshop, once no board of it is open any more.
     */
    public static void forget(UUID workshop) {
        MEMORY.remove(workshop);
    }

    private static List<Order> openOrders(Workshop workshop) {
        return workshop.orders().stream().filter(order -> !order.finished()).limit(WorkshopSnapshot.MAX_ACTIVE).toList();
    }

    /**
     * @return the open orders in priority order, each with its kept state. An order with no kept state yet is evaluated now; the kept states of
     * the orders that are gone are dropped.
     */
    private static List<OrderRow> activeRows(ServerLevel level, Workshop workshop, Memory memory) {
        List<Order> open = openOrders(workshop);
        Set<UUID> present = open.stream().map(Order::id).collect(Collectors.toUnmodifiableSet());
        if (memory.known.keySet().retainAll(present)) {
            memory.dirty = true;
        }
        memory.cursor = open.isEmpty() ? 0 : memory.cursor % open.size();

        WorkshopLookups lookups = null;
        for (Order order : open) {
            if (!memory.known.containsKey(order.id())) {
                if (lookups == null) {
                    // One lookups object for all the new orders of the build: the golems' sources and storage indexes are resolved once
                    lookups = new WorkshopLookups(level);
                }
                memory.known.put(order.id(), evaluate(workshop, order, lookups));
                memory.dirty = true;
            }
        }

        List<OrderRow> rows = new ArrayList<>(open.size());
        for (Order order : open) {
            Known known = memory.known.get(order.id());
            rows.add(new OrderRow(order.id(), order.result(), order.amount(), order.delivered(), order.target(), known.state(), known.missing()));
        }
        return List.copyOf(rows);
    }

    private static Known evaluate(Workshop workshop, Order order, WorkshopLookups lookups) {
        OrderAccounting.State state = OrderAccounting.stateOf(lookups, workshop, order);
        List<ItemStack> missing = List.of();
        if (state == OrderAccounting.State.WAITING_INGREDIENTS) {
            missing = OrderAccounting.missing(lookups, workshop, order).stream()
                    .limit(WorkshopSnapshot.MAX_MISSING)
                    .map(ingredient -> ingredient.example().copyWithCount(ingredient.missing()))
                    .toList();
        }
        return new Known(state, missing);
    }

    /**
     * Item stacks have no equality the snapshot could use, so two states are the same if their items, components and counts are.
     */
    private static boolean sameKnown(Known a, Known b) {
        if (a.state() != b.state() || a.missing().size() != b.missing().size()) {
            return false;
        }
        for (int i = 0; i < a.missing().size(); i++) {
            ItemStack x = a.missing().get(i);
            ItemStack y = b.missing().get(i);
            if (!ItemStack.isSameItemSameComponents(x, y) || x.getCount() != y.getCount()) {
                return false;
            }
        }
        return true;
    }

    /**
     * @return the snapshot as the network encodes it, so two snapshots that would be sent the same have the same bytes
     */
    public static byte[] encode(ServerLevel level, WorkshopSnapshot snapshot) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        try {
            WorkshopSnapshot.STREAM_CODEC.encode(buf, snapshot);
            byte[] bytes = new byte[buf.readableBytes()];
            buf.getBytes(buf.readerIndex(), bytes);
            return bytes;
        } finally {
            buf.release();
        }
    }
}
