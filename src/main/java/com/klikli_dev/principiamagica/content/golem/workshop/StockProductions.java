// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftClaim;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.crafting.StorageIndex;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems.StorageContainer;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageRank;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Method;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionLimits;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlan;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlanner;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ItemResource;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The stock targets that are made in several steps: a sorted container keeps an amount of an item that no golem can make in one step now, so the
 * workshop makes it as a production of a hidden {@link StockOrder}. Everything a production does for an order, it does for that order: it reserves
 * and collects the raw items, crafts the steps and delivers to the order's target, the container that keeps the item.
 * <p>
 * A workshop makes at most one stock target in steps at a time, and only while no order of a player has or waits for a production. While it runs,
 * what it still has to deliver counts as claimed for its container, see {@link #claimedFor}, so no single-step run fills the same gap again.
 */
public final class StockProductions {

    /**
     * A target of a workshop: the item a container keeps.
     */
    private record Target(UUID workshop, BlockPos container, ItemResource item) {
    }

    /**
     * The last answer for a target that did not start: when it was asked, what the answer depended on, and what it said.
     */
    private record Asked(long tick, int amount, Productions.AskState state, Productions.Start start) {
    }

    private static final Map<Target, Asked> ASKED = new HashMap<>();

    /**
     * The game time each workshop's targets were last looked at, so the golems' scans look once a second at most.
     */
    private static final Map<UUID, Long> LOOKED = new HashMap<>();

    /**
     * How many plans were made for the targets of each workshop, for the gametests.
     */
    private static final Map<UUID, Integer> PLANS = new HashMap<>();

    private StockProductions() {
    }

    /**
     * @return how many targets of the workshop were planned so far, see {@link #PLANS}
     */
    public static int plansOf(UUID workshop) {
        return PLANS.getOrDefault(workshop, 0);
    }

    static void forgetAll() {
        ASKED.clear();
        LOOKED.clear();
        PLANS.clear();
    }

    /**
     * Looks at the targets of the workshop, after its orders were asked, at the rhythm of the golems' scans and once a second at most, see
     * {@link #ask}.
     */
    public static void scan(ServerLevel level, UUID workshop) {
        long now = level.getGameTime();
        Long looked = LOOKED.get(workshop);
        if (looked != null && now - looked < Productions.TICKS_PER_SECOND && now >= looked) {
            return;
        }
        LOOKED.put(workshop, now);
        Workshops.of(level).get(workshop).ifPresent(found -> ask(level, found));
    }

    /**
     * Starts a production for the first stock target of the workshop that needs one and can have it. It needs one while its container lacks items
     * that no golem can make in one step now. It can have it while no open order of the workshop has a production, could start one, or waits for a
     * planning place, a silo or a work mat, and while a place, a mat and a silo are free.
     * <p>
     * A target that was refused is kept as refused, like an order is, see {@link Productions#ask}.
     */
    public static void ask(ServerLevel level, Workshop workshop) {
        if (!Productions.enabledFor(workshop.id()) || !Productions.ownedBy(level, Optional.of(workshop)) || workshop.stock().isPresent()) {
            return;
        }
        Optional<UUID> storage = WorkshopBoards.liveStorage(level, workshop);
        List<BlockPos> silos = Productions.loadedSilos(level, workshop);
        List<GolemEntity> golems = OrderAccounting.craftingGolems(level, workshop);
        if (storage.isEmpty() || silos.isEmpty() || golems.isEmpty()) {
            return;
        }

        List<StandingOrders.Standing> standing = StandingOrders.list(level, workshop);
        if (standing.isEmpty() || ordersCome(level, workshop)) {
            return;
        }
        if (Productions.collectingIn(level, workshop.id()) >= Productions.placesOf(level, workshop) || !Workshops.of(level).hasRoomForProduction()
                || Productions.freeSpaces(level, silos).isEmpty()) {
            return;
        }

        List<StorageContainer> containers = Productions.linkedContainers(level, storage.get());
        List<Method> methods = WorkshopProductions.methodsOf(level, workshop);
        for (StandingOrders.Standing entry : standing) {
            Optional<StorageContainer> container = sortedAt(containers, entry.container());
            if (container.isEmpty()) {
                continue;
            }
            if (tryStart(level, workshop, storage.get(), golems, silos, methods, container.get(), entry.kind()) == Productions.Start.STARTED) {
                return;
            }
        }
    }

    /**
     * @return whether an open order of the workshop has a production, could start one, or waits for a planning place, a silo or a work mat
     */
    private static boolean ordersCome(ServerLevel level, Workshop workshop) {
        for (Order order : workshop.orders()) {
            if (order.finished()) {
                continue;
            }
            switch (Productions.ask(level, workshop, order).start()) {
                // BUSY: it has a production, or starts one once its runs are done
                case STARTED, BUSY, NO_PLACE, NO_SILO_SPACE, NO_PARTS -> {
                    return true;
                }
                default -> {
                }
            }
        }
        return false;
    }

    private static Optional<StorageContainer> sortedAt(List<StorageContainer> containers, BlockPos key) {
        return containers.stream().filter(found -> found.rank() == StorageRank.SORTED && found.key().equals(key)).findFirst();
    }

    /**
     * Starts the production of one target, when it needs one.
     *
     * @return {@link Productions.Start#STARTED} if it started; otherwise why not, or {@link Productions.Start#NOT_NEEDED} when the target lacks
     * nothing that a production would make
     */
    private static Productions.Start tryStart(ServerLevel level, Workshop workshop, UUID storage, List<GolemEntity> golems, List<BlockPos> silos,
                                              List<Method> methods, StorageContainer container, ItemStack kind) {
        // The exact item the recipes make for this entry of the seal: without a recipe there is nothing to plan
        Optional<Method> method = methods.stream()
                .filter(found -> found.result().is(kind.getItem()) && CraftPlanning.targetOf(level, container, found.result()) > 0)
                .findFirst();
        if (method.isEmpty()) {
            return Productions.Start.NOT_NEEDED;
        }

        ItemStack result = method.get().result().copyWithCount(1);
        int target = CraftPlanning.targetOf(level, container, result);
        int lacks = target - CraftPlanning.countKind(container.handler(), result) - claimedBy(level, workshop, storage, container.key(), result);
        if (lacks <= 0 || !CraftPlanning.hasRoom(container, result)) {
            return Productions.Start.NOT_NEEDED;
        }

        Target key = new Target(workshop.id(), container.key(), ItemResource.of(result));
        long now = level.getGameTime();
        Productions.AskState state = stateOf(level, workshop);
        Asked asked = ASKED.get(key);
        if (asked != null) {
            long age = now - asked.tick();
            if (age < Productions.TICKS_PER_SECOND || (age < Productions.ASK_KEPT_TICKS && asked.amount() == target && asked.state().equals(state))) {
                return asked.start();
            }
        }

        Productions.Start start = plan(level, workshop, storage, golems, silos, methods, method.get(), container.key(), kind, result, target, lacks);
        if (start == Productions.Start.STARTED) {
            ASKED.remove(key);
        } else {
            ASKED.put(key, new Asked(now, target, state, start));
        }
        return start;
    }

    /**
     * @return what a refused answer for a target depends on. Only the workshop's own productions are in it, so the productions of other workshops
     * do not make an unreachable target plan again and again
     */
    private static Productions.AskState stateOf(ServerLevel level, Workshop workshop) {
        Productions.AskState state = Productions.askState(level, workshop);
        return new Productions.AskState(state.revision(), state.parts(), state.settings(), state.research(),
                state.productions().stream().filter(production -> production.workshop().equals(workshop.id())).toList());
    }

    private static Productions.Start plan(ServerLevel level, Workshop workshop, UUID storage, List<GolemEntity> golems, List<BlockPos> silos,
                                          List<Method> methods, Method method, BlockPos container, ItemStack kind, ItemStack result, int target,
                                          int lacks) {
        PLANS.merge(workshop.id(), 1, Integer::sum);
        // Containers give only what is above their stock targets and reservations, so no stock target is used as raw material
        List<ItemStack> stock = Productions.stockOf(level, storage, result);
        if (Productions.coveredInOneStep(level, golems, stock, result, 1)) {
            return Productions.Start.NOT_NEEDED;
        }

        List<Productions.Space> spaces = Productions.freeSpaces(level, silos);
        int free = spaces.stream().mapToInt(Productions.Space::free).sum();
        int depth = Productions.depthOf(level, workshop);
        int perCraft = method.result().getCount();
        int crafts = WorkshopOrders.amountFor(lacks, perCraft) / perCraft;

        ProductionPlan plan = planFor(stock, methods, result, crafts * perCraft, depth);
        if (!fits(plan, free)) {
            boolean tooBig = switch (plan.outcome()) {
                case COMPLETE, TOO_LARGE -> true;
                // With everything it takes at hand: is the amount beyond the silos anyway?
                case MISSING -> Productions.completed(stock, methods, plan, result, crafts * perCraft, depth).silo() > free;
            };
            // The largest amount the silos hold, in whole crafts
            Optional<ProductionPlan> smaller = Optional.empty();
            int low = 1;
            int high = tooBig ? crafts - 1 : 0;
            while (low <= high) {
                int middle = (low + high) >>> 1;
                ProductionPlan tried = planFor(stock, methods, result, middle * perCraft, depth);
                if (fits(tried, free)) {
                    smaller = Optional.of(tried);
                    low = middle + 1;
                } else {
                    high = middle - 1;
                }
            }
            if (smaller.isEmpty()) {
                return switch (plan.outcome()) {
                    case COMPLETE -> Productions.Start.NO_SILO_SPACE;
                    case TOO_LARGE -> Productions.Start.TOO_LARGE;
                    case MISSING -> Productions.Start.MISSING;
                };
            }
            plan = smaller.get();
        }

        if (plan.steps().stream().anyMatch(step -> !step.machine()) && !ProductionCrafts.anyFreeMat(level, workshop)) {
            return Productions.Start.NO_PARTS;
        }
        Optional<List<BlockPos>> chosen = Productions.chooseSilos(spaces, plan.silo());
        if (chosen.isEmpty()) {
            return Productions.Start.NO_SILO_SPACE;
        }

        Order order = new Order(UUID.randomUUID(), result, plan.amount(), 0, Optional.of(container), Optional.empty(), level.getGameTime());
        for (BlockPos pos : chosen.get()) {
            Productions.siloAt(level, pos).orElseThrow().setOwner(Optional.of(order.id()));
        }
        Workshops data = Workshops.of(level);
        data.update(workshop.id(), current -> current.withStock(Optional.of(new StockOrder(order, container, kind, target))));
        data.putProduction(new Production(order.id(), workshop.id(), storage, plan, Production.Stage.COLLECTING, chosen.get(), List.of()));
        data.wake(workshop.id());
        return Productions.Start.STARTED;
    }

    private static ProductionPlan planFor(List<ItemStack> stock, List<Method> methods, ItemStack result, int amount, int depth) {
        return ProductionPlanner.plan(stock, methods, result, amount, depth, ProductionLimits.DEFAULT_WORK).plan();
    }

    private static boolean fits(ProductionPlan plan, int free) {
        return plan.outcome() == ProductionPlan.Outcome.COMPLETE && plan.silo() <= free;
    }

    /**
     * @return how many of the kind the golems of the workshop already owe the container: their runs and the workshop's machine batches
     */
    private static int claimedBy(ServerLevel level, Workshop workshop, UUID storage, BlockPos container, ItemStack kind) {
        int total = MachineBatches.claimedForStock(level, workshop.id(), container, kind);
        for (CraftClaim claim : SharedStorages.of(level).claims(storage).values()) {
            if (claim.container().equals(container) && StorageItems.sameKind(claim.result(), kind)) {
                total += claim.remaining();
            }
        }
        return total;
    }

    /**
     * @return how many of the kind the production of the workshop's stock order still owes the container: what a single-step run must not make
     * again. Nothing once the production returns its items.
     */
    public static int claimedFor(ServerLevel level, Workshop workshop, BlockPos container, ItemStack kind) {
        Optional<StockOrder> stock = workshop.stock()
                .filter(found -> found.container().equals(container) && StorageItems.sameKind(found.order().result(), kind));
        if (stock.isEmpty()) {
            return 0;
        }
        return Productions.of(level, stock.get().order().id())
                .filter(production -> production.stage() != Production.Stage.RETURNING)
                .map(production -> stock.get().order().remaining())
                .orElse(0);
    }

    /**
     * @return the sorted container the stock order delivers into, while it still keeps the target: by the same rules as a single-step stock run,
     * with the seal's say at the delivery. Empty once the container is gone, its target is lowered or removed, or it is full up to the target.
     */
    static Optional<StorageContainer> placeOf(StorageIndex index, StockOrder stock) {
        ItemStack result = stock.order().result();
        return sortedAt(index.containers(StorageRank.SORTED), stock.container()).filter(container -> {
            int target = CraftPlanning.targetOf(index.level(), container, result);
            return target >= stock.target() && CraftPlanning.countKind(container.handler(), result) < target;
        });
    }
}
