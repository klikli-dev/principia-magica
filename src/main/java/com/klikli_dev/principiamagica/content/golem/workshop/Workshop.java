// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * A workshop: the golems that share one storage, plus the board that orders them and the parts linked to it. One workshop per board and per
 * storage. The workshop outlives its golems: a board keeps its orders when all its golems are gone, and they pick up again once a golem is
 * connected.
 *
 * @param id       the id of the workshop, the key it is saved with
 * @param board    the board's position, empty while the workshop has none (a storage of golems without a board is not a workshop with orders)
 * @param storage  the id of the shared storage of the golems, empty if none is set yet, or if its golems have all left
 * @param parts    the linked parts, in link order
 * @param orders   the orders, in priority order: the first one is taken first
 * @param settings the settings, see {@link WorkshopSettings}
 * @param owner    the player whose golems and board these are: only the owner connects, links and disconnects. Empty until a golem connects.
 */
public record Workshop(UUID id, Optional<GlobalPos> board, Optional<UUID> storage, List<WorkshopPart> parts, List<Order> orders,
                       WorkshopSettings settings, Optional<UUID> owner) {

    /**
     * The most parts one workshop links. Bounds the saved form.
     */
    public static final int MAX_PARTS = 64;

    /**
     * The most orders one workshop keeps. Bounds the saved form.
     */
    public static final int MAX_ORDERS = 64;

    public static final Codec<Workshop> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(Workshop::id),
            GlobalPos.CODEC.optionalFieldOf("board").forGetter(Workshop::board),
            UUIDUtil.CODEC.optionalFieldOf("storage").forGetter(Workshop::storage),
            WorkshopPart.CODEC.listOf()
                    .validate(parts -> parts.size() > MAX_PARTS ? DataResult.error(() -> "Too many parts") : DataResult.success(parts))
                    .optionalFieldOf("parts", List.of()).forGetter(Workshop::parts),
            Order.CODEC.listOf()
                    .validate(orders -> orders.size() > MAX_ORDERS ? DataResult.error(() -> "Too many orders") : DataResult.success(orders))
                    .optionalFieldOf("orders", List.of()).forGetter(Workshop::orders),
            WorkshopSettings.CODEC.optionalFieldOf("settings", WorkshopSettings.DEFAULT).forGetter(Workshop::settings),
            UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(Workshop::owner)
    ).apply(instance, Workshop::new));

    public Workshop {
        board = board == null ? Optional.empty() : board;
        storage = storage == null ? Optional.empty() : storage;
        parts = List.copyOf(parts == null ? List.of() : parts);
        orders = List.copyOf(orders == null ? List.of() : orders);
        settings = settings == null ? WorkshopSettings.DEFAULT : settings;
        owner = owner == null ? Optional.empty() : owner;
    }

    /**
     * @return a new workshop with the given id, no board, no storage, no owner and no parts, orders or favourites
     */
    public static Workshop empty(UUID id) {
        return new Workshop(id, Optional.empty(), Optional.empty(), List.of(), List.of(), WorkshopSettings.DEFAULT, Optional.empty());
    }

    public Workshop withBoard(Optional<GlobalPos> newBoard) {
        return new Workshop(this.id, newBoard, this.storage, this.parts, this.orders, this.settings, this.owner);
    }

    public Workshop withStorage(Optional<UUID> newStorage) {
        return new Workshop(this.id, this.board, newStorage, this.parts, this.orders, this.settings, this.owner);
    }

    public Workshop withParts(List<WorkshopPart> newParts) {
        return new Workshop(this.id, this.board, this.storage, newParts, this.orders, this.settings, this.owner);
    }

    public Workshop withOrders(List<Order> newOrders) {
        return new Workshop(this.id, this.board, this.storage, this.parts, newOrders, this.settings, this.owner);
    }

    public Workshop withSettings(WorkshopSettings newSettings) {
        return new Workshop(this.id, this.board, this.storage, this.parts, this.orders, newSettings, this.owner);
    }

    public Workshop withOwner(Optional<UUID> newOwner) {
        return new Workshop(this.id, this.board, this.storage, this.parts, this.orders, this.settings, newOwner);
    }

    /**
     * @return the part at the position, or empty if the workshop does not link a part there
     */
    public Optional<WorkshopPart> partAt(BlockPos pos) {
        return this.parts.stream().filter(part -> part.pos().equals(pos)).findFirst();
    }

    /**
     * @return the order with the id, or empty
     */
    public Optional<Order> order(UUID orderId) {
        return this.orders.stream().filter(order -> order.id().equals(orderId)).findFirst();
    }

    /**
     * @return the workshop with the order replaced in place, keeping its priority. Does nothing if no order has the id.
     */
    public Workshop replaceOrder(Order updated) {
        List<Order> replaced = new ArrayList<>(this.orders);
        for (int index = 0; index < replaced.size(); index++) {
            if (replaced.get(index).id().equals(updated.id())) {
                replaced.set(index, updated);
            }
        }
        return this.withOrders(replaced);
    }

    /**
     * @return the workshop with the order moved to the front of the priority list. Does nothing if no order has the id.
     */
    public Workshop moveOrderToTop(UUID orderId) {
        Optional<Order> found = this.order(orderId);
        if (found.isEmpty()) {
            return this;
        }

        List<Order> moved = new ArrayList<>(this.orders);
        moved.remove(found.get());
        moved.addFirst(found.get());
        return this.withOrders(moved);
    }

    /**
     * @return the workshop without the order. Does nothing if no order has the id.
     */
    public Workshop removeOrder(UUID orderId) {
        return this.withOrders(this.orders.stream().filter(order -> !order.id().equals(orderId)).toList());
    }
}
