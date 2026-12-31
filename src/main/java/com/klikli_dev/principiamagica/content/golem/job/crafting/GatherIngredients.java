// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.entity.GolemTask;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning.Shortfall;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.registry.MemoryModuleTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Starts a run when a container needs a craft, and gathers the ingredients of the batch into the pouch. A run starts only with a batch the
 * containers can supply, see {@link CraftPlanning#plan}; otherwise the golem touches nothing and reports why. Each interaction takes the missing
 * ingredient from the nearest linked container that holds one it may take, see {@link CraftPlanning#gatherFrom}. When the pouch holds the whole
 * batch, the run moves on to the craft stage. When nothing more can be gathered, the batch is cut to what the pouch holds, or ended if it holds
 * nothing for a craft.
 */
public class GatherIngredients extends MoveToAndInteract {

    public GatherIngredients() {
        super(Map.of(MemoryModuleTypeRegistry.CRAFT_GATHER_COOLDOWN.value(), MemoryStatus.VALUE_ABSENT), 1.0F);
    }

    @Override
    protected GolemTask.TaskType taskType() {
        return GolemTask.TaskType.GATHER;
    }

    @Override
    protected ItemStack displayItem(ServerLevel level, GolemEntity golem, BlockPos target) {
        return blockItem(level, target);
    }

    @Override
    protected BlockPos approachPos(ServerLevel level, GolemEntity golem, BlockPos target) {
        return ContainerAccess.standBeside(level, golem, target);
    }

    @Override
    protected Optional<BlockPos> findTarget(ServerLevel level, GolemEntity golem) {
        Optional<Workplace> workplace = golem.getWorkplace(level);
        if (workplace.isEmpty()) {
            return Optional.empty();
        }

        CraftRun run = golem.getCraftRun();
        if (run == null) {
            // A golem starts a run only once its pouch holds no leftovers of an earlier job: they go back to storage first, see ReturnLeftovers
            if (!golem.getPouch().isEmpty()) {
                return Optional.empty();
            }
            run = this.start(level, golem, workplace.get());
            if (run == null) {
                return Optional.empty();
            }
        }

        if (run.stage() != CraftStage.GATHER) {
            return Optional.empty();
        }

        Optional<Predicate<ItemStack>> missing = CraftPlanning.shortfall(level, golem, run).missing();
        if (missing.isEmpty()) {
            return Optional.empty();
        }

        return new StorageIndex(level, workplace.get()).supplies().stream()
                .filter(container -> isAvailable(level, golem, container.pos()))
                .filter(container -> canGive(level, container, missing.get()))
                .map(CraftContainer::pos)
                .min(Comparator.comparingDouble(pos -> pos.distSqr(golem.blockPosition())));
    }

    /**
     * Starts a run for the nearest sorted container that is short of the tablet's result, with the largest batch the containers can supply. A batch
     * that no container can supply starts nothing: the golem reports the blocker and waits.
     *
     * @return the new run, or null if no container needs a craft, the tablet does not resolve, or no batch fits
     */
    private @Nullable CraftRun start(ServerLevel level, GolemEntity golem, Workplace workplace) {
        RunChooser.Outcome outcome = RunChooser.choose(level, golem, workplace);
        if (outcome.choice().isEmpty()) {
            // The wait after a null start is set by onNoTarget, which knows whether the pass is finished, see RunChooser.awaitingNextTick
            outcome.blocked().ifPresent(blocked -> reportBlocked(golem, blocked.status(), blocked.missing()));
            return null;
        }

        RunChooser.Choice choice = outcome.choice().get();
        CraftRun run = new CraftRun(CraftStage.GATHER, choice.purpose(), choice.recipe(), choice.crafts());
        golem.setCraftRun(run);
        return run;
    }

    private static boolean canGive(ServerLevel level, CraftContainer container, Predicate<ItemStack> ingredient) {
        for (int slot = 0; slot < container.handler().size(); slot++) {
            ItemStack stack = container.handler().getResource(slot).toStack();

            if (!stack.isEmpty() && ingredient.test(stack) && CraftPlanning.takeable(level, container, stack) > 0) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected boolean isTargetValid(ServerLevel level, GolemEntity golem, BlockPos pos) {
        CraftRun run = golem.getCraftRun();
        return run != null && run.stage() == CraftStage.GATHER && level.isLoaded(pos) && this.linkedAt(level, golem, pos).isPresent();
    }

    private Optional<CraftContainer> linkedAt(ServerLevel level, GolemEntity golem, BlockPos pos) {
        return golem.getWorkplace(level).flatMap(workplace -> new StorageIndex(level, workplace).supplies().stream()
                .filter(container -> container.pos().equals(pos))
                .findFirst());
    }

    @Override
    protected void interact(ServerLevel level, GolemEntity golem, BlockPos pos) {
        CraftRun run = golem.getCraftRun();
        Optional<CraftContainer> container = this.linkedAt(level, golem, pos);
        Optional<Predicate<ItemStack>> missing = run == null ? Optional.empty() : CraftPlanning.shortfall(level, golem, run).missing();
        if (run == null || container.isEmpty() || missing.isEmpty()) {
            golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_GATHER_COOLDOWN.value(), CraftPlanning.COOLDOWN_TICKS);
            return;
        }

        int moved = CraftPlanning.gather(level, golem, run, container.get(), missing.get());
        if (moved == 0) {
            golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_GATHER_COOLDOWN.value(), rescanTicks(golem));
            reportBlocked(golem, golem.getPouch().isFull() ? GolemStatus.NO_ROOM : GolemStatus.MISSING_INGREDIENT,
                    CraftPlanning.shortfall(level, golem, run).missingItems());
        }
    }

    /**
     * @return how long a blocked golem waits before it looks again: the blocked rescan, plus the golem's own offset, so golems blocked on the same tick
     * do not call the chooser on the same ticks
     */
    private static int rescanTicks(GolemEntity golem) {
        return CraftPlanning.BLOCKED_RESCAN_TICKS + RunChooser.staggerOf(golem.getUUID());
    }

    /**
     * Reports why the golem cannot gather: a missing ingredient with the exact missing items for the next craft, or another blocker.
     */
    private static void reportBlocked(GolemEntity golem, GolemStatus blocker, List<MissingItem> missing) {
        if (blocker == GolemStatus.MISSING_INGREDIENT) {
            golem.reportMissing(missing);
        } else if (blocker == GolemStatus.WAITING_MACHINE) {
            golem.reportWaitingMachine(missing.isEmpty() ? ItemStack.EMPTY : missing.getFirst().item());
        } else {
            golem.reportBlocker(blocker, missing.isEmpty() ? ItemStack.EMPTY : missing.getFirst().item());
        }
    }

    /**
     * Nothing more to gather. A run that holds some crafts' ingredients goes on with those; one that holds none ends, and its pouch stays with the
     * golem. Without a run, the golem reports why it has nothing to do.
     */
    @Override
    protected void onNoTarget(ServerLevel level, GolemEntity golem) {
        CraftRun run = golem.getCraftRun();
        if (run == null) {
            // An unfinished pass or a held-back scan looks again on the next tick: no cooldown at all. A cooldown of one tick is not that: the
            // countdown behaviour ends one tick after it sets the cooldown, so the gather behaviour starts two ticks later. A finished pass waits,
            // staggered per golem.
            if (RunChooser.awaitingNextTick(golem.getUUID())) {
                golem.getBrain().eraseMemory(MemoryModuleTypeRegistry.CRAFT_GATHER_COOLDOWN.value());
            } else {
                golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_GATHER_COOLDOWN.value(), rescanTicks(golem));
            }
            // Nothing to do is only a blocked reason when the workshop keeps no stock target for the tablet's result.
            // A self-crafting golem has its own target, so never overwrite its blocker.
            if (golem.getOwnBatch() != null) {
                golem.reportWaitingMachine(MachineBatches.blockItem(golem.getOwnBatch().recipe().block()));
                return;
            }
            Optional<MachineBatch> workshopBatch = WorkshopBoards.boardWorkshopOf(level, golem)
                    .flatMap(workshop -> Workshops.of(level).batchesOf(workshop.id()).stream()
                            .filter(batch -> batch.claim() > 0)
                            .findFirst());
            if (workshopBatch.isPresent()) {
                GolemStatus active = golem.activeBlocker();
                if (active == GolemStatus.OK || active.isProblem()) {
                    golem.reportWaitingMachine(MachineBatches.blockItem(workshopBatch.get().recipe().block()));
                }
                return;
            }
            Optional<ItemStack> result = CraftPlanning.setupOf(level, golem).map(setup -> setup.resolved().result());
            if (!golem.hasSelfCraftTarget() && result.isPresent()) {
                if (WorkshopBoards.boardWorkshopOf(level, golem).isEmpty()) {
                    golem.reportBlocker(GolemStatus.IDLE_ZERO);
                } else if (!CraftPlanning.anyStockTarget(level, golem, result.get())) {
                    golem.reportBlocker(GolemStatus.NO_TARGET);
                }
            }
            return;
        }

        if (run.stage() != CraftStage.GATHER) {
            return;
        }

        Shortfall shortfall = CraftPlanning.shortfall(level, golem, run);
        if (shortfall.achievable() > 0) {
            golem.setCraftRun(run.withStage(CraftStage.CRAFT).withCrafts(shortfall.achievable()));
            return;
        }

        golem.endCraftRun();
        golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_GATHER_COOLDOWN.value(), CraftPlanning.COOLDOWN_TICKS);
        golem.reportMissing(shortfall.missingItems());
    }
}
