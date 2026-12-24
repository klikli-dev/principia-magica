// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftClaim;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftRun;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftStage;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftingJob;
import com.klikli_dev.principiamagica.content.golem.job.crafting.StorageIndex;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems.StorageContainer;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The accounting of a workshop's orders: how much of each order is delivered, how much the golems claim for it, and what is still free to start.
 * <p>
 * The invariant, asserted by the gametests after every step of a run:
 * <pre>
 * 0 &lt;= delivered &lt;= amount, and delivered + claimed &lt;= amount
 * </pre>
 * where {@code claimed} is the sum of the claims of all golems of the workshop's storage for the order. A claim is what a run still owes: the
 * results of its crafts left plus the results in its pouch, see {@link com.klikli_dev.principiamagica.content.golem.job.crafting.CraftRun#remaining}.
 * <p>
 * {@code delivered} rises only by what a container really accepted, and a claim falls by the same amount when its pouch hands those results over, so
 * the sum does not change while a run delivers. A run starts only with the free amount: {@code amount - delivered - claimed}. The amount is a whole
 * number of crafts, so a run never owes a part of a craft.
 */
public final class OrderAccounting {

    /**
     * What the order is doing now, as the board shows it. The reason is the translation key of the state, see {@link #reasonKey}.
     */
    public enum State {
        /** Every item of the order went into its target. */
        FINISHED,
        /** A golem of the workshop is crafting or delivering for it. */
        IN_PROGRESS,
        /** No golem of the workshop is loaded, so nothing can be crafted. */
        NO_GOLEM,
        /** The golems have no storage links, so the results have nowhere to go. */
        NO_STORAGE,
        /** No loaded golem's tablet, nor a tablet on the workshop's shelves, makes the item. */
        NO_RECIPE,
        /** The order's target, or the workshop's delivery, names a container that is not linked to the workshop. */
        NO_TARGET,
        /** Delivery is automatic and no linked container takes the item. */
        NO_ACCEPTOR,
        /** The order's target, or the workshop's delivery, is linked but its chunk is not loaded, so it cannot be reached now. */
        UNREACHABLE,
        /** The delivery container is there but has no room for the item. */
        NO_ROOM,
        /** The golems lack ingredients for the next crafts: the missing items and amounts are listed with the state. */
        WAITING_INGREDIENTS,
        /** Waiting for a golem to start a run for it. */
        QUEUED
    }

    private OrderAccounting() {
    }

    /**
     * @return the translation key of the state's reason, shown on the board
     */
    public static String reasonKey(State state) {
        return "message.principiamagica.workshop.order." + state.name().toLowerCase(Locale.ROOT);
    }

    /**
     * @return how many of the order's results the golems of the workshop's storage claim right now, in all their runs
     */
    public static int claimed(ServerLevel level, Workshop workshop, UUID order) {
        Optional<UUID> storage = WorkshopBoards.liveStorage(level, workshop);
        if (storage.isEmpty()) {
            return 0;
        }

        int total = 0;
        for (Map.Entry<UUID, CraftClaim> entry : SharedStorages.of(level).claims(storage.get()).entrySet()) {
            if (entry.getValue().purpose() instanceof CraftPurpose.Order claimed && claimed.order().equals(order)) {
                total += entry.getValue().remaining();
            }
        }
        return total;
    }

    /**
     * @return how many of the order's results the golems of the workshop's storage claim, except the golem's own claim
     */
    public static int claimedByOthers(ServerLevel level, Workshop workshop, UUID order, UUID golem) {
        Optional<UUID> storage = WorkshopBoards.liveStorage(level, workshop);
        if (storage.isEmpty()) {
            return 0;
        }

        int total = 0;
        for (Map.Entry<UUID, CraftClaim> entry : SharedStorages.of(level).claims(storage.get()).entrySet()) {
            if (!entry.getKey().equals(golem) && entry.getValue().purpose() instanceof CraftPurpose.Order claimed && claimed.order().equals(order)
                    && !deliveryBlocked(level, entry.getKey(), order)) {
                total += entry.getValue().remaining();
            }
        }
        return total;
    }

    /**
     * @return how many of the order's results the golems claim while their delivery for it has no room: such a claim waits for room, and does not
     * hold back the other golems' share of the order
     */
    private static int blockedClaims(ServerLevel level, Workshop workshop, UUID order) {
        Optional<UUID> storage = WorkshopBoards.liveStorage(level, workshop);
        if (storage.isEmpty()) {
            return 0;
        }

        int total = 0;
        for (Map.Entry<UUID, CraftClaim> entry : SharedStorages.of(level).claims(storage.get()).entrySet()) {
            if (entry.getValue().purpose() instanceof CraftPurpose.Order claimed && claimed.order().equals(order)
                    && deliveryBlocked(level, entry.getKey(), order)) {
                total += entry.getValue().remaining();
            }
        }
        return total;
    }

    /**
     * @return true if the golem is delivering the order's results into a container that has no room for them
     */
    private static boolean deliveryBlocked(ServerLevel level, UUID golemId, UUID order) {
        if (!(level.getEntity(golemId) instanceof GolemEntity golem)) {
            return false;
        }

        CraftRun run = golem.getCraftRun();
        if (run == null || run.stage() != CraftStage.DELIVER || !(run.purpose() instanceof CraftPurpose.Order owned) || !owned.order().equals(order)) {
            return false;
        }

        return CraftPlanning.stockOf(level, golem, run.purpose()).map(target -> !CraftPlanning.hasRoom(target, run.result())).orElse(false);
    }

    /**
     * @return how many of the order's results are still free to start: the amount, minus what is delivered, minus what the golems claim. Never
     * negative.
     */
    public static int free(ServerLevel level, Workshop workshop, Order order) {
        return Math.max(0, order.remaining() - claimed(level, workshop, order.id()));
    }

    /**
     * @return whether the invariant holds for every order of the workshop, see the class doc
     */
    public static boolean balanced(ServerLevel level, Workshop workshop) {
        for (Order order : workshop.orders()) {
            int claimed = claimed(level, workshop, order.id());
            if (order.delivered() < 0 || order.delivered() > order.amount() || order.delivered() + claimed > order.amount()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Records what a container accepted from a golem's run for the order: delivered grows by the count, and never past the amount.
     */
    public static void recordDelivery(ServerLevel level, UUID workshopId, UUID order, int moved) {
        if (moved <= 0) {
            return;
        }

        Workshops.of(level).update(workshopId, workshop -> workshop.order(order)
                .map(found -> workshop.updateOrder(found.withDelivered(moved)))
                .orElse(workshop));
    }

    /**
     * @return the state of the order, see {@link State}. Checked in this order, the first that holds is the state.
     */
    public static State stateOf(ServerLevel level, Workshop workshop, Order order) {
        return stateOf(new WorkshopLookups(level), workshop, order);
    }

    /**
     * The state of the order, as {@link #stateOf(ServerLevel, Workshop, Order)}, with the lookups taken from a shared evaluation. A caller that
     * evaluates many orders at the same instant passes one {@link WorkshopLookups} to all of them, so each golem's sources and storage are resolved
     * once.
     */
    public static State stateOf(WorkshopLookups lookups, Workshop workshop, Order order) {
        ServerLevel level = lookups.level();
        if (order.finished()) {
            return State.FINISHED;
        }

        int claimedNow = claimed(level, workshop, order.id());
        if (claimedNow > 0) {
            // A run whose every claim waits on a full delivery shows that, not a run in progress
            return claimedNow == blockedClaims(level, workshop, order.id()) ? State.NO_ROOM : State.IN_PROGRESS;
        }

        List<GolemEntity> golems = craftingGolems(level, workshop);
        if (golems.isEmpty()) {
            return State.NO_GOLEM;
        }

        if (golems.stream().noneMatch(golem -> golem.getWorkplace(level).map(place -> !place.links().isEmpty()).orElse(false))) {
            return State.NO_STORAGE;
        }

        if (golems.stream().noneMatch(golem -> makes(lookups.sourcesOf(golem), order))) {
            return State.NO_RECIPE;
        }

        Optional<BlockPos> wanted = order.target().or(() -> workshop.settings().delivery());
        if (isUnloaded(level, golems, wanted)) {
            return State.UNREACHABLE;
        }

        if (!hasDelivery(lookups, golems, workshop, order)) {
            return wanted.isPresent() ? State.NO_TARGET : State.NO_ACCEPTOR;
        }

        if (!hasRoom(lookups, golems, workshop, order)) {
            return State.NO_ROOM;
        }

        if (!missing(lookups, workshop, order).isEmpty()) {
            return State.WAITING_INGREDIENTS;
        }
        return State.QUEUED;
    }

    /**
     * @return the ingredients the order's next crafts need that the golems cannot supply, with how many are missing. Empty if nothing is missing, or if
     * no crafting golem makes the item. The crafts are the ones a golem would start now, see {@link WorkshopOrders#ingredients}.
     */
    public static List<CraftPlanning.Ingredient> missing(ServerLevel level, Workshop workshop, Order order) {
        return missing(new WorkshopLookups(level), workshop, order);
    }

    /**
     * {@link #missing(ServerLevel, Workshop, Order)} with the lookups taken from a shared evaluation.
     */
    public static List<CraftPlanning.Ingredient> missing(WorkshopLookups lookups, Workshop workshop, Order order) {
        return WorkshopOrders.ingredientsForNext(lookups, workshop, order).stream()
                .filter(ingredient -> ingredient.missing() > 0)
                .toList();
    }

    /**
     * @return the loaded golems of the workshop's storage that craft: the others cannot start an order
     */
    public static List<GolemEntity> craftingGolems(ServerLevel level, Workshop workshop) {
        return loadedGolems(level, workshop).stream()
                .filter(golem -> golem.getJob().filter(job -> job instanceof CraftingJob).isPresent())
                .toList();
    }

    /**
     * @return true if the wanted container is linked to a golem's workplace but its chunk is not loaded: it may be there, so it is unreachable rather
     * than missing
     */
    private static boolean isUnloaded(ServerLevel level, List<GolemEntity> golems, Optional<BlockPos> wanted) {
        if (wanted.isEmpty()) {
            return false;
        }

        return golems.stream()
                .flatMap(golem -> golem.getWorkplace(level).stream())
                .flatMap(place -> place.links().stream())
                .anyMatch(link -> link.pos().equals(wanted.get()) && !level.isLoaded(link.pos()));
    }

    /**
     * @return true if some golem's delivery container for the order has room for the result
     */
    private static boolean hasRoom(WorkshopLookups lookups, List<GolemEntity> golems, Workshop workshop, Order order) {
        for (GolemEntity golem : golems) {
            Optional<StorageIndex> storage = lookups.storageOf(golem);
            if (storage.isEmpty()) {
                continue;
            }

            Optional<StorageContainer> target = CraftPlanning.deliveryFor(storage.get(), golem, order, workshop.settings().delivery(), order.result());
            if (target.isPresent() && CraftPlanning.hasRoom(target.get(), order.result())) {
                return true;
            }
        }
        return false;
    }

    private static boolean makes(List<WorkshopRecipes.Source> sources, Order order) {
        return sources.stream()
                .anyMatch(source -> ItemStack.isSameItemSameComponents(source.tablet().result(), order.result()));
    }

    private static boolean hasDelivery(WorkshopLookups lookups, List<GolemEntity> golems, Workshop workshop, Order order) {
        for (GolemEntity golem : golems) {
            Optional<StorageIndex> storage = lookups.storageOf(golem);
            if (storage.isEmpty()) {
                continue;
            }

            if (CraftPlanning.deliveryFor(storage.get(), golem, order, workshop.settings().delivery(), order.result()).isPresent()) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return the golems of the workshop's storage that are loaded, in member order
     */
    public static List<GolemEntity> loadedGolems(ServerLevel level, Workshop workshop) {
        Optional<UUID> storage = WorkshopBoards.liveStorage(level, workshop);
        if (storage.isEmpty()) {
            return List.of();
        }

        List<GolemEntity> golems = new ArrayList<>();
        for (UUID member : SharedStorages.of(level).members(storage.get())) {
            if (level.getEntity(member) instanceof GolemEntity golem) {
                golems.add(golem);
            }
        }
        return golems;
    }
}
