// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopRecipes;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot.OrderRow;
import io.netty.buffer.Unpooled;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The server's shared copies of the order boards' snapshots. One snapshot is built per workshop at most every {@link OrderBoardMenu#SNAPSHOT_INTERVAL}
 * ticks, and every viewer of the workshop gets that same copy. Evaluating an order scans the workshop's storage, so the order states are kept
 * between builds: each build re-checks only {@link #RECHECK_PER_BUILD} orders, in a window that moves on with a cursor, and the others keep their
 * last known state. An order that has no known state yet is evaluated at once. The standing rows of containers that are not loaded are kept too,
 * so they are still listed, marked as not reachable.
 */
public final class BoardSnapshots {

    /**
     * How many orders a build re-checks, besides the ones it has never checked.
     */
    public static final int RECHECK_PER_BUILD = 8;

    /**
     * A built snapshot, and its encoded form, which the viewers compare.
     *
     * @param snapshot the snapshot
     * @param encoded  the snapshot as the network encodes it
     */
    public record Built(WorkshopSnapshot snapshot, byte[] encoded) {
    }

    private record Stamped(long tick, Built built) {
    }

    private record Known(OrderAccounting.State state, List<ItemStack> missing) {
    }

    /**
     * What a workshop's builds remember between them.
     */
    private static final class Memory {
        private final Map<UUID, Known> known = new HashMap<>();
        private List<WorkshopSnapshot.StandingRow> standing = List.of();
        private int cursor;
    }

    private static final Map<UUID, Stamped> BUILT = new HashMap<>();
    private static final Map<UUID, Memory> MEMORY = new HashMap<>();

    private BoardSnapshots() {
    }

    /**
     * @return the workshop's snapshot, built now or within the last {@link OrderBoardMenu#SNAPSHOT_INTERVAL} ticks, and shared by the viewers
     */
    public static Built current(ServerLevel level, Workshop workshop) {
        Stamped stamped = BUILT.get(workshop.id());
        long now = level.getGameTime();
        if (stamped != null && now >= stamped.tick() && now - stamped.tick() < OrderBoardMenu.SNAPSHOT_INTERVAL) {
            return stamped.built();
        }
        return rebuild(level, workshop);
    }

    /**
     * Builds the workshop's snapshot now, whatever the last one was.
     */
    public static Built rebuild(ServerLevel level, Workshop workshop) {
        Memory memory = MEMORY.computeIfAbsent(workshop.id(), id -> new Memory());
        WorkshopSnapshot snapshot = WorkshopSnapshot.build(level, workshop, activeRows(level, workshop, memory), memory.standing);
        memory.standing = snapshot.standing();
        Built built = new Built(snapshot, encode(level, snapshot));
        BUILT.put(workshop.id(), new Stamped(level.getGameTime(), built));
        return built;
    }

    /**
     * Drops the workshop's built snapshot, so the next viewer gets a fresh one. Called after an action changed the workshop.
     */
    public static void invalidate(UUID workshop) {
        BUILT.remove(workshop);
    }

    /**
     * Drops everything kept for the workshop, once no board of it is open any more.
     */
    public static void forget(UUID workshop) {
        BUILT.remove(workshop);
        MEMORY.remove(workshop);
    }

    /**
     * @return the open orders in priority order, each with its state. Orders with no known state are evaluated, and a window of
     * {@link #RECHECK_PER_BUILD} orders moves on through the others; the rest keep their known state.
     */
    private static List<OrderRow> activeRows(ServerLevel level, Workshop workshop, Memory memory) {
        List<Order> open = workshop.orders().stream().filter(order -> !order.finished()).limit(WorkshopSnapshot.MAX_ACTIVE).toList();
        Set<UUID> present = open.stream().map(Order::id).collect(Collectors.toUnmodifiableSet());
        memory.known.keySet().retainAll(present);
        if (open.isEmpty()) {
            memory.cursor = 0;
            return List.of();
        }

        int size = open.size();
        int start = memory.cursor % size;
        // The golems' sources are the same for every order evaluated in this build, so each golem resolves them once per build
        Map<UUID, List<WorkshopRecipes.Source>> sources = new HashMap<>();
        Function<GolemEntity, List<WorkshopRecipes.Source>> resolved = golem -> sources.computeIfAbsent(golem.getUUID(),
                id -> WorkshopRecipes.sourcesFor(level, golem));
        for (int i = 0; i < size; i++) {
            Order order = open.get((start + i) % size);
            Known known = memory.known.get(order.id());
            if (known == null || i < RECHECK_PER_BUILD) {
                memory.known.put(order.id(), evaluate(level, workshop, order, resolved));
            }
        }
        memory.cursor = (start + RECHECK_PER_BUILD) % size;

        List<OrderRow> rows = new ArrayList<>(size);
        for (Order order : open) {
            Known known = memory.known.get(order.id());
            rows.add(new OrderRow(order.id(), order.result(), order.amount(), order.delivered(), order.target(), known.state(), known.missing()));
        }
        return List.copyOf(rows);
    }

    private static Known evaluate(ServerLevel level, Workshop workshop, Order order, Function<GolemEntity, List<WorkshopRecipes.Source>> sources) {
        OrderAccounting.State state = OrderAccounting.stateOf(level, workshop, order, sources);
        List<ItemStack> missing = List.of();
        if (state == OrderAccounting.State.WAITING_INGREDIENTS) {
            missing = OrderAccounting.missing(level, workshop, order).stream()
                    .limit(WorkshopSnapshot.MAX_MISSING)
                    .map(ingredient -> ingredient.example().copyWithCount(ingredient.missing()))
                    .toList();
        }
        return new Known(state, missing);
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
