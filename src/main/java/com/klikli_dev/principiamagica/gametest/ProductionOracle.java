// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.production.Cell;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Method;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * An exhaustive witness for the production planner, used by the gametests only. It enumerates every unit choice: any ledger entry a cell accepts,
 * any option of a cell, any method of that option, with no pruning by level and no canonical order. A plan it finds is checked by its own depth
 * rule, the longest chain of steps from the target, so {@link #FOUND} means a real plan within the depth exists.
 * <p>
 * It shares no search code with {@link com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlanner}. It does not handle
 * crafting checks: the random cases it is used on have none.
 */
final class ProductionOracle {

    /**
     * No plan exists within the depth, the search was complete.
     */
    static final int NONE = 0;
    /**
     * A plan exists within the depth.
     */
    static final int FOUND = 1;
    /**
     * The budget ran out before the answer was known.
     */
    static final int UNKNOWN = -1;

    private final List<Method> methods;
    private final int depth;
    private int budget;
    private boolean unknown;

    private ProductionOracle(List<Method> methods, int depth, int budget) {
        this.methods = methods;
        this.depth = depth;
        this.budget = budget;
    }

    /**
     * @return {@link #FOUND} if a plan of the target within the depth exists, {@link #NONE} if none does, {@link #UNKNOWN} if the budget ran out
     */
    static int exists(List<ItemStack> stock, List<Method> methods, ItemStack target, int amount, int depth, int budget) {
        ProductionOracle oracle = new ProductionOracle(methods, depth, budget);
        OState start = new OState();
        for (OEntry kind : entriesOf(stock)) {
            start.ledger.add(kind);
        }

        for (int index : oracle.methodsFor(target)) {
            OState state = start.copy();
            Method method = methods.get(index);
            int crafts = (amount + method.result().getCount() - 1) / method.result().getCount();
            int root = state.drafts.size();
            state.drafts.add(new ODraft(index, crafts, method.cells().size()));
            List<ItemStack> path = List.of(target.copyWithCount(1));
            Goal chain = oracle.finish(root, null);
            for (int cell = method.cells().size() - 1; cell >= 0; cell--) {
                chain = oracle.fill(root, cell, method.cells().get(cell).count() * crafts, path, chain);
            }
            if (oracle.go(state, chain)) {
                return FOUND;
            }
            if (oracle.unknown) {
                return UNKNOWN;
            }
        }
        return NONE;
    }

    private static List<OEntry> entriesOf(List<ItemStack> stock) {
        List<OEntry> entries = new ArrayList<>();
        for (ItemStack stack : stock) {
            if (stack.isEmpty()) {
                continue;
            }
            boolean merged = false;
            for (OEntry entry : entries) {
                if (ItemStack.isSameItemSameComponents(entry.key, stack)) {
                    entry.count += stack.getCount();
                    merged = true;
                    break;
                }
            }
            if (!merged) {
                entries.add(new OEntry(stack.copyWithCount(1), stack.getCount(), -1));
            }
        }
        return entries;
    }

    private List<Integer> methodsFor(ItemStack item) {
        List<Integer> found = new ArrayList<>();
        for (int index = 0; index < this.methods.size(); index++) {
            if (ItemStack.isSameItemSameComponents(this.methods.get(index).result(), item)) {
                found.add(index);
            }
        }
        return found;
    }

    private boolean go(OState state, Goal goal) {
        if (goal == null) {
            return this.depthOk(state);
        }
        if (--this.budget < 0) {
            this.unknown = true;
            return false;
        }

        return switch (goal.kind) {
            case FILL -> this.goFill(state, goal);
            case FINISH -> this.goFinish(state, goal);
            case TAKE -> this.goTake(state, goal);
        };
    }

    private boolean goFill(OState state, Goal goal) {
        Method method = this.methods.get(state.drafts.get(goal.draft).method);
        Cell cell = method.cells().get(goal.cell);

        for (int index = 0; index < state.ledger.size(); index++) {
            OEntry entry = state.ledger.get(index);
            if (entry.count == 0 || (entry.producer >= 0 && inPath(goal.path, entry.key)) || !cell.accepts().test(entry.key)) {
                continue;
            }
            for (int taken = 1; taken <= Math.min(entry.count, goal.need); taken++) {
                OState next = state.copy();
                next.ledger.get(index).count -= taken;
                next.drafts.get(goal.draft).takes.get(goal.cell).add(new Take(entry.key, taken, entry.producer));
                Goal rest = taken < goal.need ? this.fill(goal.draft, goal.cell, goal.need - taken, goal.path, goal.next) : goal.next;
                if (this.go(next, rest)) {
                    return true;
                }
                if (this.unknown) {
                    return false;
                }
            }
        }

        for (ItemStack option : cell.options()) {
            if (inPath(goal.path, option)) {
                continue;
            }
            for (int index : this.methodsFor(option)) {
                Method made = this.methods.get(index);
                int per = made.result().getCount();
                int crafts = (goal.need + per - 1) / per;
                OState next = state.copy();
                int draft = next.drafts.size();
                next.drafts.add(new ODraft(index, crafts, made.cells().size()));
                List<ItemStack> path = append(goal.path, option);
                Goal chain = this.take(goal.draft, goal.cell, goal.need, option, draft, goal.next);
                chain = this.finish(draft, chain);
                for (int madeCell = made.cells().size() - 1; madeCell >= 0; madeCell--) {
                    chain = this.fill(draft, madeCell, made.cells().get(madeCell).count() * crafts, path, chain);
                }
                if (this.go(next, chain)) {
                    return true;
                }
                if (this.unknown) {
                    return false;
                }
            }
        }
        return false;
    }

    private boolean goFinish(OState state, Goal goal) {
        Method method = this.methods.get(state.drafts.get(goal.draft).method);
        ODraft draft = state.drafts.get(goal.draft);
        OState next = state.copy();
        for (int cell = 0; cell < method.cells().size(); cell++) {
            for (Take take : draft.takes.get(cell)) {
                ItemStack remainder = method.cells().get(cell).remainderOf(take.key);
                if (!remainder.isEmpty()) {
                    next.ledger.add(new OEntry(remainder.copyWithCount(1), remainder.getCount() * take.count, goal.draft));
                }
            }
        }
        for (ItemStack output : method.outputs()) {
            next.ledger.add(new OEntry(output.copyWithCount(1), output.getCount() * draft.crafts, goal.draft));
        }
        return this.go(next, goal.next);
    }

    private boolean goTake(OState state, Goal goal) {
        OState next = state.copy();
        for (OEntry entry : next.ledger) {
            if (entry.producer == goal.producer && ItemStack.isSameItemSameComponents(entry.key, goal.item) && entry.count >= goal.need) {
                entry.count -= goal.need;
                next.drafts.get(goal.draft).takes.get(goal.cell).add(new Take(entry.key, goal.need, goal.producer));
                return this.go(next, goal.next);
            }
        }
        return false;
    }

    /**
     * The depth rule of the oracle: the longest chain of steps from the target, following what each step takes from the step that made it, is at
     * most the depth.
     */
    private boolean depthOk(OState state) {
        int count = state.drafts.size();
        int[] level = new int[count];
        level[0] = 1;
        for (int round = 0; round < count; round++) {
            for (int consumer = 0; consumer < count; consumer++) {
                if (level[consumer] == 0) {
                    continue;
                }
                for (List<Take> takes : state.drafts.get(consumer).takes) {
                    for (Take take : takes) {
                        if (take.producer >= 0) {
                            level[take.producer] = Math.max(level[take.producer], level[consumer] + 1);
                        }
                    }
                }
            }
        }
        for (int value : level) {
            if (value > this.depth) {
                return false;
            }
        }
        return true;
    }

    private Goal fill(int draft, int cell, int need, List<ItemStack> path, Goal next) {
        return new Goal(Kind.FILL, draft, cell, need, path, null, -1, next);
    }

    private Goal finish(int draft, Goal next) {
        return new Goal(Kind.FINISH, draft, -1, 0, List.of(), null, -1, next);
    }

    private Goal take(int draft, int cell, int need, ItemStack item, int producer, Goal next) {
        return new Goal(Kind.TAKE, draft, cell, need, List.of(), item, producer, next);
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

    private enum Kind {
        FILL, FINISH, TAKE
    }

    /**
     * A pending piece of the search: fill a cell of a draft, finish a draft, or take the output of a draft into a cell. The goals form a list, so
     * each branch continues with its own rest.
     */
    private record Goal(Kind kind, int draft, int cell, int need, List<ItemStack> path, ItemStack item, int producer, Goal next) {
    }

    private record Take(ItemStack key, int count, int producer) {
    }

    private static final class OEntry {
        final ItemStack key;
        int count;
        final int producer;

        OEntry(ItemStack key, int count, int producer) {
            this.key = key;
            this.count = count;
            this.producer = producer;
        }

        OEntry copy() {
            return new OEntry(this.key, this.count, this.producer);
        }
    }

    private static final class ODraft {
        final int method;
        final int crafts;
        final List<List<Take>> takes = new ArrayList<>();

        ODraft(int method, int crafts, int cells) {
            this.method = method;
            this.crafts = crafts;
            for (int cell = 0; cell < cells; cell++) {
                this.takes.add(new ArrayList<>());
            }
        }

        ODraft copy() {
            ODraft copy = new ODraft(this.method, this.crafts, 0);
            for (List<Take> cell : this.takes) {
                copy.takes.add(new ArrayList<>(cell));
            }
            return copy;
        }
    }

    private static final class OState {
        final List<OEntry> ledger = new ArrayList<>();
        final List<ODraft> drafts = new ArrayList<>();

        OState copy() {
            OState copy = new OState();
            for (OEntry entry : this.ledger) {
                copy.ledger.add(entry.copy());
            }
            for (ODraft draft : this.drafts) {
                copy.drafts.add(draft.copy());
            }
            return copy;
        }
    }
}
