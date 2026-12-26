// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.StorageIndex;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

/**
 * Places, cancels and reorders the orders of a workshop. Every change goes through {@link Workshops}, so it is saved with the level.
 * <p>
 * An order is always a whole number of crafts of its item's recipe: a requested amount is rounded up to the next whole craft, see
 * {@link #amountFor}. Cancelling an order ends the runs of the golems that were working on it at once; their results go back to storage.
 */
public final class WorkshopOrders {

    /**
     * The outcome of placing an order.
     */
    public enum PlaceResult {
        /** The order was placed at the end of the priority list. */
        PLACED,
        /** The workshop is gone. */
        NO_WORKSHOP,
        /** The workshop keeps as many orders as it can. */
        FULL,
        /** No tablet of the workshop, neither a loaded golem's nor a shelf's, makes the item. */
        NO_RECIPE,
        /** The workshop is asleep and has no counted recipe for the item: what it makes is known again when it is near. Nothing was placed. */
        ASLEEP,
        /** The target is not a linked container of the workshop. Nothing was placed. */
        BAD_TARGET
    }

    /**
     * @param result the outcome
     * @param order  the placed order, if it was placed
     */
    public record Placement(PlaceResult result, Optional<Order> order) {
    }

    private WorkshopOrders() {
    }

    /**
     * Places an order for the item at the end of the priority list.
     *
     * @param level    the level the workshop is saved in
     * @param workshop the id of the workshop
     * @param result   the item; its count is ignored, an order is for one item
     * @param requested how many items are asked for, at least one
     * @param target   the container the items go to, or empty for the storage rules
     * @param placedBy the player who placed the order
     * @return the outcome, with the order if it was placed
     */
    public static Placement place(ServerLevel level, UUID workshop, ItemStack result, int requested, Optional<BlockPos> target,
                                  Optional<UUID> placedBy) {
        return place(level, workshop, result, requested, target, placedBy, false);
    }

    /**
     * Places an order for the item to the player who placed it: its items go to the player's delivery record, not to a container, and the order names
     * no container. The order is placed like any other, at the end of the priority list.
     *
     * @param level    the level the workshop is saved in
     * @param workshop the id of the workshop
     * @param result   the item; its count is ignored, an order is for one item
     * @param requested how many items are asked for, at least one
     * @param player   the player who asks for the items, and the player whose record they go to
     * @return the outcome, with the order if it was placed
     */
    public static Placement placeToPlayer(ServerLevel level, UUID workshop, ItemStack result, int requested, UUID player) {
        return place(level, workshop, result, requested, Optional.empty(), Optional.of(player), true);
    }

    private static Placement place(ServerLevel level, UUID workshop, ItemStack result, int requested, Optional<BlockPos> target,
                                   Optional<UUID> placedBy, boolean toPlayer) {
        Optional<Workshop> found = Workshops.of(level).get(workshop);
        if (found.isEmpty()) {
            return new Placement(PlaceResult.NO_WORKSHOP, Optional.empty());
        }

        if (found.get().orders().size() >= Workshop.MAX_ORDERS) {
            return new Placement(PlaceResult.FULL, Optional.empty());
        }

        if (!WorkshopDelivery.valid(level, found.get(), target)) {
            return new Placement(PlaceResult.BAD_TARGET, Optional.empty());
        }

        OptionalInt perCraft = perCraftOf(new WorkshopLookups(level), found.get(), result);
        if (perCraft.isEmpty() && WorkshopSleep.asleep(level, found.get())) {
            // Asleep: the golems and shelves that make it are not loaded, so the last counted craftables say what it makes. The order is checked
            // again on load, see OrderAccounting.stateOf, so a craftable that is no longer made shows its state, and does not vanish.
            perCraft = CraftableCache.find(Workshops.of(level).cached(workshop), result)
                    .map(entry -> OptionalInt.of(entry.perCraft())).orElse(OptionalInt.empty());
        }
        if (perCraft.isEmpty()) {
            // Asleep, nothing counted says it makes the item: the reason is the sleep, not a missing recipe
            return new Placement(WorkshopSleep.asleep(level, found.get()) ? PlaceResult.ASLEEP : PlaceResult.NO_RECIPE, Optional.empty());
        }

        Order order = new Order(UUID.randomUUID(), result, amountFor(requested, perCraft.getAsInt()), 0, target, placedBy, level.getGameTime(),
                toPlayer);
        Workshops.of(level).update(workshop, current -> current.withOrders(append(current.orders(), order)));
        return new Placement(PlaceResult.PLACED, Optional.of(order));
    }

    /**
     * @return the amount an order asks for: the requested amount rounded up to whole crafts of {@code perCraft} items, and at most the largest
     * whole number of crafts below {@link Order#MAX_AMOUNT}
     */
    public static int amountFor(int requested, int perCraft) {
        int craft = Math.max(1, perCraft);
        // Clamped first, so the rounding cannot overflow
        int asked = Math.min(Math.max(1, requested), Order.MAX_AMOUNT);
        int crafts = (asked + craft - 1) / craft;
        int largest = Math.max(craft, (Order.MAX_AMOUNT / craft) * craft);
        return Math.min(crafts * craft, largest);
    }

    /**
     * Cancels an order: it leaves the priority list, and the golems working on it end their runs at once. Their results go back to storage.
     */
    public static void cancel(ServerLevel level, UUID workshop, UUID order) {
        // The production of the order ends first: its silos return what they hold to storage, see Productions.end
        Productions.end(level, order);
        // The items collected for the order go back to storage first, see DeliveryRecords.cancelled
        Workshops.of(level).get(workshop).ifPresent(current -> DeliveryRecords.cancelled(level, current, order));
        Workshops.of(level).update(workshop, current -> current.removeOrder(order));
        Workshops.of(level).get(workshop).ifPresent(current -> endRunsOf(level, current));
    }

    /**
     * Moves an order to the front of the priority list, so the workshop takes it first. Does nothing if the order is gone.
     */
    public static void moveToTop(ServerLevel level, UUID workshop, UUID order) {
        Workshops.of(level).update(workshop, current -> current.moveOrderToTop(order));
    }

    /**
     * What an order would be for the board to show before it is placed: the amount rounded to whole crafts, the crafts, and the items per craft.
     *
     * @param amount  the amount the order would ask for
     * @param crafts  how many crafts that is
     * @param perCraft how many items one craft makes
     */
    /**
     * @param amount the amount the order would have, whole crafts
     * @param crafts how many crafts make it
     * @param perCraft how many results one craft makes
     * @param ingredients what the crafts need, from the same planner as the runs: needed, available and missing per ingredient, respecting the
     *                    surplus the containers keep. Empty if no crafting golem makes the item.
     * @param machine     the block item of the machine the item needs, when only a machine makes it; empty if a tablet makes it, or nothing does
     * @param marked      whether a machine of that kind is marked in the workshop
     */
    public record Preview(int amount, int crafts, int perCraft, List<CraftPlanning.Ingredient> ingredients, ItemStack machine, boolean marked) {
    }

    /**
     * @return the preview of an order for the item, or empty if no tablet of the workshop makes it
     */
    public static Optional<Preview> preview(ServerLevel level, Workshop workshop, ItemStack result, int requested) {
        return preview(new WorkshopLookups(level), workshop, result, requested);
    }

    /**
     * {@link #preview(ServerLevel, Workshop, ItemStack, int)} with the lookups taken from a shared evaluation.
     */
    public static Optional<Preview> preview(WorkshopLookups lookups, Workshop workshop, ItemStack result, int requested) {
        OptionalInt perCraft = perCraftOf(lookups, workshop, result);
        if (perCraft.isEmpty()) {
            return Optional.empty();
        }

        int amount = amountFor(requested, perCraft.getAsInt());
        int crafts = amount / perCraft.getAsInt();
        List<MachineRecipe> makers = OrderAccounting.machinesMaking(lookups, OrderAccounting.craftingGolems(lookups.level(), workshop), result);
        ItemStack machine = makers.isEmpty() ? ItemStack.EMPTY
                : new ItemStack(BuiltInRegistries.BLOCK.getValue(makers.get(0).block()).asItem());
        boolean marked = makers.stream().anyMatch(maker -> MachineBatches.markedFor(lookups.level(), workshop, maker).isPresent());
        return Optional.of(new Preview(amount, crafts, perCraft.getAsInt(), ingredients(lookups, workshop, result, crafts), machine, marked));
    }

    /**
     * @return the ingredients of the crafts for the item, from the first crafting golem whose tablet makes it, see {@link CraftPlanning#ingredientsOf}
     */
    public static List<CraftPlanning.Ingredient> ingredients(ServerLevel level, Workshop workshop, ItemStack result, int crafts) {
        return ingredients(new WorkshopLookups(level), workshop, result, crafts);
    }

    /**
     * {@link #ingredients(ServerLevel, Workshop, ItemStack, int)} with the lookups taken from a shared evaluation.
     */
    public static List<CraftPlanning.Ingredient> ingredients(WorkshopLookups lookups, Workshop workshop, ItemStack result, int crafts) {
        ItemStack wanted = result.copyWithCount(1);
        for (GolemEntity golem : OrderAccounting.craftingGolems(lookups.level(), workshop)) {
            Optional<StorageIndex> storage = lookups.storageOf(golem);
            if (storage.isEmpty()) {
                continue;
            }

            for (WorkshopRecipes.Source source : lookups.sourcesOf(golem)) {
                if (ItemStack.isSameItemSameComponents(source.recipe().result(), wanted)) {
                    return CraftPlanning.ingredientsOf(storage.get(), golem, source.recipe(), crafts);
                }
            }
        }
        return List.of();
    }

    /**
     * @return the ingredients of the next crafts of an order: as many as one run starts with, see {@link CraftPlanning#BATCH_MAX}
     */
    public static List<CraftPlanning.Ingredient> ingredientsForNext(ServerLevel level, Workshop workshop, Order order) {
        return ingredientsForNext(new WorkshopLookups(level), workshop, order);
    }

    /**
     * {@link #ingredientsForNext(ServerLevel, Workshop, Order)} with the lookups taken from a shared evaluation.
     */
    public static List<CraftPlanning.Ingredient> ingredientsForNext(WorkshopLookups lookups, Workshop workshop, Order order) {
        // The results per craft come from the tablet that makes the item, not from the order's one-item stack
        int perCraft = Math.max(1, perCraftOf(lookups, workshop, order.result()).orElse(1));
        int free = OrderAccounting.free(lookups.level(), workshop, order);
        // An order to the player is fetched from stock first: only what the stock cannot cover is crafted, see RunChooser
        int crafts = order.toPlayer()
                ? CraftPlanning.craftsFor(free - stockOf(lookups, workshop, order.result()), perCraft)
                : Math.min(CraftPlanning.BATCH_MAX, free / perCraft);
        return crafts <= 0 ? List.of() : ingredients(lookups, workshop, order.result(), crafts);
    }

    /**
     * @return what the containers of the workshop's storage hold above their targets, counted once, through the first loaded golem with storage
     */
    private static int stockOf(WorkshopLookups lookups, Workshop workshop, ItemStack result) {
        for (GolemEntity golem : OrderAccounting.craftingGolems(lookups.level(), workshop)) {
            Optional<StorageIndex> storage = lookups.storageOf(golem);
            if (storage.isPresent()) {
                return CraftPlanning.stockFor(storage.get(), result);
            }
        }
        return 0;
    }

    /**
     * An order that is not finished, and why it is not moving yet.
     *
     * @param order   the order
     * @param state   its state, see {@link OrderAccounting.State}
     * @param missing the ingredients that are missing, with the missing amounts; only for {@link OrderAccounting.State#WAITING_INGREDIENTS}
     */
    public record Active(Order order, OrderAccounting.State state, List<CraftPlanning.Ingredient> missing) {
    }

    /**
     * @return the orders that are not finished, in priority order, each with its state
     */
    public static List<Active> active(ServerLevel level, Workshop workshop) {
        WorkshopLookups lookups = new WorkshopLookups(level);
        List<Active> active = new ArrayList<>();
        for (Order order : workshop.orders()) {
            if (!order.finished()) {
                OrderAccounting.State state = OrderAccounting.stateOf(lookups, workshop, order);
                List<CraftPlanning.Ingredient> missing = state == OrderAccounting.State.WAITING_INGREDIENTS
                        ? OrderAccounting.shortage(lookups, workshop, order) : List.of();
                active.add(new Active(order, state, missing));
            }
        }
        return List.copyOf(active);
    }

    /**
     * Ends the runs of the loaded golems whose order is gone. Called after a cancel, so the change shows at once and not at the next job tick.
     */
    private static void endRunsOf(ServerLevel level, Workshop workshop) {
        for (GolemEntity golem : OrderAccounting.loadedGolems(level, workshop)) {
            CraftPlanning.endIfOrderGone(level, golem);
        }
    }

    /**
     * @return the number of items one craft of the item's recipe makes, from a loaded golem's tablet or a shelf of the workshop, if any is loaded and
     * makes it. Empty when none does; an asleep workshop answers from its cache in {@link #place} instead.
     */
    public static OptionalInt perCraft(ServerLevel level, Workshop workshop, ItemStack result) {
        return perCraftOf(new WorkshopLookups(level), workshop, result);
    }

    /**
     * @return the number of items one craft of the item's recipe makes, from a loaded golem's tablet or a shelf of the workshop, if any makes it
     */
    private static OptionalInt perCraftOf(WorkshopLookups lookups, Workshop workshop, ItemStack result) {
        ItemStack wanted = result.copyWithCount(1);
        for (WorkshopRecipes.ShelfTablet shelf : WorkshopRecipes.shelfTablets(lookups.level(), workshop)) {
            if (ItemStack.isSameItemSameComponents(shelf.recipe().result(), wanted)) {
                return OptionalInt.of(Math.max(1, shelf.recipe().result().getCount()));
            }
        }

        for (GolemEntity golem : OrderAccounting.loadedGolems(lookups.level(), workshop)) {
            for (WorkshopRecipes.Source source : lookups.sourcesOf(golem)) {
                if (ItemStack.isSameItemSameComponents(source.recipe().result(), wanted)) {
                    return OptionalInt.of(Math.max(1, source.recipe().result().getCount()));
                }
            }
        }
        return OptionalInt.empty();
    }

    private static List<Order> append(List<Order> orders, Order order) {
        List<Order> appended = new ArrayList<>(orders);
        appended.add(order);
        return appended;
    }
}
