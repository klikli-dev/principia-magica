// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * How many of each craftable item the workshop's storage holds. The craftables are the results of the workshop's recipes, merged per result, see
 * {@link #results}. The counts are made in steps: each {@link #advance} looks at a budget of slots and resumes where it stopped, so a large storage
 * does not cost a tick. A scan is only kept while a board of the workshop is open, see {@link #open} and {@link #close}; the counts of the last
 * finished scan are what the board shows.
 * <p>
 * The counts only cover the containers the workshop's golems are linked to, through the first loaded golem of the storage. A scan that has no golem to
 * read the links from finishes with zero counts.
 */
public final class CraftableCounts {

    /**
     * The most slots one {@link #advance} looks at for one workshop, unless the caller gives a smaller budget.
     */
    public static final int DEFAULT_BUDGET = 256;

    /**
     * One craftable and how many the storage holds of it.
     *
     * @param result the item, a stack of one
     * @param amount how many the storage holds
     */
    public record Count(ItemStack result, int amount) {
    }

    /**
     * A scan in progress: the containers it reads, its cursor, and the counts it has so far.
     */
    private static final class Scan {
        private final List<ItemStack> results;
        private final List<StorageItems.StorageContainer> containers;
        private final int[] partial;
        private int container;
        private int slot;

        private Scan(List<ItemStack> results, List<StorageItems.StorageContainer> containers) {
            this.results = results;
            this.containers = containers;
            this.partial = new int[results.size()];
        }

        private boolean done() {
            return this.container >= this.containers.size();
        }
    }

    private static final Map<UUID, Scan> SCANS = new HashMap<>();
    private static final Map<UUID, List<Count>> FINISHED = new HashMap<>();
    private static final Set<UUID> OPEN = new HashSet<>();

    private CraftableCounts() {
    }

    /**
     * @return the craftables of the workshop, merged per result: each distinct result of its loaded golems' tablets and its shelves' tablets once,
     * in the order they are found
     */
    public static List<ItemStack> results(ServerLevel level, Workshop workshop) {
        List<ItemStack> results = new ArrayList<>();
        for (WorkshopRecipes.ShelfTablet shelf : WorkshopRecipes.shelfTablets(level, workshop)) {
            addResult(results, shelf.tablet().result());
        }
        for (var golem : OrderAccounting.loadedGolems(level, workshop)) {
            for (WorkshopRecipes.Source source : WorkshopRecipes.sourcesFor(level, golem)) {
                addResult(results, source.tablet().result());
            }
        }
        return results;
    }

    private static void addResult(List<ItemStack> results, ItemStack result) {
        ItemStack wanted = result.copyWithCount(1);
        if (!wanted.isEmpty() && results.stream().noneMatch(known -> ItemStack.isSameItemSameComponents(known, wanted))) {
            results.add(wanted);
        }
    }

    /**
     * Marks a board of the workshop as open: its counts are kept up to date by {@link #advance}. Opening an open board does nothing.
     */
    public static void open(UUID workshop) {
        OPEN.add(workshop);
    }

    /**
     * Marks the board as closed: its scan and its counts are dropped, so nothing counts while no board is open.
     */
    public static void close(UUID workshop) {
        OPEN.remove(workshop);
        SCANS.remove(workshop);
        FINISHED.remove(workshop);
    }

    /**
     * @return true if a board of the workshop is open
     */
    public static boolean isOpen(UUID workshop) {
        return OPEN.contains(workshop);
    }

    /**
     * Advances the scan of every open workshop by up to {@code budget} slots. Workshops that are not open, and workshops that are gone, are skipped.
     */
    public static void advance(ServerLevel level, int budget) {
        for (UUID workshop : List.copyOf(OPEN)) {
            Optional<Workshop> found = Workshops.of(level).get(workshop);
            if (found.isEmpty()) {
                close(workshop);
                continue;
            }

            Scan scan = SCANS.get(workshop);
            if (scan == null) {
                scan = start(level, found.get());
                SCANS.put(workshop, scan);
            }
            step(scan, Math.max(1, budget));
            if (scan.done()) {
                FINISHED.put(workshop, counts(scan));
                SCANS.remove(workshop);
            }
        }
    }

    /**
     * @return the counts of the last finished scan of the workshop, one per craftable; empty if no scan has finished yet
     */
    public static List<Count> counts(UUID workshop) {
        return FINISHED.getOrDefault(workshop, List.of());
    }

    /**
     * @return how many of the item the last finished scan counted, or zero if the item is not a craftable of the workshop or nothing has counted yet
     */
    public static int countOf(UUID workshop, ItemStack result) {
        return counts(workshop).stream()
                .filter(count -> ItemStack.isSameItemSameComponents(count.result(), result.copyWithCount(1)))
                .mapToInt(Count::amount)
                .findFirst()
                .orElse(0);
    }

    /**
     * @return true if the workshop's last scan has finished, or it has no open scan and so nothing to wait for
     */
    public static boolean finished(UUID workshop) {
        return !SCANS.containsKey(workshop);
    }

    private static Scan start(ServerLevel level, Workshop workshop) {
        List<ItemStack> results = results(level, workshop);
        List<StorageItems.StorageContainer> containers = new ArrayList<>();
        for (var golem : OrderAccounting.loadedGolems(level, workshop)) {
            Optional<Workplace> place = golem.getWorkplace(level);
            if (place.isPresent()) {
                containers.addAll(CraftPlanning.linked(level, place.get()));
                break;
            }
        }
        return new Scan(results, containers);
    }

    private static void step(Scan scan, int budget) {
        int left = budget;
        while (left > 0 && !scan.done()) {
            StorageItems.StorageContainer container = scan.containers.get(scan.container);
            ResourceHandler<ItemResource> handler = container.handler();
            if (scan.slot >= handler.size()) {
                scan.container++;
                scan.slot = 0;
                continue;
            }

            ItemResource resource = handler.getResource(scan.slot);
            if (!resource.isEmpty()) {
                ItemStack stack = resource.toStack();
                for (int index = 0; index < scan.results.size(); index++) {
                    if (StorageItems.sameKind(stack, scan.results.get(index))) {
                        scan.partial[index] += handler.getAmountAsInt(scan.slot);
                        break;
                    }
                }
            }
            scan.slot++;
            left--;
        }
    }

    private static List<Count> counts(Scan scan) {
        List<Count> counts = new ArrayList<>();
        for (int index = 0; index < scan.results.size(); index++) {
            counts.add(new Count(scan.results.get(index), scan.partial[index]));
        }
        return List.copyOf(counts);
    }
}
