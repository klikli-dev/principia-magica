// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board;

import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopLookups;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot.OrderRow;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import net.minecraft.core.GlobalPos;
import io.netty.buffer.Unpooled;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The server's shared copies of the order boards' snapshots. Every viewer of a workshop gets the same copy.
 * <p>
 * Evaluating an order scans the workshop's storage, so the order states are kept between builds. While a board of the workshop is open, one order
 * is re-checked per game tick, in turn, see {@link #recheckOne}. A new order is evaluated at once, when the snapshot is built. A copy is built at
 * most once per {@link OrderBoardMenu#SNAPSHOT_INTERVAL} ticks, and at least once in each such interval: a machine's output changes without any event
 * of the workshop, so the copy is taken again on its own. A build that encodes the same bytes as the last one keeps the last copy, so nothing is sent
 * again. Nothing runs for a workshop while no board of it is open, see {@link #forget}.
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
        if (memory.built != null && held) {
            return memory.built;
        }
        return rebuild(level, workshop);
    }

    /**
     * Builds the workshop's snapshot from the kept states. The copy the viewers have is kept if the new build encodes to the same bytes.
     */
    public static Built rebuild(ServerLevel level, Workshop workshop) {
        Memory memory = MEMORY.computeIfAbsent(workshop.id(), id -> new Memory());
        WorkshopSnapshot snapshot = WorkshopSnapshot.build(level, workshop, activeRows(level, workshop, memory), memory.standing);
        memory.standing = snapshot.standing();
        byte[] encoded = encode(level, snapshot);
        // The encoded bytes decide whether the viewers see a change: an equal build keeps the copy they already have
        if (memory.built == null || !Arrays.equals(encoded, memory.built.encoded())) {
            memory.built = new Built(snapshot, encoded);
        }
        memory.forced = false;
        memory.builtTick = level.getGameTime();
        return memory.built;
    }

    /**
     * Marks the workshop changed by an action on a board: the next build is fresh and not held back by the interval.
     */
    public static void invalidate(UUID workshop) {
        Memory memory = MEMORY.get(workshop);
        if (memory != null) {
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

        Known after = evaluate(workshop, order, new WorkshopLookups(level));
        memory.known.put(order.id(), after);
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
     * The progress of a crafting production: the crafts finished of all its crafts, see {@link Production#finishedOf}.
     */
    static OrderRow.Progress craftProgress(Production production) {
        int finished = 0;
        int crafts = 0;
        for (int step = 0; step < production.plan().steps().size(); step++) {
            finished += production.finishedOf(step);
            crafts += production.craftsOf(step);
        }
        return new OrderRow.Progress(finished, crafts);
    }

    /**
     * @return what the Stock tab shows of a stock target's production: the same state and numbers as an order's row
     */
    static WorkshopSnapshot.StandingRow.Making making(ServerLevel level, Production production) {
        return switch (production.stage()) {
            case COLLECTING -> new WorkshopSnapshot.StandingRow.Making(OrderAccounting.State.COLLECTING,
                    new OrderRow.Progress(Productions.collectedTotal(production), Productions.neededTotal(production)));
            case CRAFTING, DELIVERING -> new WorkshopSnapshot.StandingRow.Making(OrderAccounting.State.CRAFTING, craftProgress(production));
            case RETURNING -> new WorkshopSnapshot.StandingRow.Making(OrderAccounting.State.RETURNING,
                    new OrderRow.Progress(Productions.siloedTotal(level, production), Productions.heldUnstoredOf(level, production)));
        };
    }

    /**
     * @return the open orders in priority order, each with its kept state. An order with no kept state yet is evaluated now; the kept states of
     * the orders that are gone are dropped.
     */
    private static List<OrderRow> activeRows(ServerLevel level, Workshop workshop, Memory memory) {
        List<Order> open = openOrders(workshop);
        Set<UUID> present = open.stream().map(Order::id).collect(Collectors.toUnmodifiableSet());
        memory.known.keySet().retainAll(present);
        memory.cursor = open.isEmpty() ? 0 : memory.cursor % open.size();

        WorkshopLookups lookups = null;
        for (Order order : open) {
            if (!memory.known.containsKey(order.id())) {
                if (lookups == null) {
                    // One lookups object for all the new orders of the build: the golems' sources and storage indexes are resolved once
                    lookups = new WorkshopLookups(level);
                }
                memory.known.put(order.id(), evaluate(workshop, order, lookups));
            }
        }

        List<OrderRow> rows = new ArrayList<>(open.size());
        for (Order order : open) {
            Known known = memory.known.get(order.id());
            // A production's order shows its progress and what its storage lacks now, not what the evaluation found when it was first seen
            Optional<Production> production = Productions.of(level, order.id());
            List<ItemStack> missing = known.missing();
            Optional<OrderRow.Progress> progress = Optional.empty();
            if (production.isPresent()) {
                missing = Productions.missingOf(level, production.get()).stream()
                        .map(amount -> amount.item().copyWithCount(amount.count())).toList();
                Production found = production.get();
                // Crafting and delivering show the crafts; collecting shows what the silos took in
                progress = Optional.of(found.stage() == Production.Stage.CRAFTING || found.stage() == Production.Stage.DELIVERING ? craftProgress(found)
                        : new OrderRow.Progress(Productions.collectedTotal(found), Productions.neededTotal(found)));
            }
            rows.add(new OrderRow(order.id(), order.result(), order.amount(), order.delivered(), order.target(), known.state(), missing, order.toPlayer(),
                    progress, false));
        }
        // A cancelled order has left the board, but its returning production keeps a row until its items are back in the storage. Its progress is the
        // items still to return, and the items the storage has no room for.
        for (Production production : Productions.returningFor(level, workshop)) {
            // A stock production shows on the Stock tab only
            if (workshop.stock().map(stock -> stock.order().id().equals(production.order())).orElse(false)
                    || open.stream().anyMatch(order -> order.id().equals(production.order()))) {
                continue;
            }
            OrderRow.Progress returning = new OrderRow.Progress(Productions.siloedTotal(level, production), Productions.heldUnstoredOf(level, production));
            rows.add(new OrderRow(production.order(), production.plan().target(), production.plan().amount(), 0, Optional.empty(),
                    OrderAccounting.State.RETURNING, List.of(), false, Optional.of(returning), true));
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
     * @return the records as the network encodes them, so the change check of a menu sees a change in them too
     */
    public static byte[] encodeRecords(ServerLevel level, List<WorkshopSnapshot.RecordRow> records) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        try {
            WorkshopSnapshot.RecordRow.STREAM_CODEC.apply(ByteBufCodecs.list(WorkshopSnapshot.MAX_RECORDS)).encode(buf, records);
            byte[] bytes = new byte[buf.readableBytes()];
            buf.getBytes(buf.readerIndex(), bytes);
            return bytes;
        } finally {
            buf.release();
        }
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
