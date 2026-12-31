// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Amount;
import com.klikli_dev.principiamagica.content.golem.workshop.production.MachineRun;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Step;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Work;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The machine steps of a production. A golem claims crafts of a ready machine step at a free marked machine, with a {@link Work} whose mat is the
 * machine, takes the inputs out of the archives as for a craft, and feeds the machine: the crafts become a machine batch, see {@link MachineBatches},
 * and the production notes them as a {@link MachineRun}. Once the machine's output holds all of the run's results, a golem takes them, and carries
 * them as the outputs of a work, into an archive or to the order. Nothing else empties such a machine while the production runs.
 * <p>
 * A run whose machine is gone, unmarked or emptied of results it had seen ends its production, see {@link #isLost}. What is left in the machine is then
 * collected to the storage like the output of any batch.
 */
public final class ProductionMachines {

    private ProductionMachines() {
    }

    /**
     * @return whether the step of the work runs in a machine
     */
    public static boolean machineStep(Production production, Work work) {
        return production.plan().steps().get(work.step()).machine();
    }

    /**
     * @return whether a golem other than this one holds a claim of a production on the machine, whose inputs are not in it yet
     */
    static boolean claimedByOther(ServerLevel level, BlockPos machine, UUID golem) {
        for (Production production : Workshops.of(level).productions()) {
            for (Work work : production.working()) {
                if (work.crafts() > 0 && work.mat().equals(machine) && !work.golem().equals(golem)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Claims crafts of a machine step at a free machine, the one nearest to the golem. The crafts left of the step are shared between the machines
     * that are free, and a claim is never more than the machine takes, a pouch carries, and one stack of results.
     *
     * @return the claim, or empty if the workshop has no free machine for the step, or no craft of it is free
     */
    static Optional<Work> claim(ServerLevel level, GolemEntity golem, Workshop workshop, Production production, int step) {
        Step planned = production.plan().steps().get(step);
        Optional<MachineRecipe> recipe = WorkshopProductions.machineNamed(level, workshop, planned.recipe());
        Optional<List<List<ItemStack>>> picks = WorkshopProductions.picksOf(level, workshop, planned);
        int start = ProductionCrafts.freeCraft(production, step);
        if (recipe.isEmpty() || picks.isEmpty() || start < 0) {
            return Optional.empty();
        }

        List<BlockPos> free = MachineBatches.freeMachines(level, workshop, recipe.get(), golem.getUUID()).stream()
                .filter(pos -> !MoveToAndInteract.isUnreachable(golem, pos))
                .toList();
        Optional<BlockPos> machine = free.stream().min(Comparator.comparingDouble(pos -> pos.distSqr(golem.blockPosition())));
        if (machine.isEmpty()) {
            return Optional.empty();
        }

        int left = 0;
        for (int craft = start; craft < production.craftsOf(step); craft++) {
            left += ProductionCrafts.covered(production, step, craft) ? 0 : 1;
        }
        ItemStack result = recipe.get().result();
        int most = Math.min(ProductionCrafts.freeRun(production, step, start), (left + free.size() - 1) / free.size());
        most = Math.min(most, Math.min(MachineBatch.MAX_CRAFTS, Math.max(1, result.getMaxStackSize() / Math.max(1, result.getCount()))));
        int count = workshop.partAt(machine.get()).flatMap(WorkshopPart::machine)
                .map(data -> MachineBatches.capacity(level, machine.get(), data, recipe.get(), most(production, step, picks.get(), start)))
                .orElse(0);
        count = Math.min(count, most);
        if (count < 1) {
            return Optional.empty();
        }

        Work work = new Work(golem.getUUID(), machine.get(), step, start, 0, count, List.of(), List.of());
        List<Work> working = new ArrayList<>(production.working());
        working.add(work);
        Workshops.of(level).putProduction(production.withWorking(working));
        MachineBatches.reserve(level, machine.get(), golem.getUUID());
        return Optional.of(work);
    }

    /**
     * @return the most crafts from the start whose inputs fit a pouch together
     */
    private static int most(Production production, int step, List<List<ItemStack>> picks, int start) {
        for (int count = ProductionCrafts.freeRun(production, step, start); count >= 1; count--) {
            List<ItemStack> inputs = new ArrayList<>();
            for (int craft = start; craft < start + count; craft++) {
                picks.get(craft).forEach(pick -> inputs.add(pick.copyWithCount(1)));
            }
            if (ProductionCrafts.fits(inputs)) {
                return count;
            }
        }
        return 0;
    }

    /**
     * @return whether the machine of the golem's claim can still be fed: marked for the recipe, standing, without a batch or output, and taking a
     * craft. A machine in an unloaded chunk is waited for.
     */
    public static boolean feedable(ServerLevel level, GolemEntity golem, Production production, Work work) {
        if (!level.isLoaded(work.mat())) {
            return true;
        }
        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        if (workshop.isEmpty()) {
            return false;
        }
        return WorkshopProductions.machineNamed(level, workshop.get(), production.plan().steps().get(work.step()).recipe())
                .map(recipe -> MachineBatches.freeMachines(level, workshop.get(), recipe, golem.getUUID()).contains(work.mat()))
                .orElse(false);
    }

    /**
     * Gives up the claim of the golem: its crafts are free again. Raw inputs the golem already fetched go back to supply storage as far as there is
     * room; raws that cannot return stay tracked on the work. Intermediate inputs go back into an archive, as outputs of a work without crafts.
     */
    public static void giveUp(ServerLevel level, GolemEntity golem, Production production, Work work) {
        Optional<List<List<ItemStack>>> picks = ProductionFlow.picksOf(level, golem, production, work.step());
        ProductionFlow.returnRawsToStorage(level, golem, production);
        Production current = Workshops.of(level).production(production.order()).orElse(production);
        Work currentWork = current.workOf(golem.getUUID()).orElse(work);
        List<Amount> held = new ArrayList<>();
        // A golem's pouch holds nothing but its work's items, see CraftForProduction
        for (ItemStack stack : golem.getPouch().stacks()) {
            boolean input = picks.map(crafts -> crafts.stream().anyMatch(craft -> craft.stream()
                    .anyMatch(pick -> ItemStack.isSameItemSameComponents(pick, stack)))).orElse(false);
            if (stack.isEmpty() || !input || held.stream().anyMatch(amount -> ItemStack.isSameItemSameComponents(amount.item(), stack))) {
                continue;
            }
            int count = golem.getPouch().count(other -> ItemStack.isSameItemSameComponents(other, stack))
                    - ProductionFlow.rawCount(currentWork, stack);
            if (count > 0) {
                held.add(new Amount(stack.copyWithCount(1), count));
            }
        }
        MachineBatches.releaseReservations(golem.getUUID());

        List<Work> working = new ArrayList<>(current.working());
        working.removeIf(other -> other.golem().equals(work.golem()));
        if (!held.isEmpty() || !currentWork.raws().isEmpty()) {
            working.add(new Work(work.golem(), work.mat(), work.step(), work.start(), 0, 0, held, currentWork.raws()));
        }
        Workshops.of(level).putProduction(current.withWorking(working));
    }

    /**
     * Feeds the machine of the golem's claim from its pouch: the crafts that go in become a batch and a run of the production in the same step. Crafts
     * that do not go in are given up.
     */
    public static void feed(ServerLevel level, GolemEntity golem, Production production, Work work) {
        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        Optional<Machine> machine = workshop.flatMap(found -> found.partAt(work.mat())).flatMap(WorkshopPart::machine);
        Optional<MachineRecipe> recipe = workshop.flatMap(found -> WorkshopProductions.machineNamed(level, found,
                production.plan().steps().get(work.step()).recipe()));
        if (workshop.isEmpty() || machine.isEmpty() || recipe.isEmpty() || !feedable(level, golem, production, work)) {
            giveUp(level, golem, production, work);
            return;
        }

        int fed = MachineBatches.feed(level, work.mat(), machine.get(), recipe.get(), golem.getPouch(), work.crafts());
        if (fed == 0) {
            giveUp(level, golem, production, work);
            return;
        }

        CraftPurpose purpose = new CraftPurpose.ProductionStep(production.order(), work.step(), work.next(), work.mat());
        Workshops data = Workshops.of(level);
        data.putBatch(MachineBatch.started(workshop.get().id(), GlobalPos.of(level.dimension(), work.mat()), purpose,
                recipe.get(), fed));
        MachineBatches.releaseReservations(golem.getUUID());

        List<Amount> raws = work.raws();
        Optional<List<List<ItemStack>>> picks = ProductionFlow.picksOf(level, golem, production, work.step());
        if (picks.isPresent()) {
            List<ItemStack> consumed = new ArrayList<>();
            for (int craft = work.next(); craft < work.next() + fed && craft < picks.get().size(); craft++) {
                consumed.addAll(picks.get().get(craft));
            }
            raws = ProductionFlow.consumeRaws(raws, consumed);
        }
        List<MachineRun> running = new ArrayList<>(production.running());
        running.add(new MachineRun(work.mat(), work.step(), work.next(), fed));
        List<Work> working = new ArrayList<>(production.working());
        working.removeIf(other -> other.golem().equals(work.golem()));
        Production started = production.withWorking(working).withRunning(running);
        data.putProduction(started);

        int remainingCrafts = work.crafts() - fed;
        if (remainingCrafts > 0) {
            // The rest has no machine: its inputs go back, while the raws left from what was fed stay tracked
            Work rest = new Work(work.golem(), work.mat(), work.step(), work.next() + fed, 0, remainingCrafts, List.of(), raws);
            List<Work> withRest = new ArrayList<>(started.working());
            withRest.add(rest);
            Production held = started.withWorking(withRest);
            data.putProduction(held);
            giveUp(level, golem, held, rest);
        } else if (!raws.isEmpty()) {
            List<Work> withRaws = new ArrayList<>(started.working());
            withRaws.add(new Work(work.golem(), work.mat(), work.step(), work.start(), 0, 0, List.of(), raws));
            data.putProduction(started.withWorking(withRaws));
        }
    }

    /**
     * @return the batch of the run, if the machine at its position still runs it
     */
    private static Optional<MachineBatch> batchOf(ServerLevel level, Production production, MachineRun run) {
        return Workshops.of(level).batchAt(GlobalPos.of(level.dimension(), run.machine()))
                .filter(batch -> batch.workshop().equals(production.workshop()))
                .filter(batch -> batch.purpose() instanceof CraftPurpose.ProductionStep step && step.order().equals(production.order())
                        && step.step() == run.step() && step.start() == run.start());
    }

    /**
     * @return whether the batch is one a production still runs: nothing but the production's golems empties its machine
     */
    public static boolean runs(ServerLevel level, MachineBatch batch) {
        if (!(batch.purpose() instanceof CraftPurpose.ProductionStep step)) {
            return false;
        }
        return Workshops.of(level).production(step.order())
                .flatMap(production -> production.runAt(batch.machine().pos()))
                .map(run -> run.step() == step.step() && run.start() == step.start())
                .orElse(false);
    }

    /**
     * Whether what a run put into its machine is lost to the production: the machine or its batch is gone, the machine is unmarked, or results the
     * batch had seen were taken out of it. A machine in an unloaded chunk is not judged. Whatever a machine does with its input inside is not judged
     * either: only its output capability is read, see {@link MachineBatches#outputOf}.
     */
    public static boolean isLost(ServerLevel level, Production production, MachineRun run) {
        if (!level.isLoaded(run.machine())) {
            return false;
        }
        Optional<MachineBatch> batch = batchOf(level, production, run);
        if (batch.isEmpty() || !MachineBatches.standing(level, Workshops.of(level), batch.get())) {
            return true;
        }

        Machine machine = machineOf(level, production, run.machine()).orElseThrow();
        return MachineBatches.outputOf(level, run.machine(), machine, batch.get().recipe().result()) < batch.get().seen();
    }

    private static Optional<Machine> machineOf(ServerLevel level, Production production, BlockPos pos) {
        return Workshops.of(level).get(production.workshop()).flatMap(workshop -> workshop.partAt(pos)).flatMap(WorkshopPart::machine);
    }

    /**
     * Ends the production if one of its runs is lost, see {@link #isLost}. The batch of a lost run stays for collecting what the machine still gives.
     *
     * @return whether the production ended
     */
    static boolean endIfLost(ServerLevel level, Production production) {
        boolean lost = false;
        for (MachineRun run : production.running()) {
            if (!isLost(level, production, run)) {
                continue;
            }
            lost = true;
        }
        if (lost) {
            Productions.end(level, production.order());
        }
        return lost;
    }

    /**
     * Drops the spent batches of a production's steps, see {@link #dropIfSpent(ServerLevel, MachineBatch)}: a production that ended leaves no batch
     * without a result in its machine, so the machine does not stay busy for good.
     */
    public static void dropSpentForOrder(ServerLevel level, UUID order) {
        for (MachineBatch batch : List.copyOf(Workshops.of(level).allBatches())) {
            if (batch.purpose() instanceof CraftPurpose.ProductionStep step && step.order().equals(order)
                    && batch.machine().dimension().equals(level.dimension())) {
                dropIfSpent(level, batch);
            }
        }
    }

    /**
     * Removes the batch of a production's step when no production waits for it any more and the machine's output holds no result of the batch: nothing
     * more of its claim comes out of the machine, so the claim would keep the machine busy for good. Only its output capability is read.
     */
    public static void dropIfSpent(ServerLevel level, MachineBatch batch) {
        if (!(batch.purpose() instanceof CraftPurpose.ProductionStep) || !level.isLoaded(batch.machine().pos()) || runs(level, batch)) {
            return;
        }
        Optional<Machine> machine = Workshops.of(level).get(batch.workshop())
                .flatMap(workshop -> workshop.partAt(batch.machine().pos()))
                .flatMap(WorkshopPart::machine);
        if (machine.isPresent() && MachineBatches.outputOf(level, batch.machine().pos(), machine.get(), batch.recipe().result()) == 0) {
            Workshops.of(level).removeBatch(batch.machine());
            MachineBatches.unreserve(batch.machine());
        }
    }

    /**
     * A batch was taken away by the game or the player: if a production ran it, the production ends at once.
     */
    static void batchRemoved(ServerLevel level, MachineBatch batch) {
        if (batch.purpose() instanceof CraftPurpose.ProductionStep step
                && Workshops.of(level).production(step.order()).flatMap(production -> production.runAt(batch.machine().pos())).isPresent()) {
            Productions.end(level, step.order());
        }
    }

    /**
     * @return whether the machine of the run holds all results the run owes, and the golem's pouch takes them
     */
    private static boolean collectable(ServerLevel level, GolemEntity golem, Production production, MachineRun run) {
        if (!level.isLoaded(run.machine()) || MachineBatches.reservedByOther(level, GlobalPos.of(level.dimension(), run.machine()), golem.getUUID())) {
            return false;
        }
        Optional<MachineBatch> batch = batchOf(level, production, run);
        Optional<Machine> machine = machineOf(level, production, run.machine());
        return batch.isPresent() && machine.isPresent() && golem.getPouch().room(batch.get().recipe().result()) >= batch.get().claim()
                && MachineBatches.outputOf(level, run.machine(), machine.get(), batch.get().recipe().result()) >= batch.get().claim();
    }

    /**
     * @return the machine nearest to the golem whose run of a production of the workshop is finished, reserved for the golem now
     */
    public static Optional<BlockPos> claimFinished(ServerLevel level, GolemEntity golem, Workshop workshop) {
        if (!Productions.craftingEnabledFor(workshop.id())) {
            return Optional.empty();
        }
        Optional<BlockPos> found = Optional.empty();
        for (Production production : Workshops.of(level).productions()) {
            if (!production.workshop().equals(workshop.id())) {
                continue;
            }
            for (MachineRun run : production.running()) {
                if (!MoveToAndInteract.isUnreachable(golem, run.machine()) && collectable(level, golem, production, run)
                        && found.map(pos -> run.machine().distSqr(golem.blockPosition()) < pos.distSqr(golem.blockPosition())).orElse(true)) {
                    found = Optional.of(run.machine());
                }
            }
        }
        found.ifPresent(pos -> MachineBatches.reserve(level, pos, golem.getUUID()));
        return found;
    }

    /**
     * @return whether a finished run of a production is at the position for the golem, see {@link #claimFinished}
     */
    public static boolean finishedAt(ServerLevel level, GolemEntity golem, BlockPos pos) {
        return runningAt(level, pos).map(production -> collectable(level, golem, production, production.runAt(pos).orElseThrow())).orElse(false);
    }

    private static Optional<Production> runningAt(ServerLevel level, BlockPos pos) {
        Optional<MachineBatch> batch = Workshops.of(level).batchAt(GlobalPos.of(level.dimension(), pos));
        if (batch.isEmpty() || !(batch.get().purpose() instanceof CraftPurpose.ProductionStep step)) {
            return Optional.empty();
        }
        return Workshops.of(level).production(step.order()).filter(production -> production.runAt(pos).isPresent());
    }

    /**
     * Takes the results of the finished run at the position into the golem's pouch: the run and its batch end, and the golem carries the results as
     * the outputs of a work, which counts the run's crafts as made. A machine that gives out only a part keeps its run for the rest.
     */
    public static void collect(ServerLevel level, GolemEntity golem, BlockPos pos) {
        Optional<Production> found = runningAt(level, pos);
        if (found.isEmpty() || !golem.getPouch().isEmpty()) {
            return;
        }
        Production production = found.get();
        MachineRun run = production.runAt(pos).orElseThrow();
        if (isLost(level, production, run)) {
            endIfLost(level, production);
            return;
        }
        if (!collectable(level, golem, production, run)) {
            return;
        }

        MachineBatch batch = batchOf(level, production, run).orElseThrow();
        Machine machine = machineOf(level, production, pos).orElseThrow();
        ItemStack result = batch.recipe().result();
        int owed = batch.claim();
        int results = MachineBatches.empty(level, pos, machine, result, owed, golem.getPouch()).results();
        MachineBatches.releaseReservations(golem.getUUID());
        if (results <= 0) {
            return;
        }

        Workshops data = Workshops.of(level);
        GlobalPos key = GlobalPos.of(level.dimension(), pos);
        List<MachineRun> running = new ArrayList<>(production.running());
        int made = 0;
        if (results >= owed) {
            made = run.crafts();
            running.remove(run);
            data.removeBatch(key);
        } else {
            data.putBatch(batch.withCollected(results, batch.loadedTicks()));
        }

        List<Work> working = new ArrayList<>(production.working());
        working.add(new Work(golem.getUUID(), pos, run.step(), run.start(), made, 0, List.of(new Amount(result.copyWithCount(1), results)), List.of()));
        data.putProduction(production.withRunning(running).withWorking(working));
    }
}
