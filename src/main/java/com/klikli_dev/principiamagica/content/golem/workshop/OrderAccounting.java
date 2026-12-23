// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftClaim;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems.StorageContainer;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageRank;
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
        /** The order's target, or the workshop's delivery, is not a sorted container of the storage, or there is none to take the item. */
        NO_TARGET,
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
            if (!entry.getKey().equals(golem) && entry.getValue().purpose() instanceof CraftPurpose.Order claimed && claimed.order().equals(order)) {
                total += entry.getValue().remaining();
            }
        }
        return total;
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
        if (order.finished()) {
            return State.FINISHED;
        }

        if (claimed(level, workshop, order.id()) > 0) {
            return State.IN_PROGRESS;
        }

        List<GolemEntity> golems = loadedGolems(level, workshop);
        if (golems.isEmpty()) {
            return State.NO_GOLEM;
        }

        if (golems.stream().noneMatch(golem -> golem.getWorkplace(level).map(place -> !place.links().isEmpty()).orElse(false))) {
            return State.NO_STORAGE;
        }

        if (golems.stream().noneMatch(golem -> makes(level, golem, order))) {
            return State.NO_RECIPE;
        }

        if (!hasDelivery(level, golems, workshop, order)) {
            return State.NO_TARGET;
        }
        return State.QUEUED;
    }

    private static boolean makes(ServerLevel level, GolemEntity golem, Order order) {
        return WorkshopRecipes.sourcesFor(level, golem).stream()
                .anyMatch(source -> ItemStack.isSameItemSameComponents(source.tablet().result(), order.result()));
    }

    private static boolean hasDelivery(ServerLevel level, List<GolemEntity> golems, Workshop workshop, Order order) {
        Optional<BlockPos> wanted = order.target().or(() -> workshop.settings().delivery());
        for (GolemEntity golem : golems) {
            Optional<Workplace> place = golem.getWorkplace(level);
            if (place.isEmpty()) {
                continue;
            }

            List<StorageContainer> sorted = StorageItems.containers(level, place.get(), StorageRank.SORTED);
            if (wanted.isPresent() ? sorted.stream().anyMatch(container -> container.key().equals(wanted.get())) : !sorted.isEmpty()) {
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
