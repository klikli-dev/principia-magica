// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.production;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A plan for making an amount of one item from the stock of a workshop: which items to take from the stock, which steps to run in which order, and
 * what is left over. Planned by {@link ProductionPlanner}; saved with the order later, so it is checked when it is loaded, see {@link #problem}.
 * <p>
 * A complete plan delivers {@link #amount} of the target. The balance holds for every exact item: what the stock gives plus what the steps make,
 * minus what the steps take, is what is left over, plus the amount of the target that is delivered.
 * <p>
 * The steps are in a valid order: every step comes after the steps it depends on. The {@link #silo} is the room the plan needs, see
 * {@link ProductionPlanner}.
 *
 * @param outcome  whether the plan is complete, missing items, or too large
 * @param target   the item, a stack of one
 * @param amount   how many of the target the plan delivers
 * @param depth    the deepest step of the plan, at most {@link ProductionLimits#MAX_DEPTH}; zero for a plan that is not complete
 * @param crafts   how many crafts the steps run, all together
 * @param silo     the silo space the plan needs: the raw items, and the most the steps add beyond what they take, see {@link ProductionPlanner}
 * @param raw      what the plan takes from the stock, per exact item
 * @param steps    the steps, in a valid order
 * @param missing  what is neither in stock nor craftable, per exact item, for a plan that is missing items
 * @param surplus  what is left over at the end, per exact item, without the delivered amount of the target
 */
public record ProductionPlan(Outcome outcome, ItemStack target, int amount, int depth, int crafts, int silo, List<Amount> raw, List<Step> steps,
                             List<Amount> missing, List<Amount> surplus) {

    /**
     * Whether the plan can be run.
     */
    public enum Outcome implements StringRepresentable {
        /**
         * Every item is in stock or can be made within the depth: the plan delivers the amount.
         */
        COMPLETE("complete"),
        /**
         * Some items are neither in stock nor craftable: the plan names them.
         */
        MISSING("missing"),
        /**
         * The plan reached a bound of {@link ProductionLimits}, or the search spent its work: no plan is given.
         */
        TOO_LARGE("too_large");

        public static final Codec<Outcome> CODEC = StringRepresentable.fromEnum(Outcome::values);

        private final String name;

        Outcome(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }
    }

    /**
     * The compact view of a plan, for the client: the numbers a board shows, without the steps.
     *
     * @param outcome the outcome of the plan
     * @param target  the item
     * @param amount  how many of the target the plan delivers
     * @param depth   the depth the plan uses
     * @param crafts  how many crafts the steps run
     * @param steps   how many steps the plan has
     * @param silo    the silo space the plan needs
     * @param raw     how many items the plan takes from the stock, all kinds together
     * @param missing how many items are missing, all kinds together
     */
    public record Summary(Outcome outcome, ItemStack target, int amount, int depth, int crafts, int steps, int silo, int raw, int missing) {

        public static final Codec<Summary> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Outcome.CODEC.fieldOf("outcome").forGetter(Summary::outcome),
                ItemStack.CODEC.fieldOf("target").forGetter(Summary::target),
                Codec.intRange(0, ProductionLimits.MAX_AMOUNT).fieldOf("amount").forGetter(Summary::amount),
                Codec.intRange(0, ProductionLimits.MAX_DEPTH).fieldOf("depth").forGetter(Summary::depth),
                Codec.intRange(0, ProductionLimits.MAX_CRAFTS).fieldOf("crafts").forGetter(Summary::crafts),
                Codec.intRange(0, ProductionLimits.MAX_STEPS).fieldOf("steps").forGetter(Summary::steps),
                Codec.intRange(0, ProductionLimits.MAX_SILO).fieldOf("silo").forGetter(Summary::silo),
                Codec.intRange(0, Integer.MAX_VALUE).fieldOf("raw").forGetter(Summary::raw),
                Codec.intRange(0, Integer.MAX_VALUE).fieldOf("missing").forGetter(Summary::missing)
        ).apply(instance, Summary::new));
    }

    public static final Codec<ProductionPlan> CODEC = RecordCodecBuilder.<ProductionPlan>create(instance -> instance.group(
            Outcome.CODEC.fieldOf("outcome").forGetter(ProductionPlan::outcome),
            ItemStack.CODEC.fieldOf("target").forGetter(ProductionPlan::target),
            Codec.intRange(0, ProductionLimits.MAX_AMOUNT).fieldOf("amount").forGetter(ProductionPlan::amount),
            Codec.intRange(0, ProductionLimits.MAX_DEPTH).fieldOf("depth").forGetter(ProductionPlan::depth),
            Codec.intRange(0, ProductionLimits.MAX_CRAFTS).fieldOf("crafts").forGetter(ProductionPlan::crafts),
            Codec.intRange(0, ProductionLimits.MAX_SILO).fieldOf("silo").forGetter(ProductionPlan::silo),
            ProductionCodecs.bounded(Amount.CODEC, ProductionLimits.MAX_KINDS).fieldOf("raw").forGetter(ProductionPlan::raw),
            ProductionCodecs.bounded(Step.CODEC, ProductionLimits.MAX_STEPS).fieldOf("steps").forGetter(ProductionPlan::steps),
            ProductionCodecs.bounded(Amount.CODEC, ProductionLimits.MAX_KINDS).fieldOf("missing").forGetter(ProductionPlan::missing),
            ProductionCodecs.bounded(Amount.CODEC, ProductionLimits.MAX_KINDS).fieldOf("surplus").forGetter(ProductionPlan::surplus)
    ).apply(instance, ProductionPlan::new)).comapFlatMap(
            plan -> {
                Optional<String> problem = plan.problem();
                return problem.isPresent() ? DataResult.error(problem::get) : DataResult.success(plan);
            },
            plan -> plan);

    public ProductionPlan {
        target = target == null || target.isEmpty() ? ItemStack.EMPTY : target.copyWithCount(1);
        raw = List.copyOf(raw == null ? List.of() : raw);
        steps = List.copyOf(steps == null ? List.of() : steps);
        missing = List.copyOf(missing == null ? List.of() : missing);
        surplus = List.copyOf(surplus == null ? List.of() : surplus);
    }

    /**
     * @return the compact view of the plan, see {@link Summary}
     */
    public Summary summary() {
        return new Summary(this.outcome, this.target, this.amount, this.depth, this.crafts, this.steps.size(), this.silo, total(this.raw),
                total(this.missing));
    }

    /**
     * @return what is wrong with the plan, or empty if the plan keeps every rule the planner keeps: the bounds, the depth, the order of the steps, the
     * balance of every item and the silo space. A plan that fails this is not used; a saved one that fails it is dropped alone.
     */
    public Optional<String> problem() {
        if (this.target.isEmpty()) {
            return Optional.of("a plan names no target");
        }
        if (this.amount < 0 || this.amount > ProductionLimits.MAX_AMOUNT) {
            return Optional.of("a plan delivers 0 to " + ProductionLimits.MAX_AMOUNT + " items");
        }
        if (this.raw.size() > ProductionLimits.MAX_KINDS || this.missing.size() > ProductionLimits.MAX_KINDS
                || this.surplus.size() > ProductionLimits.MAX_KINDS || this.steps.size() > ProductionLimits.MAX_STEPS) {
            return Optional.of("a plan is larger than its bounds");
        }
        return switch (this.outcome) {
            case MISSING -> this.missing.isEmpty() ? Optional.of("a plan that is missing items names them")
                    : this.holdsNothingElse() ? Optional.empty() : Optional.of("a missing plan holds no steps");
            case TOO_LARGE -> this.missing.isEmpty() && this.holdsNothingElse() && this.amount >= 0 && this.depth == 0 && this.crafts == 0
                    && this.silo == 0 && this.steps.isEmpty() ? Optional.empty() : Optional.of("a too large plan holds nothing");
            case COMPLETE -> this.completeProblem();
        };
    }

    private boolean holdsNothingElse() {
        return this.steps.isEmpty() && this.raw.isEmpty() && this.surplus.isEmpty() && this.depth == 0 && this.crafts == 0 && this.silo == 0;
    }

    private Optional<String> completeProblem() {
        if (!this.missing.isEmpty()) {
            return Optional.of("a complete plan misses nothing");
        }
        if (this.steps.isEmpty()) {
            return this.amount == 0 && this.depth == 0 && this.crafts == 0 && this.raw.isEmpty() && this.surplus.isEmpty() && this.silo == 0
                    ? Optional.empty() : Optional.of("a plan without steps delivers nothing");
        }

        int deepest = 0;
        int craftSum = 0;
        Tally balance = new Tally();
        Tally produced = new Tally();
        long siloNeeded = 0;
        for (Amount raw : this.raw) {
            balance.add(raw.item(), raw.count());
            siloNeeded += raw.count();
        }
        for (int index = 0; index < this.steps.size(); index++) {
            Step step = this.steps.get(index);
            deepest = Math.max(deepest, step.level());
            craftSum += step.crafts();
            for (int dependency : step.after()) {
                if (dependency < 0 || dependency >= index) {
                    return Optional.of("a step depends on a step that does not come before it");
                }
            }

            Tally in = new Tally();
            Tally out = new Tally();
            for (Amount consumed : step.consumes()) {
                balance.add(consumed.item(), -consumed.count());
                in.add(consumed.item(), consumed.count());
            }
            for (Amount made : step.produces()) {
                balance.add(made.item(), made.count());
                out.add(made.item(), made.count());
                produced.add(made.item(), made.count());
            }
            siloNeeded += Math.max(0, out.total() - in.total());
        }
        for (Amount left : this.surplus) {
            balance.add(left.item(), -left.count());
        }
        if (this.amount > 0) {
            balance.add(this.target, -this.amount);
        }

        if (this.depth != deepest) {
            return Optional.of("the depth is not the deepest step");
        }
        if (this.crafts != craftSum || this.crafts > ProductionLimits.MAX_CRAFTS) {
            return Optional.of("the crafts are not the crafts of the steps");
        }
        if (produced.of(this.target) < this.amount) {
            return Optional.of("the plan does not make the amount of the target");
        }
        if (!balance.allZero()) {
            return Optional.of("the items of the plan do not balance");
        }
        if (siloNeeded != this.silo || this.silo > ProductionLimits.MAX_SILO) {
            return Optional.of("the silo space is not the one the steps need");
        }
        return Optional.empty();
    }

    /**
     * @return the counts of the list, summed
     */
    static int total(List<Amount> amounts) {
        int total = 0;
        for (Amount amount : amounts) {
            total += amount.count();
        }
        return total;
    }

    /**
     * Sums counts per exact item, for the balance check. Items are found by their hash and then compared by item and components, so the check takes
     * time in the number of entries.
     */
    static final class Tally {
        private final List<ItemStack> keys = new ArrayList<>();
        private final List<Long> sums = new ArrayList<>();
        private final Map<Integer, List<Integer>> byHash = new HashMap<>();

        void add(ItemStack item, long delta) {
            int hash = ItemStack.hashItemAndComponents(item);
            List<Integer> bucket = this.byHash.computeIfAbsent(hash, key -> new ArrayList<>());
            for (int index : bucket) {
                if (ItemStack.isSameItemSameComponents(this.keys.get(index), item)) {
                    this.sums.set(index, this.sums.get(index) + delta);
                    return;
                }
            }
            bucket.add(this.keys.size());
            this.keys.add(item.copyWithCount(1));
            this.sums.add(delta);
        }

        long of(ItemStack item) {
            int hash = ItemStack.hashItemAndComponents(item);
            for (int index : this.byHash.getOrDefault(hash, List.of())) {
                if (ItemStack.isSameItemSameComponents(this.keys.get(index), item)) {
                    return this.sums.get(index);
                }
            }
            return 0;
        }

        long total() {
            long total = 0;
            for (long sum : this.sums) {
                total += sum;
            }
            return total;
        }

        boolean allZero() {
            for (long sum : this.sums) {
                if (sum != 0) {
                    return false;
                }
            }
            return true;
        }
    }
}
