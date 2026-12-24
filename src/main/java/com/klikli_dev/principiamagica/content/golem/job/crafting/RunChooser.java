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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Chooses the next run of a golem. The candidates are the workshop's orders, each for every recipe that makes its item, and the stock targets, each for
 * every recipe that makes the stock item. They are tried in priority order: the orders in list order and then the stock, or the other way round if the
 * workshop's setting says so. The first candidate whose plan succeeds now (ingredients and room) is the run. A candidate that cannot proceed does not
 * block the next one.
 * <p>
 * The priority list is walked lazily: a place in it costs its own lookups (the free amount and the delivery of an order, the stock goal of a stock
 * entry) only when a scan reaches it. A scan looks at at most {@link #LOOKS_PER_SCAN} places and plans at most {@link #PLANS_PER_SCAN} of them, so a
 * scan costs a bounded share of a tick however many orders and shelves there are. The position reached is kept per golem, and the next scan starts
 * there, so the places at the end are not starved by the ones at the start.
 * <p>
 * The storage is read through one {@link StorageIndex} per scan, shared by all of its lookups.
 * <p>
 * A golem whose scan finds no run waits {@link #IDLE_WAIT_TICKS} ticks, staggered per golem, before it scans again, and the answer of that scan is kept
 * for the wait. A placed, cancelled or moved order ends every wait at once, see {@link #wakeAll}.
 * <p>
 * When no candidate can proceed, the blocker reported is the one of the highest-priority candidate that was tried.
 */
public final class RunChooser {

    /**
     * The most plans one scan tries.
     */
    public static final int PLANS_PER_SCAN = 8;

    /**
     * The most places of the priority list one scan looks at, planned or not.
     */
    public static final int LOOKS_PER_SCAN = 16;

    /**
     * The ticks an idle golem waits before its next scan.
     */
    public static final int IDLE_WAIT_TICKS = 20;

    /**
     * The wait of each golem is {@link #IDLE_WAIT_TICKS} plus a fixed offset below this many ticks, by golem, so the idle golems spread their scans over
     * the ticks instead of scanning together.
     */
    public static final int IDLE_STAGGER_TICKS = 20;


    /**
     * The most scans one workshop runs in one game tick. Further golems of the workshop look on the next tick.
     */
    public static final int MAX_SCANS_PER_TICK = 2;

    /**
     * The position of the next scan of each golem, in the priority list. Lost on restart, which only restarts the scan at the first place.
     */
    private static final Map<UUID, Integer> CURSOR = new HashMap<>();

    /**
     * The places each golem has looked at since its last run or wake, counted across scans. A full pass is this reaching the list's size.
     */
    private static final Map<UUID, Integer> EXAMINED = new HashMap<>();

    /**
     * The golems whose last answer was an unfinished pass or a held-back scan: they look again on the next tick.
     */
    private static final Set<UUID> PENDING = new HashSet<>();

    /**
     * The game tick of each workshop's current scan count, and the count: at most {@link #MAX_SCANS_PER_TICK} scans per workshop and tick.
     */
    private static final Map<UUID, long[]> SCAN_SLOTS = new HashMap<>();

    /**
     * The game time before which an idle golem does not scan again.
     */
    private static final Map<UUID, Long> NEXT_SCAN = new HashMap<>();
    /**
     * How many times the idle golems have been woken, see {@link #wakeAll}. A golem compares it with the number it last saw, so a wake also ends a
     * gather cooldown that an earlier idle pass set on the golem's brain.
     */
    private static long wakeEpoch;

    /**
     * @return how many times the idle golems have been woken, see {@link #wakeAll}
     */
    public static long wakeEpoch() {
        return wakeEpoch;
    }

    /**
     * The answer of the idle golem's last scan, given again while it waits.
     */
    private static final Map<UUID, Outcome> IDLE = new HashMap<>();

    /**
     * How many scans each golem has run, for the gametests. Per golem, since gametests run side by side.
     */
    private static final Map<UUID, Long> SCANS = new HashMap<>();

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
     * @param choice   the run to start, empty if none can proceed now
     * @param blocked  the reason of the highest-priority blocked candidate, empty if none was tried
     * @param complete true if the golem has looked at every place through a full pass without a run, so it may wait before it looks again; false if
     *                 the pass is not finished yet and the golem looks again next tick
     */
    public record Outcome(Optional<Choice> choice, Optional<Blocked> blocked, boolean complete) {
        /**
         * Nothing to look at: the golem may wait.
         */
        public static final Outcome NONE = new Outcome(Optional.empty(), Optional.empty(), true);
        /**
         * The scan was held back this tick, see {@link #MAX_SCANS_PER_TICK}: the golem looks again next tick.
         */
        public static final Outcome DEFERRED = new Outcome(Optional.empty(), Optional.empty(), false);
    }

    /**
     * The scan of one call: its outcome, the places looked at, and the places in the list.
     */
    private record Scan(Outcome outcome, int looked, int size) {
    }

    /**
     * One candidate: a goal, and the recipe to make it from.
     */
    private record Candidate(CraftPlanning.Goal goal, WorkshopRecipes.Source source) {
    }

    /**
     * A place of the priority list: an order with a recipe that makes its item, or, with no order, a recipe for the stock goals.
     */
    private record Slot(Optional<Order> order, WorkshopRecipes.Source source) {
    }

    private RunChooser() {
    }

    /**
     * @return how many scans the golem has run so far, see the gametests
     */
    public static long scanCount(UUID golem) {
        return SCANS.getOrDefault(golem, 0L);
    }

    /**
     * Chooses the run of the golem now, see the class doc. Starts no run itself.
     *
     * @return the choice, or the blocker of the highest-priority candidate tried, or nothing if there are no candidates
     */
    public static Outcome choose(ServerLevel level, GolemEntity golem, Workplace workplace) {
        return chooseWaiting(level, golem, workplace);
    }

    /**
     * Scans for the run unless the golem is waiting after an idle scan, and then answers as its last scan did. A golem that gets a run is not waiting.
     */
    private static Outcome chooseWaiting(ServerLevel level, GolemEntity golem, Workplace workplace) {
        UUID id = golem.getUUID();
        long now = level.getGameTime();
        Long next = NEXT_SCAN.get(id);
        Outcome idle = IDLE.get(id);
        if (next != null && idle != null && now < next) {
            return idle;
        }

        Optional<UUID> workshop = WorkshopBoards.boardWorkshopOf(level, golem).map(Workshop::id);
        if (workshop.isPresent() && !takeScanSlot(workshop.get(), now)) {
            PENDING.add(id);
            return Outcome.DEFERRED;
        }

        Scan scan = scan(level, golem, workplace);
        int examined = EXAMINED.merge(id, scan.looked(), Integer::sum);
        Outcome outcome = scan.outcome();
        if (outcome.choice().isPresent()) {
            EXAMINED.remove(id);
            NEXT_SCAN.remove(id);
            IDLE.remove(id);
            PENDING.remove(id);
            return outcome;
        }

        // A pass is complete when every place has been looked at since the last run or wake, without a run: only then the golem waits
        boolean complete = examined >= scan.size();
        if (complete) {
            EXAMINED.remove(id);
            NEXT_SCAN.put(id, now + IDLE_WAIT_TICKS + staggerOf(id));
            IDLE.put(id, new Outcome(outcome.choice(), outcome.blocked(), true));
            PENDING.remove(id);
        } else {
            NEXT_SCAN.remove(id);
            IDLE.remove(id);
            PENDING.add(id);
        }
        return new Outcome(outcome.choice(), outcome.blocked(), complete);
    }

    /**
     * @return true if the golem's last answer was an unfinished pass or a held-back scan: the golem should look again on the next tick, not wait
     */
    public static boolean awaitingNextTick(UUID golem) {
        return PENDING.contains(golem);
    }

    /**
     * @return true if the workshop may run one more scan on the tick, and counts it; false once it has run {@link #MAX_SCANS_PER_TICK} on the tick
     */
    private static boolean takeScanSlot(UUID workshop, long now) {
        long[] slot = SCAN_SLOTS.computeIfAbsent(workshop, found -> new long[]{-1, 0});
        if (slot[0] != now) {
            slot[0] = now;
            slot[1] = 0;
        }
        if (slot[1] >= MAX_SCANS_PER_TICK) {
            return false;
        }
        slot[1]++;
        return true;
    }

    /**
     * @return the fixed offset of the golem, in {@code [0, IDLE_STAGGER_TICKS)}: added to its waits, so golems that idle together spread their scans
     */
    public static int staggerOf(UUID golem) {
        return Math.floorMod(golem.hashCode(), IDLE_STAGGER_TICKS);
    }

    /**
     * Wakes every golem after a change that can make a place possible: an order placed, cancelled or moved, a workshop setting, link or delivery
     * changed, a run ended, or items delivered into storage. Every idle golem's wait ends and its pass starts again, so it looks at the next call.
     * The workshop's scan cap, {@link #MAX_SCANS_PER_TICK}, spreads the golems that look at once over the ticks.
     */
    public static void wakeAll() {
        wakeEpoch++;
        NEXT_SCAN.clear();
        IDLE.clear();
        EXAMINED.clear();
        PENDING.clear();
    }

    /**
     * The scan itself: walks the priority list from the cursor, see the class doc.
     */
    private static Scan scan(ServerLevel level, GolemEntity golem, Workplace workplace) {
        SCANS.merge(golem.getUUID(), 1L, Long::sum);
        List<Slot> slots = slots(level, golem, workplace);
        if (slots.isEmpty()) {
            return new Scan(Outcome.NONE, 0, 0);
        }

        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        StorageIndex storage = new StorageIndex(level, workplace);
        // Several places share a tablet, so each tablet's setup is resolved once for this scan
        Map<TabletRecipe, Optional<CraftPlanning.CraftSetup>> setups = new HashMap<>();
        int size = slots.size();
        int start = Math.floorMod(CURSOR.getOrDefault(golem.getUUID(), 0), size);
        int next = start;
        int looked = 0;
        int tried = 0;
        int bestIndex = Integer.MAX_VALUE;
        Blocked best = null;
        for (int step = 0; step < size && looked < LOOKS_PER_SCAN && tried < PLANS_PER_SCAN; step++) {
            int index = (start + step) % size;
            next = (index + 1) % size;
            looked++;
            Optional<Candidate> found = evaluate(level, golem, workshop, storage, slots.get(index));
            if (found.isEmpty()) {
                continue;
            }

            Candidate candidate = found.get();
            Optional<CraftPlanning.CraftSetup> setup = setups.computeIfAbsent(candidate.source().tablet(),
                    tablet -> CraftPlanning.setupFor(level, tablet));
            if (setup.isEmpty()) {
                continue;
            }

            tried++;
            CraftPlanner.Plan plan = CraftPlanning.plan(storage, golem, candidate.goal().container(), setup.get(), candidate.goal().crafts());
            if (plan.crafts() > 0) {
                CURSOR.put(golem.getUUID(), next);
                return new Scan(new Outcome(Optional.of(new Choice(candidate.source().tablet(), candidate.goal().purpose(),
                        candidate.goal().container(), plan.crafts())), Optional.empty(), true), looked, size);
            }

            if (index < bestIndex) {
                bestIndex = index;
                best = new Blocked(plan.blocker().orElse(GolemStatus.MISSING_INGREDIENT),
                        CraftPlanning.exampleOf(candidate.source().tablet(), plan.missingCell()));
            }
        }

        CURSOR.put(golem.getUUID(), next);
        return new Scan(new Outcome(Optional.empty(), Optional.ofNullable(best), true), looked, size);
    }

    /**
     * Forgets the cursor and the wait of a golem, e.g. when it is removed. Clearing all cursors is harmless: the scans start again at the first place.
     */
    public static void forget(UUID golem) {
        CURSOR.remove(golem);
        NEXT_SCAN.remove(golem);
        IDLE.remove(golem);
    }

    /**
     * Forgets every cursor and every wait, when the server stops.
     */
    public static void forgetAll() {
        CURSOR.clear();
        NEXT_SCAN.clear();
        IDLE.clear();
    }

    /**
     * Forgets every cursor when the server stops, see {@link #forgetAll}.
     */
    public static void onServerStopped(ServerStoppedEvent event) {
        forgetAll();
    }

    /**
     * The places of the priority list, in the order they are tried: orders first and then stock, or the other way round, by the workshop's setting. An
     * order place needs a recipe that makes its item; a stock place is one recipe, and its goal is looked up only when it is reached. A golem with no
     * workshop has only its own tablet and the stock goals of its storage. Costs no storage lookup.
     */
    private static List<Slot> slots(ServerLevel level, GolemEntity golem, Workplace workplace) {
        List<WorkshopRecipes.Source> sources = WorkshopRecipes.sourcesFor(level, golem);
        if (sources.isEmpty()) {
            return List.of();
        }

        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        boolean ordersFirst = workshop.map(found -> found.settings().ordersFirst()).orElse(true);

        List<Slot> orders = new ArrayList<>();
        if (workshop.isPresent()) {
            for (Order order : workshop.get().orders()) {
                if (order.finished()) {
                    continue;
                }

                for (WorkshopRecipes.Source source : sources) {
                    if (sameItem(source, order.result())) {
                        orders.add(new Slot(Optional.of(order), source));
                    }
                }
            }
        }

        List<Slot> stock = new ArrayList<>();
        for (WorkshopRecipes.Source source : sources) {
            stock.add(new Slot(Optional.empty(), source));
        }

        List<Slot> all = new ArrayList<>(ordersFirst ? orders : stock);
        all.addAll(ordersFirst ? stock : orders);
        return List.copyOf(all);
    }

    /**
     * The candidate of one place, looked up now: for an order, its free amount, its delivery and the crafts it may make; for a stock place, its goal.
     * Empty if the place offers no candidate now.
     */
    private static Optional<Candidate> evaluate(ServerLevel level, GolemEntity golem, Optional<Workshop> workshop, StorageIndex storage, Slot slot) {
        if (slot.order().isEmpty()) {
            return CraftPlanning.findGoal(storage, golem, slot.source().tablet().result()).map(goal -> new Candidate(goal, slot.source()));
        }

        Order order = slot.order().get();
        Workshop found = workshop.orElseThrow();
        int free = OrderAccounting.free(level, found, order);
        if (free <= 0) {
            return Optional.empty();
        }

        Optional<StorageContainer> target = CraftPlanning.deliveryFor(storage, golem, order, found.settings().delivery(), order.result());
        if (target.isEmpty()) {
            return Optional.empty();
        }

        int perCraft = Math.max(1, slot.source().tablet().result().getCount());
        int crafts = Math.min(CraftPlanning.BATCH_MAX, free / perCraft);
        if (crafts <= 0) {
            return Optional.empty();
        }

        return Optional.of(new Candidate(new CraftPlanning.Goal(target.get(), crafts,
                new CraftPurpose.Order(order.id(), target.get().key())), slot.source()));
    }

    private static boolean sameItem(WorkshopRecipes.Source source, ItemStack result) {
        return ItemStack.isSameItemSameComponents(source.tablet().result(), result);
    }
}
