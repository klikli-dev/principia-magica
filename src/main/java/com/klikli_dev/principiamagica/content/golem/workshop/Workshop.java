// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.LenientLists;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * A workshop: the golems that share one storage, plus the board that orders them and the parts linked to it. One workshop per board and per
 * storage. The workshop outlives its golems: a board keeps its orders when all its golems are gone, and they pick up again once a golem is
 * connected.
 * <p>
 * An order leaves {@link #orders} when it is finished, and goes to the front of {@link #finished}, which keeps the last {@link #FINISHED_KEPT}. So the
 * list of open orders is bounded by {@link #MAX_ORDERS} however many orders were ever placed.
 * <p>
 * A workshop keeps at most one hidden {@link StockOrder} beside its orders, for a stock target made in several steps. It is found by {@link #order}
 * like any order, and is in none of the lists.
 *
 * @param id       the id of the workshop, the key it is saved with
 * @param board    the board's position, empty while the workshop has none
 * @param storage  the id of the old shared storage this workshop used before PRINCIPIA-80, kept only to migrate old worlds and unloaded golems
 * @param links         the linked containers of the workshop, in link order
 * @param members       the crafting golem ids that belong to the workshop, in join order
 * @param parts         the linked parts, in link order
 * @param orders        the open orders, in priority order: the first one is taken first
 * @param stock         the hidden order of the stock target that is being made, see {@link StockOrder}
 * @param stockTargets  the workshop-wide keep-in-stock targets, see {@link StockTarget}
 * @param finished      the finished orders, the newest first, at most {@link #FINISHED_KEPT}
 * @param settings      the settings, see {@link WorkshopSettings}
 * @param owner         the player whose golems and board these are: only the owner connects, links and disconnects. Empty until a golem connects.
 * @param research      the planning research the owner had when last seen online, see {@link WorkshopResearch}
 * @param hadSilo       whether a silo was ever linked, so a workshop that lost its silo is told apart from one that never had one. Set by the parts
 *                      themselves, and never cleared
 */
public record Workshop(UUID id, Optional<GlobalPos> board, Optional<UUID> storage, List<ContainerLink> links, List<UUID> members,
                       List<WorkshopPart> parts, List<Order> orders, Optional<StockOrder> stock, List<StockTarget> stockTargets,
                       List<Order> finished, WorkshopSettings settings, Optional<UUID> owner, int research, boolean hadSilo) {

    /**
     * The most container links one workshop keeps. Bounds the saved form.
     */
    public static final int MAX_LINKS = 128;

    /**
     * The most crafting golems one workshop keeps as members. Bounds the saved form.
     */
    public static final int MAX_MEMBERS = 64;

    /**
     * The most parts one workshop links. Bounds the saved form.
     */
    public static final int MAX_PARTS = 64;

    /**
     * The most open orders one workshop keeps. Bounds the saved form.
     */
    public static final int MAX_ORDERS = 64;

    /**
     * The most finished orders one workshop keeps for the board to show.
     */
    public static final int FINISHED_KEPT = 16;

    public static final Codec<Workshop> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(Workshop::id),
            GlobalPos.CODEC.optionalFieldOf("board").forGetter(Workshop::board),
            UUIDUtil.CODEC.optionalFieldOf("storage").forGetter(Workshop::storage),
            LenientLists.of(ContainerLink.CODEC, "container link")
                    .validate(links -> links.size() > MAX_LINKS ? DataResult.error(() -> "Too many links") : DataResult.success(links))
                    .optionalFieldOf("links", List.of()).forGetter(Workshop::links),
            LenientLists.of(UUIDUtil.CODEC, "member")
                    .validate(members -> members.size() > MAX_MEMBERS ? DataResult.error(() -> "Too many members") : DataResult.success(members))
                    .optionalFieldOf("members", List.of()).forGetter(Workshop::members),
            LenientLists.of(WorkshopPart.CODEC, "workshop part")
                    .validate(parts -> parts.size() > MAX_PARTS ? DataResult.error(() -> "Too many parts") : DataResult.success(parts))
                    .optionalFieldOf("parts", List.of()).forGetter(Workshop::parts),
            LenientLists.of(Order.CODEC, "order")
                    .validate(orders -> orders.size() > MAX_ORDERS ? DataResult.error(() -> "Too many orders") : DataResult.success(orders))
                    .optionalFieldOf("orders", List.of()).forGetter(Workshop::orders),
            // A list of at most one, so a stock order that does not load is dropped alone and not with its workshop
            LenientLists.of(StockOrder.CODEC, "stock order")
                    .optionalFieldOf("stock_order", List.of()).forGetter(workshop -> workshop.stock().stream().toList()),
            LenientLists.of(StockTarget.CODEC, "stock target")
                    .validate(targets -> targets.size() > StockTarget.MAX_TARGETS ? DataResult.error(() -> "Too many stock targets") : DataResult.success(targets))
                    .optionalFieldOf("stock_targets", List.of()).forGetter(Workshop::stockTargets),
            LenientLists.of(Order.CODEC, "finished order")
                    .validate(orders -> orders.size() > FINISHED_KEPT ? DataResult.error(() -> "Too many finished orders") : DataResult.success(orders))
                    .optionalFieldOf("finished", List.of()).forGetter(Workshop::finished),
            WorkshopSettings.CODEC.optionalFieldOf("settings", WorkshopSettings.DEFAULT).forGetter(Workshop::settings),
            UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(Workshop::owner),
            Codec.INT.optionalFieldOf("research", 0).forGetter(Workshop::research),
            Codec.BOOL.optionalFieldOf("had_silo", false).forGetter(Workshop::hadSilo)
    ).apply(instance, (id, board, storage, links, members, parts, orders, stock, stockTargets, finished, settings, owner, research, hadSilo) ->
            new Workshop(id, board, storage, links, members, parts, orders, stock.stream().findFirst(), stockTargets, finished, settings, owner, research, hadSilo)));

    public Workshop(UUID id, Optional<GlobalPos> board, Optional<UUID> storage, List<ContainerLink> links, List<UUID> members,
                    List<WorkshopPart> parts, List<Order> orders, Optional<StockOrder> stock, List<Order> finished,
                    WorkshopSettings settings, Optional<UUID> owner, int research, boolean hadSilo) {
        this(id, board, storage, links, members, parts, orders, stock, List.of(), finished, settings, owner, research, hadSilo);
    }

    public Workshop(UUID id, Optional<GlobalPos> board, Optional<UUID> storage, List<WorkshopPart> parts, List<Order> orders,
                    Optional<StockOrder> stock, List<Order> finished, WorkshopSettings settings, Optional<UUID> owner, int research,
                    boolean hadSilo) {
        this(id, board, storage, List.of(), List.of(), parts, orders, stock, List.of(), finished, settings, owner, research, hadSilo);
    }

    public Workshop {
        board = board == null ? Optional.empty() : board;
        storage = storage == null ? Optional.empty() : storage;
        links = List.copyOf(links == null ? List.of() : links);
        members = List.copyOf(members == null ? List.of() : members);
        parts = List.copyOf(parts == null ? List.of() : parts);
        orders = List.copyOf(orders == null ? List.of() : orders);
        stock = stock == null ? Optional.empty() : stock;
        stockTargets = List.copyOf(stockTargets == null ? List.of() : stockTargets);
        finished = List.copyOf(finished == null ? List.of() : finished);
        settings = settings == null ? WorkshopSettings.DEFAULT : settings;
        owner = owner == null ? Optional.empty() : owner;
        hadSilo = hadSilo || parts.stream().anyMatch(part -> part.kind() == PartKind.SILO);
    }

    /**
     * @return a new workshop with the given id, no board, no storage, no owner and no links, members, parts, orders, stock targets or favourites
     */
    public static Workshop empty(UUID id) {
        return new Workshop(id, Optional.empty(), Optional.empty(), List.of(), List.of(), List.of(), List.of(), Optional.empty(), List.of(),
                List.of(), WorkshopSettings.DEFAULT, Optional.empty(), 0, false);
    }

    public Workshop withBoard(Optional<GlobalPos> newBoard) {
        return new Workshop(this.id, newBoard, this.storage, this.links, this.members, this.parts, this.orders, this.stock, this.stockTargets,
                this.finished, this.settings, this.owner, this.research, this.hadSilo);
    }

    public Workshop withStorage(Optional<UUID> newStorage) {
        return new Workshop(this.id, this.board, newStorage, this.links, this.members, this.parts, this.orders, this.stock, this.stockTargets,
                this.finished, this.settings, this.owner, this.research, this.hadSilo);
    }

    public Workshop withLinks(List<ContainerLink> newLinks) {
        return new Workshop(this.id, this.board, this.storage, newLinks, this.members, this.parts, this.orders, this.stock, this.stockTargets,
                this.finished, this.settings, this.owner, this.research, this.hadSilo);
    }

    public Workshop withMembers(List<UUID> newMembers) {
        return new Workshop(this.id, this.board, this.storage, this.links, newMembers, this.parts, this.orders, this.stock, this.stockTargets,
                this.finished, this.settings, this.owner, this.research, this.hadSilo);
    }

    public Workshop withParts(List<WorkshopPart> newParts) {
        return new Workshop(this.id, this.board, this.storage, this.links, this.members, newParts, this.orders, this.stock, this.stockTargets,
                this.finished, this.settings, this.owner, this.research, this.hadSilo);
    }

    public Workshop withOrders(List<Order> newOrders) {
        return new Workshop(this.id, this.board, this.storage, this.links, this.members, this.parts, newOrders, this.stock, this.stockTargets,
                this.finished, this.settings, this.owner, this.research, this.hadSilo);
    }

    public Workshop withSettings(WorkshopSettings newSettings) {
        return new Workshop(this.id, this.board, this.storage, this.links, this.members, this.parts, this.orders, this.stock, this.stockTargets,
                this.finished, newSettings, this.owner, this.research, this.hadSilo);
    }

    public Workshop withStock(Optional<StockOrder> newStock) {
        return new Workshop(this.id, this.board, this.storage, this.links, this.members, this.parts, this.orders, newStock, this.stockTargets,
                this.finished, this.settings, this.owner, this.research, this.hadSilo);
    }

    public Workshop withStockTargets(List<StockTarget> newTargets) {
        return new Workshop(this.id, this.board, this.storage, this.links, this.members, this.parts, this.orders, this.stock, newTargets,
                this.finished, this.settings, this.owner, this.research, this.hadSilo);
    }

    /**
     * @return the workshop with the target amount for the exact item set, or removed when {@code amount <= 0}.
     */
    public Workshop withStockTarget(ItemStack item, int amount) {
        ItemStack single = item.copyWithCount(1);
        List<StockTarget> updated = new ArrayList<>(this.stockTargets);
        int existing = -1;
        for (int i = 0; i < updated.size(); i++) {
            if (updated.get(i).matches(single)) {
                existing = i;
                break;
            }
        }
        if (amount <= 0) {
            if (existing >= 0) {
                updated.remove(existing);
            }
        } else if (existing >= 0) {
            updated.set(existing, new StockTarget(single, amount));
        } else if (updated.size() < StockTarget.MAX_TARGETS) {
            updated.add(new StockTarget(single, amount));
        }
        return this.withStockTargets(updated);
    }

    /**
     * @return the workshop-wide stock target for the exact item, or 0 if none is set
     */
    public int stockTargetOf(ItemStack item) {
        if (item.isEmpty()) {
            return 0;
        }
        for (StockTarget target : this.stockTargets) {
            if (target.matches(item)) {
                return target.amount();
            }
        }
        return 0;
    }

    /**
     * @return the workshop of the new owner. Another owner's research is not kept.
     */
    public Workshop withOwner(Optional<UUID> newOwner) {
        return new Workshop(this.id, this.board, this.storage, this.links, this.members, this.parts, this.orders, this.stock, this.stockTargets,
                this.finished, this.settings, newOwner, this.owner.equals(newOwner) ? this.research : 0, this.hadSilo);
    }

    public Workshop withResearch(int newResearch) {
        return new Workshop(this.id, this.board, this.storage, this.links, this.members, this.parts, this.orders, this.stock, this.stockTargets,
                this.finished, this.settings, this.owner, newResearch, this.hadSilo);
    }

    /**
     * @return the container link at the position, or empty if the workshop does not link a container there
     */
    public Optional<ContainerLink> linkAt(BlockPos pos) {
        return this.links.stream().filter(link -> link.pos().equals(pos)).findFirst();
    }

    /**
     * @return the part at the position, or empty if the workshop does not link a part there
     */
    public Optional<WorkshopPart> partAt(BlockPos pos) {
        return this.parts.stream().filter(part -> part.pos().equals(pos)).findFirst();
    }

    /**
     * @return the open order with the id, or the hidden stock order with it, or empty. A finished order is not open: see {@link #finishedOrder}.
     */
    public Optional<Order> order(UUID orderId) {
        return this.playerOrder(orderId).or(() -> this.stock.map(StockOrder::order).filter(order -> order.id().equals(orderId)));
    }

    /**
     * @return the open order with the id that a player placed, one of {@link #orders}: never the hidden stock order
     */
    public Optional<Order> playerOrder(UUID orderId) {
        return this.orders.stream().filter(order -> order.id().equals(orderId)).findFirst();
    }

    /**
     * @return every order a production may make: the open orders in priority order, then the stock order, which is always last
     */
    public List<Order> producingOrders() {
        if (this.stock.isEmpty()) {
            return this.orders;
        }
        List<Order> producing = new ArrayList<>(this.orders);
        producing.add(this.stock.get().order());
        return producing;
    }

    /**
     * @return the finished order with the id, if it is still in the history
     */
    public Optional<Order> finishedOrder(UUID orderId) {
        return this.finished.stream().filter(order -> order.id().equals(orderId)).findFirst();
    }

    /**
     * Takes in an updated order. An order that is still open is replaced in place, keeping its priority. A finished one leaves the open orders and
     * goes to the front of the history, which keeps the last {@link #FINISHED_KEPT}. Does nothing if no open order has the id.
     */
    public Workshop updateOrder(Order updated) {
        if (this.order(updated.id()).isEmpty()) {
            return this;
        }

        // The stock order stays where it is, finished or not: it leaves with its production, and is never kept as history
        if (!updated.finished() || this.playerOrder(updated.id()).isEmpty()) {
            return this.replaceOrder(updated);
        }

        List<Order> history = new ArrayList<>();
        history.add(updated);
        history.addAll(this.finished);
        return new Workshop(this.id, this.board, this.storage, this.links, this.members, this.parts,
                this.orders.stream().filter(order -> !order.id().equals(updated.id())).toList(), this.stock, this.stockTargets,
                history.subList(0, Math.min(FINISHED_KEPT, history.size())), this.settings, this.owner, this.research, this.hadSilo);
    }

    /**
     * @return the workshop with the open order replaced in place, keeping its priority, whether it is finished or not. Does nothing if no open order has
     * the id. Use {@link #updateOrder} to let a finished order leave the open orders.
     */
    public Workshop replaceOrder(Order updated) {
        if (this.stock.isPresent() && this.stock.get().order().id().equals(updated.id())) {
            return this.withStock(Optional.of(this.stock.get().withOrder(updated)));
        }
        return this.withOrders(this.orders.stream().map(order -> order.id().equals(updated.id()) ? updated : order).toList());
    }

    /**
     * @return the workshop with the order moved to the front of the priority list. Does nothing if no order has the id.
     */
    public Workshop moveOrderToTop(UUID orderId) {
        Optional<Order> found = this.playerOrder(orderId);
        if (found.isEmpty()) {
            return this;
        }

        List<Order> moved = new ArrayList<>(this.orders);
        moved.remove(found.get());
        moved.addFirst(found.get());
        return this.withOrders(moved);
    }

    /**
     * @return the workshop without the open order. Does nothing if no order has the id.
     */
    public Workshop removeOrder(UUID orderId) {
        return this.withOrders(this.orders.stream().filter(order -> !order.id().equals(orderId)).toList());
    }
}
