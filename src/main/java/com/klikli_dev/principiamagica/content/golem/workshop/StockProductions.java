// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftClaim;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftContainer;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.StorageIndex;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveWall;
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
 * The workshop-wide stock targets that are made in several steps: a workshop keeps a total amount of an item that no golem can make in one step
 * now, so the workshop makes it as a production of a hidden {@link StockOrder}. Everything a production does for an order, it does for that order:
 * it reserves the raw items in storage and fetches them as steps need them, crafts the steps and delivers to the workshop's stock destination, see
 * {@link WorkshopStock#destinationFor}.
 * <p>
 * A workshop makes at most one stock target in steps at a time, and only while no order of a player has or waits for a production. While it runs,
 * what it still has to deliver counts as claimed for its item, see {@link #claimedFor}, so no single-step run fills the same gap again.
 * While any container linked to the workshop is unloaded, stock productions pause so golems never overproduce from uncounted chests.
 */
public final class StockProductions {

    /**
     * A workshop-wide stock target key.
     */
    private record Target(UUID workshop, ItemResource item) {
    }

    /**
     * The last answer for a target that did not start: when it was asked, what the answer depended on, and what it said.
     */
    private record Asked(long tick, int amount, Productions.AskState state, Productions.Start start) {
    }

    private static final Map<Target, Asked> ASKED = new HashMap<>();

    /**
     * The game time until which a target whose production ended without a delivery is left alone, so it does not start again at once.
     */
    private static final Map<Target, Long> RESTING = new HashMap<>();

    /**
     * How long a target rests after a production that delivered nothing.
     */
    public static final int REST_TICKS = 60 * Productions.TICKS_PER_SECOND;

    /**
     * The orders that were seen not to start even without the stock production, with what that depended on, see {@link #yields}.
     */
    private static final Map<UUID, Asked> UNHELPED = new HashMap<>();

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
        RESTING.clear();
        UNHELPED.clear();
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
     * Starts a production for the first stock target of the workshop that needs one and can have it. It needs one while the workshop total lacks
     * items that no golem can make in one step now. It can have it while all linked containers are loaded, no open order of the workshop has a
     * production, could start one, or waits for a planning place, an archive or a work mat, and while a place, a mat and an archive are free.
     */
    public static void ask(ServerLevel level, Workshop workshop) {
        if (!Productions.enabledFor(workshop.id()) || !Productions.ownedBy(level, Optional.of(workshop)) || workshop.stock().isPresent()) {
            return;
        }
        List<ArchiveWall> walls = Productions.loadedWalls(level, workshop);
        List<GolemEntity> golems = OrderAccounting.craftingGolems(level, workshop);
        if (workshop.stockTargets().isEmpty() || !WorkshopStock.allLinksLoaded(level, workshop) || walls.isEmpty() || golems.isEmpty()) {
            return;
        }

        if (ordersCome(level, workshop)) {
            return;
        }
        if (Productions.activeIn(level, workshop.id()) >= Productions.placesOf(level, workshop) || !Workshops.of(level).hasRoomForProduction()
                || Productions.freeSpaces(level, walls).isEmpty()) {
            return;
        }

        List<CraftContainer> containers = Productions.linkedContainers(level, workshop.id());
        List<Method> methods = WorkshopProductions.methodsOf(level, workshop);
        for (StockTarget entry : workshop.stockTargets()) {
            if (tryStart(level, workshop, workshop.id(), golems, walls, containers, methods, entry) == Productions.Start.STARTED) {
                return;
            }
        }
    }

    /**
     * @return whether an open order of the workshop has a production, could start one, or waits for a planning place, an archive or a work mat
     */
    private static boolean ordersCome(ServerLevel level, Workshop workshop) {
        for (Order order : workshop.orders()) {
            if (order.finished()) {
                continue;
            }
            switch (Productions.ask(level, workshop, order).start()) {
                case STARTED, BUSY, NO_PLACE, NO_ARCHIVE_SPACE, NO_PARTS, NO_ARCHIVE -> {
                    return true;
                }
                default -> {
                }
            }
        }
        return false;
    }

    /**
     * Starts the production of one workshop-wide target, when it needs one.
     */
    private static Productions.Start tryStart(ServerLevel level, Workshop workshop, UUID storage, List<GolemEntity> golems, List<ArchiveWall> walls,
                                              List<CraftContainer> containers, List<Method> methods, StockTarget entry) {
        Optional<Method> method = methods.stream()
                .filter(found -> ItemStack.isSameItemSameComponents(found.result(), entry.item()))
                .findFirst();
        if (method.isEmpty()) {
            return Productions.Start.NOT_NEEDED;
        }

        ItemStack result = method.get().result().copyWithCount(1);
        int target = entry.amount();
        int have = WorkshopStock.countIn(containers, result);
        int onWay = claimedBy(level, workshop, containers, result);
        int lacks = target - have - onWay;
        if (lacks <= 0) {
            return Productions.Start.NOT_NEEDED;
        }

        Optional<CraftContainer> destination = golems.getFirst().getWorkplace(level)
                .flatMap(place -> WorkshopStock.destinationFor(new StorageIndex(level, place), workshop, golems.getFirst().blockPosition(), result));
        if (destination.isEmpty() || !CraftPlanning.hasRoom(destination.get(), result)) {
            return Productions.Start.NOT_NEEDED;
        }

        Target key = new Target(workshop.id(), ItemResource.of(result));
        long now = level.getGameTime();
        if (now < RESTING.getOrDefault(key, 0L)) {
            return Productions.Start.NOT_NEEDED;
        }
        Productions.AskState state = stateOf(level, workshop);
        Asked asked = ASKED.get(key);
        if (asked != null) {
            long age = now - asked.tick();
            if (age < Productions.TICKS_PER_SECOND || (age < Productions.ASK_KEPT_TICKS && asked.amount() == target && asked.state().equals(state))) {
                return asked.start();
            }
        }

        Productions.Start start = plan(level, workshop, storage, golems, walls, methods, method.get(), result, target, lacks);
        if (start == Productions.Start.STARTED) {
            ASKED.remove(key);
        } else {
            ASKED.put(key, new Asked(now, target, state, start));
        }
        return start;
    }

    /**
     * @return what a refused answer for a target depends on. Only the workshop's own productions are in it.
     */
    private static Productions.AskState stateOf(ServerLevel level, Workshop workshop) {
        Productions.AskState state = Productions.askState(level, workshop);
        return new Productions.AskState(state.revision(), state.parts(), state.settings(), state.research(),
                state.productions().stream().filter(production -> production.workshop().equals(workshop.id())).toList());
    }

    private static Productions.Start plan(ServerLevel level, Workshop workshop, UUID storage, List<GolemEntity> golems, List<ArchiveWall> walls,
                                          List<Method> methods, Method method, ItemStack result, int target, int lacks) {
        PLANS.merge(workshop.id(), 1, Integer::sum);
        List<ItemStack> stock = Productions.stockOf(level, storage, result);
        if (Productions.coveredInOneStep(level, golems, stock, result, 1)) {
            return Productions.Start.NOT_NEEDED;
        }

        List<Productions.WallSpace> spaces = Productions.freeSpaces(level, walls);
        int depth = Productions.depthOf(level, workshop);
        int perCraft = method.result().getCount();
        int crafts = WorkshopOrders.amountFor(lacks, perCraft) / perCraft;

        ProductionPlan plan = planFor(stock, methods, result, crafts * perCraft, depth);
        if (!fits(plan, spaces)) {
            boolean tooBig = switch (plan.outcome()) {
                case COMPLETE, TOO_LARGE -> true;
                case MISSING -> !fits(Productions.completed(stock, methods, plan, result, crafts * perCraft, depth), spaces);
            };
            Optional<ProductionPlan> smaller = Optional.empty();
            int low = 1;
            int high = tooBig ? crafts - 1 : 0;
            while (low <= high) {
                int middle = (low + high) >>> 1;
                ProductionPlan tried = planFor(stock, methods, result, middle * perCraft, depth);
                if (fits(tried, spaces)) {
                    smaller = Optional.of(tried);
                    low = middle + 1;
                } else {
                    high = middle - 1;
                }
            }
            if (smaller.isEmpty()) {
                return switch (plan.outcome()) {
                    case COMPLETE -> Productions.Start.NO_ARCHIVE_SPACE;
                    case TOO_LARGE -> Productions.Start.TOO_LARGE;
                    case MISSING -> Productions.Start.MISSING;
                };
            }
            plan = smaller.get();
        }

        if (plan.steps().stream().anyMatch(step -> !step.machine()) && !ProductionCrafts.anyFreeMat(level, workshop)) {
            return Productions.Start.NO_PARTS;
        }
        Optional<List<BlockPos>> chosen = Productions.chooseSlates(spaces, plan.slots(), plan.producedKinds());
        if (chosen.isEmpty()) {
            return Productions.Start.NO_ARCHIVE_SPACE;
        }

        Order order = new Order(UUID.randomUUID(), result, plan.amount(), 0, workshop.settings().delivery(), Optional.empty(), level.getGameTime(), false);
        for (BlockPos pos : chosen.get()) {
            Productions.slateAt(level, pos).orElseThrow().setOwner(Optional.of(order.id()));
        }
        Workshops data = Workshops.of(level);
        data.update(workshop.id(), current -> current.withStock(Optional.of(new StockOrder(order, result, target))));
        data.putProduction(new Production(order.id(), workshop.id(), storage, plan, Production.Stage.CRAFTING, chosen.get(), List.of(), List.of(), List.of(), List.of()));
        data.wake(workshop.id());
        return Productions.Start.STARTED;
    }

    private static ProductionPlan planFor(List<ItemStack> stock, List<Method> methods, ItemStack result, int amount, int depth) {
        return ProductionPlanner.plan(stock, methods, result, amount, depth, ProductionLimits.DEFAULT_WORK).plan();
    }

    private static boolean fits(ProductionPlan plan, List<Productions.WallSpace> spaces) {
        return plan.outcome() == ProductionPlan.Outcome.COMPLETE
                && Productions.chooseSlates(spaces, plan.slots(), plan.producedKinds()).isPresent();
    }

    /**
     * @return whether a stock production has not consumed anything yet: no craft is finished or made, and nothing runs in a machine. Only such a
     * production gives way to an order of a player.
     */
    private static boolean untouched(Production production) {
        return production.finished().isEmpty()
                && production.working().stream().allMatch(work -> work.made() == 0)
                && production.running().isEmpty();
    }

    /**
     * @return how many of the kind the golems of the workshop already owe for its stock target: their stock runs and the workshop's machine batches
     */
    private static int claimedBy(ServerLevel level, Workshop workshop, List<CraftContainer> containers, ItemStack kind) {
        int total = 0;
        for (CraftContainer container : containers) {
            total += MachineBatches.claimedForStock(level, workshop.id(), container.key(), kind);
        }
        for (CraftClaim claim : Workshops.of(level).claims(workshop.id()).values()) {
            if (claim.purpose() instanceof CraftPurpose.Stock && StorageItems.sameKind(claim.result(), kind)) {
                total += claim.remaining();
            }
        }
        return total;
    }

    /**
     * @return how many of the kind the production of the workshop's stock order still owes: what a single-step run must not make again.
     * Nothing once the production returns its items.
     */
    public static int claimedFor(ServerLevel level, Workshop workshop, ItemStack kind) {
        Optional<StockOrder> stock = workshop.stock()
                .filter(found -> StorageItems.sameKind(found.order().result(), kind));
        if (stock.isEmpty()) {
            return 0;
        }
        return Productions.of(level, stock.get().order().id())
                .filter(production -> production.stage() != Production.Stage.RETURNING)
                .map(production -> stock.get().order().remaining())
                .orElse(0);
    }

    /**
     * The stock order is gone with its production. A target that got nothing rests for {@link #REST_TICKS}.
     */
    static void ended(ServerLevel level, UUID workshop, StockOrder stock) {
        if (stock.order().delivered() == 0) {
            RESTING.put(new Target(workshop, ItemResource.of(stock.order().result())), level.getGameTime() + REST_TICKS);
        }
    }

    /**
     * Whether the production is the workshop's stock production and has nothing left to do: its order is filled, the target was lowered or removed,
     * or the workshop total already meets the target. While any linked container is unloaded, it waits.
     */
    static boolean over(ServerLevel level, Workshop workshop, Production production) {
        Optional<StockOrder> stock = stockOf(workshop, production);
        if (stock.isEmpty()) {
            return false;
        }
        if (stock.get().order().finished()) {
            return true;
        }

        if (!WorkshopStock.allLinksLoaded(level, workshop)) {
            return false;
        }

        ItemStack result = stock.get().order().result();
        int target = workshop.stockTargetOf(result);
        if (target < stock.get().target()) {
            return true;
        }
        int total = WorkshopStock.countTotal(level, workshop, result);
        return total >= target;
    }

    /**
     * Whether the stock production gives way to an order of a player: it has not consumed anything yet, and an open order that now waits for a place,
     * archive slots or items would start without it. A production that has finished or made crafts, or runs in a machine, finishes.
     */
    static boolean yields(ServerLevel level, Workshop workshop, Production production) {
        if (production.stage() != Production.Stage.CRAFTING || !untouched(production) || stockOf(workshop, production).isEmpty()) {
            return false;
        }

        long now = level.getGameTime();
        Productions.AskState state = stateOf(level, workshop);
        for (Order order : workshop.orders()) {
            if (order.finished()) {
                continue;
            }
            Productions.Start start = Productions.ask(level, workshop, order).start();
            if (start != Productions.Start.NO_PLACE && start != Productions.Start.NO_ARCHIVE_SPACE && start != Productions.Start.MISSING) {
                continue;
            }
            Asked unhelped = UNHELPED.get(order.id());
            if (unhelped != null && now - unhelped.tick() < Productions.ASK_KEPT_TICKS && unhelped.state().equals(state)) {
                continue;
            }

            Productions.Start without = Productions.wouldStart(level, workshop, order, production).start();
            if (without == Productions.Start.STARTED || (start == Productions.Start.MISSING && without == Productions.Start.NOT_NEEDED)) {
                UNHELPED.remove(order.id());
                return true;
            }
            UNHELPED.put(order.id(), new Asked(now, order.remaining(), state, without));
        }
        return false;
    }

    private static Optional<StockOrder> stockOf(Workshop workshop, Production production) {
        return production.stage() == Production.Stage.RETURNING
                ? Optional.empty()
                : workshop.stock().filter(found -> found.order().id().equals(production.order()));
    }

    /**
     * @return the container the stock order delivers into, while the target still applies and is short
     */
    static Optional<CraftContainer> placeOf(StorageIndex index, Workshop workshop, StockOrder stock, BlockPos near) {
        ItemStack result = stock.order().result();
        if (!WorkshopStock.allLinksLoaded(index.level(), workshop)) {
            return Optional.empty();
        }
        int target = workshop.stockTargetOf(result);
        if (target < stock.target() || WorkshopStock.countIn(index.linked(), result) >= target) {
            return Optional.empty();
        }
        return WorkshopStock.destinationFor(index, workshop, near, result);
    }
}
