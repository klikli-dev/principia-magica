// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.entity.GolemTask;
import com.klikli_dev.principiamagica.content.golem.workshop.Machine;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionCrafts;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionMachines;
import com.klikli_dev.principiamagica.content.golem.workshop.TickCost;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.Comparator;
import java.util.Map;
import java.util.Optional;

/**
 * Empties the output of a machine of the golem's workshop into the golem's pouch, for storage. Two kinds of output are emptied:
 * <ul>
 *     <li>the output of a batch: the results, once the batch owes no more than the output holds, or the output slot is full, or the batch is stuck or waits for fuel
 *     with output. The results the batch owes count against its claim, and the golem runs a delivery of them; by-products and results beyond the
 *     claim go to storage and never count.</li>
 *     <li>the output of a machine with no batch: any item, emptied so the machine can take a craft. The golem's pouch goes back to storage with its
 *     leftovers, see {@link ReturnLeftovers}.</li>
 * </ul>
 * Only a golem with no run walks here, and only after gathering found nothing to start, see {@link CraftingJob}. One golem walks to a machine at a
 * time, see {@link MachineBatches#reserve}. A machine whose output the pouch has no room for stays as it is: the machine is not free until it is
 * empty, and the golem does not wait for it.
 * <p>
 * The machine of a batch that a production runs is left alone, see {@link ProductionMachines}. Once the production has ended, the batch's output is
 * emptied like any other, and goes to storage. A golem with work of a production collects nothing: its pouch holds the work's items.
 */
public class CollectMachine extends MoveToAndInteract {

    private final boolean partial;

    /**
     * @param partial true for the late collection, which also takes the output of a batch that owes more than the output holds, for an idle golem;
     *                false for the collection before a new run, which takes only finished, full or stuck output
     */
    public CollectMachine(boolean partial) {
        super(Map.of(), 1.0F);
        this.partial = partial;
    }

    @Override
    protected GolemTask.TaskType taskType() {
        return GolemTask.TaskType.COLLECT;
    }

    @Override
    protected ItemStack displayItem(ServerLevel level, GolemEntity golem, BlockPos target) {
        return blockItem(level, target);
    }

    @Override
    protected BlockPos approachPos(ServerLevel level, GolemEntity golem, BlockPos target) {
        return ContainerAccess.standBeside(level, golem, target);
    }

    /**
     * The nearest machine of the golem's workshop that is due for emptying and is not reserved by another golem. The golem reserves it.
     */
    @Override
    protected Optional<BlockPos> findTarget(ServerLevel level, GolemEntity golem) {
        if (golem.getLoad() != null) {
            // A golem carrying a production's raw items only delivers them, see CollectForProduction
            return Optional.empty();
        }
        if (ProductionCrafts.working(level, golem.getUUID())) {
            return Optional.empty();
        }
        if (golem.getCraftRun() != null) {
            MachineBatches.releaseReservations(golem.getUUID());
            return Optional.empty();
        }

        if (!looks(level, golem)) {
            return Optional.empty();
        }
        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        if (workshop.isEmpty()) {
            return Optional.empty();
        }

        TickCost.count(TickCost.Work.OUTPUT_CHECK, golem.getUUID());
        Optional<BlockPos> target = workshop.get().parts().stream()
                .filter(part -> part.machine().isPresent() && level.isLoaded(part.pos()) && !isUnreachable(golem, part.pos()))
                .filter(part -> !MachineBatches.reservedByOther(level, GlobalPos.of(level.dimension(), part.pos()), golem.getUUID()))
                .filter(part -> due(level, workshop.get(), part.pos(), part.machine().get(), partial))
                .map(WorkshopPart::pos)
                .min(Comparator.comparingDouble(pos -> pos.distSqr(golem.blockPosition())));
        target.ifPresent(pos -> MachineBatches.reserve(level, pos, golem.getUUID()));
        return target;
    }

    /**
     * @return true if the machine's output should be emptied now: it holds something and no batch runs there, or its batch of the workshop owes the
     * results in the output, the output is full, or the batch is stuck with output
     */
    private static boolean due(ServerLevel level, Workshop workshop, BlockPos pos, Machine machine, boolean partial) {
        if (MachineBatches.outputCount(level, pos, machine) == 0) {
            return false;
        }

        Optional<MachineBatch> batch = Workshops.of(level).batchAt(GlobalPos.of(level.dimension(), pos));
        if (batch.isEmpty()) {
            return true;
        }

        if (!batch.get().workshop().equals(workshop.id()) || ProductionMachines.runs(level, batch.get())) {
            return false;
        }

        MachineBatch owed = batch.get();
        if (partial) {
            return true;
        }
        return MachineBatches.outputOf(level, pos, machine, owed.recipe().result()) >= owed.claim()
                || MachineBatches.outputFull(level, pos, machine)
                || owed.state() == MachineBatch.State.STUCK
                || OrderAccounting.waitsForFuel(level, owed);
    }

    @Override
    protected boolean isTargetValid(ServerLevel level, GolemEntity golem, BlockPos pos) {
        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        Optional<Machine> machine = workshop.flatMap(found -> found.partAt(pos)).flatMap(WorkshopPart::machine);
        return golem.getCraftRun() == null && !ProductionCrafts.working(level, golem.getUUID()) && level.isLoaded(pos) && workshop.isPresent()
                && machine.isPresent()
                && due(level, workshop.get(), pos, machine.get(), partial)
                && !MachineBatches.reservedByOther(level, GlobalPos.of(level.dimension(), pos), golem.getUUID());
    }

    /**
     * Empties the output: the results of the batch up to what it owes go into the pouch and count against its claim, the rest of the output goes into
     * the pouch too, and does not count. A batch the results of which are all taken ends, and frees its claim. A results delivery is started only if
     * results were taken.
     */
    @Override
    protected void interact(ServerLevel level, GolemEntity golem, BlockPos pos) {
        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        Optional<Machine> machine = workshop.flatMap(found -> found.partAt(pos)).flatMap(WorkshopPart::machine);
        if (golem.getCraftRun() != null || ProductionCrafts.working(level, golem.getUUID()) || workshop.isEmpty() || machine.isEmpty()) {
            return;
        }

        GlobalPos key = GlobalPos.of(level.dimension(), pos);
        Optional<MachineBatch> batch = Workshops.of(level).batchAt(key).filter(found -> found.workshop().equals(workshop.get().id()));
        Optional<ItemStack> result = batch.map(found -> found.recipe().result());
        int owed = batch.map(MachineBatch::claim).orElse(0);
        MachineBatches.Emptied emptied = MachineBatches.empty(level, pos, machine.get(), result, owed, golem.getPouch());
        MachineBatches.releaseReservations(golem.getUUID());

        if (batch.isPresent()) {
            MachineBatch left = batch.get().withCollected(emptied.results(), batch.get().loadedTicks());
            if (left.claim() > 0) {
                Workshops.of(level).putBatch(left);
                // A player took inputs out of the furnace of an ended production: what is left of the claim never comes
                ProductionMachines.dropIfSpent(level, left);
            } else {
                Workshops.of(level).removeBatch(key);
            }

            // The results of a production that has ended are no delivery: they go back to storage as leftovers
            if (emptied.results() > 0 && !(batch.get().purpose() instanceof CraftPurpose.ProductionStep)) {
                // The results the batch owed are the golem's now: a delivery of them, by the normal delivery rules
                golem.setCraftRun(new CraftRun(CraftStage.DELIVER, batch.get().purpose(), batch.get().recipe(), 0));
                golem.syncCraftClaim();
            }
        }

        if (emptied.results() + emptied.others() == 0 && golem.getPouch().isFull()) {
            golem.reportBlocker(GolemStatus.NO_ROOM);
        }
    }

    /**
     * The machine is reserved for a golem on its way only.
     */
    @Override
    protected void stop(ServerLevel level, GolemEntity golem, long timestamp) {
        super.stop(level, golem, timestamp);
        MachineBatches.releaseReservations(golem.getUUID());
    }

    /**
     * Nothing to empty now: the golem waits, as the other behaviours do.
     */
    @Override
    protected void onNoTarget(ServerLevel level, GolemEntity golem) {
    }
}
