// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemTask;
import com.klikli_dev.principiamagica.content.golem.workshop.Machine;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.Optional;

/**
 * Feeds a machine run: walks to a free marked machine of the run's block and puts the whole crafts it holds ingredients for into the machine's input.
 * The crafts become a batch of the machine at once, in the same step that gives them up from the run: the claim goes from the golem to the batch,
 * see {@link MachineBatch}. A run with crafts left goes back to gathering for them, and a run that is fed in full ends, so the golem is free.
 * <p>
 * A machine is free for the golem only if it has no batch, its output is empty, it takes one craft now, and no other golem reserved it, see
 * {@link MachineBatches#freeMachine}. The golem reserves the machine it walks to. A golem that finds no free machine for about 10 seconds ends its run,
 * and its pouch goes back to storage, so it can do other work. The golem puts only the recipe's ingredients into the machine's input, see
 * {@link MachineBatches#feed}.
 */
public class FeedMachine extends MoveToAndInteract {

    public FeedMachine() {
        super(Map.of(), 1.0F);
    }

    @Override
    protected GolemTask.TaskType taskType() {
        return GolemTask.TaskType.CRAFT;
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
     * The machine of a run that is ready to feed: a free machine of its block in the golem's workshop, reserved for the golem now.
     */
    @Override
    protected Optional<BlockPos> findTarget(ServerLevel level, GolemEntity golem) {
        if (golem.getLoad() != null) {
            // A golem carrying a production's raw items only delivers them, see CollectForProduction
            return Optional.empty();
        }
        Optional<MachineRecipe> machine = feedable(level, golem);
        if (machine.isEmpty()) {
            MachineBatches.release(golem.getUUID());
            return Optional.empty();
        }

        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        if (workshop.isEmpty()) {
            if (!golem.hasValidMachine(level, machine.get()) || golem.getOwnBatch() != null) {
                return Optional.empty();
            }
            BlockPos pos = golem.getWorkstation();
            Machine data = Machine.of(machine.get().block());
            if (pos != null && !MachineBatches.machineOccupied(level, GlobalPos.of(level.dimension(), pos), golem.getUUID())
                    && !MachineBatches.coolingDown(level, pos, machine.get())
                    && MachineBatches.outputFree(level, pos, data, machine.get(), golem)
                    && MachineBatches.acceptsOneCraft(level, pos, data, machine.get())) {
                MachineBatches.clearWait(golem.getUUID());
                MachineBatches.reserve(level, pos, golem.getUUID());
                return Optional.of(pos);
            }
            return Optional.empty();
        }

        Optional<BlockPos> free = workshop
                .flatMap(found -> MachineBatches.freeMachine(level, found, machine.get(), golem.getUUID()));
        if (free.isPresent()) {
            MachineBatches.clearWait(golem.getUUID());
            MachineBatches.reserve(level, free.get(), golem.getUUID());
        }
        return free;
    }

    /**
     * @return the recipe of the golem's run when the run can be fed now: a machine run in the craft stage, with crafts left, the ingredients of one
     * craft at least in the pouch
     */
    private static Optional<MachineRecipe> feedable(ServerLevel level, GolemEntity golem) {
        CraftRun run = golem.getCraftRun();
        if (run == null || run.stage() != CraftStage.CRAFT || run.crafts() <= 0 || !(run.recipe() instanceof MachineRecipe machine)) {
            return Optional.empty();
        }

        return CraftPlanning.shortfall(level, golem, run.withCrafts(1)).achievable() > 0 ? Optional.of(machine) : Optional.empty();
    }

    /**
     * @return the marked machine of the golem's workshop at the position, if it is one
     */
    private static Optional<Machine> machineAt(ServerLevel level, GolemEntity golem, BlockPos pos) {
        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        if (workshop.isEmpty()) {
            CraftRun run = golem.getCraftRun();
            if (run != null && run.recipe() instanceof MachineRecipe recipe && pos.equals(golem.getWorkstation())
                    && golem.hasValidMachine(level, recipe)) {
                return Optional.of(Machine.of(recipe.block()));
            }
            return Optional.empty();
        }
        return workshop.flatMap(found -> found.partAt(pos)).flatMap(WorkshopPart::machine);
    }

    @Override
    protected boolean isTargetValid(ServerLevel level, GolemEntity golem, BlockPos pos) {
        Optional<Machine> machine = machineAt(level, golem, pos);
        boolean hasBatch = WorkshopBoards.boardWorkshopOf(level, golem).isPresent()
                ? Workshops.of(level).batchAt(GlobalPos.of(level.dimension(), pos)).isPresent()
                : golem.getOwnBatch() != null || MachineBatches.machineOccupied(level, GlobalPos.of(level.dimension(), pos), golem.getUUID());
        Optional<MachineRecipe> feedable = feedable(level, golem);
        return feedable.isPresent() && level.isLoaded(pos) && machine.isPresent()
                && !hasBatch
                && !MachineBatches.coolingDown(level, pos, feedable.get())
                && !MachineBatches.reservedByOther(level, GlobalPos.of(level.dimension(), pos), golem.getUUID())
                && MachineBatches.outputFree(level, pos, machine.get(), feedable.get(), golem);
    }

    /**
     * Feeds the machine: the whole crafts the pouch and the machine take go in, in one step, with the batch that owes them. The run keeps the crafts
     * that did not go in, and goes back to gathering for them. The reservation ends with the feed.
     */
    @Override
    protected void interact(ServerLevel level, GolemEntity golem, BlockPos pos) {
        CraftRun run = golem.getCraftRun();
        if (run == null || !(run.recipe() instanceof MachineRecipe recipe)) {
            return;
        }

        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        Optional<Machine> machine = machineAt(level, golem, pos);
        if (machine.isEmpty() || !MachineBatches.outputFree(level, pos, machine.get(), recipe, golem)) {
            return;
        }
        if (workshop.isPresent() && Workshops.of(level).batchAt(GlobalPos.of(level.dimension(), pos)).isPresent()) {
            return;
        }
        if (workshop.isEmpty() && (golem.getOwnBatch() != null
                || MachineBatches.machineOccupied(level, GlobalPos.of(level.dimension(), pos), golem.getUUID()))) {
            return;
        }

        int fed = MachineBatches.feed(level, pos, machine.get(), recipe, golem.getPouch(), run.crafts());
        if (fed == 0) {
            // The input takes no craft now: the run keeps its pouch and waits for a machine, see onNoTarget
            return;
        }

        // The claim changes hands in this step: the run gives up the fed crafts, and the batch takes them
        if (workshop.isPresent()) {
            Workshops.of(level).putBatch(MachineBatch.started(workshop.get().id(), GlobalPos.of(level.dimension(), pos), run.purpose(),
                    recipe, fed));
        } else {
            golem.setOwnBatch(MachineBatch.started(golem.getUUID(), GlobalPos.of(level.dimension(), pos), run.purpose(),
                    recipe, fed));
        }
        MachineBatches.release(golem.getUUID());
        int left = run.crafts() - fed;
        if (left <= 0) {
            golem.endCraftRun();
        } else {
            golem.setCraftRun(run.withCrafts(left).withStage(CraftStage.GATHER));
        }
        golem.syncCraftClaim();
    }

    /**
     * No free machine now: the run waits with its pouch. A golem that has waited {@link MachineBatches#NO_MACHINE_TICKS} ends its run, so it can do other
     * work; the pouch goes back to storage with the leftovers.
     */
    @Override
    protected void onNoTarget(ServerLevel level, GolemEntity golem) {
        if (feedable(level, golem).isEmpty()) {
            return;
        }

        if (MachineBatches.waitedTooLong(level, golem.getUUID())) {
            MachineBatches.release(golem.getUUID());
            golem.endCraftRun();
            golem.syncCraftClaim();
        }
    }
}
