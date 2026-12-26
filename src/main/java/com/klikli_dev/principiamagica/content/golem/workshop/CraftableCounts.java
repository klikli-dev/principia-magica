// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftContainer;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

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
 * does not cost a tick. A scan is only kept while a board of the workshop is open for some player, see {@link #open} and {@link #close}; the counts of
 * the last finished scan are what the board shows. After a scan finishes, the next one waits {@link #RESCAN_PAUSE_TICKS} ticks.
 * <p>
 * The counts only cover the containers the workshop's golems are linked to, through the first loaded golem of the storage. A scan that has no golem to
 * read the links from finishes with zero counts. Containers that are linked but whose chunk is not loaded are not counted: they are reported as
 * {@link #unreachable}.
 */
public final class CraftableCounts {

    /**
     * The most slots one {@link #advance} looks at for one workshop, unless the caller gives a smaller budget.
     */
    public static final int DEFAULT_BUDGET = 256;

    /**
     * Ticks a workshop waits after a finished scan before it scans again.
     */
    public static final int RESCAN_PAUSE_TICKS = 40;

    /**
     * One craftable and how many the storage holds of it that are free: every linked container counts, without its stock target and reservations.
     *
     * @param result the item, a stack of one
     * @param amount how many are in stock
     */
    public record Count(ItemStack result, int amount) {
    }

    /**
     * A finished scan: the counts, and how many linked containers were not loaded, so not counted.
     *
     * @param counts      one per craftable
     * @param unreachable how many linked containers have an unloaded chunk
     */
    public record Finished(List<Count> counts, int unreachable) {
    }

    /**
     * A scan in progress: the containers it reads, its cursor, what the container at the cursor holds so far, and the counts of the containers it
     * has finished.
     */
    private static final class Scan {
        private final List<ItemStack> results;
        private final List<CraftContainer> containers;
        private final int[] partial;
        private final int[] current;
        private final int unreachable;
        private int container;
        private int slot;

        private Scan(List<ItemStack> results, List<CraftContainer> containers, int unreachable) {
            this.results = results;
            this.containers = containers;
            this.partial = new int[results.size()];
            this.current = new int[results.size()];
            this.unreachable = unreachable;
        }

        private boolean done() {
            return this.container >= this.containers.size();
        }
    }

    /**
     * The viewers of each open workshop: a board is counted while at least one player has it open.
     */
    private static final Map<UUID, Set<UUID>> VIEWERS = new HashMap<>();
    private static final Map<UUID, Scan> SCANS = new HashMap<>();
    private static final Map<UUID, Finished> FINISHED = new HashMap<>();
    private static final Map<UUID, Integer> PAUSES = new HashMap<>();

    /**
     * The workshops the keeper asked to count without a board open, see {@link CraftableKeeper}. Each is counted once, then leaves the set.
     */
    private static final Set<UUID> WANTED = new HashSet<>();

    /**
     * How many slots were read by the scans, for the work measure. Not saved.
     */
    private static long slotsRead;

    private CraftableCounts() {
    }

    /**
     * Asks for one count of the workshop while no board of it is open, see {@link CraftableKeeper}.
     */
    public static void want(UUID workshop) {
        WANTED.add(workshop);
    }

    /**
     * @return whether a count of the workshop is asked for and not finished yet
     */
    public static boolean wanted(UUID workshop) {
        return WANTED.contains(workshop);
    }

    /**
     * @return how many storage slots the scans have read so far, for the work measure
     */
    public static long slotsRead() {
        return slotsRead;
    }

    /**
     * @return the craftables of the workshop, merged per result: each distinct result of its loaded golems' tablets and its shelves' tablets once,
     * in the order they are found
     */
    public static List<ItemStack> results(ServerLevel level, Workshop workshop) {
        List<ItemStack> results = new ArrayList<>();
        for (WorkshopRecipes.ShelfTablet shelf : WorkshopRecipes.shelfTablets(level, workshop)) {
            addResult(results, shelf.recipe().result());
        }
        for (var golem : OrderAccounting.loadedGolems(level, workshop)) {
            for (WorkshopRecipes.Source source : WorkshopRecipes.sourcesFor(level, golem)) {
                addResult(results, source.recipe().result());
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
     * Marks a board of the workshop as open for a player: the workshop is counted while any player has it open. Opening it again for the same player
     * does nothing.
     */
    public static void open(UUID workshop, UUID viewer) {
        VIEWERS.computeIfAbsent(workshop, id -> new HashSet<>()).add(viewer);
    }

    /**
     * Marks the board as closed for a player. When no player has it open any more, its scan and its counts are dropped, so nothing counts while no
     * board is open.
     */
    public static void close(UUID workshop, UUID viewer) {
        Set<UUID> viewers = VIEWERS.get(workshop);
        if (viewers == null) {
            return;
        }

        viewers.remove(viewer);
        if (viewers.isEmpty()) {
            drop(workshop);
        }
    }

    /**
     * Closes every board the player had open: called when the player logs out, so a stale viewer never keeps a workshop counted.
     */
    public static void forget(UUID viewer) {
        for (UUID workshop : List.copyOf(VIEWERS.keySet())) {
            close(workshop, viewer);
        }
    }

    /**
     * Drops every scan, count and viewer: called when the server stops, so a later world starts clean.
     */
    public static void clear() {
        VIEWERS.clear();
        SCANS.clear();
        FINISHED.clear();
        PAUSES.clear();
        WANTED.clear();
    }

    private static void drop(UUID workshop) {
        VIEWERS.remove(workshop);
        SCANS.remove(workshop);
        FINISHED.remove(workshop);
        PAUSES.remove(workshop);
    }

    /**
     * @return true if a board of the workshop is open for some player
     */
    public static boolean isOpen(UUID workshop) {
        Set<UUID> viewers = VIEWERS.get(workshop);
        return viewers != null && !viewers.isEmpty();
    }

    /**
     * Advances the scan of every open workshop, and of every workshop the keeper asked to count, by up to {@code budget} slots. Workshops that are not
     * open and not wanted, and workshops that are gone, are skipped. A workshop whose scan has just finished waits {@link #RESCAN_PAUSE_TICKS} ticks
     * before the next scan starts, if a board of it is open; a count the keeper asked for is finished and handed to it at once.
     */
    public static void advance(MinecraftServer server, int budget) {
        Set<UUID> workshops = new HashSet<>(VIEWERS.keySet());
        workshops.addAll(WANTED);
        for (UUID workshop : List.copyOf(workshops)) {
            Optional<Workshop> found = Workshops.of(server.overworld()).get(workshop);
            if (found.isEmpty()) {
                drop(workshop);
                WANTED.remove(workshop);
                continue;
            }

            // The golems, links and chunks of a workshop are those of its board's dimension, so the scan runs in that level
            ServerLevel level = levelOf(server, found.get());
            if (level == null) {
                WANTED.remove(workshop);
                continue;
            }

            Scan scan = SCANS.get(workshop);
            if (scan == null) {
                int pause = isOpen(workshop) ? PAUSES.getOrDefault(workshop, 0) : 0;
                if (pause > 0) {
                    PAUSES.put(workshop, pause - 1);
                    continue;
                }
                scan = start(level, found.get());
                SCANS.put(workshop, scan);
            }

            step(level, scan, Math.max(1, budget));
            if (scan.done()) {
                SCANS.remove(workshop);
                List<Count> counted = counts(scan);
                if (isOpen(workshop)) {
                    FINISHED.put(workshop, new Finished(counted, scan.unreachable));
                    PAUSES.put(workshop, RESCAN_PAUSE_TICKS);
                }
                if (WANTED.remove(workshop)) {
                    CraftableKeeper.finished(level, found.get(), counted);
                }
            }
        }
    }

    /**
     * The level a workshop is counted in: the dimension of its board. The workshops are saved in the overworld's data, but the golems, the links and
     * the chunks they read are those of the board's level.
     *
     * @return the board's level, or null if the workshop has no board or its dimension is not loaded
     */
    @Nullable
    public static ServerLevel levelOf(MinecraftServer server, Workshop workshop) {
        return workshop.board().map(board -> server.getLevel(board.dimension())).orElse(null);
    }

    /**
     * The server tick hook: advances the scans of the open workshops by the default budget, each in its own level.
     */
    public static void onServerTick(ServerTickEvent.Post event) {
        advance(event.getServer(), DEFAULT_BUDGET);
    }

    /**
     * Drops every count when the server stops, see {@link #clear}.
     */
    public static void onServerStopped(ServerStoppedEvent event) {
        clear();
    }

    /**
     * Stops the player's viewing when they log out, see {@link #forget}.
     */
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        forget(event.getEntity().getUUID());
    }

    /**
     * @return the counts of the last finished scan of the workshop, one per craftable; empty if no scan has finished yet
     */
    public static List<Count> counts(UUID workshop) {
        Finished finished = FINISHED.get(workshop);
        return finished == null ? List.of() : finished.counts();
    }

    /**
     * @return how many linked containers of the workshop were unloaded at the last finished scan, so not counted
     */
    public static int unreachable(UUID workshop) {
        Finished finished = FINISHED.get(workshop);
        return finished == null ? 0 : finished.unreachable();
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
     * @return true if a scan of the workshop has finished, so its counts are known; false while the first scan is still running
     */
    public static boolean hasCounts(UUID workshop) {
        return FINISHED.containsKey(workshop);
    }

    /**
     * @return true if the workshop's last scan has finished, or it has no open scan and so nothing to wait for
     */
    public static boolean finished(UUID workshop) {
        return !SCANS.containsKey(workshop);
    }

    private static Scan start(ServerLevel level, Workshop workshop) {
        List<ItemStack> results = results(level, workshop);
        List<CraftContainer> containers = new ArrayList<>();
        int unreachable = 0;
        for (var golem : OrderAccounting.loadedGolems(level, workshop)) {
            Optional<Workplace> place = golem.getWorkplace(level);
            if (place.isPresent()) {
                containers.addAll(CraftPlanning.linked(level, place.get()));
                for (ContainerLink link : place.get().links()) {
                    if (!level.isLoaded(link.pos())) {
                        unreachable++;
                    }
                }
                break;
            }
        }
        return new Scan(results, containers, unreachable);
    }

    private static void step(ServerLevel level, Scan scan, int budget) {
        int left = budget;
        while (left > 0 && !scan.done()) {
            CraftContainer container = scan.containers.get(scan.container);
            ResourceHandler<ItemResource> handler = container.handler();
            if (scan.slot >= handler.size()) {
                finishContainer(level, scan, container);
                scan.container++;
                scan.slot = 0;
                continue;
            }

            ItemResource resource = handler.getResource(scan.slot);
            if (!resource.isEmpty()) {
                ItemStack stack = resource.toStack();
                for (int index = 0; index < scan.results.size(); index++) {
                    if (StorageItems.sameKind(stack, scan.results.get(index))) {
                        scan.current[index] += handler.getAmountAsInt(scan.slot);
                        break;
                    }
                }
            }
            scan.slot++;
            slotsRead++;
            left--;
        }
    }

    /**
     * Adds what the finished container holds to the counts: without what its stock target keeps and what productions reserve in it, so the count is
     * what is free to use.
     */
    private static void finishContainer(ServerLevel level, Scan scan, CraftContainer container) {
        for (int index = 0; index < scan.results.size(); index++) {
            if (scan.current[index] > 0) {
                ItemStack result = scan.results.get(index);
                int kept = CraftPlanning.targetOf(level, container, result) + Productions.reservedAt(level, container, result);
                scan.partial[index] += Math.max(0, scan.current[index] - kept);
                scan.current[index] = 0;
            }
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
