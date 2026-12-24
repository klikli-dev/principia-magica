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
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.registry.MemoryModuleTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.Comparator;
import java.util.Map;
import java.util.Optional;

/**
 * Collects the finished results of a machine batch: a golem with no run walks to a machine of its workshop whose output holds results of a batch, and
 * takes them into its pouch. The claim goes from the batch to the golem in the same step: the batch owes less, and the golem's run for the results
 * is a delivery with no crafts left, so the results go to their purpose by the normal delivery rules, see {@link DeliverCrafted}.
 * <p>
 * Collecting has priority over starting a new run: the behaviour is listed before the ones that start or craft, and only a golem with no run
 * collects. Results that do not fit the pouch stay in the machine, and the golem reports no room.
 */
public class CollectMachine extends MoveToAndInteract {

    public CollectMachine() {
        super(Map.of(), 1.0F);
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
     * The nearest machine of the golem's workshop whose batch owes results and whose output holds some of them. Only a golem with no run looks.
     */
    @Override
    protected Optional<BlockPos> findTarget(ServerLevel level, GolemEntity golem) {
        if (golem.getCraftRun() != null) {
            return Optional.empty();
        }

        return WorkshopBoards.boardWorkshopOf(level, golem).flatMap(workshop -> Workshops.of(level).batchesOf(workshop.id()).stream()
                .filter(batch -> batch.claim() > 0 && batch.machine().dimension().equals(level.dimension()))
                .map(batch -> batch.machine().pos())
                .filter(pos -> level.isLoaded(pos) && hasOutput(level, golem, pos))
                .min(Comparator.comparingDouble(pos -> pos.distSqr(golem.blockPosition()))));
    }

    /**
     * @return true if the machine at the position is marked in the golem's workshop and its output holds results of the batch running there
     */
    private static boolean hasOutput(ServerLevel level, GolemEntity golem, BlockPos pos) {
        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        Optional<MachineBatch> batch = Workshops.of(level).batchAt(GlobalPos.of(level.dimension(), pos));
        if (workshop.isEmpty() || batch.isEmpty() || !batch.get().workshop().equals(workshop.get().id())) {
            return false;
        }

        Optional<Machine> machine = workshop.get().partAt(pos).flatMap(WorkshopPart::machine);
        return machine.isPresent() && MachineBatches.outputOf(level, pos, machine.get(), batch.get().recipe().result()) > 0;
    }

    @Override
    protected boolean isTargetValid(ServerLevel level, GolemEntity golem, BlockPos pos) {
        return golem.getCraftRun() == null && level.isLoaded(pos) && hasOutput(level, golem, pos);
    }

    /**
     * Takes the results of the batch out of the machine into the pouch, as many as the batch owes and the pouch has room for. The batch's claim goes
     * down by what was taken, and the golem runs a delivery of it.
     */
    @Override
    protected void interact(ServerLevel level, GolemEntity golem, BlockPos pos) {
        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        GlobalPos key = GlobalPos.of(level.dimension(), pos);
        Optional<MachineBatch> batch = Workshops.of(level).batchAt(key);
        Optional<Machine> machine = workshop.flatMap(found -> found.partAt(pos)).flatMap(WorkshopPart::machine);
        if (golem.getCraftRun() != null || workshop.isEmpty() || batch.isEmpty() || machine.isEmpty()
                || !batch.get().workshop().equals(workshop.get().id())) {
            return;
        }

        int moved = MachineBatches.collect(level, pos, machine.get(), batch.get().recipe().result(), batch.get().claim(), golem.getPouch());
        if (moved == 0) {
            if (golem.getPouch().isFull()) {
                golem.reportBlocker(GolemStatus.NO_ROOM);
            }
            golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_GATHER_COOLDOWN.value(), CraftPlanning.COOLDOWN_TICKS);
            return;
        }

        // The claim changes hands in this step: the batch owes less, and the golem's delivery of the results holds the rest
        MachineBatch left = batch.get().withCollected(moved, batch.get().loadedTicks());
        if (left.claim() > 0) {
            Workshops.of(level).putBatch(left);
        } else {
            Workshops.of(level).removeBatch(key);
        }
        golem.setCraftRun(new CraftRun(CraftStage.DELIVER, batch.get().purpose(), batch.get().recipe(), 0));
        golem.syncCraftClaim();
    }

    /**
     * Nothing to collect now: the golem waits, as the other behaviours do.
     */
    @Override
    protected void onNoTarget(ServerLevel level, GolemEntity golem) {
    }
}
