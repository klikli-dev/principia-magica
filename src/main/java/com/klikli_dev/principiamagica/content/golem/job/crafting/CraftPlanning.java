// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopRecipes;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopDelivery;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workshop.DeliveryRecords;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.StockProductions;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopStock;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * The rules of the crafting job that do not depend on the golem's behaviour: what a stock target asks for, how much of a container may leave it,
 * which ingredients the pouch holds for a craft, and what one craft does. The behaviours in this package only decide when to call these.
 * <p>
 * Containers: see {@link CraftContainer}. Items are taken from the supply containers, results go into the deposit containers, and leftovers go back
 * into the supply containers. An order's items are fetched from any linked container.
 * <p>
 * Stock: workshop-wide keep-in-stock targets are saved on the {@link Workshop}, see {@link WorkshopStock}. Ingredients may be taken from any
 * supply container regardless of stock targets; only active production reservations are held back.
 * <p>
 * Chunks: every container is read only if its chunk is loaded.
 */
public final class CraftPlanning {

    /**
     * The most crafts a golem plans in one batch, so its pouch can hold the batch's ingredients and results.
     */
    public static final int BATCH_MAX = 8;

    /**
     * Ticks one craft takes at full work speed. The sitting animation loops every 2.6 seconds, so a craft lasts one loop.
     */
    public static final int CRAFT_TICKS = 52;

    /**
     * Ticks a behaviour waits after it found nothing to do, before it scans again.
     */
    public static final int COOLDOWN_TICKS = 100;

    /**
     * Ticks a behaviour waits after it reported a blocked reason. Shorter than the time a blocker stays shown, so the reason does not flicker
     * between scans.
     */
    public static final int BLOCKED_RESCAN_TICKS = 20;

    /**
     * Ticks a delivery waits while its golem's membership is still settling: one tick settles it, so the golem decides again after two.
     */
    public static final int SETTLE_TICKS = 2;

    /**
     * The return tier of a container that has no room for a leftover, see {@link #returnTier}.
     */
    public static final int NO_TIER = Integer.MAX_VALUE;

    /**
     * A deposit container that needs crafts of the result, and how many crafts it needs.
     *
     * @param container the container
     * @param crafts    the crafts needed to reach the stock target, within the batch maximum
     */
    public record Goal(CraftContainer container, int crafts, CraftPurpose purpose) {
    }

    /**
     * What a pouch can do for a batch.
     *
     * @param achievable   how many crafts the pouch holds the ingredients for
     * @param missing      the predicate of the cell that stops the next craft, empty if the whole batch is achievable or no cell can be named
     * @param example      one example item of that cell, the item its tablet's pattern holds there; empty if no cell stops the craft
     * @param missingItems all ingredients the next craft is short of, with exact missing amounts (merged by example item)
     */
    public record Shortfall(int achievable, Optional<Predicate<ItemStack>> missing, ItemStack example, List<MissingItem> missingItems) {
        public Shortfall(int achievable, Optional<Predicate<ItemStack>> missing, ItemStack example) {
            this(achievable, missing, example, example.isEmpty() ? List.of() : List.of(new MissingItem(example.copyWithCount(1), 1)));
        }
    }

    /**
     * Converts missing cell positions into merged {@link MissingItem} entries using the tablet's displayed example items.
     */
    public static List<MissingItem> missingItems(TabletRecipe tablet, List<CraftPlanner.MissingCell> cells) {
        List<MissingItem> out = new ArrayList<>();
        for (CraftPlanner.MissingCell missing : cells) {
            MissingItem.addTo(out, exampleOf(tablet, missing.cell()), missing.count());
        }
        return List.copyOf(out);
    }

    /**
     * Converts missing cell positions into merged {@link MissingItem} entries using the golem's tablet's displayed example items.
     */
    public static List<MissingItem> missingItems(GolemEntity golem, List<CraftPlanner.MissingCell> cells) {
        return missingItems(tabletOf(golem), cells);
    }

    /**
     * @return one example item of the tablet's cell, the item the pattern holds there, or empty for no cell or an empty one
     */
    public static ItemStack exampleOf(GolemEntity golem, int cell) {
        return exampleOf(tabletOf(golem), cell);
    }

    /**
     * @return one example item of the cell of the tablet's pattern, see {@link #exampleOf(GolemEntity, int)}
     */
    public static ItemStack exampleOf(TabletRecipe tablet, int cell) {
        List<ItemStack> pattern = tablet.pattern();
        return cell >= 0 && cell < pattern.size() && !pattern.get(cell).isEmpty() ? pattern.get(cell).copyWithCount(1) : ItemStack.EMPTY;
    }

    /**
     * What a run's tablet makes: the recipe, the predicate of each cell and the craft check of the recipe, see {@link CraftPlanner}.
     *
     * @param resolved the recipe the tablet names and its result
     * @param cells    the predicate of each cell, empty for an empty cell
     * @param crafting the craft check
     * @param tablet   the tablet resolved, the copy a new run takes, see {@link CraftRun#tablet()}
     */
    public record CraftSetup(TabletRecipes.Resolved resolved, List<Optional<Predicate<ItemStack>>> cells, CraftPlanner.Crafting crafting,
                             TabletRecipe tablet) {
    }

    /**
     * @return the tablet the golem crafts from: the tablet of its open run, else the source of a new run, see {@link WorkshopRecipes#sourceFor}.
     * A run keeps its copy, see {@link CraftRun}. Without a source, the golem's own tablet. A machine run has no tablet, so it has no crafting
     * setup: the empty tablet, which resolves to nothing.
     */
    public static TabletRecipe tabletOf(GolemEntity golem) {
        CraftRun run = golem.getCraftRun();
        return run != null ? run.tablet().orElse(TabletRecipe.EMPTY) : RecipeTabletItem.recipeOf(golem.getTablet());
    }

    /**
     * The result of one craft.
     */
    public enum Outcome {
        /**
         * The craft happened: the ingredients are gone, the result and the remainders are in the pouch.
         */
        CRAFTED,
        /**
         * The pouch does not hold the ingredients for a craft that makes the run's result. Picked items that make another result count as missing.
         */
        MISSING,
        /**
         * The pouch has no room for the result and the remainders.
         */
        NO_ROOM,
        /**
         * The tablet's recipe no longer exists, or no longer makes the tablet's result from its pattern.
         */
        RECIPE_GONE
    }

    private CraftPlanning() {
    }

    /**
     * @return every usable container of the workplace's supply and deposit links, see {@link StorageIndex#linked}
     */
    public static List<CraftContainer> linked(ServerLevel level, Workplace workplace) {
        return new StorageIndex(level, workplace).linked();
    }

    /**
     * @return the items of the kind in the handler, see {@link StorageItems#sameKind}
     */
    public static int countKind(ResourceHandler<ItemResource> handler, ItemStack kind) {
        int count = 0;
        for (int slot = 0; slot < handler.size(); slot++) {
            ItemResource resource = handler.getResource(slot);
            if (!resource.isEmpty() && StorageItems.sameKind(resource.toStack(), kind)) {
                count += handler.getAmountAsInt(slot);
            }
        }
        return count;
    }

    /**
     * @return how many of the kind may leave the container: its count minus what collecting productions reserve in it, never below zero.
     * Stock targets do not hold items back.
     */
    public static int takeable(Level level, CraftContainer container, ItemStack kind) {
        return Math.max(0, countKind(container.handler(), kind) - reservedFor(level, container, kind));
    }

    /**
     * @return how many of the kind the collecting productions reserve in the container, see {@link Productions#reservedAt}
     */
    static int reservedFor(Level level, CraftContainer container, ItemStack kind) {
        return level instanceof ServerLevel server ? Productions.reservedAt(server, container, kind) : 0;
    }

    /**
     * @return how many of the kind the other golems of the golem's workshop already owe for its stock target: their stock runs,
     * the workshop's machine batches for stock, and any active stock production.
     */
    public static int claimedByOthers(ServerLevel level, GolemEntity golem, BlockPos container, ItemStack kind) {
        return WorkshopBoards.boardWorkshopOf(level, golem)
                .map(workshop -> WorkshopStock.claimedByOthers(level, workshop, kind, Optional.of(golem.getUUID())))
                .orElse(0);
    }

    /**
     * Finds a workshop-wide keep-in-stock goal for the result. Counts across all linked containers (each physical container once)
     * plus all in-flight stock claims, machine batches, and stock productions. Pauses (returns empty) while any linked container
     * of the workshop is unloaded so golems never overproduce from uncounted chests.
     *
     * @return the goal, or empty if the workshop has no target, is paused, already has enough, or has no usable destination
     */
    public static Optional<Goal> findGoal(ServerLevel level, GolemEntity golem, Workplace workplace, ItemStack result) {
        return findGoal(new StorageIndex(level, workplace), golem, result);
    }

    /**
     * {@link #findGoal(ServerLevel, GolemEntity, Workplace, ItemStack)} with the containers taken from a shared index.
     */
    public static Optional<Goal> findGoal(StorageIndex index, GolemEntity golem, ItemStack result) {
        ServerLevel level = index.level();
        Optional<Workshop> found = WorkshopBoards.boardWorkshopOf(level, golem);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        Workshop workshop = found.get();
        int target = workshop.stockTargetOf(result);
        if (target <= 0 || !WorkshopStock.allLinksLoaded(level, workshop)) {
            return Optional.empty();
        }

        int have = WorkshopStock.countIn(index.linked(), result);
        int onWay = WorkshopStock.claimedByOthers(level, workshop, result, Optional.of(golem.getUUID()));
        int deficit = target - have - onWay;
        if (deficit <= 0) {
            return Optional.empty();
        }

        Optional<CraftContainer> destination = WorkshopStock.destinationFor(index, workshop, golem.blockPosition(), result);
        if (destination.isEmpty()) {
            return Optional.empty();
        }

        int perCraft = Math.max(1, result.getCount());
        int crafts = Math.min(BATCH_MAX, (deficit + perCraft - 1) / perCraft);
        return Optional.of(new Goal(destination.get(), crafts, new CraftPurpose.Stock(destination.get().key())));
    }

    /**
     * Ends the golem's run if it is for an order that is gone: no workshop, no such order, or the order is finished. The run's pouch stays, and goes
     * back to storage as leftovers. A stock run is never ended here.
     *
     * @return true if the run was ended
     */
    public static boolean endIfOrderGone(ServerLevel level, GolemEntity golem) {
        CraftRun run = golem.getCraftRun();
        if (run == null || !(run.purpose() instanceof CraftPurpose.Order order)) {
            return false;
        }

        boolean gone = WorkshopBoards.boardWorkshopOf(level, golem)
                .flatMap(workshop -> workshop.order(order.order()))
                .map(Order::finished)
                .orElse(true);
        if (gone) {
            golem.endCraftRun();
        }
        return gone;
    }

    /**
     * Trims the golem's run to what is still free for it, so a run restored after a pickup or a save never claims more than the order or the stock still
     * needs. An order run may claim what the order has left after the other golems' claims; a stock run may craft what the container still misses.
     * A run that no longer fits drops the crafts that do not fit; results in the pouch that do not fit end the run, and go back to storage as leftovers.
     * A run with nothing left to craft or deliver ends.
     */
    public static void trimRun(ServerLevel level, GolemEntity golem) {
        CraftRun run = golem.getCraftRun();
        if (run == null) {
            return;
        }

        Optional<Integer> free = freeFor(level, golem, run);
        if (free.isEmpty()) {
            return;
        }

        if (run.remaining(golem.getPouch()) <= free.get()) {
            return;
        }

        ItemStack result = run.result();
        int pouch = golem.getPouch().count(stack -> ItemStack.isSameItemSameComponents(stack, result));
        int room = free.get() - pouch;
        int per = Math.max(1, result.getCount());
        if (run.purpose() instanceof CraftPurpose.Self) {
            // A self-crafting run makes whole crafts up to the golem's remaining amount (or unlimited)
            golem.setCraftRun(run.withCrafts(Math.min(run.crafts(), (Math.max(0, room) + per - 1) / per)));
            return;
        }
        if (run.purpose() instanceof CraftPurpose.Stock && free.get() > 0) {
            // A stock run makes whole crafts until the target is reached, as findGoal plans it: the surplus of the last craft goes into the
            // container with the rest
            golem.setCraftRun(run.withCrafts(Math.min(run.crafts(), (Math.max(0, room) + per - 1) / per)));
            return;
        }
        if (room < 0 && pouch > 0 && run.crafts() == 0 && toRecord(level, golem, run.purpose())) {
            // A run to a record needs no room: the record takes what the order still owes, and the surplus of the last craft stays in the pouch as
            // leftovers. The run keeps its pouch to deliver the owed results, and makes no more crafts.
            golem.setCraftRun(run.withCrafts(0));
            return;
        }
        if (room < 0) {
            golem.endCraftRun();
            return;
        }

        // An order to the player rounds up to whole crafts: its surplus is returned as leftovers, see craftsFor. Other orders keep the whole crafts only.
        int crafts = toRecord(level, golem, run.purpose()) ? (room + per - 1) / per : room / per;
        if (crafts == 0 && pouch == 0) {
            golem.endCraftRun();
            return;
        }
        golem.setCraftRun(run.withCrafts(crafts));
    }

    /**
     * @return how many results the run may still make, not counting its own claim: for an order what the order has left after the other claims, for a
     * stock target what the container still misses after the other claims. Empty if the purpose has no accounting now, the run's end is decided elsewhere.
     */
    private static Optional<Integer> freeFor(ServerLevel level, GolemEntity golem, CraftRun run) {
        if (run.purpose() instanceof CraftPurpose.Self) {
            if (golem.isCraftUnlimited()) {
                return Optional.empty();
            }
            return Optional.of(Math.max(0, golem.getCraftAmount() - golem.ownBatchClaimFor(run.result())));
        }
        if (run.purpose() instanceof CraftPurpose.Order order) {
            return WorkshopBoards.boardWorkshopOf(level, golem).flatMap(workshop -> workshop.order(order.order())
                    .map(open -> open.remaining() - OrderAccounting.claimedByOthers(level, workshop, order.order(), golem.getUUID())));
        }

        return WorkshopBoards.boardWorkshopOf(level, golem).flatMap(workshop -> {
            if (!WorkshopStock.allLinksLoaded(level, workshop)) {
                return Optional.empty();
            }
            int target = workshop.stockTargetOf(run.result());
            if (target <= 0) {
                return Optional.of(0);
            }
            int have = WorkshopStock.countTotal(level, workshop, run.result());
            if (have < 0) {
                return Optional.empty();
            }
            int onWay = WorkshopStock.claimedByOthers(level, workshop, run.result(), Optional.of(golem.getUUID()));
            return Optional.of(Math.max(0, target - have - onWay));
        });
    }

    /**
     * @return how many results the run may hand into its purpose's container: the order's remaining amount for an order, which keeps an order from
     * taking surplus, and no limit for stock
     */
    public static int deliveryLimit(ServerLevel level, GolemEntity golem, CraftPurpose purpose) {
        if (purpose instanceof CraftPurpose.Self) {
            return golem.isCraftUnlimited() ? Integer.MAX_VALUE : Math.max(0, golem.getCraftAmount());
        }
        if (!(purpose instanceof CraftPurpose.Order order)) {
            return Integer.MAX_VALUE;
        }

        return WorkshopBoards.boardWorkshopOf(level, golem)
                .flatMap(workshop -> workshop.order(order.order()))
                .map(Order::remaining)
                .orElse(0);
    }

    /**
     * What a delivery of a run did, see {@link #deliverRun}.
     */
    public enum Delivery {
        /**
         * Results moved into the container.
         */
        MOVED,
        /**
         * The run ended: its order is finished or gone, and its results stay in the pouch, to go back to storage with the leftovers.
         */
        ENDED,
        /**
         * Nothing is decided yet, the golem's membership is still being settled: the golem waits a moment and asks again.
         */
        SETTLING,
        /**
         * The container has no room for the results.
         */
        NO_ROOM
    }

    /**
     * Delivers the results of a run into its stock container: the place the golem stands at for the delivery.
     *
     * @return what the delivery did
     */
    public static Delivery deliverRun(ServerLevel level, GolemEntity golem, CraftRun run, CraftContainer stock) {
        int limit = deliveryLimit(level, golem, run.purpose());
        if (limit == 0) {
            // Nothing may be delivered: the order is finished or gone, or the golem is not in its workshop. While the golem's membership is still
            // settling the answer is not known yet, so the golem waits; otherwise the run ends, and its results stay in the pouch as leftovers.
            if (golem.membershipSettling()) {
                return Delivery.SETTLING;
            }
            golem.endCraftRun();
            return Delivery.ENDED;
        }

        // Only a place the player chose ignores its seal: an order's target or the workshop's delivery place.
        // An automatic stock run and an automatic order keep the seal rule at the moment of delivery.
        boolean hasDelivery = WorkshopBoards.boardWorkshopOf(level, golem)
                .flatMap(workshop -> workshop.settings().delivery()).isPresent();
        boolean sealed = run.purpose() instanceof CraftPurpose.Order
                ? automaticOrder(level, golem, run.purpose()).isPresent()
                : run.purpose() instanceof CraftPurpose.Stock && !hasDelivery;
        int moved = deliverInto(level, stock, golem.getPouch(), run.result(), limit, sealed);
        if (moved == 0) {
            return Delivery.NO_ROOM;
        }

        return afterDelivery(level, golem, run, moved);
    }

    /**
     * True if the run's order goes to its player's delivery record, see {@link Order#toPlayer}. Such a run delivers with {@link #deliverToRecord}, to a
     * place that needs no room.
     */
    public static boolean toRecord(ServerLevel level, GolemEntity golem, CraftPurpose purpose) {
        return purpose instanceof CraftPurpose.Order owned
                && WorkshopBoards.boardWorkshopOf(level, golem).flatMap(workshop -> workshop.order(owned.order())).map(Order::toPlayer).orElse(false);
    }

    /**
     * Moves the run's results from the pouch into the record of the order's player, in this step: the record takes what it has room for, the pouch
     * keeps the rest, and {@code delivered} counts what moved. A run to a record never needs a container with room.
     */
    public static Delivery deliverToRecord(ServerLevel level, GolemEntity golem, CraftRun run) {
        int limit = deliveryLimit(level, golem, run.purpose());
        if (limit == 0) {
            if (golem.membershipSettling()) {
                return Delivery.SETTLING;
            }
            golem.endCraftRun();
            return Delivery.ENDED;
        }

        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        Optional<UUID> player = workshop.flatMap(found -> found.order(((CraftPurpose.Order) run.purpose()).order())).flatMap(Order::placedBy);
        if (workshop.isEmpty() || player.isEmpty()) {
            golem.endCraftRun();
            return Delivery.ENDED;
        }

        int held = golem.getPouch().count(stack -> ItemStack.isSameItemSameComponents(stack, run.result()));
        int offer = Math.min(limit, held);
        if (offer <= 0) {
            return Delivery.NO_ROOM;
        }

        UUID order = ((CraftPurpose.Order) run.purpose()).order();
        int left = DeliveryRecords.deposit(level, workshop.get().id(), player.get(), order, run.result().copyWithCount(offer));
        int moved = offer - left;
        if (moved == 0) {
            return Delivery.NO_ROOM;
        }

        golem.getPouch().removeKind(run.result(), moved);
        return afterDelivery(level, golem, run, moved);
    }

    /**
     * After {@code moved} results left the pouch for the run's order: the run ends when the pouch holds none of them, otherwise it keeps its claim,
     * which is what the pouch still holds, see {@link CraftRun#remaining}.
     */
    private static Delivery afterDelivery(ServerLevel level, GolemEntity golem, CraftRun run, int moved) {
        RunChooser.wakeScope(level, golem);
        if (run.purpose() instanceof CraftPurpose.Self) {
            golem.recordSelfDelivered(moved);
        } else {
            recordDelivered(level, golem, run.purpose(), moved);
        }
        if (golem.getPouch().count(stack -> ItemStack.isSameItemSameComponents(stack, run.result())) == 0) {
            golem.endCraftRun();
        } else if (!endIfOrderGone(level, golem)) {
            golem.syncCraftClaim();
        }
        return Delivery.MOVED;
    }

    /**
     * The place a run to a record walks to: the order's own place or the workshop's delivery place if it is a linked loaded container, else the
     * nearest linked loaded container. Needs no room. Empty if none is loaded.
     */
    public static Optional<CraftContainer> recordPlaceOf(ServerLevel level, GolemEntity golem, CraftPurpose purpose) {
        if (!(purpose instanceof CraftPurpose.Order owned)) {
            return Optional.empty();
        }

        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        Optional<Order> order = workshop.flatMap(found -> found.order(owned.order())).filter(Order::toPlayer);
        if (order.isEmpty()) {
            return Optional.empty();
        }

        return golem.getWorkplace(level).flatMap(place -> recordPlace(new StorageIndex(level, place), golem, order.get(),
                workshop.get().settings().delivery()));
    }

    /**
     * The container a to-record order's items are delivered at, see {@link #recordPlaceOf}. The choice does not depend on the container's room.
     */
    public static Optional<CraftContainer> recordPlace(StorageIndex index, GolemEntity golem, Order order, Optional<BlockPos> delivery) {
        ServerLevel level = index.level();
        Optional<BlockPos> wanted = order.target().or(() -> delivery);
        if (wanted.isPresent()) {
            BlockPos key = WorkshopDelivery.keyOf(level, wanted.get());
            return index.linkedAt(key).filter(container -> level.isLoaded(container.pos()));
        }

        Comparator<CraftContainer> nearest = Comparator.comparingDouble(container -> container.pos().distSqr(golem.blockPosition()));
        return index.linked().stream().filter(container -> level.isLoaded(container.pos())).min(nearest);
    }

    /**
     * @return how many of the result the loaded containers of the index hold above their own stock targets: what a golem may fetch for an order
     * without touching a stock target
     */
    public static int stockFor(StorageIndex index, ItemStack result) {
        ItemStack kind = result.copyWithCount(1);
        int total = 0;
        for (CraftContainer container : index.linked()) {
            if (index.level().isLoaded(container.pos())) {
                total += takeable(index.level(), container, kind);
            }
        }
        return total;
    }

    /**
     * @return how many crafts of {@code perCraft} results make up the {@code needed} results, rounded up to whole crafts, and at most a batch. Zero if
     * nothing is needed. The rounding can make one craft more than the order's rest; its surplus goes back to storage as leftovers.
     */
    public static int craftsFor(int needed, int perCraft) {
        if (needed <= 0) {
            return 0;
        }
        return Math.min(BATCH_MAX, (needed + perCraft - 1) / perCraft);
    }

    /**
     * Fetches results for a to-record order from one loaded container, in one step: the items leave the container and enter the record in the same
     * step, so none waits in a pouch and no claim is needed. Takes no more than the container's stock target allows, and no more than the order still
     * needs, and only what the record takes: the rest stays in the container.
     *
     * @return how many moved
     */
    public static int fetchForRecord(ServerLevel level, Workshop workshop, Order order, CraftContainer container, ItemStack result) {
        if (!order.toPlayer() || order.placedBy().isEmpty() || !level.isLoaded(container.pos())) {
            return 0;
        }

        ItemStack kind = result.copyWithCount(1);
        int want = Math.min(takeable(level, container, kind), OrderAccounting.free(level, workshop, order));
        int accept = Math.min(want, DeliveryRecords.room(level, order.id(), kind.copyWithCount(Math.max(0, want))));
        if (accept <= 0) {
            return 0;
        }

        ResourceHandler<ItemResource> handler = container.handler();
        try (Transaction transaction = Transaction.openRoot()) {
            int extracted = 0;
            for (int slot = 0; slot < handler.size() && extracted < accept; slot++) {
                ItemResource resource = handler.getResource(slot);
                if (resource.isEmpty() || !ItemStack.isSameItemSameComponents(resource.toStack(), kind)) {
                    continue;
                }
                int take = Math.min(accept - extracted, handler.getAmountAsInt(slot));
                extracted += handler.extract(slot, resource, take, transaction);
            }

            if (extracted <= 0) {
                return 0;
            }

            // The record had room for the accepted count when it was counted above, and nothing changed since: it takes all of it
            DeliveryRecords.deposit(level, workshop.id(), order.placedBy().get(), order.id(), kind.copyWithCount(extracted));
            // The order's delivered count rises with the record: the same step, see OrderAccounting.recordDelivery
            OrderAccounting.recordDelivery(level, workshop.id(), order.id(), extracted);
            transaction.commit();
            return extracted;
        }
    }

    /**
     * Records what a container accepted from the golem's run: for an order, the order's delivered count grows by it. Stock runs have no accounting.
     */
    public static void recordDelivered(ServerLevel level, GolemEntity golem, CraftPurpose purpose, int moved) {
        if (!(purpose instanceof CraftPurpose.Order order)) {
            return;
        }

        WorkshopBoards.boardWorkshopOf(level, golem)
                .ifPresent(workshop -> OrderAccounting.recordDelivery(level, workshop.id(), order.order(), moved));
    }

    /**
     * The container an order delivers to. A wanted container (the order's target, else the workshop's delivery setting) may be any linked container,
     * of any role or seal. Without one, it is a deposit container that admits the item: one with room before a full one, among those one whose
     * filtering seal admits the item before one without a filtering seal, then the nearest. Empty if no deposit container admits it: the order has no
     * target.
     */
    public static Optional<CraftContainer> deliveryFor(ServerLevel level, GolemEntity golem, Workplace workplace, Order order,
                                                          Optional<BlockPos> delivery, ItemStack result) {
        return deliveryFor(new StorageIndex(level, workplace), golem, order, delivery, result);
    }

    /**
     * {@link #deliveryFor(ServerLevel, GolemEntity, Workplace, Order, Optional, ItemStack)} with the containers taken from a shared index.
     */
    public static Optional<CraftContainer> deliveryFor(StorageIndex index, GolemEntity golem, Order order, Optional<BlockPos> delivery,
                                                          ItemStack result) {
        ServerLevel level = index.level();
        Optional<BlockPos> wanted = order.target().or(() -> delivery);
        if (wanted.isPresent()) {
            BlockPos key = WorkshopDelivery.keyOf(level, wanted.get());
            return index.linkedAt(key);
        }

        return index.deposits().stream()
                .filter(container -> container.admits(level, result))
                .min(Comparator.<CraftContainer, Boolean>comparing(container -> !hasRoom(container, result))
                        .thenComparing(container -> !container.sealed())
                        .thenComparingDouble(container -> container.pos().distSqr(golem.blockPosition())));
    }

    /**
     * @return true if the golem's workshop keeps the item in stock
     */
    public static boolean anyStockTarget(ServerLevel level, GolemEntity golem, ItemStack result) {
        return WorkshopBoards.boardWorkshopOf(level, golem)
                .map(workshop -> workshop.stockTargetOf(result) > 0)
                .orElse(false);
    }

    /**
     * How many of the kind the batch still needs in the pouch: each craft takes one from every cell the kind fits, and the pouch's own items count
     * towards that. Gathering takes no more than this, so the pouch never fills with more than the batch.
     */
    public static int stillNeeded(List<Optional<Predicate<ItemStack>>> cells, int crafts, CraftPouch pouch, ItemStack kind) {
        int cellsPerCraft = 0;
        for (Optional<Predicate<ItemStack>> wanted : cells) {
            if (wanted.isPresent() && wanted.get().test(kind)) {
                cellsPerCraft++;
            }
        }
        return Math.max(0, cellsPerCraft * crafts - pouch.count(stack -> ItemStack.isSameItemSameComponents(stack, kind)));
    }

    /**
     * Gathers for the run from one container: the missing ingredient, up to what the batch still needs of each kind, see {@link #stillNeeded}.
     * Only what the stock floor of the container allows leaves it, and only what fits into the pouch.
     *
     * @return how many items moved
     */
    public static int gather(ServerLevel level, GolemEntity golem, CraftRun run, CraftContainer container, Predicate<ItemStack> missing) {
        CraftPouch pouch = golem.getPouch();
        if (run.tablet().isEmpty()) {
            // A machine run needs its recipe's cells, each with its count per craft
            List<WorkshopRecipe.Cell> cells = run.recipe().ingredientCells(level).orElse(List.of());
            return gatherFrom(level, container, missing, kind -> neededOf(cells, run.crafts(), pouch, kind), pouch);
        }

        List<Optional<Predicate<ItemStack>>> cells = setupOf(level, golem).map(CraftSetup::cells).orElse(List.of());
        return gatherFrom(level, container, missing, kind -> stillNeeded(cells, run.crafts(), pouch, kind), pouch);
    }

    /**
     * @return how many of the kind the crafts still need beyond the pouch: the count per craft of every cell the kind fits, times the crafts
     */
    public static int neededOf(List<WorkshopRecipe.Cell> cells, int crafts, CraftPouch pouch, ItemStack kind) {
        int perCraft = 0;
        for (WorkshopRecipe.Cell wanted : cells) {
            if (wanted.wanted().test(kind)) {
                perCraft += wanted.perCraft();
            }
        }
        return Math.max(0, perCraft * crafts - pouch.count(stack -> ItemStack.isSameItemSameComponents(stack, kind)));
    }

    /**
     * Moves what the wanted amount of each kind allows from the container into the pouch, for the stacks the missing predicate accepts.
     *
     * @return how many items moved
     */
    public static int gatherFrom(ServerLevel level, CraftContainer container, Predicate<ItemStack> missing, ToIntFunction<ItemStack> wanted,
                                 CraftPouch pouch) {
        int moved = 0;
        ResourceHandler<ItemResource> handler = container.handler();
        for (int slot = 0; slot < handler.size(); slot++) {
            ItemResource resource = handler.getResource(slot);
            if (resource.isEmpty()) {
                continue;
            }

            ItemStack stack = resource.toStack();
            if (!missing.test(stack)) {
                continue;
            }

            int take = Math.min(wanted.applyAsInt(stack), Math.min(takeable(level, container, stack), pouch.room(stack)));
            take = Math.min(take, handler.getAmountAsInt(slot));
            if (take <= 0) {
                continue;
            }

            try (Transaction transaction = Transaction.openRoot()) {
                int extracted = handler.extract(slot, resource, take, transaction);
                if (extracted > 0) {
                    pouch.insert(stack.copyWithCount(extracted));
                    transaction.commit();
                    moved += extracted;
                }
            }
        }
        return moved;
    }

    /**
     * Crafts once from the pouch. The picked items are checked against the tablet's recipe, and the assembled result must be the run's result.
     * The ingredients leave the pouch, the result and the remainders of the recipe go into it. Nothing changes unless the craft happens.
     *
     * @return the outcome
     */
    public static Outcome craftOnce(ServerLevel level, GolemEntity golem, CraftRun run) {
        Optional<CraftSetup> setup = setupOf(level, golem);
        if (setup.isEmpty()) {
            return Outcome.RECIPE_GONE;
        }

        CraftPouch pouch = golem.getPouch();
        List<ItemStack> pool = CraftPlanner.pool(pouch.stacks(), run.result());
        Optional<CraftPlanner.Craft> craft = CraftPlanner.pick(pool, setup.get().cells(), setup.get().crafting());
        if (craft.isEmpty()) {
            return Outcome.MISSING;
        }

        // The ingredients are already in the pouch, so the fit check only has to see the result and the remainders find their slots.
        if (!CraftPlanner.fits(pouch, List.of(craft.get()))) {
            return Outcome.NO_ROOM;
        }

        for (ItemStack pick : craft.get().picks()) {
            if (!pick.isEmpty()) {
                pouch.removeKind(pick, 1);
            }
        }
        for (ItemStack output : craft.get().outputs()) {
            pouch.insert(output);
        }
        return Outcome.CRAFTED;
    }

    /**
     * Puts the pouch's results of the run into the stock container. Only the room of the container limits it.
     *
     * @return how many results went into the container
     */
    public static int deliverInto(ServerLevel level, CraftContainer container, CraftPouch pouch, ItemStack result) {
        return deliverInto(level, container, pouch, result, Integer.MAX_VALUE);
    }

    /**
     * Like {@link #deliverInto(ServerLevel, CraftContainer, CraftPouch, ItemStack)}, but at most {@code limit} of the results go in. An order
     * delivers no more than it still needs, so the rest of the pouch goes back to storage: surplus protection.
     *
     * @return how many results went into the container
     */
    public static int deliverInto(ServerLevel level, CraftContainer container, CraftPouch pouch, ItemStack result, int limit) {
        return deliverInto(level, container, pouch, result, limit, true);
    }

    /**
     * Like {@link #deliverInto(ServerLevel, CraftContainer, CraftPouch, ItemStack, int)}. With {@code sealed} false the container's seal does not
     * decide: an order's explicit target takes its results whatever its role or seal, because the order chose it. Room still limits the delivery.
     */
    public static int deliverInto(ServerLevel level, CraftContainer container, CraftPouch pouch, ItemStack result, int limit, boolean sealed) {
        int moved = 0;
        for (int slot = 0; slot < CraftPouch.SIZE && moved < limit; slot++) {
            ItemStack stack = pouch.get(slot);
            if (stack.isEmpty() || !ItemStack.isSameItemSameComponents(stack, result) || (sealed && !container.admits(level, stack))) {
                continue;
            }

            ItemStack kind = stack.copy();
            try (Transaction transaction = Transaction.openRoot()) {
                int inserted = container.handler().insert(ItemResource.of(kind), Math.min(kind.getCount(), limit - moved), transaction);
                if (inserted > 0) {
                    transaction.commit();
                    pouch.removeKind(kind, inserted);
                    moved += inserted;
                }
            }
        }
        return moved;
    }

    /**
     * @return how many of the stack the container would take right now, the insert is simulated and nothing moves
     */
    public static int simulateInto(ServerLevel level, CraftContainer container, ItemStack stack) {
        return StorageItems.simulateInsert(container.handler(), stack, stack.getCount());
    }

    /**
     * The tier of a container for a leftover stack, lower is better: 0 for a supply container that already holds the kind, 1 for another supply
     * container, 2 for a deposit container with a filtering seal, 3 for a deposit container without one. 4 is the last resort: a supply container
     * whose seal does not admit the stack, so a golem never keeps a leftover while a container it takes from has room. {@link #NO_TIER} if the
     * container has no room for the stack, or if it is no supply container and its seal does not admit it.
     */
    public static int returnTier(ServerLevel level, CraftContainer container, ItemStack stack) {
        boolean admitted = container.admits(level, stack);
        if (!admitted && !container.supply() || simulateInto(level, container, stack) <= 0) {
            return NO_TIER;
        }

        if (!admitted) {
            return 4;
        }

        if (container.supply()) {
            return StorageItems.containsKind(container.handler(), stack) ? 0 : 1;
        }
        return container.sealed() ? 2 : 3;
    }

    /**
     * @return the best tier any of the containers offers for the stack, see {@link #returnTier}
     */
    public static int bestReturnTier(ServerLevel level, List<CraftContainer> containers, ItemStack stack) {
        int best = NO_TIER;
        for (CraftContainer container : containers) {
            best = Math.min(best, returnTier(level, container, stack));
        }
        return best;
    }

    /**
     * The best tier a container offers for the pouch's leftovers: the tier of the stacks that the container is the best home for. Empty stacks
     * and stacks no container has room for do not count.
     *
     * @return the tier, or {@link #NO_TIER} if the container is the best home for none of the leftovers
     */
    public static int offeredTier(ServerLevel level, List<CraftContainer> containers, CraftContainer container, CraftPouch pouch) {
        int offered = NO_TIER;
        for (ItemStack stack : pouch.stacks()) {
            if (stack.isEmpty()) {
                continue;
            }

            int best = bestReturnTier(level, containers, stack);
            if (best != NO_TIER && returnTier(level, container, stack) == best) {
                offered = Math.min(offered, best);
            }
        }
        return offered;
    }

    /**
     * Puts a stack back into storage: as far as the containers have room, each part into the best home that takes it, see {@link #returnTier}. Used
     * for the items of a cancelled order, which go back to storage. Each insert is one transaction, and nothing is added past a container's room.
     *
     * @return how many items went into the containers
     */
    public static int returnToStorage(ServerLevel level, List<CraftContainer> containers, ItemStack stack) {
        int moved = 0;
        ItemStack left = stack.copy();
        while (!left.isEmpty()) {
            int tier = bestReturnTier(level, containers, left);
            if (tier == NO_TIER) {
                break;
            }

            ItemStack part = left;
            CraftContainer home = containers.stream().filter(container -> returnTier(level, container, part) == tier).findFirst().orElseThrow();
            int inserted;
            try (Transaction transaction = Transaction.openRoot()) {
                inserted = home.handler().insert(ItemResource.of(left), left.getCount(), transaction);
                if (inserted > 0) {
                    transaction.commit();
                }
            }
            if (inserted <= 0) {
                break;
            }
            moved += inserted;
            left = left.copyWithCount(left.getCount() - inserted);
        }
        return moved;
    }

    /**
     * Puts the pouch's stacks that the wanted predicate picks into the container, as far as it has room. Nothing else moves.
     *
     * @return how many items went into the container
     */
    public static int returnInto(CraftContainer container, CraftPouch pouch, Predicate<ItemStack> wanted) {
        int moved = 0;
        for (int slot = 0; slot < CraftPouch.SIZE; slot++) {
            ItemStack stack = pouch.get(slot);
            if (stack.isEmpty() || !wanted.test(stack)) {
                continue;
            }

            ItemStack kind = stack.copy();
            try (Transaction transaction = Transaction.openRoot()) {
                int inserted = container.handler().insert(ItemResource.of(kind), kind.getCount(), transaction);
                if (inserted > 0) {
                    transaction.commit();
                    pouch.removeKind(kind, inserted);
                    moved += inserted;
                }
            }
        }
        return moved;
    }

    /**
     * What a run does with its stock container, see {@link #classify}.
     */
    public enum TargetState {
        /**
         * The deposit container is there, in a loaded chunk: the run goes on.
         */
        PRESENT,
        /**
         * The container's chunk is not loaded: the run pauses, keeping its pouch and its claim, and resumes once the chunk loads.
         */
        PAUSED,
        /**
         * The container is not linked any more, it is broken, or it takes no results any more: the run ends.
         */
        GONE,
        /**
         * The container is there and loaded, but it has no room for the result: the run waits with its results in the pouch.
         */
        FULL
    }

    /**
     * Decides what a run does with its stock container. Not linked is gone. Linked in an unloaded chunk is paused, because the container may still
     * be there. Linked and loaded without a container for the run is gone: it was broken, or it takes no results any more.
     */
    public static TargetState classify(boolean linked, boolean loaded, boolean present) {
        return classify(linked, loaded, present, true);
    }

    /**
     * @return the state with the room of the container: a present container without room for the result is full
     */
    public static TargetState classify(boolean linked, boolean loaded, boolean present, boolean hasRoom) {
        if (!linked) {
            return TargetState.GONE;
        }

        if (!loaded) {
            return TargetState.PAUSED;
        }

        if (!present) {
            return TargetState.GONE;
        }

        return hasRoom ? TargetState.PRESENT : TargetState.FULL;
    }

    /**
     * @return the state of the run's container for the result, see {@link #classify}. The link is found even if its chunk is unloaded, unlike the
     * containers. An order's container may be any linked container; a stock run's must be a deposit container.
     */
    public static TargetState stockState(ServerLevel level, GolemEntity golem, CraftPurpose purpose, ItemStack result) {
        return golem.getWorkplace(level).map(workplace -> {
            boolean anyRole = purpose instanceof CraftPurpose.Order
                    || (purpose instanceof CraftPurpose.Stock && WorkshopBoards.boardWorkshopOf(level, golem)
                    .flatMap(workshop -> workshop.settings().delivery()).isPresent());
            Optional<ContainerLink> link = workplace.links().stream()
                    .filter(candidate -> anyRole || candidate.role().canDeposit())
                    .filter(candidate -> candidate.pos().equals(purpose.container())
                            || level.isLoaded(candidate.pos()) && StorageItems.canonical(level, candidate.pos()).equals(purpose.container()))
                    .findFirst();
            boolean loaded = link.map(found -> level.isLoaded(found.pos())).orElse(false);
            Optional<CraftContainer> container = loaded ? stockOf(level, golem, purpose) : Optional.empty();
            boolean hasRoom = container.map(found -> hasRoom(found, result)).orElse(true);
            return classify(link.isPresent(), loaded, container.isPresent(), hasRoom);
        }).orElse(TargetState.GONE);
    }

    /**
     * @return true if the container can take at least one of the stack, simulated: nothing is moved
     */
    public static boolean hasRoom(CraftContainer container, ItemStack stack) {
        try (Transaction transaction = Transaction.openRoot()) {
            // Not committed: the transaction closes without changes, so the probe moves nothing
            return container.handler().insert(ItemResource.of(stack), 1, transaction) > 0;
        }
    }

    /**
     * @return the container of the golem's workplace that the run is for: an order's container is any linked one, a stock run's is the deposit one
     * at the purpose's position. Empty if it is gone.
     */
    public static Optional<CraftContainer> stockOf(ServerLevel level, GolemEntity golem, CraftPurpose purpose) {
        return golem.getWorkplace(level).flatMap(workplace -> {
            boolean anyRole = purpose instanceof CraftPurpose.Order
                    || (purpose instanceof CraftPurpose.Stock && WorkshopBoards.boardWorkshopOf(level, golem)
                    .flatMap(workshop -> workshop.settings().delivery()).isPresent());
            return new StorageIndex(level, workplace).linkedAt(purpose.container())
                    .filter(container -> anyRole || container.deposit());
        });
    }

    /**
     * @return the order of an automatic run: an order run whose place no one chose, neither the order's target nor the workshop's delivery place.
     * Empty for a stock run, for a run whose place was chosen, or if its workshop or order is gone.
     */
    public static Optional<Order> automaticOrder(ServerLevel level, GolemEntity golem, CraftPurpose purpose) {
        if (!(purpose instanceof CraftPurpose.Order owned)) {
            return Optional.empty();
        }

        return WorkshopBoards.boardWorkshopOf(level, golem)
                .flatMap(workshop -> workshop.order(owned.order())
                        .filter(order -> order.target().isEmpty() && workshop.settings().delivery().isEmpty()));
    }

    /**
     * @return the place an automatic order delivers to, chosen now, see {@link #deliveryFor}. Empty if no linked place takes it.
     */
    public static Optional<CraftContainer> automaticPlace(ServerLevel level, GolemEntity golem, Order order, ItemStack result) {
        return golem.getWorkplace(level).flatMap(workplace -> deliveryFor(level, golem, workplace, order, Optional.empty(), result));
    }

    /**
     * @return what the golem's tablet makes, if its recipe still exists and still makes the pattern's result: the cells and the craft check
     */
    public static Optional<CraftSetup> setupOf(ServerLevel level, GolemEntity golem) {
        golem.refreshTabletResult();
        return setupFor(level, tabletOf(golem));
    }

    /**
     * @return the setup of a tablet, whichever it is: the run's, the golem's own or a shelf's. Empty if its recipe no longer makes its result.
     */
    public static Optional<CraftSetup> setupFor(ServerLevel level, TabletRecipe tablet) {
        return TabletRecipes.stillResolves(level, tablet).map(resolved -> new CraftSetup(resolved,
                TabletRecipes.cellPredicates(resolved.recipe(), tablet.pattern()),
                crafting(level, resolved.recipe(), resolved.result()),
                new TabletRecipe(tablet.pattern(), Optional.of(resolved.key()), resolved.result())));
    }

    /**
     * The craft check of a recipe for a run: the picks, in cell order, must make the run's result with the recipe's own assembly. The outputs are
     * the result, then the remainders.
     */
    public static CraftPlanner.Crafting crafting(ServerLevel level, CraftingRecipe recipe, ItemStack result) {
        return picks -> {
            CraftingInput input = CraftingInput.of(3, 3, picks);
            if (!recipe.matches(input, level)) {
                return Optional.empty();
            }

            ItemStack made = recipe.assemble(input);
            if (made.isEmpty() || !ItemStack.isSameItemSameComponents(made, result) || made.getCount() != result.getCount()) {
                return Optional.empty();
            }

            List<ItemStack> outputs = new ArrayList<>();
            outputs.add(made);
            for (ItemStack remainder : recipe.getRemainingItems(input)) {
                if (!remainder.isEmpty()) {
                    outputs.add(remainder);
                }
            }
            return Optional.of(outputs);
        };
    }

    /**
     * @return the items the golem may take for its runs: its pouch, and the surplus of every supply container. The results of the run are not in
     * the pool, see {@link CraftPlanner#pool}.
     */
    public static List<ItemStack> poolOf(ServerLevel level, GolemEntity golem, Workplace workplace, ItemStack result) {
        return poolOf(new StorageIndex(level, workplace), golem, result);
    }

    /**
     * {@link #poolOf(ServerLevel, GolemEntity, Workplace, ItemStack)} with the containers and their kinds taken from a shared index.
     */
    public static List<ItemStack> poolOf(StorageIndex index, GolemEntity golem, ItemStack result) {
        List<ItemStack> stacks = new ArrayList<>(golem.getPouch().stacks());
        stacks.addAll(index.surplus());
        return CraftPlanner.pool(stacks, result);
    }

    /**
     * @return one stack per kind in the container with the amount that may leave it, see {@link #takeable}
     */
    public static List<ItemStack> surplus(Level level, CraftContainer container) {
        return surplus(level, container, kindsOf(container));
    }

    /**
     * @param kinds the kinds the container holds, see {@link #kindsOf}
     * @return one stack per kind in the container with the amount that may leave it, see {@link #takeable}
     */
    public static List<ItemStack> surplus(Level level, CraftContainer container, List<ItemStack> kinds) {
        List<ItemStack> surplus = new ArrayList<>();
        for (ItemStack kind : kinds) {
            int amount = Math.max(0, kind.getCount() - reservedFor(level, container, kind));
            if (amount > 0) {
                surplus.add(kind.copyWithCount(amount));
            }
        }
        return surplus;
    }

    /**
     * @return one stack per kind the container holds, with the amount it holds of the kind
     */
    static List<ItemStack> kindsOf(CraftContainer container) {
        List<ItemStack> kinds = new ArrayList<>();
        ResourceHandler<ItemResource> handler = container.handler();
        for (int slot = 0; slot < handler.size(); slot++) {
            ItemResource resource = handler.getResource(slot);
            if (!resource.isEmpty()) {
                CraftPlanner.addTo(kinds, resource.toStack(), handler.getAmountAsInt(slot));
            }
        }
        return kinds;
    }

    /**
     * @return how many items matching the predicate lie in containers linked only as deposit, so the golems never take them: the count in each
     *         deposit-only container minus what collecting productions reserve there, never below zero per kind.
     *         Deposit containers that also supply are excluded: the golems take from those.
     */
    public static int inDepositOnly(StorageIndex index, Predicate<ItemStack> wanted) {
        int total = 0;
        for (CraftContainer container : index.linked()) {
            if (!container.deposit() || container.supply()) {
                continue;
            }
            for (ItemStack kind : index.kindsOf(container)) {
                if (wanted.test(kind)) {
                    total += Math.max(0, kind.getCount() - reservedFor(index.level(), container, kind));
                }
            }
        }
        return total;
    }

    /**
     * {@link #inDepositOnly(StorageIndex, Predicate)} for one example item, when no predicate is at hand: counts the kinds that are the same kind
     * as the example.
     */
    public static int inDepositOnly(StorageIndex index, ItemStack example) {
        return inDepositOnly(index, kind -> StorageItems.sameKind(kind, example));
    }

    /**
     * Plans the batch a run starts with, from the pouch and the containers: the largest batch that the items may supply, that the target has room
     * for, and that fits the pouch. Touches nothing; see {@link CraftPlanner#plan}.
     *
     * @param target the container the results go to
     */
    public static CraftPlanner.Plan plan(ServerLevel level, GolemEntity golem, Workplace workplace, CraftContainer target, CraftSetup setup,
                                         int maxCrafts) {
        return plan(new StorageIndex(level, workplace), golem, target, setup, maxCrafts);
    }

    /**
     * {@link #plan(ServerLevel, GolemEntity, Workplace, CraftContainer, CraftSetup, int)} with the pool taken from a shared index.
     */
    public static CraftPlanner.Plan plan(StorageIndex index, GolemEntity golem, CraftContainer target, CraftSetup setup, int maxCrafts) {
        ItemStack result = setup.resolved().result();
        int perCraft = Math.max(1, result.getCount());
        List<ItemStack> pool = poolOf(index, golem, result);
        // The room is asked for the largest batch, since a simulated insert stops at the amount it is given.
        int room = StorageItems.simulateInsert(target.handler(), result, BATCH_MAX * perCraft);
        return CraftPlanner.plan(pool, golem.getPouch(), setup.cells(), setup.crafting(), maxCrafts, room, perCraft);
    }

    /**
     * One ingredient of a recipe for some crafts: an example item of the cell (for tags, one of the tag's items), how many the crafts need, and how
     * many the golem may take for them: its pouch and the surplus of the containers, see {@link #poolOf}. The kept amount is what the containers
     * hold of it and their stock targets keep back, so a player can tell why an item in storage is not taken. The in-deposit amount is what lies
     * in deposit-only containers, see {@link #inDepositOnly(StorageIndex, Predicate)}; it is counted only when some of the ingredient is missing.
     */
    public record Ingredient(ItemStack example, int needed, int available, int kept, int inDeposit) {
        /**
         * @return how many are still missing for the crafts, never negative
         */
        public int missing() {
            return Math.max(0, this.needed - this.available);
        }
    }

    /**
     * The ingredients of a recipe for the crafts, from the same pool and cells the planner uses: each cell of the recipe, see
     * {@link WorkshopRecipe#ingredientCells}, needs its count per craft. Each cell takes what it needs from the pool in cell order, so two cells that
     * fit the same stack share it, as they do when crafting. Empty if the recipe is not usable now.
     */
    public static List<Ingredient> ingredientsOf(ServerLevel level, GolemEntity golem, Workplace workplace, WorkshopRecipe recipe, int crafts) {
        return ingredientsOf(new StorageIndex(level, workplace), golem, recipe, crafts);
    }

    /**
     * {@link #ingredientsOf(ServerLevel, GolemEntity, Workplace, WorkshopRecipe, int)} with the containers taken from a shared index.
     */
    public static List<Ingredient> ingredientsOf(StorageIndex index, GolemEntity golem, WorkshopRecipe recipe, int crafts) {
        return recipe.ingredientCells(index.level()).map(cells -> {
            List<ItemStack> pool = poolOf(index, golem, recipe.result());
            int[] left = new int[pool.size()];
            for (int i = 0; i < pool.size(); i++) {
                left[i] = pool.get(i).getCount();
            }

            List<Ingredient> ingredients = new ArrayList<>();
            for (WorkshopRecipe.Cell cell : cells) {
                int needed = crafts * cell.perCraft();
                int taken = 0;
                for (int i = 0; i < pool.size() && taken < needed; i++) {
                    if (left[i] > 0 && cell.wanted().test(pool.get(i))) {
                        int take = Math.min(left[i], needed - taken);
                        left[i] -= take;
                        taken += take;
                    }
                }
                ingredients.add(new Ingredient(cell.example(), needed, taken, 0,
                        needed > taken ? inDepositOnly(index, cell.wanted()) : 0));
            }
            return List.copyOf(ingredients);
        }).orElse(List.of());
    }

    /**
     * How many crafts of the run the pouch holds the ingredients for, in a row, and the predicate of the cell that stops the next one. The run's
     * results are not counted as ingredients.
     */
    public static Shortfall shortfall(ServerLevel level, GolemEntity golem, CraftRun run) {
        if (run.tablet().isEmpty()) {
            return machineShortfall(level, golem, run);
        }

        return setupOf(level, golem).map(setup -> {
            List<ItemStack> pool = CraftPlanner.pool(golem.getPouch().stacks(), run.result());
            CraftPlanner.Progress progress = CraftPlanner.progress(pool, setup.cells(), setup.crafting(), run.crafts());
            int cell = progress.missingCell();
            Optional<Predicate<ItemStack>> missing = cell < 0 ? Optional.empty() : setup.cells().get(cell);
            return new Shortfall(progress.achievable(), missing, exampleOf(golem, cell), missingItems(golem, progress.missingCells()));
        }).orElse(new Shortfall(0, Optional.empty(), ItemStack.EMPTY, List.of()));
    }

    /**
     * The result of planning the cells of a machine recipe over a pool: how many whole crafts fit, the first cell that stops the next craft,
     * and the exact missing amounts for the next craft.
     *
     * @param crafts       how many whole crafts the pool holds, at most the planned maximum
     * @param missingCell  the index of the cell that stops the next craft, or -1 if the crafts are not stopped by a cell
     * @param missingItems all ingredients the next craft is short of, with exact missing amounts
     */
    public record CellPlan(int crafts, int missingCell, List<MissingItem> missingItems) {
        public CellPlan(int crafts, int missingCell) {
            this(crafts, missingCell, List.of());
        }
    }

    /**
     * Plans whole crafts of the cells over the pool. Each craft takes its count from every cell in cell order, and a craft that cannot be completed
     * takes nothing: the crafts are whole, and the first cell short for the next craft is named. Two cells that fit the same stack share it.
     *
     * @return the crafts the pool holds, at most {@code maxCrafts}, and the cell(s) that stop the next one
     */
    public static CellPlan planCells(List<ItemStack> pool, List<WorkshopRecipe.Cell> cells, int maxCrafts) {
        int[] left = new int[pool.size()];
        for (int i = 0; i < pool.size(); i++) {
            left[i] = pool.get(i).getCount();
        }

        int crafts = 0;
        while (crafts < maxCrafts) {
            int[] trial = left.clone();
            int missing = -1;
            for (int cell = 0; cell < cells.size() && missing < 0; cell++) {
                WorkshopRecipe.Cell wanted = cells.get(cell);
                int needed = wanted.perCraft();
                for (int i = 0; i < pool.size() && needed > 0; i++) {
                    if (trial[i] > 0 && wanted.wanted().test(pool.get(i))) {
                        int take = Math.min(trial[i], needed);
                        trial[i] -= take;
                        needed -= take;
                    }
                }
                if (needed > 0) {
                    missing = cell;
                }
            }

            if (missing >= 0) {
                int[] deficitLeft = left.clone();
                List<MissingItem> missingItems = new ArrayList<>();
                for (WorkshopRecipe.Cell wanted : cells) {
                    int needed = wanted.perCraft();
                    for (int i = 0; i < pool.size() && needed > 0; i++) {
                        if (deficitLeft[i] > 0 && wanted.wanted().test(pool.get(i))) {
                            int take = Math.min(deficitLeft[i], needed);
                            deficitLeft[i] -= take;
                            needed -= take;
                        }
                    }
                    if (needed > 0) {
                        MissingItem.addTo(missingItems, wanted.example(), needed);
                    }
                }
                return new CellPlan(crafts, missing, List.copyOf(missingItems));
            }
            left = trial;
            crafts++;
        }
        return new CellPlan(crafts, -1, List.of());
    }

    /**
     * The shortfall of a machine run: the pouch's items planned over the cells of the recipe, for the crafts the run has left. Only the pouch counts,
     * as for the crafting runs: the gathering fetches what is missing.
     */
    private static Shortfall machineShortfall(ServerLevel level, GolemEntity golem, CraftRun run) {
        List<WorkshopRecipe.Cell> cells = run.recipe().ingredientCells(level).orElse(List.of());
        if (cells.isEmpty()) {
            return new Shortfall(0, Optional.empty(), ItemStack.EMPTY, List.of());
        }

        CellPlan plan = planCells(CraftPlanner.pool(golem.getPouch().stacks(), run.result()), cells, run.crafts());
        if (plan.missingCell() < 0) {
            return new Shortfall(plan.crafts(), Optional.empty(), ItemStack.EMPTY, List.of());
        }

        WorkshopRecipe.Cell cell = cells.get(plan.missingCell());
        return new Shortfall(plan.crafts(), Optional.of(cell.wanted()), cell.example(), plan.missingItems());
    }

    /**
     * How many whole crafts of a machine recipe the containers of the workshop and the pouch can supply, for the golem's run of them, see
     * {@link #planCells}. The pool is the one a run gathers from, see {@link #poolOf}.
     */
    public static CellPlan planMachine(StorageIndex index, GolemEntity golem, WorkshopRecipe recipe, int maxCrafts) {
        return recipe.ingredientCells(index.level())
                .map(cells -> planCells(poolOf(index, golem, recipe.result()), cells, maxCrafts))
                .orElse(new CellPlan(0, -1));
    }
}
