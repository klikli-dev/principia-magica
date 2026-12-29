// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftClaim;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftContainer;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.StorageIndex;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardSnapshots;
import com.klikli_dev.principiamagica.content.golem.job.crafting.RunChooser;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Workshop-wide keep-in-stock helpers.
 * <p>
 * A stock target belongs to the workshop (saved in {@link Workshop#stockTargets()}), never to a chest or a seal.
 * It counts all containers linked to the workshop, each physical container once (double chests and duplicate links
 * are deduplicated by canonical position via {@link StorageIndex}).
 * <p>
 * While any container linked to the workshop is unloaded, stock targets pause so golems never overproduce from
 * uncounted chests.
 */
public final class WorkshopStock {

    /**
     * Result of setting, changing, or removing a stock target.
     */
    public enum EditResult {
        CHANGED,
        REFUSED,
        NO_RECIPE,
        FULL
    }

    private WorkshopStock() {
    }

    /**
     * @return true if the workshop has at least one link and every linked container's chunk is currently loaded
     */
    public static boolean allLinksLoaded(ServerLevel level, Workshop workshop) {
        List<ContainerLink> links = workshop.links();
        if (links.isEmpty()) {
            return false;
        }
        for (ContainerLink link : links) {
            if (!level.isLoaded(link.pos())) {
                return false;
            }
        }
        return true;
    }

    /**
     * @return the deduplicated linked containers of the workshop (one per physical container, all roles that hold items),
     * or empty if any linked container is unloaded
     */
    public static List<CraftContainer> loadedContainers(ServerLevel level, Workshop workshop) {
        if (!allLinksLoaded(level, workshop)) {
            return List.of();
        }
        return Productions.linkedContainers(level, workshop.id());
    }

    /**
     * Counts an exact item across all containers in the list (already deduplicated per physical container).
     */
    public static int countIn(List<CraftContainer> containers, ItemStack kind) {
        ItemStack single = kind.copyWithCount(1);
        int total = 0;
        for (CraftContainer container : containers) {
            total += CraftPlanning.countKind(container.handler(), single);
        }
        return total;
    }

    /**
     * Counts an exact item across all linked containers of the workshop.
     *
     * @return the total count, or {@code -1} if any linked container of the workshop is unloaded
     */
    public static int countTotal(ServerLevel level, Workshop workshop, ItemStack kind) {
        if (!allLinksLoaded(level, workshop)) {
            return -1;
        }
        return countIn(Productions.linkedContainers(level, workshop.id()), kind);
    }

    /**
     * @return how many of the exact item are currently on their way for this workshop's stock target:
     * all other golems' {@link CraftPurpose.Stock} claims, machine batches for stock, and any active stock production.
     */
    public static int claimedByOthers(ServerLevel level, Workshop workshop, ItemStack kind, Optional<UUID> excludeGolem) {
        int total = StockProductions.claimedFor(level, workshop, kind);
        for (var entry : Workshops.of(level).claims(workshop.id()).entrySet()) {
            if (excludeGolem.isPresent() && excludeGolem.get().equals(entry.getKey())) {
                continue;
            }
            CraftClaim claim = entry.getValue();
            if (claim.purpose() instanceof CraftPurpose.Stock && StorageItems.sameKind(claim.result(), kind)) {
                total += claim.remaining();
            }
        }
        // Add machine batches for stock across all linked containers of this workshop
        for (CraftContainer container : Productions.linkedContainers(level, workshop.id())) {
            total += MachineBatches.claimedForStock(level, workshop.id(), container.key(), kind);
        }
        return total;
    }

    /**
     * Chooses the destination container for finished stock, reusing the same rule as orders:
     * 1. If the workshop has an explicit delivery place set, use it if it is a linked container (guaranteed to be counted in the total).
     * 2. Otherwise, pick a linked deposit container that admits the item: one with room before a full one,
     *    one with a filtering seal before one without, then nearest to {@code near}.
     *
     * @return the destination container, or empty if none is usable
     */
    public static Optional<CraftContainer> destinationFor(StorageIndex index, Workshop workshop, BlockPos near, ItemStack result) {
        ServerLevel level = index.level();
        Optional<BlockPos> delivery = workshop.settings().delivery();
        if (delivery.isPresent()) {
            BlockPos key = WorkshopDelivery.keyOf(level, delivery.get());
            return index.linkedAt(key);
        }

        return index.deposits().stream()
                .filter(container -> container.admits(level, result))
                .min(Comparator.<CraftContainer, Boolean>comparing(container -> !CraftPlanning.hasRoom(container, result))
                        .thenComparing(container -> !container.sealed())
                        .thenComparingDouble(container -> container.pos().distSqr(near)));
    }

    /**
     * Sets, updates, or removes (when {@code amount == 0}) a workshop-wide stock target.
     */
    public static EditResult setTarget(ServerLevel level, Workshop workshop, ItemStack item, int amount) {
        if (item.isEmpty() || amount < 0 || amount > StockTarget.MAX_AMOUNT) {
            return EditResult.REFUSED;
        }

        ItemStack single = item.copyWithCount(1);
        if (amount == 0) {
            Workshops.of(level).update(workshop.id(), current -> current.withStockTarget(single, 0));
            StockConflicts.invalidate(workshop.id());
            BoardSnapshots.invalidate(workshop.id());
            RunChooser.wakeWorkshop(workshop.id());
            return EditResult.CHANGED;
        }

        boolean exists = workshop.stockTargetOf(single) > 0;
        if (!exists && workshop.stockTargets().size() >= StockTarget.MAX_TARGETS) {
            return EditResult.FULL;
        }

        boolean craftable = CraftableCounts.results(level, workshop).stream()
                .anyMatch(result -> ItemStack.isSameItemSameComponents(result, single));
        if (!craftable && !exists) {
            return EditResult.NO_RECIPE;
        }

        Workshops.of(level).update(workshop.id(), current -> current.withStockTarget(single, amount));
        StockConflicts.invalidate(workshop.id());
        BoardSnapshots.invalidate(workshop.id());
        RunChooser.wakeWorkshop(workshop.id());
        return EditResult.CHANGED;
    }
}
