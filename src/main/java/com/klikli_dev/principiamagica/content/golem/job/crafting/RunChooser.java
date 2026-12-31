// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workshop.Couriers;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.Machine;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.StockProductions;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionCrafts;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopRecipes;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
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
 * A pass is one walk over the priority list, from its first place. It ends with a run, which starts the next pass at the first place again, so the
 * priority decides: a place is reached only when every place before it has no run now. A scan looks at at most {@link #LOOKS_PER_SCAN} places and
 * plans at most {@link #PLANS_PER_SCAN} of them, so a scan costs a bounded share of a tick. A pass that stops at a limit continues on the next tick, from
 * the place where it stopped.
 * <p>
 * A pass that walks every place without a run is finished: the golem waits {@link #IDLE_WAIT_TICKS} ticks, staggered per golem, before it scans again,
 * and keeps the answer for the wait. A wake during a pass that is not finished is remembered, and the pass goes on to its end; a finished pass that was
 * woken starts again at once, without waiting. A wake comes from a change in the golem's scope, see {@link #wakeScope}.
 * <p>
 * The storage is read through one {@link StorageIndex} per scan, shared by all of its lookups.
 * <p>
 * When no candidate can proceed, the blocker reported is the one of the highest-priority candidate that was tried.
 * <p>
 * The state of a golem is kept in one {@link GolemState}, removed when the golem is removed. The state of a workshop is kept in one
 * {@link WorkshopState}, removed with the workshop. Everything is cleared when the server stops.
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
     * Where a golem is in its pass, and what it knows of its wait. One per golem, removed with the golem.
     */
    private static final class GolemState {
        /**
         * The place of the priority list the next scan of the pass starts at.
         */
        private int cursor;
        /**
         * The places the pass has looked at so far. A pass is finished when this reaches the list's size.
         */
        private int examined;
        /**
         * Whether a wake came during the pass: a finished pass then starts again at once.
         */
        private boolean wakeSeen;
        /**
         * Whether the last answer was an unfinished pass or a held-back scan: the golem looks again on the next tick.
         */
        private boolean pending;
        /**
         * The game time before which an idle golem does not scan again, or -1.
         */
        private long nextScan = -1;
        /**
         * The answer of the golem's last finished pass, given again while it waits.
         */
        private Outcome idle;
        /**
         * The scope the golem last saw, with its wake number: a change of the scope, or of its number, is a wake.
         */
        private Scope seenScope;
        /**
         * The wake number of the golem alone, used when it has no workshop.
         */
        private long ownEpoch;
        /**
         * How many scans the golem has run, for the gametests.
         */
        private long scans;
    }

    /**
     * The scan cap and the wake epoch of a workshop. One per workshop, removed with the workshop.
     */
    private static final class WorkshopState {
        /**
         * Bumped by every change of the workshop: the golems of the workshop see it and wake.
         */
        private long epoch;
        /**
         * The game tick of the current scan count, and the count: at most {@link #MAX_SCANS_PER_TICK} scans per tick.
         */
        private long slotTick = -1;
        private int slotCount;
    }

    private static final Map<UUID, GolemState> GOLEMS = new HashMap<>();
    private static final Map<UUID, WorkshopState> WORKSHOPS = new HashMap<>();

    /**
     * A run the golem can start now.
     *
     * @param recipe   the recipe to make, which the run keeps
     * @param purpose  what the results are for
     * @param target   the container the run gathers for and delivers to
     * @param crafts   how many crafts the run makes
     */
    public record Choice(WorkshopRecipe recipe, CraftPurpose purpose, CraftContainer target, int crafts) {
    }

    /**
     * A scope of wakes, with the wake number it is at. A golem keeps the scope and the number together, so a golem that changes its scope is woken
     * even when the two scopes' numbers are equal.
     *
     * @param owner  the workshop's id, or the golem's own id if it has no workshop
     * @param number the scope's wake number, which grows with every wake of the scope
     */
    public record Scope(UUID owner, long number) {
    }

    /**
     * Why the candidate that was tried first in priority order cannot proceed.
     *
     * @param status  the reason
     * @param missing all ingredients the next craft is short of, with exact missing amounts (empty if not short of ingredients)
     */
    public record Blocked(GolemStatus status, List<MissingItem> missing) {
        public Blocked(GolemStatus status, ItemStack example) {
            this(status, example.isEmpty() ? List.of() : List.of(new MissingItem(example.copyWithCount(1), 1)));
        }

        public ItemStack example() {
            return this.missing.isEmpty() ? ItemStack.EMPTY : this.missing.getFirst().item();
        }
    }

    /**
     * @param choice   the run to start, empty if none can proceed now
     * @param blocked  the reason of the highest-priority blocked candidate, empty if none was tried
     * @param complete true if the golem has walked every place without a run and may wait before it looks again; false if the pass is not finished
     *                 yet, or was woken, and the golem looks again next tick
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
     * A place of the priority list: an order with a recipe that makes its item, a lone golem's own target (self), or a recipe for the stock goals.
     */
    private record Slot(Optional<Order> order, WorkshopRecipes.Source source, boolean self) {
    }

    private RunChooser() {
    }

    /**
     * @return how many scans the golem has run so far, see the gametests
     */
    public static long scanCount(UUID golem) {
        return GOLEMS.containsKey(golem) ? GOLEMS.get(golem).scans : 0L;
    }

    /**
     * @return true if the golem has state kept here, see {@link #forget}
     */
    public static boolean retainsGolem(UUID golem) {
        return GOLEMS.containsKey(golem);
    }

    /**
     * @return true if the workshop has state kept here, see {@link #forgetWorkshop}
     */
    public static boolean retainsWorkshop(UUID workshop) {
        return WORKSHOPS.containsKey(workshop);
    }

    /**
     * Chooses the run of the golem now, see the class doc. Starts no run itself.
     *
     * @return the choice, or the blocker of the highest-priority candidate tried, or nothing if there are no candidates
     */
    public static Outcome choose(ServerLevel level, GolemEntity golem, Workplace workplace) {
        UUID id = golem.getUUID();
        long now = level.getGameTime();
        GolemState state = GOLEMS.computeIfAbsent(id, found -> new GolemState());

        // A golem that works on a production's crafts takes no run until it is done with them, see CraftForProduction
        if (ProductionCrafts.working(level, id)) {
            return Outcome.NONE;
        }

        // A complete record that waited long enough goes before the golem's next job; the golem then carries it, see Couriers
        if (Couriers.claim(level, golem, true)) {
            return Outcome.DEFERRED;
        }

        // A wake of the golem's scope ends its wait. During a pass that is not finished, the pass goes on and remembers the wake.
        Scope scope = scope(level, golem);
        if (!scope.equals(state.seenScope)) {
            state.seenScope = scope;
            state.nextScan = -1;
            state.idle = null;
            if (state.examined > 0) {
                state.wakeSeen = true;
            }
        }

        if (state.nextScan >= 0 && state.idle != null && now < state.nextScan) {
            if (Couriers.claim(level, golem, false)) {
                return Outcome.DEFERRED;
            }
            return state.idle;
        }

        Optional<UUID> workshop = WorkshopBoards.boardWorkshopOf(level, golem).map(Workshop::id);
        if (workshop.isPresent() && !takeScanSlot(workshop.get(), now)) {
            state.pending = true;
            return Outcome.DEFERRED;
        }

        Scan scan = scan(level, golem, workplace, state);
        Outcome outcome = scan.outcome();
        if (outcome.choice().isPresent()) {
            state.nextScan = -1;
            state.idle = null;
            return outcome;
        }

        // No job for the golem: an idle golem carries a waiting record, see Couriers
        if (Couriers.claim(level, golem, false)) {
            state.nextScan = -1;
            state.idle = null;
            return Outcome.DEFERRED;
        }

        if (outcome.complete()) {
            state.nextScan = now + IDLE_WAIT_TICKS + staggerOf(id);
            state.idle = outcome;
            state.pending = false;
        } else {
            state.nextScan = -1;
            state.idle = null;
            state.pending = true;
        }
        return outcome;
    }

    /**
     * @return true if the golem's last answer was an unfinished pass or a held-back scan: the golem should look again on the next tick, not wait
     */
    public static boolean awaitingNextTick(UUID golem) {
        return GOLEMS.containsKey(golem) && GOLEMS.get(golem).pending;
    }

    /**
     * @return true if the workshop may run one more scan on the tick, and counts it; false once it has run {@link #MAX_SCANS_PER_TICK} on the tick
     */
    private static boolean takeScanSlot(UUID workshop, long now) {
        WorkshopState state = WORKSHOPS.computeIfAbsent(workshop, found -> new WorkshopState());
        if (state.slotTick != now) {
            state.slotTick = now;
            state.slotCount = 0;
        }
        if (state.slotCount >= MAX_SCANS_PER_TICK) {
            return false;
        }
        state.slotCount++;
        return true;
    }

    /**
     * @return the fixed offset of the golem, in {@code [0, IDLE_STAGGER_TICKS)}: added to its waits, so golems that idle together spread their scans
     */
    public static int staggerOf(UUID golem) {
        return Math.floorMod(golem.hashCode(), IDLE_STAGGER_TICKS);
    }

    /**
     * @return the golem's scope with the wake number it is at: its workshop's if it has one, else its own. A golem compares it with the one it last
     * saw, as a whole, so a change of scope is a wake whatever the numbers are.
     */
    public static Scope scope(ServerLevel level, GolemEntity golem) {
        Optional<UUID> workshop = WorkshopBoards.boardWorkshopOf(level, golem).map(Workshop::id);
        if (workshop.isPresent()) {
            return new Scope(workshop.get(), WORKSHOPS.computeIfAbsent(workshop.get(), found -> new WorkshopState()).epoch);
        }
        return new Scope(golem.getUUID(), GOLEMS.computeIfAbsent(golem.getUUID(), found -> new GolemState()).ownEpoch);
    }

    /**
     * Wakes the golems of the workshop: an order placed, cancelled or moved, a workshop setting, link or delivery changed. Their waits end, and a pass
     * that is not finished goes on, see the class doc.
     */
    public static void wakeWorkshop(UUID workshop) {
        WORKSHOPS.computeIfAbsent(workshop, found -> new WorkshopState()).epoch++;
    }

    /**
     * Wakes the golem's scope: its workshop's golems if it has a workshop, else the golem alone. Used when a run ends, or items reach storage for a
     * golem of the workshop.
     */
    public static void wakeScope(ServerLevel level, GolemEntity golem) {
        Optional<UUID> workshop = WorkshopBoards.boardWorkshopOf(level, golem).map(Workshop::id);
        if (workshop.isPresent()) {
            wakeWorkshop(workshop.get());
        } else {
            GOLEMS.computeIfAbsent(golem.getUUID(), found -> new GolemState()).ownEpoch++;
        }
    }

    /**
     * The scan itself: walks the priority list from the golem's cursor, see the class doc. A scan that finds a run ends the pass; a scan that walks
     * the last place of the pass ends it too, complete if no wake came during it.
     */
    private static Scan scan(ServerLevel level, GolemEntity golem, Workplace workplace, GolemState state) {
        state.scans++;
        WorkshopBoards.boardWorkshopOf(level, golem).ifPresent(workshop -> askOrders(level, workshop));
        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        List<Slot> slots = slots(level, golem, workplace);
        if (slots.isEmpty()) {
            endPass(state);
            Blocked adjusted = adjustBlocked(level, workshop, null);
            return new Scan(new Outcome(Optional.empty(), Optional.ofNullable(adjusted), true), 0, 0);
        }

        StorageIndex storage = new StorageIndex(level, workplace);
        // Several places share a tablet, so each tablet's setup is resolved once for this scan. Only crafting recipes have a setup: the golems
        // plan their runs from the pouch, see CraftPlanning.
        Map<TabletRecipe, Optional<CraftPlanning.CraftSetup>> setups = new HashMap<>();
        int size = slots.size();
        int start = state.cursor < size ? state.cursor : 0;
        int looked = 0;
        int tried = 0;
        int bestIndex = Integer.MAX_VALUE;
        Blocked best = null;
        for (int step = 0; step < size && looked < LOOKS_PER_SCAN && tried < PLANS_PER_SCAN; step++) {
            int index = (start + step) % size;
            looked++;
            Optional<Candidate> found = evaluate(level, golem, workshop, storage, slots.get(index));
            if (found.isEmpty()) {
                continue;
            }

            Candidate candidate = found.get();
            if (candidate.source().recipe() instanceof MachineRecipe machine) {
                tried++;
                Optional<GolemStatus> waiting = machineBlocker(level, golem, workshop, machine);
                if (waiting.isPresent()) {
                    if (index < bestIndex) {
                        bestIndex = index;
                        best = waiting.get() == GolemStatus.WAITING_MACHINE
                                ? new Blocked(GolemStatus.WAITING_MACHINE, MachineBatches.blockItem(machine.block()))
                                : new Blocked(waiting.get(), List.of());
                    }
                    continue;
                }

                // In a workshop, no blocker already means a free machine takes the recipe; only a lone golem still checks that it takes a craft
                if (!machineCanAccept(level, golem, workshop, machine)) {
                    continue;
                }

                CraftPlanning.CellPlan machinePlan = CraftPlanning.planMachine(storage, golem, machine, candidate.goal().crafts());
                if (machinePlan.crafts() > 0) {
                    endPass(state);
                    return new Scan(new Outcome(Optional.of(new Choice(machine, candidate.goal().purpose(),
                            candidate.goal().container(), machinePlan.crafts())), Optional.empty(), true), looked, size);
                }
                if (!machinePlan.missingItems().isEmpty() && index < bestIndex) {
                    bestIndex = index;
                    best = new Blocked(GolemStatus.MISSING_INGREDIENT, machinePlan.missingItems());
                }
                continue;
            }

            // The crafting golems plan crafting recipes from the pouch: see CraftPlanning
            if (!(candidate.source().recipe() instanceof TabletRecipe tablet)) {
                continue;
            }

            // A lone crafting golem REQUIRES a linked, free work mat before starting any bench recipe run
            if (workshop.isEmpty()) {
                if (!golem.hasValidWorkMat(level)) {
                    if (index < bestIndex) {
                        bestIndex = index;
                        best = new Blocked(GolemStatus.NO_MAT, ItemStack.EMPTY);
                    }
                    continue;
                }
                if (!MoveToAndInteract.isAvailable(level, golem, golem.getWorkstation())) {
                    if (index < bestIndex) {
                        bestIndex = index;
                        best = new Blocked(GolemStatus.MAT_BUSY, ItemStack.EMPTY);
                    }
                    continue;
                }
            }

            Optional<CraftPlanning.CraftSetup> setup = setups.computeIfAbsent(tablet, resolving -> CraftPlanning.setupFor(level, resolving));
            if (setup.isEmpty()) {
                continue;
            }

            tried++;
            CraftPlanner.Plan plan = CraftPlanning.plan(storage, golem, candidate.goal().container(), setup.get(), candidate.goal().crafts());
            if (plan.crafts() > 0) {
                endPass(state);
                return new Scan(new Outcome(Optional.of(new Choice(tablet, candidate.goal().purpose(),
                        candidate.goal().container(), plan.crafts())), Optional.empty(), true), looked, size);
            }

            if (index < bestIndex) {
                bestIndex = index;
                GolemStatus blocker = plan.blocker().orElse(GolemStatus.MISSING_INGREDIENT);
                List<MissingItem> missing = blocker == GolemStatus.MISSING_INGREDIENT
                        ? CraftPlanning.missingItems(tablet, plan.missingCells())
                        : List.of();
                best = new Blocked(blocker, missing);
            }
        }

        int examined = state.examined + looked;
        Blocked adjusted = adjustBlocked(level, workshop, best);
        if (examined >= size) {
            // The pass walked every place without a run. A wake during it starts the pass again at once instead of waiting.
            boolean woke = state.wakeSeen;
            endPass(state);
            return new Scan(new Outcome(Optional.empty(), Optional.ofNullable(adjusted), !woke), looked, size);
        }

        state.cursor = (start + looked) % size;
        state.examined = examined;
        return new Scan(new Outcome(Optional.empty(), Optional.ofNullable(adjusted), false), looked, size);
    }

    /**
     * Suppresses problem statuses while a workshop is actively crafting or smelting results: a running machine batch turns a problem (or none)
     * into {@link GolemStatus#WAITING_MACHINE}, while active claims or crafting productions suppress problem blockers so the golem does not show
     * an error while waiting for a result. Idle statuses such as {@link GolemStatus#NO_FREE_MACHINE} are preserved.
     */
    private static @Nullable Blocked adjustBlocked(ServerLevel level, Optional<Workshop> workshop, @Nullable Blocked best) {
        if (workshop.isEmpty()) {
            return best;
        }
        Workshops data = Workshops.of(level);
        UUID workshopId = workshop.get().id();
        Optional<MachineBatch> runningBatch = data.batchesOf(workshopId).stream()
                .filter(batch -> batch.claim() > 0)
                .findFirst();
        if (runningBatch.isPresent()) {
            if (best == null || best.status().isProblem()) {
                return new Blocked(GolemStatus.WAITING_MACHINE, MachineBatches.blockItem(runningBatch.get().recipe().block()));
            }
            return best;
        }
        if (best != null && best.status().isProblem()) {
            boolean craftingInFlight = !data.claims(workshopId).isEmpty()
                    || data.productions().stream().anyMatch(production -> production.workshop().equals(workshopId)
                    && production.stage() == Production.Stage.CRAFTING
                    && (!production.working().isEmpty() || !production.running().isEmpty()));
            if (craftingInFlight) {
                return null;
            }
        }
        return best;
    }

    /**
     * Asks each open order of the workshop whether its production can start, see {@link Productions#ask}, then its stock targets, see
     * {@link StockProductions#scan}. The golems' scans do this, so a production starts by itself, at the scans' rhythm and within their budget. Does
     * nothing where productions are off for the workshop.
     */
    private static void askOrders(ServerLevel level, Workshop workshop) {
        if (!Productions.enabledFor(workshop.id())) {
            return;
        }
        for (Order order : workshop.orders()) {
            if (!order.finished()) {
                Productions.ask(level, workshop, order);
            }
        }
        StockProductions.scan(level, workshop.id());
    }

    /**
     * Ends the golem's pass: the next scan starts at the first place, and nothing is waited for.
     */
    private static void endPass(GolemState state) {
        state.cursor = 0;
        state.examined = 0;
        state.wakeSeen = false;
        state.pending = false;
    }

    /**
     * Forgets the state of a golem, when it is removed or unloaded. A golem that comes back starts its pass at the first place.
     */
    public static void forget(UUID golem) {
        GOLEMS.remove(golem);
    }

    /**
     * Forgets the state of a workshop, when it is gone.
     */
    public static void forgetWorkshop(UUID workshop) {
        WORKSHOPS.remove(workshop);
    }

    /**
     * Forgets all state, when the server stops.
     */
    public static void forgetAll() {
        GOLEMS.clear();
        WORKSHOPS.clear();
        MachineBatches.forgetAll();
        Productions.forgetAll();
    }

    /**
     * Forgets all state when the server stops, see {@link #forgetAll}.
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
        // The one place a golem's run is limited to the recipes golems run, see WorkshopRecipe#golemRuns
        List<WorkshopRecipes.Source> sources = WorkshopRecipes.sourcesFor(level, golem).stream()
                .filter(source -> source.recipe().golemRuns())
                .toList();
        if (sources.isEmpty()) {
            return List.of();
        }

        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        if (workshop.isEmpty()) {
            // Boardless golems craft only for their own amount/unlimited setting.
            if (!golem.isCraftUnlimited() && golem.getCraftAmount() <= 0) {
                return List.of();
            }
            List<Slot> self = new ArrayList<>();
            for (WorkshopRecipes.Source source : sources) {
                self.add(new Slot(Optional.empty(), source, true));
            }
            return List.copyOf(self);
        }

        boolean ordersFirst = workshop.get().settings().ordersFirst();

        List<Slot> orders = new ArrayList<>();
        for (Order order : workshop.get().orders()) {
            if (order.finished()) {
                continue;
            }
            // An order with a production is made by its golems' steps, see ProductionCrafts: a normal run would take the items the steps need
            if (Productions.craftingEnabledFor(workshop.get().id()) && Productions.of(level, order.id()).isPresent()) {
                continue;
            }

            for (WorkshopRecipes.Source source : sources) {
                if (sameItem(source, order.result())) {
                    orders.add(new Slot(Optional.of(order), source, false));
                }
            }
        }

        List<Slot> stock = new ArrayList<>();
        for (WorkshopRecipes.Source source : sources) {
            stock.add(new Slot(Optional.empty(), source, false));
        }

        List<Slot> all = new ArrayList<>();
        all.addAll(ordersFirst ? orders : stock);
        all.addAll(ordersFirst ? stock : orders);
        return List.copyOf(all);
    }

    /**
     * The candidate of one place, looked up now: for an order, its free amount, its delivery and the crafts it may make; for a stock place, its goal.
     * Empty if the place offers no candidate now.
     */
    private static Optional<Candidate> evaluate(ServerLevel level, GolemEntity golem, Optional<Workshop> workshop, StorageIndex storage, Slot slot) {
        if (slot.self()) {
            ItemStack result = slot.source().recipe().result();
            int inFlight = golem.ownBatchClaimFor(result);
            int needed = golem.isCraftUnlimited() ? Integer.MAX_VALUE : golem.getCraftAmount() - inFlight;
            if (needed <= 0) {
                return Optional.empty();
            }

            List<CraftContainer> deposits = storage.deposits().stream()
                    .filter(container -> level.isLoaded(container.pos()))
                    .toList();
            if (deposits.isEmpty()) {
                return Optional.empty();
            }
            CraftContainer target = deposits.stream()
                    .filter(container -> container.admits(level, result) && CraftPlanning.hasRoom(container, result))
                    .min(Comparator.comparingDouble(container -> container.pos().distSqr(golem.blockPosition())))
                    .orElseGet(() -> deposits.stream()
                            .min(Comparator.comparingDouble(container -> container.pos().distSqr(golem.blockPosition())))
                            .orElseThrow());

            int perCraft = Math.max(1, result.getCount());
            int crafts = golem.isCraftUnlimited() ? CraftPlanning.BATCH_MAX : CraftPlanning.craftsFor(needed, perCraft);
            if (crafts <= 0) {
                return Optional.empty();
            }

            return Optional.of(new Candidate(new CraftPlanning.Goal(target, crafts, new CraftPurpose.Self(target.key())), slot.source()));
        }

        if (slot.order().isEmpty()) {
            return CraftPlanning.findGoal(storage, golem, slot.source().recipe().result()).map(goal -> new Candidate(goal, slot.source()));
        }

        Order order = slot.order().get();
        Workshop found = workshop.orElseThrow();
        int free = OrderAccounting.free(level, found, order);
        if (free <= 0) {
            return Optional.empty();
        }

        // An order to the player goes to its record, at a place that needs no room; any other order to a container that has room
        Optional<CraftContainer> target = order.toPlayer()
                ? CraftPlanning.recordPlace(storage, golem, order, found.settings().delivery())
                : CraftPlanning.deliveryFor(storage, golem, order, found.settings().delivery(), order.result());
        if (target.isEmpty()) {
            return Optional.empty();
        }

        int perCraft = Math.max(1, slot.source().recipe().result().getCount());
        int crafts = order.toPlayer()
                ? CraftPlanning.craftsFor(free - CraftPlanning.stockFor(storage, order.result()), perCraft)
                : Math.min(CraftPlanning.BATCH_MAX, free / perCraft);
        if (crafts <= 0) {
            return Optional.empty();
        }

        return Optional.of(new Candidate(new CraftPlanning.Goal(target.get(), crafts,
                new CraftPurpose.Order(order.id(), target.get().key())), slot.source()));
    }

    /**
     * The reason a machine recipe waits while no free machine takes it: NO_MACHINE if no machine of the recipe is marked, else NO_FREE_MACHINE when
     * every marked machine of a workshop is busy, or WAITING_MACHINE for a lone golem waiting for its own linked machine. Empty if a free machine
     * takes the recipe, or the workshop is missing.
     */
    private static Optional<GolemStatus> machineBlocker(ServerLevel level, GolemEntity golem, Optional<Workshop> workshop, MachineRecipe machine) {
        if (workshop.isEmpty()) {
            if (!golem.hasValidMachine(level, machine)) {
                return Optional.of(GolemStatus.NO_MACHINE);
            }
            if (golem.getOwnBatch() != null) {
                return Optional.of(GolemStatus.WAITING_MACHINE);
            }
            BlockPos pos = golem.getWorkstation();
            if (pos != null && (MachineBatches.machineOccupied(level, GlobalPos.of(level.dimension(), pos), golem.getUUID())
                    || MachineBatches.coolingDown(level, pos, machine)
                    || !MachineBatches.outputFree(level, pos, Machine.of(machine.block()), machine, golem))) {
                return Optional.of(GolemStatus.WAITING_MACHINE);
            }
            return Optional.empty();
        }
        if (MachineBatches.freeMachine(level, workshop.get(), machine, golem.getUUID()).isPresent()) {
            return Optional.empty();
        }

        return Optional.of(MachineBatches.markedAll(level, workshop.get(), machine).isEmpty() ? GolemStatus.NO_MACHINE : GolemStatus.NO_FREE_MACHINE);
    }

    /**
     * @return whether the machine that {@link #machineBlocker} found free for this recipe also takes one craft now. A workshop machine already did
     * when it was chosen as free; a lone golem's machine is checked here.
     */
    private static boolean machineCanAccept(ServerLevel level, GolemEntity golem, Optional<Workshop> workshop, MachineRecipe machine) {
        if (!workshop.isEmpty()) {
            return true;
        }
        BlockPos pos = golem.getWorkstation();
        return pos != null && MachineBatches.acceptsOneCraft(level, pos, Machine.of(machine.block()), machine);
    }

    private static boolean sameItem(WorkshopRecipes.Source source, ItemStack result) {
        return ItemStack.isSameItemSameComponents(source.recipe().result(), result);
    }
}
