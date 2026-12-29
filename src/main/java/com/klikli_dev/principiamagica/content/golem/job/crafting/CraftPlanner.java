// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * The pure planning of a crafting batch: which items of a pool make each craft, and how many crafts a batch holds with the pouch's slots. It works
 * on stacks and predicates only, so the search and the slot simulation do not need a level.
 * <p>
 * A pool is a list of stacks, one per kind, with the number of that kind. A craft takes one item per filled cell, each from a different kind unit,
 * and the recipe check decides whether the picks make the run's result: the search backtracks over the cells until a set of picks passes it.
 * <p>
 * A batch of crafts fits when the pouch holds every ingredient of the batch at once and the outputs of each craft fit after its ingredients leave.
 */
public final class CraftPlanner {

    /**
     * The most nodes one craft's search may visit before it gives up.
     */
    public static final int SEARCH_LIMIT = 4096;

    /**
     * Checks one craft. Given the picks in cell order, it returns the outputs of the craft, the result first and the remainders after it, or
     * empty if the picks do not make the run's result.
     */
    @FunctionalInterface
    public interface Crafting {
        Optional<List<ItemStack>> outputs(List<ItemStack> picks);
    }

    /**
     * One craft: the items picked per cell (empty for empty cells) and the outputs it makes.
     */
    public record Craft(List<ItemStack> picks, List<ItemStack> outputs) {
    }

    /**
     * One cell that the pool cannot fill for the next craft.
     */
    public record MissingCell(int cell, int count) {
    }

    /**
     * A planned batch.
     *
     * @param crafts       the crafts the batch holds, zero if none fits
     * @param needed       the ingredients the batch takes, merged per kind
     * @param missingCell  the first cell no pool item can fill, or -1 if every cell has a candidate
     * @param missingCells all cells the next craft cannot fill, in cell order (empty when crafts > 0)
     * @param blocker      why no craft fits, empty if the batch holds crafts
     */
    public record Plan(int crafts, List<ItemStack> needed, int missingCell, List<MissingCell> missingCells, Optional<GolemStatus> blocker) {
        public Plan(int crafts, List<ItemStack> needed, int missingCell, Optional<GolemStatus> blocker) {
            this(crafts, needed, missingCell, missingCell >= 0 ? List.of(new MissingCell(missingCell, 1)) : List.of(), blocker);
        }
    }

    /**
     * How far a pool gets towards a batch.
     *
     * @param achievable   the crafts the pool holds the ingredients for, in a row
     * @param missingCell  the first cell no item of the pool left after those crafts can fill, or -1
     * @param missingCells all cells the next craft cannot fill, in cell order (empty when achievable >= crafts)
     */
    public record Progress(int achievable, int missingCell, List<MissingCell> missingCells) {
    }

    private CraftPlanner() {
    }

    /**
     * @return the stacks as a pool: one stack per kind with its count, without the excluded kind and without empty stacks
     */
    public static List<ItemStack> pool(List<ItemStack> stacks, ItemStack excluded) {
        List<ItemStack> pool = new ArrayList<>();
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty() && !ItemStack.isSameItemSameComponents(stack, excluded)) {
                addTo(pool, stack, stack.getCount());
            }
        }
        return pool;
    }

    /**
     * Adds the count of the kind to the list, merging it into the stack of the same kind if there is one.
     */
    public static void addTo(List<ItemStack> stacks, ItemStack kind, int count) {
        for (ItemStack existing : stacks) {
            if (ItemStack.isSameItemSameComponents(existing, kind)) {
                existing.grow(count);
                return;
            }
        }
        stacks.add(kind.copyWithCount(count));
    }

    /**
     * Picks one item per cell from the pool, searching over the candidates of each cell, so an overlap between cells is resolved by backtracking.
     * The craft is made only when the crafting check accepts the picks. On success the pool loses the picked items; on failure it is unchanged.
     *
     * @return the craft, or empty if no set of picks makes it, within {@link #SEARCH_LIMIT} nodes
     */
    public static Optional<Craft> pick(List<ItemStack> pool, List<Optional<Predicate<ItemStack>>> cells, Crafting crafting) {
        List<ItemStack> work = copyOf(pool);
        List<ItemStack> picks = new ArrayList<>(Collections.nCopies(cells.size(), ItemStack.EMPTY));
        int[] budget = {SEARCH_LIMIT};
        Optional<List<ItemStack>> outputs = search(0, work, cells, crafting, picks, budget);
        if (outputs.isEmpty()) {
            return Optional.empty();
        }

        pool.clear();
        pool.addAll(work);
        return Optional.of(new Craft(List.copyOf(picks), outputs.get()));
    }

    private static Optional<List<ItemStack>> search(int cell, List<ItemStack> pool, List<Optional<Predicate<ItemStack>>> cells, Crafting crafting,
                                                    List<ItemStack> picks, int[] budget) {
        if (budget[0]-- <= 0) {
            return Optional.empty();
        }

        if (cell == cells.size()) {
            return crafting.outputs(List.copyOf(picks));
        }

        Optional<Predicate<ItemStack>> wanted = cells.get(cell);
        if (wanted.isEmpty()) {
            picks.set(cell, ItemStack.EMPTY);
            return search(cell + 1, pool, cells, crafting, picks, budget);
        }

        for (ItemStack stack : pool) {
            if (stack.isEmpty() || !wanted.get().test(stack)) {
                continue;
            }

            picks.set(cell, stack.copyWithCount(1));
            stack.shrink(1);
            Optional<List<ItemStack>> outputs = search(cell + 1, pool, cells, crafting, picks, budget);
            if (outputs.isPresent()) {
                return outputs;
            }
            stack.grow(1);
        }
        return Optional.empty();
    }

    /**
     * The first cell the pool runs out for, filling the cells in order and taking the first stack each one accepts. A cell that is short of items
     * is the one to gather for. Greedy, so it names a cell that backtracking could still fill only when the pool is short of that cell's items.
     *
     * @return the cell, or -1 if the greedy fill reaches every cell
     */
    public static int missingCell(List<ItemStack> pool, List<Optional<Predicate<ItemStack>>> cells) {
        List<ItemStack> work = copyOf(pool);
        for (int cell = 0; cell < cells.size(); cell++) {
            Optional<Predicate<ItemStack>> wanted = cells.get(cell);
            if (wanted.isEmpty()) {
                continue;
            }

            Optional<ItemStack> candidate = work.stream().filter(stack -> !stack.isEmpty() && wanted.get().test(stack)).findFirst();
            if (candidate.isEmpty()) {
                return cell;
            }
            candidate.get().shrink(1);
        }
        return -1;
    }

    /**
     * All cells the pool runs out for in the next craft, filling the cells in order and taking the first stack each one accepts.
     *
     * @return the missing cells in cell order, empty if the greedy fill reaches every cell
     */
    public static List<MissingCell> missingCells(List<ItemStack> pool, List<Optional<Predicate<ItemStack>>> cells) {
        List<ItemStack> work = copyOf(pool);
        List<MissingCell> missing = new ArrayList<>();
        for (int cell = 0; cell < cells.size(); cell++) {
            Optional<Predicate<ItemStack>> wanted = cells.get(cell);
            if (wanted.isEmpty()) {
                continue;
            }

            Optional<ItemStack> candidate = work.stream().filter(stack -> !stack.isEmpty() && wanted.get().test(stack)).findFirst();
            if (candidate.isEmpty()) {
                missing.add(new MissingCell(cell, 1));
            } else {
                candidate.get().shrink(1);
            }
        }
        return missing;
    }

    /**
     * How many crafts of the pool come one after another, up to the given crafts, and the cells that stop the next one. Works on a copy of the pool.
     */
    public static Progress progress(List<ItemStack> pool, List<Optional<Predicate<ItemStack>>> cells, Crafting crafting, int crafts) {
        List<ItemStack> work = copyOf(pool);
        int achievable = 0;
        while (achievable < crafts && pick(work, cells, crafting).isPresent()) {
            achievable++;
        }
        // A whole batch has no missing cell: the cells are only named when the next craft is short of items.
        List<MissingCell> missing = achievable >= crafts ? List.of() : missingCells(work, cells);
        int firstMissing = missing.isEmpty() ? -1 : missing.getFirst().cell();
        return new Progress(achievable, firstMissing, missing);
    }

    /**
     * Plans the largest batch the pool and the pouch hold. Batches go from the largest down; a batch needs its ingredients to be found in the pool,
     * its results to fit the target's room, and every craft's ingredients and outputs to fit the pouch's slots. When no batch fits, the blocker says
     * why: a missing ingredient, or no room.
     *
     * @param pool      the items the golem may take: its pouch and the surplus of the containers, see {@link #pool}
     * @param pouch     the golem's pouch, whose slots the batch must fit
     * @param cells     the ingredient predicate of each cell, see {@link TabletRecipes#cellPredicates}
     * @param crafting  the craft check of the run's recipe
     * @param maxCrafts the most crafts to plan, the batch maximum applies on top
     * @param resultRoom how many results the target takes
     * @param perCraft  how many results one craft makes
     */
    public static Plan plan(List<ItemStack> pool, CraftPouch pouch, List<Optional<Predicate<ItemStack>>> cells, Crafting crafting, int maxCrafts,
                            int resultRoom, int perCraft) {
        int limit = Math.min(maxCrafts, CraftPlanning.BATCH_MAX);
        for (int crafts = limit; crafts >= 1; crafts--) {
            if ((long) crafts * perCraft > resultRoom) {
                continue;
            }

            Optional<List<Craft>> batch = batch(pool, pouch, cells, crafting, crafts);
            if (batch.isPresent()) {
                return new Plan(crafts, needed(batch.get()), -1, Optional.empty());
            }
        }

        if (pick(copyOf(pool), cells, crafting).isEmpty()) {
            List<MissingCell> missing = missingCells(pool, cells);
            int firstMissing = missing.isEmpty() ? -1 : missing.getFirst().cell();
            return new Plan(0, List.of(), firstMissing, missing, Optional.of(GolemStatus.MISSING_INGREDIENT));
        }
        return new Plan(0, List.of(), -1, List.of(), Optional.of(GolemStatus.NO_ROOM));
    }

    private static Optional<List<Craft>> batch(List<ItemStack> pool, CraftPouch pouch, List<Optional<Predicate<ItemStack>>> cells, Crafting crafting,
                                               int crafts) {
        List<ItemStack> work = copyOf(pool);
        List<Craft> batch = new ArrayList<>(crafts);
        for (int craft = 0; craft < crafts; craft++) {
            Optional<Craft> picked = pick(work, cells, crafting);
            if (picked.isEmpty()) {
                return Optional.empty();
            }
            batch.add(picked.get());
        }
        return fits(pouch, batch) ? Optional.of(batch) : Optional.empty();
    }

    /**
     * Simulates the crafts on a copy of the pouch: the ingredients the crafts take that the pouch does not hold yet are put in first, then each craft
     * takes its picks out and puts its outputs in. The check fails as soon as an item has no slot.
     *
     * @return true if every step fits the pouch
     */
    public static boolean fits(CraftPouch pouch, List<Craft> crafts) {
        CraftPouch trial = pouch.copy();
        for (ItemStack kind : needed(crafts)) {
            int outside = kind.getCount() - pouch.count(stack -> ItemStack.isSameItemSameComponents(stack, kind));
            if (outside > 0 && trial.insert(kind.copyWithCount(outside)) < outside) {
                return false;
            }
        }

        for (Craft craft : crafts) {
            for (ItemStack pick : craft.picks()) {
                if (!pick.isEmpty()) {
                    trial.removeKind(pick, 1);
                }
            }
            for (ItemStack output : craft.outputs()) {
                if (trial.insert(output) < output.getCount()) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * @return the picks of the crafts, merged per kind
     */
    public static List<ItemStack> needed(List<Craft> crafts) {
        List<ItemStack> needed = new ArrayList<>();
        for (Craft craft : crafts) {
            for (ItemStack pick : craft.picks()) {
                if (!pick.isEmpty()) {
                    addTo(needed, pick, 1);
                }
            }
        }
        return needed;
    }

    private static List<ItemStack> copyOf(List<ItemStack> pool) {
        List<ItemStack> copy = new ArrayList<>(pool.size());
        for (ItemStack stack : pool) {
            copy.add(stack.copy());
        }
        return copy;
    }
}
