// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems.StorageContainer;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopRecipes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Chooses the next run of a golem. The candidates are the workshop's orders, each for every recipe that makes its item, and the stock targets, each for
 * every recipe that makes the stock item. They are tried in priority order: the orders in list order and then the stock, or the other way round if the
 * workshop's setting says so. The first candidate whose plan succeeds now (ingredients and room) is the run. A candidate that cannot proceed does not
 * block the next one.
 * <p>
 * A scan tries at most {@link #PLANS_PER_SCAN} plans, so a scan costs a bounded share of a tick however many orders and shelves there are. The
 * position reached is kept per golem, and the next scan starts there, so the candidates at the end are not starved by the ones at the start.
 * <p>
 * When no candidate can proceed, the blocker reported is the one of the highest-priority candidate that was tried.
 */
public final class RunChooser {

    /**
     * The most plans one scan tries.
     */
    public static final int PLANS_PER_SCAN = 8;

    /**
     * The position of the next scan of each golem, in the candidate list. Lost on restart, which only restarts the scan at the first candidate.
     */
    private static final Map<UUID, Integer> CURSOR = new HashMap<>();

    /**
     * A run the golem can start now.
     *
     * @param tablet   the tablet to craft from, the recipe the run keeps
     * @param purpose  what the results are for
     * @param target   the container the run gathers for and delivers to
     * @param crafts   how many crafts the run makes
     */
    public record Choice(TabletRecipe tablet, CraftPurpose purpose, StorageContainer target, int crafts) {
    }

    /**
     * Why the candidate that was tried first in priority order cannot proceed.
     *
     * @param status  the reason
     * @param example an example item of the missing cell, or empty
     */
    public record Blocked(GolemStatus status, ItemStack example) {
    }

    /**
     * @param choice  the run to start, empty if none can proceed now
     * @param blocked the reason of the highest-priority blocked candidate, empty if none was tried
     */
    public record Outcome(Optional<Choice> choice, Optional<Blocked> blocked) {
        public static final Outcome NONE = new Outcome(Optional.empty(), Optional.empty());
    }

    /**
     * One candidate: a goal, and the recipe to make it from.
     */
    private record Candidate(CraftPlanning.Goal goal, WorkshopRecipes.Source source) {
    }

    private RunChooser() {
    }

    /**
     * Chooses the run of the golem now, see the class doc. Starts no run itself.
     *
     * @return the choice, or the blocker of the highest-priority candidate tried, or nothing if there are no candidates
     */
    public static Outcome choose(ServerLevel level, GolemEntity golem, Workplace workplace) {
        List<Candidate> candidates = candidates(level, golem, workplace);
        if (candidates.isEmpty()) {
            return Outcome.NONE;
        }

        int start = Math.floorMod(CURSOR.getOrDefault(golem.getUUID(), 0), candidates.size());
        int next = start;
        int tried = 0;
        int bestIndex = Integer.MAX_VALUE;
        Blocked best = null;
        for (int step = 0; step < candidates.size() && tried < PLANS_PER_SCAN; step++) {
            int index = (start + step) % candidates.size();
            next = (index + 1) % candidates.size();
            Candidate candidate = candidates.get(index);
            Optional<CraftPlanning.CraftSetup> setup = CraftPlanning.setupFor(level, candidate.source().tablet());
            if (setup.isEmpty()) {
                continue;
            }

            tried++;
            CraftPlanner.Plan plan = CraftPlanning.plan(level, golem, workplace, candidate.goal().container(), setup.get(), candidate.goal().crafts());
            if (plan.crafts() > 0) {
                CURSOR.put(golem.getUUID(), next);
                return new Outcome(Optional.of(new Choice(candidate.source().tablet(), candidate.goal().purpose(), candidate.goal().container(),
                        plan.crafts())), Optional.empty());
            }

            if (index < bestIndex) {
                bestIndex = index;
                best = new Blocked(plan.blocker().orElse(GolemStatus.MISSING_INGREDIENT),
                        CraftPlanning.exampleOf(candidate.source().tablet(), plan.missingCell()));
            }
        }

        CURSOR.put(golem.getUUID(), next);
        return new Outcome(Optional.empty(), Optional.ofNullable(best));
    }

    /**
     * Forgets the cursor of a golem, e.g. when it is removed. Clearing all cursors is harmless: the scans start again at the first candidate.
     */
    public static void forget(UUID golem) {
        CURSOR.remove(golem);
    }

    /**
     * Forgets every cursor, when the server stops.
     */
    public static void forgetAll() {
        CURSOR.clear();
    }

    /**
     * Forgets every cursor when the server stops, see {@link #forgetAll}.
     */
    public static void onServerStopped(ServerStoppedEvent event) {
        forgetAll();
    }

    /**
     * The candidates in the order they are tried: orders first and then stock, or the other way round, by the workshop's setting. A golem with no
     * workshop has only its own tablet and the stock goals of its storage.
     */
    private static List<Candidate> candidates(ServerLevel level, GolemEntity golem, Workplace workplace) {
        List<WorkshopRecipes.Source> sources = WorkshopRecipes.sourcesFor(level, golem);
        if (sources.isEmpty()) {
            return List.of();
        }

        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        boolean ordersFirst = workshop.map(found -> found.settings().ordersFirst()).orElse(true);

        List<Candidate> orders = new ArrayList<>();
        if (workshop.isPresent()) {
            for (Order order : workshop.get().orders()) {
                if (order.finished()) {
                    continue;
                }

                // Only the sources that make the order's item can make a candidate, so the claims and the delivery are looked up only for an order
                // that has one
                List<WorkshopRecipes.Source> matching = sources.stream().filter(source -> sameItem(source, order.result())).toList();
                if (matching.isEmpty()) {
                    continue;
                }

                int free = OrderAccounting.free(level, workshop.get(), order);
                if (free <= 0) {
                    continue;
                }

                Optional<StorageContainer> target = CraftPlanning.deliveryFor(level, golem, workplace, order,
                        workshop.get().settings().delivery(), order.result());
                if (target.isEmpty()) {
                    continue;
                }

                for (WorkshopRecipes.Source source : matching) {
                    int perCraft = Math.max(1, source.tablet().result().getCount());
                    int crafts = Math.min(CraftPlanning.BATCH_MAX, free / perCraft);
                    if (crafts > 0) {
                        orders.add(new Candidate(new CraftPlanning.Goal(target.get(), crafts,
                                new CraftPurpose.Order(order.id(), target.get().key())), source));
                    }
                }
            }
        }

        List<Candidate> stock = new ArrayList<>();
        for (WorkshopRecipes.Source source : sources) {
            CraftPlanning.findGoal(level, golem, workplace, source.tablet().result())
                    .ifPresent(goal -> stock.add(new Candidate(goal, source)));
        }

        List<Candidate> all = new ArrayList<>(ordersFirst ? orders : stock);
        all.addAll(ordersFirst ? stock : orders);
        return List.copyOf(all);
    }

    private static boolean sameItem(WorkshopRecipes.Source source, ItemStack result) {
        return ItemStack.isSameItemSameComponents(source.tablet().result(), result);
    }
}
