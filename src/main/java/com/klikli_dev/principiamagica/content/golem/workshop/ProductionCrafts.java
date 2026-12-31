// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPouch;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Amount;
import com.klikli_dev.principiamagica.content.golem.workshop.production.MachineRun;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Method;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Step;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveAccess;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveVessel;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveWall;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveWalls;
import com.klikli_dev.principiamagica.content.golem.workshop.mat.WorkMatBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Work;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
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
 * A step is ready when every step it takes items from is finished: then its inputs are in the archives. The claims take the nearest step to the end first,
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
        if (method.cells().isEmpty()) {
            return Optional.empty();
        }
        if (method.machine()) {
            return machineCrafts(method, step);
        }

        return method.crafting() == null ? Optional.empty() : search(method, step);
    }

    /**
     * The picks of a machine step: every craft takes each cell's item as many times as the cell says, as a machine takes exact items only.
     *
     * @return the picks, or empty if the step's consumes are not what its crafts take
     */
    private static Optional<List<List<ItemStack>>> machineCrafts(Method method, Step step) {
        List<ItemStack> craft = new ArrayList<>();
        for (var cell : method.cells()) {
            for (int taken = 0; taken < cell.count(); taken++) {
                craft.add(cell.options().getFirst());
            }
        }
        for (Amount consumed : step.consumes()) {
            long perCraft = craft.stream().filter(pick -> ItemStack.isSameItemSameComponents(pick, consumed.item())).count();
            if (perCraft * step.crafts() != consumed.count()) {
                return Optional.empty();
            }
        }
        return Optional.of(Collections.nCopies(step.crafts(), List.copyOf(craft)));
    }

    /**
     * Depth-first search for the picks of the crafts: the consumes are the kinds left, each craft takes one kind for each cell, and the method's check
     * must pass for each craft. Kinds are tried in the order of the step's consumes. A loop, not a recursion: a step has thousands of picks.
     */
    private static Optional<List<List<ItemStack>>> search(Method method, Step step) {
        int cells = method.cells().size();
        int total = step.crafts() * cells;
        List<ItemStack> kinds = new ArrayList<>();
        int[] left = new int[step.consumes().size()];
        for (int index = 0; index < left.length; index++) {
            kinds.add(step.consumes().get(index).item().copyWithCount(1));
            left[index] = step.consumes().get(index).count();
        }

        int[] choice = new int[total];
        Arrays.fill(choice, -1);
        // The budget grows with the step: a step that needs no step back takes one try for each pick
        long budget = SEARCH_BUDGET + 2L * total;
        int position = 0;
        while (position >= 0) {
            if (position == total) {
                if (Arrays.stream(left).allMatch(count -> count == 0)) {
                    return Optional.of(picksFrom(kinds, choice, cells));
                }
                position--;
                continue;
            }

            int from = choice[position] + 1;
            if (choice[position] >= 0) {
                left[choice[position]]++;
                choice[position] = -1;
            }
            int cell = position % cells;
            for (int index = from; index < kinds.size(); index++) {
                if (left[index] == 0 || !method.cells().get(cell).accepts().test(kinds.get(index))) {
                    continue;
                }
                if (budget-- <= 0) {
                    return Optional.empty();
                }
                choice[position] = index;
                if (cell == cells - 1) {
                    Optional<List<ItemStack>> outputs = method.crafting().apply(craftAt(kinds, choice, position - cell, cells));
                    if (outputs.isEmpty() || outputs.get().isEmpty()) {
                        choice[position] = -1;
                        continue;
                    }
                }
                left[index]--;
                break;
            }
            position += choice[position] < 0 ? -1 : 1;
        }
        return Optional.empty();
    }

    /**
     * @return the picks of the craft that starts at the position, a stack of one per cell
     */
    private static List<ItemStack> craftAt(List<ItemStack> kinds, int[] choice, int start, int cells) {
        List<ItemStack> picks = new ArrayList<>(cells);
        for (int cell = 0; cell < cells; cell++) {
            picks.add(kinds.get(choice[start + cell]).copy());
        }
        return picks;
    }

    private static List<List<ItemStack>> picksFrom(List<ItemStack> kinds, int[] choice, int cells) {
        List<List<ItemStack>> crafts = new ArrayList<>();
        for (int start = 0; start < choice.length; start += cells) {
            crafts.add(List.copyOf(craftAt(kinds, choice, start, cells)));
        }
        return List.copyOf(crafts);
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
        for (MachineRun run : production.running()) {
            if (run.step() == step && craft >= run.start() && craft < run.end()) {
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
     * @return the nearest of the mats that are free for the golem, see {@link #isFreeMat}. Every craft by hand takes its mat here: the crafts of a
     * production and the single crafts of a run alike
     */
    public static Optional<BlockPos> freeMat(ServerLevel level, Workshop workshop, GolemEntity golem) {
        Set<BlockPos> held = heldMats(level, workshop);
        return workshop.parts().stream()
                .filter(part -> part.kind() == PartKind.MAT && !held.contains(part.pos()) && canSit(level, golem, part.pos()))
                .map(WorkshopPart::pos)
                .min(Comparator.comparingDouble(pos -> pos.distSqr(golem.blockPosition())));
    }

    /**
     * @return whether the position is a mat of the workshop that is loaded, held by no work of its productions, reserved by no other golem and not
     * given up by this golem
     */
    public static boolean isFreeMat(ServerLevel level, Workshop workshop, GolemEntity golem, BlockPos pos) {
        return workshop.parts().stream().anyMatch(part -> part.kind() == PartKind.MAT && part.pos().equals(pos))
                && canSit(level, golem, pos) && !heldMats(level, workshop).contains(pos);
    }

    private static boolean canSit(ServerLevel level, GolemEntity golem, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockState(pos).getBlock() instanceof WorkMatBlock && MoveToAndInteract.isAvailable(level, golem, pos);
    }

    private static Set<BlockPos> heldMats(ServerLevel level, Workshop workshop) {
        Set<BlockPos> held = new HashSet<>();
        for (Production production : Workshops.of(level).productions()) {
            if (production.workshop().equals(workshop.id())) {
                for (Work work : production.working()) {
                    if (work.crafts() > 0) {
                        held.add(work.mat());
                    }
                }
            }
        }
        return held;
    }

    /**
     * @return whether the workshop has a loaded work mat that no work of its productions holds
     */
    public static boolean anyFreeMat(ServerLevel level, Workshop workshop) {
        Set<BlockPos> held = heldMats(level, workshop);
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
     * claim takes the first free crafts, as many as a pouch carries in inputs and results at once, and a free work mat, see {@link #freeMat}. A
     * machine step takes a free machine instead, see {@link ProductionMachines#claim}. A step without a mat or machine is passed over.
     *
     * @return the claim, if one was made; empty if no production has a step the golem can make now
     */
    public static Optional<Work> claim(ServerLevel level, GolemEntity golem, Workshop workshop) {
        if (!Productions.craftingEnabledFor(workshop.id())) {
            return Optional.empty();
        }
        Workshops data = Workshops.of(level);
        for (Order order : workshop.producingOrders()) {
            Optional<Production> found = Productions.of(level, order.id())
                    .filter(production -> production.stage() == Production.Stage.CRAFTING && production.workshop().equals(workshop.id()));
            if (found.isEmpty()) {
                continue;
            }

            Production production = found.get();
            if (Productions.archiveOutOfReach(level, golem, production)) {
                continue;
            }
            for (int step : readySteps(production)) {
                Step planned = production.plan().steps().get(step);
                if (planned.machine()) {
                    Optional<Work> claimed = ProductionMachines.claim(level, golem, workshop, production, step);
                    if (claimed.isPresent()) {
                        return claimed;
                    }
                    continue;
                }
                Optional<List<List<ItemStack>>> picks = WorkshopProductions.picksOf(level, workshop, planned);
                int start = freeCraft(production, step);
                if (picks.isEmpty() || start < 0) {
                    continue;
                }

                Optional<BlockPos> mat = freeMat(level, workshop, golem);
                if (mat.isEmpty()) {
                    continue;
                }
                int count = batchFor(production, step, start, picks.get());
                if (count < 1) {
                    continue;
                }

                Work work = new Work(golem.getUUID(), mat.get(), step, start, 0, count, List.of(), List.of());
                List<Work> working = new ArrayList<>(production.working());
                working.add(work);
                data.putProduction(production.withWorking(working));
                return Optional.of(work);
            }
        }
        return Optional.empty();
    }

    /**
     * Claims the delivery of the target for an idle golem: a production that waits for a place (see {@link ProductionFlow#waitsForPlace}) and has no
     * work out, whose place the golem reaches. The golem takes what its pouch holds of the target from the nearest wall vessel that holds it, and
     * its work carries those outputs to the place. The work has no crafts, and the access spot it took the target from is its mat, which only
     * crafts use.
     *
     * @return the work, if one was made; empty if no production waits for a place the golem can deliver to
     */
    public static Optional<Work> claimDelivery(ServerLevel level, GolemEntity golem, Workshop workshop) {
        if (!Productions.craftingEnabledFor(workshop.id())) {
            return Optional.empty();
        }
        for (Order order : workshop.producingOrders()) {
            Optional<Production> found = Productions.of(level, order.id()).filter(production -> production.stage() == Production.Stage.DELIVERING
                    && production.workshop().equals(workshop.id()) && production.working().isEmpty());
            if (found.isEmpty() || ProductionFlow.deliverablePlaceOf(level, golem, found.get()).isEmpty()) {
                continue;
            }

            Production production = found.get();
            ItemStack target = production.plan().target();
            Optional<BlockPos> spot = ProductionFlow.archiveHolding(level, production, target, golem)
                    .filter(pos -> !MoveToAndInteract.isUnreachable(golem, pos));
            if (spot.isEmpty()) {
                continue;
            }
            Optional<ArchiveWall> wall = ArchiveAccess.wallFor(level, production, spot.get());
            Optional<ArchiveVessel> vessel = wall.flatMap(foundWall -> ArchiveWalls.vesselOf(level, foundWall, production.order()));
            if (vessel.isEmpty()) {
                continue;
            }
            int count = Math.min(vessel.get().count(target), golem.getPouch().room(target));
            if (count <= 0) {
                continue;
            }
            int taken = 0;
            try (ArchiveVessel.Transaction transaction = vessel.get().begin()) {
                int moved = vessel.get().extract(target, count);
                if (moved > 0) {
                    int stored = golem.getPouch().insert(target.copyWithCount(moved));
                    if (stored != moved) {
                        if (stored > 0) {
                            golem.getPouch().removeKind(target, stored);
                        }
                        continue;
                    }
                    taken = moved;
                    transaction.commit();
                }
            }
            if (taken <= 0) {
                continue;
            }
            Work work = new Work(golem.getUUID(), spot.get(), production.plan().steps().size() - 1, 0, 0, 0,
                    List.of(new Amount(target.copyWithCount(1), taken)), List.of());
            List<Work> working = new ArrayList<>(production.working());
            working.add(work);
            Workshops.of(level).putProduction(production.withWorking(working));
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
