// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.production;

import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;

/**
 * Plans how the workshop makes an amount of one item from its stock and its methods: which stock to take, which steps to run in which order, and what
 * is left over. It works on stacks and predicates only, so it needs no level and no world.
 * <p>
 * The search is exhaustive within the depth and the work bound. Each cell of a method is filled from the ledger, which holds the stock and the items
 * the steps made, or by crafting one of its options, with every method of that option in priority order; a cell that cannot be filled backtracks
 * into the choices of the cells before it. The first complete plan in that order is the answer, so the order of the choices is the priority:
 * <ul>
 *     <li>the ledger before crafting, the stock and the made items in ledger order, each cell taking a multiset of kinds;</li>
 *     <li>the options of a cell in order, and the methods of an option in order.</li>
 * </ul>
 * An item being made further up the branch is never crafted again below it (a circle), but stock may still fill it. A made item may be taken by any
 * later need, and the steps' levels are then their longest chains from the target (see {@link Search#assignLevels}); a plan whose deepest chain is
 * beyond the depth limit is rejected and the search goes on. A method with a crafting check
 * takes its picks by a search over the kinds it took, and keeps the picks the check accepts; its remainders are those of the picks.
 * <p>
 * Steps are recorded in the order the search finishes them, and sorted by level, deepest first: a step takes only from steps of a deeper level, so
 * that order is valid. The plan's depth is the deepest step.
 * <p>
 * The stock of the target may fill a cell, as any stock does: the target delivered is always the root's own output, so a stock block may make the
 * ingots that make the block.
 * <p>
 * Archive slots: raw items never enter the archives; they stay in storage until a golem fetches them, so they need no archive slots. A plan's slot requirement
 * is the sum over every kind its steps produce of ceil(total produced count of that kind / that item's maximum stack size). The steps follow the rule
 * that a step starts only after every step that produces its inputs has fully finished, so the consumption of a kind cannot begin before all of its
 * producers are done. Therefore, if delivery is blocked and nothing is consumed yet, all items the plan ever produces of a kind can be in the archives at
 * once: budgeting that total in full stacks needs no more than the computed slots. Producers never wait for consumers, so the bound is safe against
 * deadlock. Deadlock is also avoided when a plan claims several archives: each extra vessel can leave one extra partial stack per produced kind, so
 * {@link ProductionPlan#slotsFor(int)} allows one extra slot per produced kind per additional vessel.
 * <p>
 * When no method completes, the plan names what is missing, see {@link #explainItem}: an item that can be made within the depth is replaced by the
 * items it needs, the lowest ones that stock could bring.
 */
public final class ProductionPlanner {

    private ProductionPlanner() {
    }

    /**
     * A planned production, and the work the search spent on it.
     *
     * @param plan the plan, complete, missing items, or too large
     * @param work the work spent, in search steps: each goal, each ledger entry read, each method tried, each partition checked
     */
    public record Result(ProductionPlan plan, int work) {
    }

    /**
     * Plans the amount of the target.
     *
     * @param stock      the stock: stacks of any kind, merged by exact item, in the order the stock is read
     * @param methods    the methods in priority order; a method with a problem is never used
     * @param target     the item, its count is ignored
     * @param amount     how many of the target to deliver; zero delivers nothing, more than {@link ProductionLimits#MAX_AMOUNT} is too large
     * @param depthLimit the deepest step, from 1 to {@link ProductionLimits#MAX_DEPTH}; the final recipe counts as 1
     * @param workLimit  the work the search may spend before the plan is too large
     * @return the plan and the work it took
     */
    public static Result plan(List<ItemStack> stock, List<Method> methods, ItemStack target, int amount, int depthLimit, int workLimit) {
        if (target.isEmpty()) {
            throw new IllegalArgumentException("A production plan needs a target item");
        }
        if (depthLimit < 1 || depthLimit > ProductionLimits.MAX_DEPTH) {
            throw new IllegalArgumentException("The depth limit is 1 to " + ProductionLimits.MAX_DEPTH + ", not " + depthLimit);
        }
        if (workLimit < 1) {
            throw new IllegalArgumentException("The work limit is at least 1, not " + workLimit);
        }

        ItemStack wanted = target.copyWithCount(1);
        if (amount <= 0) {
            return new Result(new ProductionPlan(ProductionPlan.Outcome.COMPLETE, wanted, 0, 0, 0, 0, List.of(), List.of(), List.of(), List.of()), 0);
        }
        if (amount > ProductionLimits.MAX_AMOUNT) {
            return tooLarge(wanted, amount, 0);
        }

        List<Method> usable = new ArrayList<>();
        for (Method method : methods) {
            if (method.problem().isEmpty()) {
                usable.add(method);
            }
        }
        return new Search(usable, depthLimit, workLimit).run(stock, wanted, amount);
    }

    private static Result tooLarge(ItemStack target, int amount, int work) {
        return new Result(new ProductionPlan(ProductionPlan.Outcome.TOO_LARGE, target, amount, 0, 0, 0, List.of(), List.of(), List.of(), List.of()),
                work);
    }

    /**
     * A kind of item in the ledger: a stock kind (producer -1), or what one step made, with the level of that step. A need uses a made kind only at
     * its level or shallower.
     */
    private static final class Entry {
        final ItemStack key;
        int count;
        final int producer;
        final int level;

        Entry(ItemStack key, int count, int producer, int level) {
            this.key = key;
            this.count = count;
            this.producer = producer;
            this.level = level;
        }

        Entry copy() {
            return new Entry(this.key, this.count, this.producer, this.level);
        }
    }

    /**
     * Items moved by a step: what it takes (with the step that made them, -1 for stock) or what it makes.
     */
    private record Movement(ItemStack key, int count, int producer) {
    }

    /**
     * A step on the search tree: the method, its crafts, its level, what each cell takes, and what it makes once it is finished.
     */
    private static final class Draft {
        final int method;
        final int crafts;
        int level;
        final List<List<Movement>> takes = new ArrayList<>();
        List<Movement> produces = List.of();

        Draft(int method, int crafts, int level, int cells) {
            this.method = method;
            this.crafts = crafts;
            this.level = level;
            for (int cell = 0; cell < cells; cell++) {
                this.takes.add(new ArrayList<>());
            }
        }

        Draft copy() {
            Draft copy = new Draft(this.method, this.crafts, this.level, 0);
            for (List<Movement> cell : this.takes) {
                copy.takes.add(new ArrayList<>(cell));
            }
            copy.produces = this.produces;
            return copy;
        }
    }

    /**
     * One branch of the search: the ledger, the steps, and the crafts so far. A branch that goes on copies the state, so each branch owns its own.
     */
    private static final class State {
        final List<Entry> ledger;
        final List<Draft> drafts;

        State(List<Entry> ledger, List<Draft> drafts) {
            this.ledger = ledger;
            this.drafts = drafts;
        }

        int crafts() {
            int crafts = 0;
            for (Draft draft : this.drafts) {
                crafts += draft.crafts;
            }
            return crafts;
        }

        State copy() {
            List<Entry> entries = new ArrayList<>(this.ledger.size());
            for (Entry entry : this.ledger) {
                entries.add(entry.copy());
            }
            List<Draft> steps = new ArrayList<>(this.drafts.size());
            for (Draft draft : this.drafts) {
                steps.add(draft.copy());
            }
            return new State(entries, steps);
        }
    }

    private enum Kind {
        /**
         * Fill a cell of a step, from the ledger or by crafting an option.
         */
        FILL,
        /**
         * The step has all its cells: check its crafting, and put what it makes in the ledger.
         */
        FINISH,
        /**
         * Take the made item of a crafted option into the cell that asked for it.
         */
        TAKE
    }

    /**
     * A pending goal. The goals form a list, so each branch continues with its own rest.
     *
     * @param kind     what to do
     * @param draft    the step the goal belongs to (the consumer for a take)
     * @param cell     the cell of the step, for fill and take
     * @param need     how many units the cell still needs, for fill and take
     * @param level    the level the cell's items are needed at: the step's level plus one
     * @param path     the items of the steps above, the target first, including this step's own result
     * @param from     the first ledger index a fill may take from, so one multiset of kinds is tried once
     * @param item     the item a take moves, for take
     * @param producer the step a take moves the item from, for take
     * @param next     the goal after this one, or null
     */
    private record Goal(Kind kind, int draft, int cell, int need, int level, List<ItemStack> path, int from, ItemStack item, int producer,
                        Goal next) {
    }

    /**
     * What an item needs that the ledger cannot give: the items, merged per exact item, their total, and whether the explanation ran into a circle.
     */
    private static final class Missing {
        final List<Movement> items = new ArrayList<>();
        int total;
        boolean circular;

        static Missing single(ItemStack item, int count) {
            Missing missing = new Missing();
            missing.add(item, count);
            return missing;
        }

        void add(ItemStack item, int count) {
            addTo(this.items, item, count);
            this.total += count;
        }

        void addAll(Missing other) {
            for (Movement item : other.items) {
                this.add(item.key(), item.count());
            }
        }
    }

    private static final class Search {
        private final List<Method> methods;
        private final Map<Integer, List<Integer>> methodsByResult = new HashMap<>();
        private final int depthLimit;
        private final int workLimit;
        private int work;
        private boolean exhausted;
        private State answer;

        Search(List<Method> methods, int depthLimit, int workLimit) {
            this.methods = methods;
            this.depthLimit = depthLimit;
            this.workLimit = workLimit;
            for (int index = 0; index < methods.size(); index++) {
                this.methodsByResult.computeIfAbsent(ItemStack.hashItemAndComponents(methods.get(index).result()), key -> new ArrayList<>()).add(index);
            }
        }

        Result run(List<ItemStack> stock, ItemStack target, int amount) {
            State start = new State(this.loadStock(stock), new ArrayList<>());
            if (this.exhausted) {
                return tooLarge(target, amount, this.work);
            }

            List<Integer> roots = this.methodsFor(target);
            for (int index : roots) {
                Method method = this.methods.get(index);
                State state = start.copy();
                int crafts = (amount + method.result().getCount() - 1) / method.result().getCount();
                List<ItemStack> path = List.of(target);
                if (!this.addDraft(state, index, crafts, 1)) {
                    return tooLarge(target, amount, this.work);
                }
                Goal goal = this.cells(method, 0, crafts, 1, path, this.finish(0, null));
                if (this.solve(state, goal)) {
                    return new Result(this.complete(this.answer, target, amount), this.work);
                }
                if (this.exhausted) {
                    return tooLarge(target, amount, this.work);
                }
            }
            if (this.exhausted) {
                return tooLarge(target, amount, this.work);
            }
            return new Result(this.explain(start, target, amount, roots), this.work);
        }

        /**
         * Spends work. Once the budget is gone the search is exhausted, and every branch after that fails.
         */
        private boolean spend(int cost) {
            this.work += cost;
            if (this.work > this.workLimit) {
                this.exhausted = true;
            }
            return !this.exhausted;
        }

        /**
         * Puts the stock into the ledger, merged per exact item. Only stock some cell of some method accepts is kept.
         */
        private List<Entry> loadStock(List<ItemStack> stock) {
            List<Entry> ledger = new ArrayList<>();
            for (ItemStack stack : stock) {
                if (stack.isEmpty() || !this.spend(1)) {
                    continue;
                }
                ItemStack key = stack.copyWithCount(1);
                if (!this.acceptedByAnyCell(key)) {
                    continue;
                }
                Entry existing = null;
                for (Entry entry : ledger) {
                    if (ItemStack.isSameItemSameComponents(entry.key, key)) {
                        existing = entry;
                        break;
                    }
                }
                if (existing != null) {
                    existing.count += stack.getCount();
                } else if (ledger.size() >= ProductionLimits.MAX_ENTRIES) {
                    this.exhausted = true;
                } else {
                    ledger.add(new Entry(key, stack.getCount(), -1, Integer.MAX_VALUE));
                }
            }
            return ledger;
        }

        private boolean acceptedByAnyCell(ItemStack key) {
            for (Method method : this.methods) {
                for (Cell cell : method.cells()) {
                    if (!this.spend(1)) {
                        return false;
                    }
                    if (cell.accepts().test(key)) {
                        return true;
                    }
                }
            }
            return false;
        }

        private List<Integer> methodsFor(ItemStack item) {
            List<Integer> bucket = this.methodsByResult.getOrDefault(ItemStack.hashItemAndComponents(item), List.of());
            List<Integer> found = new ArrayList<>();
            if (!this.spend(1 + bucket.size())) {
                return found;
            }
            for (int index : bucket) {
                if (ItemStack.isSameItemSameComponents(this.methods.get(index).result(), item)) {
                    found.add(index);
                }
            }
            return found;
        }

        /**
         * Adds a step to the state, if the plan's bounds allow it: its crafts, its steps and its level.
         *
         * @return false if a bound is passed, which marks the search exhausted
         */
        private boolean addDraft(State state, int method, int crafts, int level) {
            if (state.drafts.size() >= ProductionLimits.MAX_STEPS || state.crafts() + crafts > ProductionLimits.MAX_CRAFTS
                    || crafts > ProductionLimits.MAX_COUNT) {
                this.exhausted = true;
                return false;
            }
            Method made = this.methods.get(method);
            state.drafts.add(new Draft(method, crafts, level, made.cells().size()));
            return true;
        }

        /**
         * The goals that fill every cell of a step, in cell order: each cell needs its count per craft, times the crafts, at the step's level plus one.
         */
        private Goal cells(Method method, int draft, int crafts, int level, List<ItemStack> path, Goal next) {
            Goal goal = next;
            for (int cell = method.cells().size() - 1; cell >= 0; cell--) {
                goal = this.fill(draft, cell, method.cells().get(cell).count() * crafts, level + 1, path, 0, goal);
            }
            return goal;
        }

        private Goal fill(int draft, int cell, int need, int level, List<ItemStack> path, int from, Goal next) {
            return new Goal(Kind.FILL, draft, cell, need, level, path, from, null, -1, next);
        }

        private Goal finish(int draft, Goal next) {
            return new Goal(Kind.FINISH, draft, -1, 0, 0, List.of(), 0, null, -1, next);
        }

        private Goal take(int draft, int cell, int need, ItemStack item, int producer, Goal next) {
            return new Goal(Kind.TAKE, draft, cell, need, 0, List.of(), 0, item, producer, next);
        }

        /**
         * Sets each step's level to its longest chain from the target: a step is one level deeper than every step that takes from it. A made item
         * may be taken by any step, so the levels are only known when the plan is finished; the depth of the plan is the deepest level.
         *
         * @return the depth of the state
         */
        private int assignLevels(State state) {
            int count = state.drafts.size();
            int[] level = new int[count];
            Arrays.fill(level, 1);
            boolean changed = true;
            while (changed) {
                changed = false;
                for (int consumer = 0; consumer < count; consumer++) {
                    for (List<Movement> cell : state.drafts.get(consumer).takes) {
                        for (Movement taken : cell) {
                            if (taken.producer() >= 0 && level[taken.producer()] < level[consumer] + 1) {
                                level[taken.producer()] = level[consumer] + 1;
                                changed = true;
                            }
                        }
                    }
                }
            }
            int depth = 0;
            for (int index = 0; index < count; index++) {
                state.drafts.get(index).level = level[index];
                depth = Math.max(depth, level[index]);
            }
            return depth;
        }

        private boolean solve(State state, Goal goal) {
            if (goal == null) {
                if (this.assignLevels(state) > this.depthLimit) {
                    return false;
                }
                this.answer = state;
                return true;
            }
            if (!this.spend(1)) {
                return false;
            }
            return switch (goal.kind()) {
                case FILL -> this.fillCell(state, goal);
                case FINISH -> this.finishDraft(state, goal);
                case TAKE -> this.takeMade(state, goal);
            };
        }

        /**
         * Fills part of a cell from the ledger, in ledger order, or crafts one option for the rest. Every choice is tried in turn.
         */
        private boolean fillCell(State state, Goal goal) {
            Method method = this.methods.get(state.drafts.get(goal.draft()).method);
            Cell cell = method.cells().get(goal.cell());

            for (int index = goal.from(); index < state.ledger.size(); index++) {
                Entry entry = state.ledger.get(index);
                if (!this.spend(1)) {
                    return false;
                }
                if (entry.count == 0 || (entry.producer >= 0 && inPath(goal.path(), entry.key))) {
                    continue;
                }
                if (!cell.accepts().test(entry.key)) {
                    continue;
                }

                State next = state.copy();
                Entry taken = next.ledger.get(index);
                int amount = Math.min(taken.count, goal.need());
                taken.count -= amount;
                next.drafts.get(goal.draft()).takes.get(goal.cell()).add(new Movement(taken.key, amount, taken.producer));
                Goal rest = goal.need() > amount
                        ? this.fill(goal.draft(), goal.cell(), goal.need() - amount, goal.level(), goal.path(), index + 1, goal.next())
                        : goal.next();
                if (this.solve(next, rest)) {
                    return true;
                }
                if (this.exhausted) {
                    return false;
                }
            }

            if (goal.level() > this.depthLimit) {
                return false;
            }
            for (ItemStack option : cell.options()) {
                if (inPath(goal.path(), option)) {
                    continue;
                }
                for (int index : this.methodsFor(option)) {
                    if (this.exhausted) {
                        return false;
                    }
                    Method made = this.methods.get(index);
                    int perCraft = made.result().getCount();
                    int crafts = (goal.need() + perCraft - 1) / perCraft;
                    State next = state.copy();
                    if (!this.addDraft(next, index, crafts, goal.level())) {
                        return false;
                    }
                    int draft = next.drafts.size() - 1;
                    List<ItemStack> path = append(goal.path(), option);
                    Goal chain = this.take(goal.draft(), goal.cell(), goal.need(), option, draft, goal.next());
                    chain = this.finish(draft, chain);
                    chain = this.cells(made, draft, crafts, goal.level(), path, chain);
                    if (this.solve(next, chain)) {
                        return true;
                    }
                    if (this.exhausted) {
                        return false;
                    }
                }
            }
            return false;
        }

        /**
         * Finishes a step whose cells are all filled: its crafting check, its remainders, and its outputs go into the ledger.
         */
        private boolean finishDraft(State state, Goal goal) {
            Draft draft = state.drafts.get(goal.draft());
            Method method = this.methods.get(draft.method);
            List<Movement> produces = new ArrayList<>();
            for (ItemStack output : method.outputs()) {
                produces.add(new Movement(output.copyWithCount(1), output.getCount() * draft.crafts, goal.draft()));
            }

            if (method.crafting() == null) {
                for (int cell = 0; cell < method.cells().size(); cell++) {
                    for (Movement taken : draft.takes.get(cell)) {
                        ItemStack remainder = method.cells().get(cell).remainderOf(taken.key());
                        if (!remainder.isEmpty()) {
                            produces.add(new Movement(remainder.copyWithCount(1), remainder.getCount() * taken.count(), goal.draft()));
                        }
                    }
                }
            } else {
                Optional<List<Movement>> remainders = this.crafted(method, draft, goal.draft());
                if (remainders.isEmpty()) {
                    return false;
                }
                produces.addAll(remainders.get());
            }

            State next = state.copy();
            next.drafts.get(goal.draft()).produces = List.copyOf(produces);
            for (Movement made : produces) {
                next.ledger.add(new Entry(made.key(), made.count(), goal.draft(), draft.level));
            }
            if (next.ledger.size() > ProductionLimits.MAX_ENTRIES) {
                this.exhausted = true;
                return false;
            }
            return this.solve(next, goal.next());
        }

        /**
         * Takes the made item of a crafted option into the cell that asked for it.
         */
        private boolean takeMade(State state, Goal goal) {
            for (int index = 0; index < state.ledger.size(); index++) {
                Entry entry = state.ledger.get(index);
                if (entry.producer == goal.producer() && ItemStack.isSameItemSameComponents(entry.key, goal.item()) && entry.count >= goal.need()) {
                    State next = state.copy();
                    next.ledger.get(index).count -= goal.need();
                    next.drafts.get(goal.draft()).takes.get(goal.cell()).add(new Movement(entry.key, goal.need(), goal.producer()));
                    return this.solve(next, goal.next());
                }
            }
            return false;
        }

        /**
         * The crafting check of a method with the kinds its cells took: every craft takes one pick per cell, from the kinds the cells took, and each craft
         * must pass the check. A search over the kinds finds a partition of the taken items into the crafts, so a set of picks that no order of the
         * cells finds is not accepted. The remainders are the outputs after the result of the passing picks.
         *
         * @return the remainders, or empty if no partition passes
         */
        private Optional<List<Movement>> crafted(Method method, Draft draft, int producer) {
            int cells = method.cells().size();
            int[][] left = new int[cells][];
            for (int cell = 0; cell < cells; cell++) {
                List<Movement> kinds = draft.takes.get(cell);
                left[cell] = new int[kinds.size()];
                for (int index = 0; index < kinds.size(); index++) {
                    left[cell][index] = kinds.get(index).count();
                }
            }
            ItemStack[] picks = new ItemStack[cells];
            for (int cell = 0; cell < cells; cell++) {
                picks[cell] = ItemStack.EMPTY;
            }
            List<Movement> remainders = new ArrayList<>();
            if (this.partition(method, draft, left, picks, 0, producer, remainders)) {
                return Optional.of(List.copyOf(remainders));
            }
            return Optional.empty();
        }

        private boolean partition(Method method, Draft draft, int[][] left, ItemStack[] picks, int craft, int producer, List<Movement> remainders) {
            if (craft == draft.crafts) {
                return true;
            }
            int cells = picks.length;
            int depthCap = (int) Math.min((long) draft.crafts * (cells + 1) + 2, 1_000_000L);
            int[] frameCraft = new int[depthCap];
            int[] frameCell = new int[depthCap];
            int[] frameNextKind = new int[depthCap];
            int[] frameMark = new int[depthCap];
            boolean[] frameWaiting = new boolean[depthCap];
            int top = 0;
            frameCraft[0] = craft;
            frameCell[0] = 0;
            while (top >= 0) {
                int currentCraft = frameCraft[top];
                int currentCell = frameCell[top];
                if (currentCell == cells) {
                    if (frameWaiting[top]) {
                        while (remainders.size() > frameMark[top]) {
                            remainders.remove(remainders.size() - 1);
                        }
                        top--;
                        this.restoreCell(left, picks, frameCell, frameNextKind, top, cells);
                        if (this.exhausted) {
                            return false;
                        }
                        continue;
                    }
                    if (!this.spend(1)) {
                        return false;
                    }
                    Optional<List<ItemStack>> outputs = method.crafting().apply(List.of(picks));
                    if (outputs.isEmpty() || outputs.get().isEmpty()) {
                        top--;
                        this.restoreCell(left, picks, frameCell, frameNextKind, top, cells);
                        continue;
                    }
                    frameMark[top] = remainders.size();
                    for (int output = 1; output < outputs.get().size(); output++) {
                        ItemStack extra = outputs.get().get(output);
                        if (!extra.isEmpty()) {
                            remainders.add(new Movement(extra.copyWithCount(1), extra.getCount(), producer));
                        }
                    }
                    if (currentCraft + 1 == draft.crafts) {
                        return true;
                    }
                    frameWaiting[top] = true;
                    top++;
                    frameCraft[top] = currentCraft + 1;
                    frameCell[top] = 0;
                    frameNextKind[top] = 0;
                    frameMark[top] = 0;
                    frameWaiting[top] = false;
                    continue;
                }

                List<Movement> kinds = draft.takes.get(currentCell);
                boolean descended = false;
                while (frameNextKind[top] < kinds.size()) {
                    int index = frameNextKind[top]++;
                    if (left[currentCell][index] == 0) {
                        continue;
                    }
                    if (!this.spend(1)) {
                        return false;
                    }
                    left[currentCell][index]--;
                    picks[currentCell] = kinds.get(index).key().copyWithCount(1);
                    top++;
                    frameCraft[top] = currentCraft;
                    frameCell[top] = currentCell + 1;
                    frameNextKind[top] = 0;
                    frameMark[top] = 0;
                    frameWaiting[top] = false;
                    descended = true;
                    break;
                }
                if (descended) {
                    continue;
                }
                picks[currentCell] = ItemStack.EMPTY;
                top--;
                this.restoreCell(left, picks, frameCell, frameNextKind, top, cells);
                if (this.exhausted) {
                    return false;
                }
            }
            return false;
        }

        private void restoreCell(int[][] left, ItemStack[] picks, int[] frameCell, int[] frameNextKind, int top, int cells) {
            if (top < 0 || frameCell[top] >= cells || frameNextKind[top] <= 0) {
                return;
            }
            int cell = frameCell[top];
            int index = frameNextKind[top] - 1;
            left[cell][index]++;
            picks[cell] = ItemStack.EMPTY;
        }

        /**
         * The plan of the search's answer: steps sorted deepest first, the stock taken, the surplus left, and the archive slots.
         */
        private ProductionPlan complete(State state, ItemStack target, int amount) {
            List<Integer> order = new ArrayList<>();
            for (int index = 0; index < state.drafts.size(); index++) {
                order.add(index);
            }
            order.sort((first, second) -> {
                int byLevel = Integer.compare(state.drafts.get(second).level, state.drafts.get(first).level);
                return byLevel != 0 ? byLevel : Integer.compare(first, second);
            });
            int[] position = new int[order.size()];
            for (int index = 0; index < order.size(); index++) {
                position[order.get(index)] = index;
            }

            List<Movement> raw = new ArrayList<>();
            List<Step> steps = new ArrayList<>();
            int depth = 0;
            for (int old : order) {
                Draft draft = state.drafts.get(old);
                Method method = this.methods.get(draft.method);
                List<Movement> consumes = new ArrayList<>();
                TreeSet<Integer> after = new TreeSet<>();
                for (List<Movement> cell : draft.takes) {
                    for (Movement taken : cell) {
                        addTo(consumes, taken.key(), taken.count());
                        if (taken.producer() >= 0) {
                            after.add(position[taken.producer()]);
                        } else {
                            addTo(raw, taken.key(), taken.count());
                        }
                    }
                }
                List<Movement> produces = new ArrayList<>();
                for (Movement made : draft.produces) {
                    addTo(produces, made.key(), made.count());
                }
                if (consumes.size() > ProductionLimits.MAX_STEP_KINDS || produces.size() > ProductionLimits.MAX_STEP_KINDS) {
                    return tooLarge(target, amount, this.work).plan();
                }
                steps.add(new Step(method.id(), method.machine(), draft.crafts, draft.level, amounts(consumes), amounts(produces),
                        List.copyOf(after)));
                depth = Math.max(depth, draft.level);
            }

            List<Movement> surplus = new ArrayList<>();
            for (Entry entry : state.ledger) {
                if (entry.producer >= 0 && entry.count > 0) {
                    addTo(surplus, entry.key, entry.count);
                }
            }
            for (int index = 0; index < surplus.size(); index++) {
                Movement left = surplus.get(index);
                if (ItemStack.isSameItemSameComponents(left.key(), target)) {
                    surplus.set(index, new Movement(left.key(), Math.max(0, left.count() - amount), -1));
                }
            }
            surplus.removeIf(left -> left.count() == 0);

            int slots = ProductionPlan.slotCountFor(steps);
            if (raw.size() > ProductionLimits.MAX_KINDS || surplus.size() > ProductionLimits.MAX_KINDS || slots > ProductionLimits.MAX_SLOTS
                    || total(raw) > ProductionLimits.MAX_COUNT || steps.size() > ProductionLimits.MAX_STEPS) {
                return tooLarge(target, amount, this.work).plan();
            }
            return new ProductionPlan(ProductionPlan.Outcome.COMPLETE, target, amount, depth, state.crafts(), slots, amounts(raw), steps,
                    List.of(), amounts(surplus));
        }

        /**
         * The plan of a target that no method completes: for each method of the target, the items its explanation leaves missing, and the method with
         * the fewest missing is reported, the first in priority order on a tie.
         */
        private ProductionPlan explain(State start, ItemStack target, int amount, List<Integer> roots) {
            Missing best = null;
            for (int index : roots) {
                if (this.exhausted) {
                    break;
                }
                Method method = this.methods.get(index);
                int crafts = (amount + method.result().getCount() - 1) / method.result().getCount();
                Missing trial = this.explainMethod(start.copy(), index, crafts, 1, List.of(target));
                if (trial.circular) {
                    trial = Missing.single(target, amount);
                }
                if (best == null || trial.total < best.total) {
                    best = trial;
                }
            }
            if (this.exhausted) {
                return tooLarge(target, amount, this.work).plan();
            }
            if (best == null || best.total == 0) {
                best = Missing.single(target, amount);
            }
            if (best.items.size() > ProductionLimits.MAX_KINDS) {
                return tooLarge(target, amount, this.work).plan();
            }
            return new ProductionPlan(ProductionPlan.Outcome.MISSING, target, amount, 0, 0, 0, List.of(), List.of(), amounts(best.items), List.of());
        }

        /**
         * What one item needs, for the explanation: a method that makes it within the depth, with its cells explained in turn; or the item itself when no
         * method can make it, when the depth ends, or when every method runs into a circle. The method with the fewest missing items is used.
         *
         * @param state the ledger the explanation takes from, copied by the caller
         * @param level the level the item's step would have
         * @param path  the items of the steps above, the target first
         */
        private Missing explainItem(State state, ItemStack item, int need, int level, List<ItemStack> path) {
            if (level > this.depthLimit || !this.spend(1)) {
                return Missing.single(item, need);
            }
            List<Integer> makers = this.methodsFor(item);
            if (makers.isEmpty()) {
                return Missing.single(item, need);
            }

            Missing best = null;
            for (int index : makers) {
                if (this.exhausted) {
                    return Missing.single(item, need);
                }
                Method method = this.methods.get(index);
                int crafts = (need + method.result().getCount() - 1) / method.result().getCount();
                List<ItemStack> inner = append(path, item);
                Missing trial = this.explainMethod(state.copy(), index, crafts, level, inner);
                if (trial.circular) {
                    trial = Missing.single(item, need);
                }
                if (best == null || trial.total < best.total) {
                    best = trial;
                }
            }
            return best;
        }

        /**
         * The explanation of one method: each cell takes what the ledger holds, in ledger order, and the rest is explained by its options. A cell whose
         * options are all in the path is circular, so the method is.
         *
         * @param path the items of the steps above, including this method's result
         */
        private Missing explainMethod(State state, int index, int crafts, int level, List<ItemStack> path) {
            Method method = this.methods.get(index);
            Missing missing = new Missing();
            for (Cell cell : method.cells()) {
                int need = cell.count() * crafts;
                int remaining = need - this.takeGreedy(state, cell, need, level + 1, path);
                if (remaining == 0) {
                    continue;
                }

                Missing best = null;
                for (ItemStack option : cell.options()) {
                    if (inPath(path, option)) {
                        continue;
                    }
                    Missing alternative = this.explainItem(state.copy(), option, remaining, level + 1, path);
                    if (best == null || alternative.total < best.total) {
                        best = alternative;
                    }
                }
                if (best == null || best.circular) {
                    missing.circular = true;
                    return missing;
                }
                missing.addAll(best);
            }
            return missing;
        }

        /**
         * Takes what a cell can from the ledger, in ledger order, for the explanation.
         *
         * @return how many were taken
         */
        private int takeGreedy(State state, Cell cell, int need, int level, List<ItemStack> path) {
            int taken = 0;
            for (Entry entry : state.ledger) {
                if (taken == need) {
                    break;
                }
                if (entry.count == 0 || (entry.producer >= 0 && inPath(path, entry.key))
                        || !cell.accepts().test(entry.key)) {
                    continue;
                }
                int amount = Math.min(entry.count, need - taken);
                entry.count -= amount;
                taken += amount;
            }
            return taken;
        }
    }

    private static boolean inPath(List<ItemStack> path, ItemStack item) {
        for (ItemStack step : path) {
            if (ItemStack.isSameItemSameComponents(step, item)) {
                return true;
            }
        }
        return false;
    }

    private static List<ItemStack> append(List<ItemStack> path, ItemStack item) {
        List<ItemStack> next = new ArrayList<>(path);
        next.add(item.copyWithCount(1));
        return List.copyOf(next);
    }

    /**
     * Adds the count of the item to the movements, merged with the one of the same exact item.
     */
    private static void addTo(List<Movement> movements, ItemStack item, int count) {
        for (int index = 0; index < movements.size(); index++) {
            Movement existing = movements.get(index);
            if (ItemStack.isSameItemSameComponents(existing.key(), item)) {
                movements.set(index, new Movement(existing.key(), existing.count() + count, existing.producer()));
                return;
            }
        }
        movements.add(new Movement(item.copyWithCount(1), count, -1));
    }

    private static List<Amount> amounts(List<Movement> movements) {
        List<Amount> amounts = new ArrayList<>(movements.size());
        for (Movement movement : movements) {
            amounts.add(new Amount(movement.key(), movement.count()));
        }
        return List.copyOf(amounts);
    }

    private static int total(List<Movement> movements) {
        int total = 0;
        for (Movement movement : movements) {
            total += movement.count();
        }
        return total;
    }
}
