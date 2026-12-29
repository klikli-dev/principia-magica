// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanner;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Cell;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Method;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionLimits;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlan;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlanner;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;

/**
 * The crafting check of a method: one-step plans must agree with the crafting planner on overlapping cells, and remainders follow the items that were
 * picked, not the item of the cell.
 */
public final class ProductionCraftingGameTests {

    private static final List<Item> KINDS = List.of(Items.OAK_LOG, Items.OAK_PLANKS, Items.STICK, Items.COAL, Items.EGG, Items.SUGAR, Items.MILK_BUCKET,
            Items.WATER_BUCKET);

    private ProductionCraftingGameTests() {
    }

    /**
     * One random one-step case: overlapping cells, a pool, and a crafting check that accepts the picks whose item indices sum to a residue.
     */
    record Case(List<Optional<Set<Item>>> cells, List<ItemStack> pool, int residue) {
    }

    static Case randomCase(Random random) {
        int cellCount = 1 + random.nextInt(4);
        List<Optional<Set<Item>>> cells = new ArrayList<>();
        for (int cell = 0; cell < cellCount; cell++) {
            if (random.nextInt(6) == 0) {
                cells.add(Optional.empty());
                continue;
            }
            Set<Item> accepted = new LinkedHashSet<>();
            int kinds = 1 + random.nextInt(3);
            while (accepted.size() < kinds) {
                accepted.add(KINDS.get(random.nextInt(KINDS.size())));
            }
            cells.add(Optional.of(accepted));
        }
        List<ItemStack> pool = new ArrayList<>();
        int stacks = 1 + random.nextInt(5);
        for (int index = 0; index < stacks; index++) {
            pool.add(new ItemStack(KINDS.get(random.nextInt(KINDS.size())), 1 + random.nextInt(2)));
        }
        List<Integer> reachable = reachableResidues(cells, pool);
        int residue = reachable.isEmpty() || random.nextInt(4) == 0 ? random.nextInt(3) : reachable.get(random.nextInt(reachable.size()));
        return new Case(cells, pool, residue);
    }

    /**
     * The residues that one pick per filled cell can reach from the pool, ignoring counts. Choosing one of them makes most cases craft.
     */
    static List<Integer> reachableResidues(List<Optional<Set<Item>>> cells, List<ItemStack> pool) {
        Set<Integer> sums = new TreeSet<>(List.of(0));
        for (Optional<Set<Item>> cell : cells) {
            if (cell.isEmpty()) {
                continue;
            }
            Set<Integer> next = new TreeSet<>();
            for (int sum : sums) {
                for (ItemStack stack : pool) {
                    if (cell.get().contains(stack.getItem())) {
                        next.add((sum + KINDS.indexOf(stack.getItem())) % 3);
                    }
                }
            }
            if (next.isEmpty()) {
                return List.of();
            }
            sums = next;
        }
        return List.copyOf(sums);
    }

    /**
     * The crafting check the case uses: the picks, one per cell in cell order with empty for empty cells, make a torch when their item indices sum to
     * the residue modulo three.
     */
    static Optional<List<ItemStack>> check(List<ItemStack> picks, int residue) {
        int sum = 0;
        for (ItemStack pick : picks) {
            if (!pick.isEmpty()) {
                sum += KINDS.indexOf(pick.getItem());
            }
        }
        return sum % 3 == residue ? Optional.of(List.of(new ItemStack(Items.TORCH))) : Optional.empty();
    }

    /**
     * Single-step plans agree with {@link CraftPlanner#pick} on random cases: the crafting planner finds a craft exactly when the production planner
     * completes the one-step plan from the same pool.
     */
    public static void craftingMatchesCraftPlanner(GameTestHelper helper) {
        int agreements = 0;
        int feasible = 0;
        int firstMismatch = -1;
        for (int seed = 0; seed < 1000; seed++) {
            Case value = randomCase(new Random(seed));
            List<Optional<Predicate<ItemStack>>> predicates = new ArrayList<>();
            List<Cell> cells = new ArrayList<>();
            List<Integer> slots = new ArrayList<>();
            for (int cell = 0; cell < value.cells().size(); cell++) {
                Optional<Set<Item>> accepted = value.cells().get(cell);
                predicates.add(accepted.map(items -> stack -> items.contains(stack.getItem())));
                if (accepted.isPresent()) {
                    Item example = accepted.get().iterator().next();
                    cells.add(new Cell(stack -> accepted.get().contains(stack.getItem()), List.of(new ItemStack(example)), 1, null));
                    slots.add(cell);
                }
            }

            CraftPlanner.Crafting crafting = picks -> check(picks, value.residue());
            boolean single = CraftPlanner.pick(new ArrayList<>(copy(value.pool())), predicates, crafting).isPresent();

            int size = value.cells().size();
            Method method = new Method("torch", false, cells, List.of(new ItemStack(Items.TORCH)), picked -> {
                List<ItemStack> full = new ArrayList<>();
                for (int cell = 0; cell < size; cell++) {
                    full.add(ItemStack.EMPTY);
                }
                for (int index = 0; index < slots.size(); index++) {
                    full.set(slots.get(index), picked.get(index));
                }
                return check(full, value.residue());
            });
            ProductionPlan plan = ProductionPlanner.plan(value.pool(), List.of(method), new ItemStack(Items.TORCH), 1, 1,
                    ProductionLimits.DEFAULT_WORK).plan();
            boolean planned = plan.outcome() == ProductionPlan.Outcome.COMPLETE;

            if (single) {
                feasible++;
            }
            if (single == planned) {
                agreements++;
            } else if (firstMismatch < 0) {
                firstMismatch = seed;
            }
        }
        helper.assertTrue(firstMismatch < 0, "The planner and the crafting planner agree on every one-step case: " + agreements
                + " agree, " + feasible + " crafts are feasible, first disagreement at seed " + firstMismatch);
        helper.assertTrue(feasible >= 100, "Enough one-step cases craft, got " + feasible);
        helper.succeed();
    }

    private static List<ItemStack> copy(List<ItemStack> pool) {
        List<ItemStack> copy = new ArrayList<>();
        for (ItemStack stack : pool) {
            copy.add(stack.copy());
        }
        return copy;
    }

    /**
     * A cake takes one bucket of milk or water. Milk leaves an empty bucket behind, water leaves nothing, and the cell's own rule says a bucket for
     * either. With water in stock the cake leaves no bucket; with milk it leaves one.
     */
    public static void productionRemaindersFollowThePick(GameTestHelper helper) {
        Method cake = new Method("cake", false,
                List.of(new Cell(stack -> stack.getItem() == Items.MILK_BUCKET || stack.getItem() == Items.WATER_BUCKET,
                        List.of(new ItemStack(Items.MILK_BUCKET)), 1, stack -> new ItemStack(Items.BUCKET))),
                List.of(new ItemStack(Items.CAKE)),
                picks -> picks.get(0).getItem() == Items.MILK_BUCKET
                        ? Optional.of(List.of(new ItemStack(Items.CAKE), new ItemStack(Items.BUCKET)))
                        : Optional.of(List.of(new ItemStack(Items.CAKE))));

        ProductionPlan water = ProductionPlanner.plan(List.of(new ItemStack(Items.WATER_BUCKET)), List.of(cake), new ItemStack(Items.CAKE), 1, 1,
                ProductionLimits.DEFAULT_WORK).plan();
        helper.assertTrue(water.outcome() == ProductionPlan.Outcome.COMPLETE, "A water bucket makes the cake, got " + water.outcome());
        helper.assertTrue(water.surplus().isEmpty(), "Water leaves no bucket behind, got " + water.surplus());

        ProductionPlan milk = ProductionPlanner.plan(List.of(new ItemStack(Items.MILK_BUCKET)), List.of(cake), new ItemStack(Items.CAKE), 1, 1,
                ProductionLimits.DEFAULT_WORK).plan();
        helper.assertTrue(milk.outcome() == ProductionPlan.Outcome.COMPLETE, "A milk bucket makes the cake, got " + milk.outcome());
        helper.assertTrue(milk.surplus().size() == 1 && milk.surplus().get(0).item().getItem() == Items.BUCKET,
                "Milk leaves a bucket behind, got " + milk.surplus());
        helper.succeed();
    }
}
