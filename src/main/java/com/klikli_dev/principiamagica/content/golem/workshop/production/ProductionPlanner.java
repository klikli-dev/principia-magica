// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.production;

import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;

/**
 * Plans how the workshop makes an amount of one item from its stock and its methods: which stock to take, which steps to run in which order, and what
 * is left over. It works on stacks and predicates only, so it needs no level and no world.
 * <p>
 * The search walks down from the target. An item is made by the first of its methods, in priority order, that can be completed: each of its cells is
 * filled from the ledger first, then by crafting the cell's first option that can be made. The ledger holds the stock and the items the steps made
 * so far, with the step that made them and the depth of that step. Two rules keep the plan sound:
 * <ul>
 *     <li>An item being made further up the branch is never crafted again below it (a circle). Stock may still fill it.</li>
 *     <li>A made item is only reused by a need at the same depth or shallower than the step that made it. A deeper need would make the step's own
 *     chain longer than the step was planned for, so it is crafted again instead, within the depth limit.</li>
 * </ul>
 * Steps are recorded in the order their search commits them, which is a valid order: every step comes after the steps whose items it takes, so the
 * plan's depth is the deepest step and the depth limit bounds every chain of the plan.
 * <p>
 * Silo space: a plan's silo is the raw items plus, over all steps, the most each step adds beyond what it takes. A silo holds the raw items from the
 * start, a step takes its inputs out when it starts and puts its outputs in when it finishes, so at any moment the silo holds at most the raw items
 * plus what the finished steps added beyond what they took, and that is at most the bound: the bound is safe for every order, parallel or not.
 * <p>
 * When no method completes, the plan names what is missing: the method missing the least, see {@link #explain}.
 */
public final class ProductionPlanner {

    private ProductionPlanner() {
    }

    /**
     * A planned production, and the work the search spent on it.
     *
     * @param plan the plan, complete, missing items, or too large
     * @param work the work spent, in search steps: each method tried, each cell checked, each ledger entry read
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
     * A kind of item in the ledger: a stock kind, or the items one step made. A stock entry has no producer and is always usable; a made entry is
     * usable by a need at its level or shallower.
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
    }

    /**
     * A movement of items: what a step takes or makes, with the step it comes from or goes to, and the count.
     */
    private record Movement(ItemStack key, int count, int producer) {
    }

    /**
     * A committed step: the method, its crafts, its depth, and the items it takes and makes.
     */
    private record Draft(int method, int crafts, int level, List<Movement> consumes, List<Movement> produces) {
    }

    /**
     * The items a method attempt takes and leaves behind, before the attempt commits.
     */
    private static final class Pending {
        final List<Movement> takes = new ArrayList<>();
        final List<Movement> remains = new ArrayList<>();
    }

    /**
     * The state of the ledger and the drafts at one point, so a failed attempt is undone.
     */
    private record Snapshot(int drafts, int entries, int[] counts, int crafts) {
    }

    /**
     * What a failed plan misses: the items, merged per exact item, and their total count.
     */
    private static final class Missing {
        final List<Movement> items = new ArrayList<>();
        int total;

        void add(ItemStack item, int count) {
            addTo(this.items, item, count);
            this.total += count;
        }
    }

    private static final class Search {
        private final List<Method> methods;
        private final Map<Integer, List<Integer>> methodsByResult = new HashMap<>();
        private final int depthLimit;
        private final int workLimit;
        private final List<Entry> entries = new ArrayList<>();
        private final List<Draft> drafts = new ArrayList<>();
        private int totalCrafts;
        private int work;
        private boolean exhausted;

        Search(List<Method> methods, int depthLimit, int workLimit) {
            this.methods = methods;
            this.depthLimit = depthLimit;
            this.workLimit = workLimit;
            for (int index = 0; index < methods.size(); index++) {
                this.methodsByResult.computeIfAbsent(ItemStack.hashItemAndComponents(methods.get(index).result()), key -> new ArrayList<>()).add(index);
            }
        }

        Result run(List<ItemStack> stock, ItemStack target, int amount) {
            if (!this.loadStock(stock)) {
                return tooLarge(target, amount, this.work);
            }

            List<Integer> roots = this.methodsFor(target);
            for (int index : roots) {
                Snapshot snapshot = this.snapshot();
                if (this.tryMethod(index, amount, 1, List.of())) {
                    return new Result(this.complete(target, amount), this.work);
                }
                this.restore(snapshot);
                if (this.exhausted) {
                    return tooLarge(target, amount, this.work);
                }
            }
            if (this.exhausted) {
                return tooLarge(target, amount, this.work);
            }
            return new Result(this.explain(target, amount, roots), this.work);
        }

        /**
         * Spends work. Once the budget is gone the search is exhausted, and every attempt after that fails.
         */
        private boolean spend(int cost) {
            this.work += cost;
            if (this.work > this.workLimit) {
                this.exhausted = true;
            }
            return !this.exhausted;
        }

        /**
         * Puts the stock into the ledger, merged per exact item. Only stock some cell of some method accepts is kept, since the rest can never
         * be used.
         *
         * @return false if the search ran out of work or of ledger entries
         */
        private boolean loadStock(List<ItemStack> stock) {
            for (ItemStack stack : stock) {
                if (stack.isEmpty() || !this.spend(1)) {
                    continue;
                }

                ItemStack key = stack.copyWithCount(1);
                if (!this.acceptedByAnyCell(key)) {
                    continue;
                }

                Entry existing = null;
                for (Entry entry : this.entries) {
                    if (entry.producer < 0 && ItemStack.isSameItemSameComponents(entry.key, key)) {
                        existing = entry;
                        break;
                    }
                }
                if (existing != null) {
                    existing.count += stack.getCount();
                } else if (this.entries.size() >= ProductionLimits.MAX_ENTRIES) {
                    this.exhausted = true;
                } else {
                    this.entries.add(new Entry(key, stack.getCount(), -1, Integer.MAX_VALUE));
                }
            }
            return !this.exhausted;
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

        private Snapshot snapshot() {
            int[] counts = new int[this.entries.size()];
            for (int index = 0; index < counts.length; index++) {
                counts[index] = this.entries.get(index).count;
            }
            return new Snapshot(this.drafts.size(), this.entries.size(), counts, this.totalCrafts);
        }

        private void restore(Snapshot snapshot) {
            this.entries.subList(snapshot.entries(), this.entries.size()).clear();
            this.drafts.subList(snapshot.drafts(), this.drafts.size()).clear();
            for (int index = 0; index < snapshot.entries(); index++) {
                this.entries.get(index).count = snapshot.counts()[index];
            }
            this.totalCrafts = snapshot.crafts();
        }

        /**
         * Makes an item: the first method, in priority order, that can be completed for the need, within the depth. A failed method is undone.
         */
        private boolean craft(ItemStack item, int need, int level, List<ItemStack> path) {
            if (level > this.depthLimit) {
                return false;
            }

            for (int index : this.methodsFor(item)) {
                Snapshot snapshot = this.snapshot();
                if (this.tryMethod(index, need, level, path)) {
                    return true;
                }
                this.restore(snapshot);
                if (this.exhausted) {
                    return false;
                }
            }
            return false;
        }

        /**
         * Runs one method for the need of its result: its crafts are the need rounded up to whole crafts, and every cell is filled for all of them. A
         * step is committed only when every cell is filled.
         */
        private boolean tryMethod(int index, int need, int level, List<ItemStack> path) {
            if (!this.spend(1)) {
                return false;
            }

            Method method = this.methods.get(index);
            int perCraft = method.result().getCount();
            int crafts = (need + perCraft - 1) / perCraft;
            if (crafts > ProductionLimits.MAX_CRAFTS - this.totalCrafts) {
                this.exhausted = true;
                return false;
            }

            List<ItemStack> inner = new ArrayList<>(path);
            inner.add(method.result());
            Pending pending = new Pending();
            for (Cell cell : method.cells()) {
                if (!this.satisfy(cell, cell.count() * crafts, level + 1, inner, pending)) {
                    return false;
                }
            }
            return this.commit(index, crafts, level, pending);
        }

        /**
         * Fills a cell with the need: first from the ledger, any usable item the cell accepts, then by making the cell's first option that can be
         * made. A cell that cannot be filled fails, and the caller undoes its attempt.
         */
        private boolean satisfy(Cell cell, int need, int level, List<ItemStack> path, Pending pending) {
            if (!this.spend(1)) {
                return false;
            }

            int remaining = need - this.take(cell, need, level, path, pending);
            if (this.exhausted) {
                return false;
            }
            if (remaining == 0) {
                return true;
            }

            for (ItemStack option : cell.options()) {
                if (inPath(path, option)) {
                    continue;
                }

                Snapshot snapshot = this.snapshot();
                int takes = pending.takes.size();
                int remains = pending.remains.size();
                if (this.craft(option, remaining, level, path) && this.take(cell, remaining, level, path, pending) == remaining) {
                    return true;
                }
                this.restore(snapshot);
                pending.takes.subList(takes, pending.takes.size()).clear();
                pending.remains.subList(remains, pending.remains.size()).clear();
                if (this.exhausted) {
                    return false;
                }
            }
            return false;
        }

        /**
         * Takes up to the want from the ledger, for a cell: the made items first, the most recent last, then the stock. A made item is usable at the
         * level of the need or shallower, and is never an item being made further up the branch. Whatever the take leaves behind is recorded as
         * the step's remainders.
         *
         * @return how many were taken
         */
        private int take(Cell cell, int want, int level, List<ItemStack> path, Pending pending) {
            int taken = 0;
            for (int pass = 0; pass < 2 && taken < want && !this.exhausted; pass++) {
                boolean stockPass = pass == 1;
                for (int index = 0; index < this.entries.size() && taken < want; index++) {
                    Entry entry = this.entries.get(index);
                    if (entry.count == 0 || (entry.producer < 0) != stockPass) {
                        continue;
                    }
                    if (!stockPass && (entry.level < level || inPath(path, entry.key))) {
                        continue;
                    }
                    if (!this.spend(1)) {
                        return taken;
                    }
                    if (!cell.accepts().test(entry.key)) {
                        continue;
                    }

                    int amount = Math.min(entry.count, want - taken);
                    entry.count -= amount;
                    taken += amount;
                    pending.takes.add(new Movement(entry.key, amount, entry.producer));
                    ItemStack remainder = cell.remainderOf(entry.key);
                    if (!remainder.isEmpty()) {
                        pending.remains.add(new Movement(remainder.copyWithCount(1), remainder.getCount() * amount, -1));
                    }
                }
            }
            return taken;
        }

        /**
         * Commits a step: its consumes, its outputs and remainders, and the ledger entries they add. The step comes after every step it takes from.
         *
         * @return false if a bound of the plan would be passed, which marks the search exhausted
         */
        private boolean commit(int index, int crafts, int level, Pending pending) {
            Method method = this.methods.get(index);
            int draft = this.drafts.size();
            List<Movement> produces = new ArrayList<>();
            for (ItemStack output : method.outputs()) {
                produces.add(new Movement(output.copyWithCount(1), output.getCount() * crafts, draft));
            }
            for (Movement remain : pending.remains) {
                produces.add(new Movement(remain.key(), remain.count(), draft));
            }

            if (this.drafts.size() >= ProductionLimits.MAX_STEPS || this.entries.size() + produces.size() > ProductionLimits.MAX_ENTRIES) {
                this.exhausted = true;
                return false;
            }
            for (Movement produced : produces) {
                if (produced.count() > ProductionLimits.MAX_COUNT) {
                    this.exhausted = true;
                    return false;
                }
            }

            this.spend(produces.size());
            this.drafts.add(new Draft(index, crafts, level, List.copyOf(pending.takes), List.copyOf(produces)));
            this.totalCrafts += crafts;
            for (Movement produced : produces) {
                this.entries.add(new Entry(produced.key(), produced.count(), draft, level));
            }
            return true;
        }

        /**
         * The plan of the target, with the drafts in order and the ledger's made items left over, less the delivered amount of the target.
         */
        private ProductionPlan complete(ItemStack target, int amount) {
            List<Movement> raw = new ArrayList<>();
            for (Draft draft : this.drafts) {
                for (Movement take : draft.consumes()) {
                    if (take.producer() < 0) {
                        addTo(raw, take.key(), take.count());
                    }
                }
            }

            List<Step> steps = new ArrayList<>();
            int depth = 0;
            long silo = 0;
            for (Draft draft : this.drafts) {
                Method method = this.methods.get(draft.method());
                List<Movement> consumes = merged(draft.consumes());
                List<Movement> produces = merged(draft.produces());
                if (consumes.size() > ProductionLimits.MAX_STEP_KINDS || produces.size() > ProductionLimits.MAX_STEP_KINDS) {
                    return tooLarge(target, amount, this.work).plan();
                }

                TreeSet<Integer> after = new TreeSet<>();
                for (Movement take : draft.consumes()) {
                    if (take.producer() >= 0) {
                        after.add(take.producer());
                    }
                }
                steps.add(new Step(method.id(), method.machine(), draft.crafts(), draft.level(), amounts(consumes), amounts(produces), List.copyOf(after)));
                depth = Math.max(depth, draft.level());
                silo += Math.max(0, total(produces) - total(consumes));
            }

            List<Movement> surplus = new ArrayList<>();
            for (Entry entry : this.entries) {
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

            silo += total(raw);
            if (raw.size() > ProductionLimits.MAX_KINDS || surplus.size() > ProductionLimits.MAX_KINDS || silo > ProductionLimits.MAX_SILO
                    || total(raw) > ProductionLimits.MAX_COUNT || steps.size() > ProductionLimits.MAX_STEPS) {
                return tooLarge(target, amount, this.work).plan();
            }
            return new ProductionPlan(ProductionPlan.Outcome.COMPLETE, target, amount, depth, this.totalCrafts, (int) silo, amounts(raw), steps,
                    List.of(), amounts(surplus));
        }

        /**
         * The plan of a target that no method completes: for each of its methods, the items the method is missing, and the method with the least
         * missing is reported, the first in priority order on a tie. A cell that cannot be filled names the first option that is not being made
         * further up the branch, and the item it needs is explained the same way, down to the depth limit or to a circle.
         */
        private ProductionPlan explain(ItemStack target, int amount, List<Integer> roots) {
            Missing best = null;
            for (int index : roots) {
                if (this.exhausted) {
                    break;
                }
                Snapshot snapshot = this.snapshot();
                Missing trial = new Missing();
                this.explainMethod(index, amount, 1, List.of(), trial);
                this.restore(snapshot);
                if (best == null || trial.total < best.total) {
                    best = trial;
                }
            }
            if (this.exhausted) {
                return tooLarge(target, amount, this.work).plan();
            }
            if (best == null || best.total == 0) {
                best = new Missing();
                best.add(target, amount);
            }
            if (best.items.size() > ProductionLimits.MAX_KINDS) {
                return tooLarge(target, amount, this.work).plan();
            }
            return new ProductionPlan(ProductionPlan.Outcome.MISSING, target, amount, 0, 0, 0, List.of(), List.of(), amounts(best.items), List.of());
        }

        private void explainMethod(int index, int need, int level, List<ItemStack> path, Missing missing) {
            if (!this.spend(1)) {
                return;
            }

            Method method = this.methods.get(index);
            int perCraft = method.result().getCount();
            int crafts = (need + perCraft - 1) / perCraft;
            List<ItemStack> inner = new ArrayList<>(path);
            inner.add(method.result());
            Pending pending = new Pending();
            for (Cell cell : method.cells()) {
                if (this.exhausted) {
                    return;
                }

                int cellNeed = cell.count() * crafts;
                int remaining = cellNeed - this.take(cell, cellNeed, level + 1, inner, pending);
                if (remaining == 0) {
                    continue;
                }

                boolean filled = false;
                for (ItemStack option : cell.options()) {
                    if (inPath(inner, option)) {
                        continue;
                    }
                    Snapshot snapshot = this.snapshot();
                    int takes = pending.takes.size();
                    int remains = pending.remains.size();
                    if (this.craft(option, remaining, level + 1, inner) && this.take(cell, remaining, level + 1, inner, pending) == remaining) {
                        filled = true;
                        break;
                    }
                    this.restore(snapshot);
                    pending.takes.subList(takes, pending.takes.size()).clear();
                    pending.remains.subList(remains, pending.remains.size()).clear();
                    if (this.exhausted) {
                        return;
                    }
                }

                if (!filled) {
                    Optional<ItemStack> pick = cell.options().stream().filter(option -> !inPath(inner, option)).findFirst();
                    if (pick.isEmpty()) {
                        missing.add(method.result(), need);
                    } else {
                        this.explainCraft(pick.get(), remaining, level + 1, inner, missing);
                    }
                }
            }
        }

        private void explainCraft(ItemStack item, int need, int level, List<ItemStack> path, Missing missing) {
            if (this.exhausted) {
                return;
            }
            if (level > this.depthLimit) {
                missing.add(item, need);
                return;
            }

            Missing best = null;
            for (int index : this.methodsFor(item)) {
                if (this.exhausted) {
                    return;
                }
                Snapshot snapshot = this.snapshot();
                Missing trial = new Missing();
                this.explainMethod(index, need, level, path, trial);
                this.restore(snapshot);
                if (best == null || trial.total < best.total) {
                    best = trial;
                }
            }

            if (best == null) {
                missing.add(item, need);
            } else {
                for (Movement left : best.items) {
                    missing.add(left.key(), left.count());
                }
            }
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

    /**
     * @return the movements merged per exact item, in the order they first appear
     */
    private static List<Movement> merged(List<Movement> movements) {
        List<Movement> merged = new ArrayList<>();
        for (Movement movement : movements) {
            addTo(merged, movement.key(), movement.count());
        }
        return merged;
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
