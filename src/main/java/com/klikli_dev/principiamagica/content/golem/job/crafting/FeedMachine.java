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
 * A machine with a batch already runs no second one, and a machine whose input does not take a craft is not fed: the golem waits, the run keeps its
 * pouch. The golem never puts fuel into a machine, see {@link MachineBatches#feed}.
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
     * The machine of a run that is ready to feed: a machine run in the craft stage with whole crafts left and their ingredients in the pouch, and a
     * free machine of its block in the golem's workshop.
     */
    @Override
    protected Optional<BlockPos> findTarget(ServerLevel level, GolemEntity golem) {
        Optional<MachineRecipe> machine = feedable(level, golem);
        if (machine.isEmpty()) {
            return Optional.empty();
        }

        return WorkshopBoards.boardWorkshopOf(level, golem).flatMap(workshop -> MachineBatches.freeMachine(level, workshop, machine.get()));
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

    @Override
    protected boolean isTargetValid(ServerLevel level, GolemEntity golem, BlockPos pos) {
        return feedable(level, golem).isPresent() && level.isLoaded(pos) && Workshops.of(level).batchAt(GlobalPos.of(level.dimension(), pos)).isEmpty();
    }

    /**
     * Feeds the machine: the whole crafts the pouch and the machine take go in, in one step, with the batch that owes them. The run keeps the crafts
     * that did not go in, and goes back to gathering for them.
     */
    @Override
    protected void interact(ServerLevel level, GolemEntity golem, BlockPos pos) {
        CraftRun run = golem.getCraftRun();
        if (run == null || !(run.recipe() instanceof MachineRecipe recipe)) {
            return;
        }

        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        Optional<WorkshopPart> part = workshop.flatMap(found -> found.partAt(pos)).filter(found -> found.machine().isPresent());
        if (workshop.isEmpty() || part.isEmpty()) {
            return;
        }

        Machine machine = part.get().machine().get();
        int before = MachineBatches.outputOf(level, pos, machine, recipe.result());
        int fed = MachineBatches.feed(level, pos, machine, recipe, golem.getPouch(), run.crafts());
        if (fed == 0) {
            // The input takes no craft now: the run keeps its pouch and tries again on the next scan of this behaviour
            return;
        }

        // The claim changes hands in this step: the run gives up the fed crafts, and the batch takes them
        Workshops.of(level).putBatch(MachineBatch.started(workshop.get().id(), GlobalPos.of(level.dimension(), pos), run.purpose(),
                MachineBatches.batchRecipe(level, recipe), fed, before));
        int left = run.crafts() - fed;
        if (left <= 0) {
            golem.endCraftRun();
        } else {
            golem.setCraftRun(run.withCrafts(left).withStage(CraftStage.GATHER));
        }
        golem.syncCraftClaim();
    }

    /**
     * Nothing to feed now: the run waits with its pouch. This behaviour has no cooldown of its own: the gathering of the same run and the other
     * behaviours must not be held back by it, so it is only asked again on the next scan.
     */
    @Override
    protected void onNoTarget(ServerLevel level, GolemEntity golem) {
    }
}
