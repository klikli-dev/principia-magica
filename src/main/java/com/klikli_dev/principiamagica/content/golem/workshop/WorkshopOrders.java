// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import net.minecraft.core.BlockPos;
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
        NO_RECIPE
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
        Optional<Workshop> found = Workshops.of(level).get(workshop);
        if (found.isEmpty()) {
            return new Placement(PlaceResult.NO_WORKSHOP, Optional.empty());
        }

        if (found.get().orders().size() >= Workshop.MAX_ORDERS) {
            return new Placement(PlaceResult.FULL, Optional.empty());
        }

        OptionalInt perCraft = perCraftOf(level, found.get(), result);
        if (perCraft.isEmpty()) {
            return new Placement(PlaceResult.NO_RECIPE, Optional.empty());
        }

        Order order = new Order(UUID.randomUUID(), result, amountFor(requested, perCraft.getAsInt()), 0, target, placedBy, level.getGameTime());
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
    public record Preview(int amount, int crafts, int perCraft) {
    }

    /**
     * @return the preview of an order for the item, or empty if no tablet of the workshop makes it
     */
    public static Optional<Preview> preview(ServerLevel level, Workshop workshop, ItemStack result, int requested) {
        OptionalInt perCraft = perCraftOf(level, workshop, result);
        if (perCraft.isEmpty()) {
            return Optional.empty();
        }

        int amount = amountFor(requested, perCraft.getAsInt());
        return Optional.of(new Preview(amount, amount / perCraft.getAsInt(), perCraft.getAsInt()));
    }

    /**
     * An order that is not finished, and why it is not moving yet.
     *
     * @param order the order
     * @param state its state, see {@link OrderAccounting.State}
     */
    public record Active(Order order, OrderAccounting.State state) {
    }

    /**
     * @return the orders that are not finished, in priority order, each with its state
     */
    public static List<Active> active(ServerLevel level, Workshop workshop) {
        List<Active> active = new ArrayList<>();
        for (Order order : workshop.orders()) {
            if (!order.finished()) {
                active.add(new Active(order, OrderAccounting.stateOf(level, workshop, order)));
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
     * @return the number of items one craft of the item's recipe makes, from a loaded golem's tablet or a shelf of the workshop, if any makes it
     */
    private static OptionalInt perCraftOf(ServerLevel level, Workshop workshop, ItemStack result) {
        ItemStack wanted = result.copyWithCount(1);
        for (WorkshopRecipes.ShelfTablet shelf : WorkshopRecipes.shelfTablets(level, workshop)) {
            if (ItemStack.isSameItemSameComponents(shelf.tablet().result(), wanted)) {
                return OptionalInt.of(Math.max(1, shelf.tablet().result().getCount()));
            }
        }

        for (GolemEntity golem : OrderAccounting.loadedGolems(level, workshop)) {
            Optional<WorkshopRecipes.Source> source = WorkshopRecipes.sourceFor(level, golem);
            if (source.isPresent() && ItemStack.isSameItemSameComponents(source.get().tablet().result(), wanted)) {
                return OptionalInt.of(Math.max(1, source.get().tablet().result().getCount()));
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
