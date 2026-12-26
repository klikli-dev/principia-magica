// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.production.Amount;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Cell;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Method;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionLimits;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlan;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlanner;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Step;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;

/**
 * The property of the planner, on random recipe sets and stocks from fixed seeds: every complete plan is valid, and an independent simulator runs its
 * steps in random order, a few at a time, and finds no input short, the balance right, the target reached, the silo within its bound and no raw item
 * more than the stock holds. A missing plan names what it lacks, and the planner is deterministic on every case.
 */
public final class ProductionPropertyGameTests {

    /**
     * The number of random cases, each with its own seed.
     */
    private static final int CASES = 1500;

    /**
     * The schedules each complete plan is replayed with.
     */
    private static final int SCHEDULES = 3;

    /**
     * How many steps the simulator runs at once.
     */
    private static final int PARALLEL = 3;

    private static final List<Item> POOL = List.of(Items.STICK, Items.OAK_PLANKS, Items.OAK_LOG, Items.SPRUCE_PLANKS, Items.SPRUCE_LOG, Items.COAL,
            Items.TORCH, Items.IRON_INGOT, Items.IRON_BLOCK, Items.RAW_IRON, Items.MILK_BUCKET, Items.BUCKET, Items.EGG, Items.SUGAR);

    private ProductionPropertyGameTests() {
    }

    /**
     * One random case: the recipes in priority order, the stock, and the request.
     */
    record Case(List<Method> methods, List<ItemStack> stock, Item target, int amount, int depth) {
    }

    static Case randomCase(Random random) {
        List<Method> methods = new ArrayList<>();
        int methodCount = 1 + random.nextInt(6);
        for (int index = 0; index < methodCount; index++) {
            Item result = POOL.get(random.nextInt(POOL.size()));
            int perCraft = 1 + random.nextInt(4);
            List<Cell> cells = new ArrayList<>();
            int cellCount = random.nextInt(4);
            for (int cell = 0; cell < cellCount; cell++) {
                int optionCount = 1 + random.nextInt(3);
                Set<Item> options = new LinkedHashSet<>();
                while (options.size() < optionCount) {
                    options.add(POOL.get(random.nextInt(POOL.size())));
                }
                List<Item> ordered = List.copyOf(options);
                Set<Item> accepted = new LinkedHashSet<>(ordered);
                if (random.nextInt(4) == 0) {
                    accepted.add(POOL.get(random.nextInt(POOL.size())));
                }
                Function<ItemStack, ItemStack> remainder = null;
                if (ordered.contains(Items.MILK_BUCKET) && random.nextBoolean()) {
                    remainder = stack -> stack.getItem() == Items.MILK_BUCKET ? new ItemStack(Items.BUCKET) : ItemStack.EMPTY;
                }
                cells.add(new Cell(stack -> accepted.contains(stack.getItem()), ordered.stream().map(ItemStack::new).toList(), 1 + random.nextInt(2),
                        remainder));
            }
            List<ItemStack> outputs = new ArrayList<>();
            outputs.add(new ItemStack(result, perCraft));
            if (random.nextInt(5) == 0) {
                outputs.add(new ItemStack(POOL.get(random.nextInt(POOL.size()))));
            }
            methods.add(new Method("m" + index, random.nextInt(5) == 0, cells, outputs));
        }

        List<ItemStack> stock = new ArrayList<>();
        int kinds = 1 + random.nextInt(7);
        for (int kind = 0; kind < kinds; kind++) {
            stock.add(new ItemStack(POOL.get(random.nextInt(POOL.size())), 1 + random.nextInt(12)));
        }
        return new Case(methods, stock, POOL.get(random.nextInt(POOL.size())), 1 + random.nextInt(8), 1 + random.nextInt(4));
    }

    /**
     * A ledger of exact items: the silo of the simulator, counted per item.
     */
    static final class Ledger {
        private final List<ItemStack> keys = new ArrayList<>();
        private final List<Long> counts = new ArrayList<>();

        void add(ItemStack item, long delta) {
            for (int index = 0; index < this.keys.size(); index++) {
                if (ItemStack.isSameItemSameComponents(this.keys.get(index), item)) {
                    this.counts.set(index, this.counts.get(index) + delta);
                    return;
                }
            }
            this.keys.add(item.copyWithCount(1));
            this.counts.add(delta);
        }

        long count(ItemStack item) {
            for (int index = 0; index < this.keys.size(); index++) {
                if (ItemStack.isSameItemSameComponents(this.keys.get(index), item)) {
                    return this.counts.get(index);
                }
            }
            return 0;
        }

        long total() {
            long total = 0;
            for (long count : this.counts) {
                total += count;
            }
            return total;
        }
    }

    static long stockOf(List<ItemStack> stock, ItemStack item) {
        long total = 0;
        for (ItemStack stack : stock) {
            if (ItemStack.isSameItemSameComponents(stack, item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    /**
     * Replays the plan: steps start when every step they depend on has finished, take their inputs from the silo, and put their outputs in when they
     * finish. Up to {@link #PARALLEL} run at once, and which one starts or finishes is random.
     *
     * @return what is wrong with the replay, or null if every rule holds
     */
    static String simulate(ProductionPlan plan, List<ItemStack> stock, Random random) {
        for (Amount raw : plan.raw()) {
            if (stockOf(stock, raw.item()) < raw.count()) {
                return "The plan takes " + raw.count() + " of " + raw.item() + " but the stock holds " + stockOf(stock, raw.item());
            }
        }

        Ledger silo = new Ledger();
        for (Amount raw : plan.raw()) {
            silo.add(raw.item(), raw.count());
        }
        long peak = silo.total();

        List<Step> steps = plan.steps();
        boolean[] started = new boolean[steps.size()];
        boolean[] finished = new boolean[steps.size()];
        List<Integer> running = new ArrayList<>();
        int done = 0;
        while (done < steps.size()) {
            List<Integer> ready = new ArrayList<>();
            for (int index = 0; index < steps.size(); index++) {
                if (!started[index] && dependenciesFinished(steps.get(index), finished)) {
                    ready.add(index);
                }
            }

            if (!ready.isEmpty() && running.size() < PARALLEL && (running.isEmpty() || random.nextBoolean())) {
                int index = ready.get(random.nextInt(ready.size()));
                for (Amount consumed : steps.get(index).consumes()) {
                    if (silo.count(consumed.item()) < consumed.count()) {
                        return "Step " + index + " takes " + consumed.count() + " of " + consumed.item() + " but the silo holds " + silo.count(consumed.item());
                    }
                    silo.add(consumed.item(), -consumed.count());
                }
                started[index] = true;
                running.add(index);
            } else if (!running.isEmpty()) {
                int index = running.remove(random.nextInt(running.size()));
                for (Amount produced : steps.get(index).produces()) {
                    silo.add(produced.item(), produced.count());
                }
                finished[index] = true;
                done++;
                peak = Math.max(peak, silo.total());
            } else {
                return "No step can run: the order of the steps is not valid";
            }
        }

        long surplusTotal = 0;
        for (Amount left : plan.surplus()) {
            surplusTotal += left.count();
            long expected = left.count() + (ItemStack.isSameItemSameComponents(left.item(), new ItemStack(plan.target().getItem())) ? plan.amount() : 0);
            if (silo.count(left.item()) != expected) {
                return "The silo holds " + silo.count(left.item()) + " of " + left.item() + " at the end, the plan leaves " + expected;
            }
        }
        if (silo.count(plan.target()) < plan.amount()) {
            return "The target is short: " + silo.count(plan.target()) + " of " + plan.amount();
        }
        if (silo.total() != surplusTotal + plan.amount()) {
            return "The silo holds " + silo.total() + " at the end, the plan leaves " + (surplusTotal + plan.amount());
        }
        if (peak > plan.silo()) {
            return "The silo peaks at " + peak + ", the plan bounds it at " + plan.silo();
        }
        return null;
    }

    private static boolean dependenciesFinished(Step step, boolean[] finished) {
        for (int dependency : step.after()) {
            if (!finished[dependency]) {
                return false;
            }
        }
        return true;
    }

    /**
     * The main property: over random cases, every complete plan replays correctly, every missing plan is valid and names its items, and the planner
     * repeats its answer.
     */
    public static void randomPlansHoldTheirRules(GameTestHelper helper) {
        int complete = 0;
        int missing = 0;
        int tooLarge = 0;
        for (int seed = 0; seed < CASES; seed++) {
            Case value = randomCase(new Random(seed));
            ProductionPlanner.Result result = ProductionPlanner.plan(value.stock(), value.methods(), new ItemStack(value.target()), value.amount(),
                    value.depth(), ProductionLimits.DEFAULT_WORK);
            ProductionPlan plan = result.plan();

            ProductionPlan again = ProductionPlanner.plan(value.stock(), value.methods(), new ItemStack(value.target()), value.amount(), value.depth(),
                    ProductionLimits.DEFAULT_WORK).plan();
            Tag first = ProductionPlan.CODEC.encodeStart(NbtOps.INSTANCE, plan).getOrThrow();
            Tag second = ProductionPlan.CODEC.encodeStart(NbtOps.INSTANCE, again).getOrThrow();
            helper.assertTrue(first.equals(second), "Seed " + seed + ": the same input gives the same plan");

            helper.assertTrue(plan.problem().isEmpty(), "Seed " + seed + ": the plan keeps its rules: " + plan.problem().orElse(""));
            switch (plan.outcome()) {
                case COMPLETE -> {
                    complete++;
                    for (int schedule = 0; schedule < SCHEDULES; schedule++) {
                        String failure = simulate(plan, value.stock(), new Random(seed * 31L + schedule));
                        helper.assertTrue(failure == null, "Seed " + seed + ", schedule " + schedule + ": " + failure);
                    }
                    ProductionPlan back = ProductionPlan.CODEC.parse(NbtOps.INSTANCE, first).getOrThrow();
                    helper.assertTrue(back.problem().isEmpty(), "Seed " + seed + ": the saved plan loads");
                }
                case MISSING -> {
                    missing++;
                    helper.assertTrue(!plan.missing().isEmpty() && plan.steps().isEmpty(), "Seed " + seed + ": a missing plan names its items and holds no steps");
                }
                case TOO_LARGE -> tooLarge++;
            }
            helper.assertTrue(result.work() <= ProductionLimits.DEFAULT_WORK, "Seed " + seed + ": the work stays within its bound");
        }
        helper.assertTrue(complete >= 100, "Enough cases are complete to test the rules, got " + complete + " of " + CASES);
        helper.assertTrue(missing > 0 && tooLarge < CASES / 4, "The cases cover missing plans, got " + missing + " missing and " + tooLarge + " too large");
        helper.succeed();
    }
}
