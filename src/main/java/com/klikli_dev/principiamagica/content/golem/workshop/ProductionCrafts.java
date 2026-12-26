// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPouch;
import com.klikli_dev.principiamagica.content.golem.workplace.WorkReservations;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Amount;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Method;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Step;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Work;
import com.klikli_dev.principiamagica.content.golem.workshop.silo.SiloBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The crafting of a production's steps by the golems: which crafts of a step are free, the claims of the golems on them, the work mats they craft at,
 * and the picks of each craft. A craft is numbered from zero in the order of {@link #crafts}; a claim takes a run of free numbers, see {@link Work}.
 * <p>
 * A step is ready when every step it takes items from is finished: then its inputs are in the silos. The claims take the nearest step to the end first,
 * within the order of the workshop's orders. A claim needs a free work mat of the workshop, held for the whole work.
 */
public final class ProductionCrafts {

    /**
     * The most crafts one claim takes: a batch that a pouch carries in its inputs and results at once, at most.
     */
    public static final int BATCH = 64;

    /**
     * The most search steps spent on the picks of one step's crafts. A step the search cannot pick within it is not made.
     */
    private static final int SEARCH_BUDGET = 20_000;

    private ProductionCrafts() {
    }

    /**
     * The picks of each craft of a step, in craft order: one stack per cell of the method, each of one item taken from the step's consumes, so that
     * the crafts take exactly the step's consumes and every craft passes the method's crafting check.
     *
     * @return the picks of the crafts, or empty if the method cannot make the step's crafts from its consumes within the search's budget
     */
    public static Optional<List<List<ItemStack>>> crafts(Method method, Step step) {
        if (method.crafting() == null || method.cells().isEmpty()) {
            return Optional.empty();
        }

        Search search = new Search(method, step);
        if (search.craft(0)) {
            return Optional.of(List.copyOf(search.crafted));
        }
        return Optional.empty();
    }

    /**
     * Depth-first search for the picks of the crafts: the consumes are the kinds left, each craft takes one kind for each cell, and the method's check
     * must pass for each craft. Kinds are tried in the order of the step's consumes.
     */
    private static final class Search {
        private final Method method;
        private final List<ItemStack> kinds = new ArrayList<>();
        private final int[] left;
        private final int crafts;
        private final List<List<ItemStack>> crafted = new ArrayList<>();
        private int budget = SEARCH_BUDGET;

        Search(Method method, Step step) {
            this.method = method;
            this.crafts = step.crafts();
            this.left = new int[step.consumes().size()];
            for (int index = 0; index < step.consumes().size(); index++) {
                Amount consumed = step.consumes().get(index);
                this.kinds.add(consumed.item().copyWithCount(1));
                this.left[index] = consumed.count();
            }
        }

        /**
         * @return whether the crafts from number {@code craft} on can take what is left, and the consumes are all taken
         */
        boolean craft(int craft) {
            if (craft == this.crafts) {
                for (int count : this.left) {
                    if (count != 0) {
                        return false;
                    }
                }
                return true;
            }
            return this.cell(craft, 0, new ItemStack[this.method.cells().size()]);
        }

        private boolean cell(int craft, int cell, ItemStack[] picks) {
            if (this.budget-- <= 0) {
                return false;
            }

            if (cell == picks.length) {
                Optional<List<ItemStack>> outputs = this.method.crafting().apply(List.of(picks));
                if (outputs.isEmpty() || outputs.get().isEmpty()) {
                    return false;
                }
                this.crafted.add(List.of(picks));
                if (this.craft(craft + 1)) {
                    return true;
                }
                this.crafted.remove(this.crafted.size() - 1);
                return false;
            }

            for (int index = 0; index < this.kinds.size(); index++) {
                ItemStack kind = this.kinds.get(index);
                if (this.left[index] == 0 || !this.method.cells().get(cell).accepts().test(kind)) {
                    continue;
                }
                this.left[index]--;
                picks[cell] = kind.copy();
                if (this.cell(craft, cell + 1, picks)) {
                    return true;
                }
                this.left[index]++;
                if (this.budget <= 0) {
                    return false;
                }
            }
            picks[cell] = ItemStack.EMPTY;
            return false;
        }
    }

    /**
     * @return whether the craft of the step is held by a work of the production, or is finished
     */
    static boolean covered(Production production, int step, int craft) {
        for (var span : production.finished()) {
            if (span.step() == step && craft >= span.start() && craft < span.end()) {
                return true;
            }
        }
        for (Work work : production.working()) {
            if (work.step() == step && craft >= work.start() && craft < work.end()) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return the first craft of the step that nothing covers, or -1 if every craft is taken or finished
     */
    static int freeCraft(Production production, int step) {
        for (int craft = 0; craft < production.craftsOf(step); craft++) {
            if (!covered(production, step, craft)) {
                return craft;
            }
        }
        return -1;
    }

    /**
     * @return how many crafts from the number on are free in a row, at most {@link #BATCH}
     */
    static int freeRun(Production production, int step, int from) {
        int run = 0;
        while (from + run < production.craftsOf(step) && run < BATCH && !covered(production, step, from + run)) {
            run++;
        }
        return run;
    }

    /**
     * @return whether the step is ready: every step its items come from is finished, and it has crafts left
     */
    static boolean ready(Production production, int step) {
        if (production.finishedOf(step) >= production.craftsOf(step)) {
            return false;
        }
        for (int dependency : production.plan().steps().get(step).after()) {
            if (production.finishedOf(dependency) < production.craftsOf(dependency)) {
                return false;
            }
        }
        return true;
    }

    /**
     * @return the ready steps of the production, the nearest to the end first (the smallest level), then in plan order
     */
    static List<Integer> readySteps(Production production) {
        List<Integer> steps = new ArrayList<>();
        for (int step = 0; step < production.plan().steps().size(); step++) {
            if (ready(production, step)) {
                steps.add(step);
            }
        }
        steps.sort(Comparator.comparingInt((Integer step) -> production.plan().steps().get(step).level()).thenComparingInt(step -> step));
        return steps;
    }

    /**
     * @return the mats of the workshop that are loaded and held by no work of any production of the workshop, the nearest to the golem first
     */
    public static Optional<BlockPos> freeMat(ServerLevel level, Workshop workshop, GolemEntity golem) {
        Set<BlockPos> held = new HashSet<>();
        for (Production production : Workshops.of(level).productions()) {
            if (production.workshop().equals(workshop.id())) {
                for (Work work : production.working()) {
                    held.add(work.mat());
                }
            }
        }
        return workshop.parts().stream()
                .filter(part -> part.kind() == PartKind.MAT && level.isLoaded(part.pos()) && !held.contains(part.pos()))
                .map(WorkshopPart::pos)
                .filter(pos -> !WorkReservations.isReservedByOther(level, pos, golem.getUUID()))
                .min(Comparator.comparingDouble(pos -> pos.distSqr(golem.blockPosition())));
    }

    /**
     * @return whether the workshop has a loaded work mat that no work of its productions holds
     */
    public static boolean anyFreeMat(ServerLevel level, Workshop workshop) {
        Set<BlockPos> held = new HashSet<>();
        for (Production production : Workshops.of(level).productions()) {
            if (production.workshop().equals(workshop.id())) {
                for (Work work : production.working()) {
                    held.add(work.mat());
                }
            }
        }
        return workshop.parts().stream()
                .anyMatch(part -> part.kind() == PartKind.MAT && level.isLoaded(part.pos()) && !held.contains(part.pos()));
    }

    /**
     * @return whether the golem holds a work of a production, so that no other behaviour takes it for other work
     */
    public static boolean working(GolemEntity golem) {
        return golem.level() instanceof ServerLevel level && working(level, golem.getUUID());
    }

    /**
     * @return whether a work of any production of the workshop belongs to the golem
     */
    public static boolean working(ServerLevel level, UUID golem) {
        for (Production production : Workshops.of(level).productions()) {
            if (production.workOf(golem).isPresent()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Claims crafts of a ready step for the golem, the first step in the order of the workshop's orders, and the nearest step to the end within it. The
     * claim takes the first free crafts, as many as a pouch carries in inputs and results at once, and a free work mat, see {@link #freeMat}.
     *
     * @return the claim, if one was made; empty if no production has a step the golem can make and a free mat
     */
    public static Optional<Work> claim(ServerLevel level, GolemEntity golem, Workshop workshop) {
        if (!Productions.craftingEnabledFor(workshop.id())) {
            return Optional.empty();
        }
        Workshops data = Workshops.of(level);
        for (Order order : workshop.orders()) {
            Optional<Production> found = Productions.of(level, order.id())
                    .filter(production -> production.stage() == Production.Stage.CRAFTING && production.workshop().equals(workshop.id()));
            if (found.isEmpty()) {
                continue;
            }

            Production production = found.get();
            for (int step : readySteps(production)) {
                Step planned = production.plan().steps().get(step);
                Optional<Method> method = WorkshopProductions.methodNamed(level, golem, planned.recipe());
                if (method.isEmpty()) {
                    continue;
                }
                Optional<List<List<ItemStack>>> picks = crafts(method.get(), planned);
                int start = freeCraft(production, step);
                if (picks.isEmpty() || start < 0) {
                    continue;
                }

                Optional<BlockPos> mat = freeMat(level, workshop, golem);
                if (mat.isEmpty()) {
                    return Optional.empty();
                }
                int count = batchFor(production, step, start, picks.get());
                if (count < 1) {
                    continue;
                }

                Work work = new Work(golem.getUUID(), mat.get(), step, start, 0, count, List.of());
                List<Work> working = new ArrayList<>(production.working());
                working.add(work);
                data.putProduction(production.withWorking(working));
                return Optional.of(work);
            }
        }
        return Optional.empty();
    }

    /**
     * Claims the delivery of the target for an idle golem: a production that waits for a place (see {@link ProductionFlow#waitsForPlace}) and has no work
     * out, whose place the golem reaches. The golem takes what its pouch holds of the target from the nearest silo that holds it, and its work carries
     * those outputs to the place. The work has no crafts, and the silo it took the target from is its mat, which only crafts use.
     *
     * @return the work, if one was made; empty if no production waits for a place the golem can deliver to
     */
    public static Optional<Work> claimDelivery(ServerLevel level, GolemEntity golem, Workshop workshop) {
        if (!Productions.craftingEnabledFor(workshop.id())) {
            return Optional.empty();
        }
        for (Order order : workshop.orders()) {
            Optional<Production> found = Productions.of(level, order.id()).filter(production -> production.stage() == Production.Stage.DELIVERING
                    && production.workshop().equals(workshop.id()) && production.working().isEmpty());
            if (found.isEmpty() || ProductionFlow.targetPlaceOf(level, golem, found.get()).isEmpty()) {
                continue;
            }

            Production production = found.get();
            ItemStack target = production.plan().target();
            Optional<BlockPos> silo = ProductionFlow.siloHolding(level, production, target, golem.blockPosition());
            if (silo.isEmpty()) {
                continue;
            }
            SiloBlockEntity holder = Productions.siloAt(level, silo.get()).orElseThrow();
            int count = Math.min(holder.count(target), golem.getPouch().room(target));
            int taken = count > 0 ? holder.extract(target, count) : 0;
            if (taken <= 0) {
                continue;
            }

            golem.getPouch().insert(target.copyWithCount(taken));
            // A target that is also a raw item of the plan was collected with the silo's raw items: the items that leave the silo are not collected now
            Production current = production;
            if (ProductionFlow.isRaw(production, target)) {
                Productions.uncollect(level, production.order(), target, taken);
                current = Workshops.of(level).production(production.order()).orElseThrow();
            }
            Work work = new Work(golem.getUUID(), silo.get(), production.plan().steps().size() - 1, 0, 0, 0,
                    List.of(new Amount(target.copyWithCount(1), taken)));
            List<Work> working = new ArrayList<>(current.working());
            working.add(work);
            Workshops.of(level).putProduction(current.withWorking(working));
            return Optional.of(work);
        }
        return Optional.empty();
    }

    /**
     * @return how many crafts from the start a pouch carries: the most of the free run, up to {@link #BATCH}, whose inputs and estimated results both fit
     * a pouch. Zero if not even one craft fits.
     */
    static int batchFor(Production production, int step, int start, List<List<ItemStack>> picks) {
        Step planned = production.plan().steps().get(step);
        int crafts = production.craftsOf(step);
        for (int count = freeRun(production, step, start); count >= 1; count--) {
            List<ItemStack> inputs = new ArrayList<>();
            for (int craft = start; craft < start + count; craft++) {
                for (ItemStack pick : picks.get(craft)) {
                    inputs.add(pick.copyWithCount(1));
                }
            }
            List<ItemStack> results = new ArrayList<>();
            for (Amount made : planned.produces()) {
                int perPouch = (made.count() * count + crafts - 1) / crafts;
                results.add(made.item().copyWithCount(Math.max(1, perPouch)));
            }
            if (fits(inputs) && fits(results)) {
                return count;
            }
        }
        return 0;
    }

    /**
     * @return whether the stacks all fit an empty pouch together
     */
    static boolean fits(List<ItemStack> stacks) {
        CraftPouch pouch = new CraftPouch();
        for (ItemStack stack : stacks) {
            if (pouch.insert(stack.copy()) < stack.getCount()) {
                return false;
            }
        }
        return true;
    }
}
