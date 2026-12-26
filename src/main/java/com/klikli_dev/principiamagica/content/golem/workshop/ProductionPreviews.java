// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.board.PlanPreview;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Amount;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Method;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionLimits;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlan;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlanner;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Step;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * What the order board shows of an order's production before it is placed. It plans as {@link Productions#tryStart} does, with the same bounds on
 * the planner's work, and changes nothing: no silo is owned, no item reserved, no production saved.
 */
public final class ProductionPreviews {

    private ProductionPreviews() {
    }

    /**
     * @param level    the level the workshop is saved in
     * @param workshop the workshop
     * @param item     the item asked for
     * @param amount   the amount the order would have, in whole crafts
     * @return the plan of the order; empty when the golems make it in one step, or productions are off for the workshop. A workshop without a silo or
     * without a work mat gets only the hint that both would let the golems make it, when a two step plan is complete.
     */
    public static Optional<PlanPreview> of(ServerLevel level, Workshop workshop, ItemStack item, int amount) {
        if (!Productions.enabledFor(workshop.id()) || !Productions.ownedBy(level, Optional.of(workshop))) {
            return Optional.empty();
        }

        Optional<UUID> storage = WorkshopBoards.liveStorage(level, workshop);
        List<GolemEntity> golems = OrderAccounting.craftingGolems(level, workshop);
        if (storage.isEmpty() || golems.isEmpty()) {
            return Optional.empty();
        }

        List<ItemStack> stock = Productions.stockOf(level, storage.get(), item);
        if (Productions.coveredInOneStep(level, golems, stock, item, amount)) {
            return Optional.empty();
        }

        List<Method> methods = WorkshopProductions.methodsOf(level, workshop);
        boolean parts = linked(workshop, PartKind.SILO) && linked(workshop, PartKind.MAT);
        ProductionPlan plan = plan(stock, methods, item, amount, parts ? Productions.depthOf(level, workshop) : Productions.DEPTH);
        if (!parts) {
            return plan.outcome() == ProductionPlan.Outcome.COMPLETE ? Optional.of(PlanPreview.needsParts()) : Optional.empty();
        }

        List<BlockPos> silos = Productions.loadedSilos(level, workshop);
        int free = Productions.freeSpaces(level, silos).stream().mapToInt(Productions.Space::free).sum();

        return Optional.of(switch (plan.outcome()) {
            case TOO_LARGE -> shown(PlanPreview.Blocker.TOO_LARGE, plan, stock, free, item, amount);
            case MISSING -> missing(level, workshop, stock, methods, plan, item, amount, free);
            case COMPLETE -> shown(blockerOf(level, workshop, plan, silos), plan, stock, free, item, amount);
        });
    }

    private static ProductionPlan plan(List<ItemStack> stock, List<Method> methods, ItemStack item, int amount, int depth) {
        return ProductionPlanner.plan(stock, methods, item, amount, depth, ProductionLimits.DEFAULT_WORK).plan();
    }

    private static boolean linked(Workshop workshop, PartKind kind) {
        return workshop.parts().stream().anyMatch(part -> part.kind() == kind);
    }

    /**
     * Why a complete plan would not start now, in the order a player would fix it.
     */
    private static PlanPreview.Blocker blockerOf(ServerLevel level, Workshop workshop, ProductionPlan plan, List<BlockPos> silos) {
        if (silos.isEmpty()) {
            return PlanPreview.Blocker.NO_SILO;
        }
        if (plan.steps().stream().anyMatch(step -> !step.machine())
                && workshop.parts().stream().noneMatch(part -> part.kind() == PartKind.MAT && level.isLoaded(part.pos()))) {
            return PlanPreview.Blocker.NO_MAT;
        }
        if (Productions.collectingIn(level, workshop.id()) >= Productions.placesOf(level, workshop) || !Workshops.of(level).hasRoomForProduction()) {
            return PlanPreview.Blocker.NO_PLACE;
        }
        if (Productions.chooseSilos(Productions.freeSpaces(level, silos), plan.silo()).isEmpty()) {
            return PlanPreview.Blocker.SILO_SPACE;
        }
        return PlanPreview.Blocker.NONE;
    }

    /**
     * The preview of an order whose plan is missing items. To show the steps anyway, the missing items are added to the stock and the order is planned
     * again; what that plan takes beyond the real stock is what is missing. That is more exact than the first plan's list, which counts each cell of
     * a recipe on its own. A plan that only lacks a marked machine is shown with one.
     */
    private static PlanPreview missing(ServerLevel level, Workshop workshop, List<ItemStack> stock, List<Method> methods, ProductionPlan plan,
                                       ItemStack item, int amount, int free) {
        int depth = Productions.depthOf(level, workshop);
        Optional<List<Method>> every = WorkshopProductions.methodsWithEveryMachine(level, workshop);
        if (every.isPresent()) {
            ProductionPlan marked = plan(stock, every.get(), item, amount, depth);
            if (marked.outcome() == ProductionPlan.Outcome.COMPLETE) {
                return shown(PlanPreview.Blocker.NO_MACHINE, marked, stock, free, item, amount);
            }
        }

        List<ItemStack> augmented = new ArrayList<>(stock);
        for (Amount lacking : plan.missing()) {
            augmented.add(lacking.item().copyWithCount(lacking.count()));
        }
        ProductionPlan completed = plan(augmented, methods, item, amount, depth);
        if (completed.outcome() == ProductionPlan.Outcome.COMPLETE) {
            return shown(PlanPreview.Blocker.MISSING, completed, stock, free, item, amount);
        }

        // No tree can be built from here: the item, and what it lacks
        List<PlanPreview.Node> tree = new ArrayList<>();
        tree.add(new PlanPreview.Node(0, item.copyWithCount(1), amount, PlanPreview.How.HAND));
        for (Amount lacking : plan.missing()) {
            tree.add(new PlanPreview.Node(1, lacking.item().copyWithCount(1), lacking.count(), PlanPreview.How.MISSING));
        }
        return new PlanPreview(PlanPreview.Blocker.MISSING, 0, 0, 0, free, List.of(), List.of(), entries(plan.missing()),
                List.copyOf(tree.subList(0, Math.min(tree.size(), PlanPreview.MAX_NODES))), tree.size() > PlanPreview.MAX_NODES);
    }

    /**
     * @param plan  a complete plan, or one that is too large and holds nothing
     * @param stock what the storage holds; what the plan takes beyond it is missing
     */
    private static PlanPreview shown(PlanPreview.Blocker blocker, ProductionPlan plan, List<ItemStack> stock, int free, ItemStack item, int amount) {
        List<Amount> fromStock = new ArrayList<>();
        List<Amount> lacking = new ArrayList<>();
        for (Amount raw : plan.raw()) {
            int held = Math.min(raw.count(), countOf(stock, raw.item()));
            if (held > 0) {
                fromStock.add(new Amount(raw.item(), held));
            }
            if (raw.count() > held) {
                lacking.add(new Amount(raw.item(), raw.count() - held));
            }
        }

        List<PlanPreview.Make> make = new ArrayList<>();
        for (int index = 0; index < plan.steps().size() - 1; index++) {
            Step step = plan.steps().get(index);
            Amount result = step.produces().getFirst();
            add(make, result.item(), result.count(), step.machine());
        }

        Tree tree = new Tree(plan, fromStock);
        if (!plan.steps().isEmpty()) {
            int last = plan.steps().size() - 1;
            tree.node(0, item, amount, plan.steps().get(last).machine() ? PlanPreview.How.MACHINE : PlanPreview.How.HAND);
            tree.inputs(List.of(last), 1);
        }

        // Steps as the player sees them: the planner may split one item over several
        int steps = plan.steps().isEmpty() ? 0 : make.size() + 1;
        return new PlanPreview(blocker, plan.crafts(), steps, plan.silo(), free, entries(fromStock),
                List.copyOf(make.subList(0, Math.min(make.size(), PlanPreview.MAX_ITEMS))), entries(lacking), List.copyOf(tree.nodes), tree.cut);
    }

    private static void add(List<PlanPreview.Make> make, ItemStack item, int count, boolean machine) {
        for (int index = 0; index < make.size(); index++) {
            PlanPreview.Make found = make.get(index);
            if (found.machine() == machine && ItemStack.isSameItemSameComponents(found.stack(), item)) {
                make.set(index, new PlanPreview.Make(found.stack(), found.count() + count, machine));
                return;
            }
        }
        make.add(new PlanPreview.Make(item.copyWithCount(1), count, machine));
    }

    private static List<PlanPreview.Entry> entries(List<Amount> amounts) {
        return amounts.stream().limit(PlanPreview.MAX_ITEMS)
                .map(amount -> new PlanPreview.Entry(amount.item().copyWithCount(1), amount.count()))
                .toList();
    }

    private static int countOf(List<ItemStack> stacks, ItemStack item) {
        int count = 0;
        for (ItemStack stack : stacks) {
            if (ItemStack.isSameItemSameComponents(stack, item)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    /**
     * The rows of a plan, from the item of the order down. The inputs of a row are one row per item and source, over all the steps that make the row's
     * item. A step's inputs are listed under the first row that takes from it, so a step that several others use is not repeated. What the storage
     * holds is handed out to the rows in their order; the rest of an input is missing.
     */
    private static final class Tree {
        private final ProductionPlan plan;
        private final List<PlanPreview.Node> nodes = new ArrayList<>();
        private final List<Left> stock = new ArrayList<>();
        private final List<List<Left>> made = new ArrayList<>();
        private final Set<Integer> listed = new HashSet<>();
        private boolean cut;

        private Tree(ProductionPlan plan, List<Amount> fromStock) {
            this.plan = plan;
            fromStock.forEach(amount -> this.stock.add(new Left(amount)));
            for (Step step : plan.steps()) {
                this.made.add(step.produces().stream().map(Left::new).toList());
            }
        }

        private void node(int indent, ItemStack item, int count, PlanPreview.How how) {
            if (this.nodes.size() >= PlanPreview.MAX_NODES) {
                this.cut = true;
                return;
            }
            this.nodes.add(new PlanPreview.Node(indent, item.copyWithCount(1), count, how));
        }

        private void inputs(List<Integer> steps, int indent) {
            List<Input> inputs = new ArrayList<>();
            for (int index : steps) {
                if (!this.listed.add(index)) {
                    continue;
                }
                Step step = this.plan.steps().get(index);
                for (Amount consumed : step.consumes()) {
                    int rest = consumed.count();
                    for (int before : step.after()) {
                        int taken = Left.take(this.made.get(before), consumed.item(), rest);
                        if (taken > 0) {
                            rest -= taken;
                            PlanPreview.How how = this.plan.steps().get(before).machine() ? PlanPreview.How.MACHINE : PlanPreview.How.HAND;
                            Input.add(inputs, consumed.item(), taken, how).from.add(before);
                        }
                    }
                    if (rest > 0) {
                        int held = Left.take(this.stock, consumed.item(), rest);
                        if (held > 0) {
                            Input.add(inputs, consumed.item(), held, PlanPreview.How.STOCK);
                        }
                        if (rest > held) {
                            Input.add(inputs, consumed.item(), rest - held, PlanPreview.How.MISSING);
                        }
                    }
                }
            }

            for (Input input : inputs) {
                this.node(indent, input.item, input.count, input.how);
                if (this.cut) {
                    return;
                }
                this.inputs(input.from, indent + 1);
            }
        }
    }

    /**
     * One input row of the tree, and the steps it is made by.
     */
    private static final class Input {
        private final ItemStack item;
        private final PlanPreview.How how;
        private final List<Integer> from = new ArrayList<>();
        private int count;

        private Input(ItemStack item, PlanPreview.How how) {
            this.item = item;
            this.how = how;
        }

        private static Input add(List<Input> inputs, ItemStack item, int count, PlanPreview.How how) {
            for (Input input : inputs) {
                if (input.how == how && ItemStack.isSameItemSameComponents(input.item, item)) {
                    input.count += count;
                    return input;
                }
            }
            Input input = new Input(item, how);
            input.count = count;
            inputs.add(input);
            return input;
        }
    }

    /**
     * What is left of an item to hand out.
     */
    private static final class Left {
        private final ItemStack item;
        private int count;

        private Left(Amount amount) {
            this.item = amount.item();
            this.count = amount.count();
        }

        private static int take(List<Left> from, ItemStack item, int wanted) {
            for (Left left : from) {
                if (left.count > 0 && ItemStack.isSameItemSameComponents(left.item, item)) {
                    int taken = Math.min(wanted, left.count);
                    left.count -= taken;
                    return taken;
                }
            }
            return 0;
        }
    }
}
