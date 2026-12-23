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
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems.StorageContainer;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.registry.MemoryModuleTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Starts a run when a container needs a craft, and gathers the ingredients of the batch into the pouch. Each interaction takes the first missing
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
            run = this.start(level, golem, workplace.get());
            if (run == null) {
                return Optional.empty();
            }
        }

        if (run.stage() != CraftStage.GATHER) {
            return Optional.empty();
        }

        Optional<Ingredient> missing = this.missing(level, golem, run);
        if (missing.isEmpty()) {
            return Optional.empty();
        }

        return CraftPlanning.linked(level, workplace.get()).stream()
                .filter(container -> isAvailable(level, golem, container.pos()))
                .filter(container -> canGive(level, container, missing.get()))
                .map(StorageContainer::pos)
                .min(Comparator.comparingDouble(pos -> pos.distSqr(golem.blockPosition())));
    }

    /**
     * Starts a run for the nearest sorted container that is short of the tablet's result. The batch is cut to {@link CraftPlanning#BATCH_MAX}.
     *
     * @return the new run, or null if no container needs a craft or the tablet does not resolve
     */
    private @Nullable CraftRun start(ServerLevel level, GolemEntity golem, Workplace workplace) {
        Optional<TabletRecipes.Resolved> resolved = CraftPlanning.resolveTablet(level, golem);
        if (resolved.isEmpty()) {
            return null;
        }

        return CraftPlanning.findGoal(level, golem, workplace, resolved.get().result())
                .map(goal -> new CraftRun(CraftStage.GATHER, new CraftPurpose.Stock(goal.container().key()), resolved.get().result(), goal.crafts()))
                .map(run -> {
                    golem.setCraftRun(run);
                    return run;
                })
                .orElse(null);
    }

    /**
     * @return the first ingredient the pouch lacks for the run's batch, or empty if it holds all of it
     */
    private Optional<Ingredient> missing(ServerLevel level, GolemEntity golem, CraftRun run) {
        return CraftPlanning.cellsOf(level, golem)
                .flatMap(cells -> CraftPlanning.shortfall(golem.getPouch(), cells, run.crafts()).missing());
    }

    private static boolean canGive(ServerLevel level, StorageContainer container, Ingredient ingredient) {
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

    private Optional<StorageContainer> linkedAt(ServerLevel level, GolemEntity golem, BlockPos pos) {
        return golem.getWorkplace(level).flatMap(workplace -> CraftPlanning.linked(level, workplace).stream()
                .filter(container -> container.pos().equals(pos))
                .findFirst());
    }

    @Override
    protected void interact(ServerLevel level, GolemEntity golem, BlockPos pos) {
        CraftRun run = golem.getCraftRun();
        Optional<StorageContainer> container = this.linkedAt(level, golem, pos);
        Optional<Ingredient> missing = run == null ? Optional.empty() : this.missing(level, golem, run);
        if (run == null || container.isEmpty() || missing.isEmpty()) {
            golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_GATHER_COOLDOWN.value(), CraftPlanning.COOLDOWN_TICKS);
            return;
        }

        int moved = CraftPlanning.gatherFrom(level, container.get(), missing.get(), run.crafts(), golem.getPouch());
        if (moved == 0) {
            golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_GATHER_COOLDOWN.value(), CraftPlanning.COOLDOWN_TICKS);
            golem.reportBlocker(golem.getPouch().isFull() ? GolemStatus.NO_ROOM : GolemStatus.MISSING_INGREDIENT);
        }
    }

    /**
     * Nothing more to gather. A run that holds some crafts' ingredients goes on with those; one that holds none ends, and its pouch goes back to
     * the storage. Without a run, the golem reports why it has nothing to do.
     */
    @Override
    protected void onNoTarget(ServerLevel level, GolemEntity golem) {
        CraftRun run = golem.getCraftRun();
        if (run == null) {
            golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_GATHER_COOLDOWN.value(), CraftPlanning.COOLDOWN_TICKS);
            // Nothing to do is only a stuck reason when no sorted container keeps the tablet's result in stock at all. A container that is full
            // is not reported here: the craft stage reports what it runs into.
            Optional<TabletRecipes.Resolved> resolved = CraftPlanning.resolveTablet(level, golem);
            if (resolved.isPresent() && golem.getWorkplace(level).map(workplace -> !CraftPlanning.anyStockTarget(level, workplace, resolved.get().result())).orElse(true)) {
                golem.reportBlocker(GolemStatus.NO_TARGET);
            }
            return;
        }

        if (run.stage() != CraftStage.GATHER) {
            return;
        }

        Optional<List<Optional<Ingredient>>> cells = CraftPlanning.cellsOf(level, golem);
        Shortfall shortfall = cells.map(list -> CraftPlanning.shortfall(golem.getPouch(), list, run.crafts()))
                .orElse(new Shortfall(0, Optional.empty()));
        if (shortfall.achievable() > 0) {
            golem.setCraftRun(run.withStage(CraftStage.CRAFT).withCrafts(shortfall.achievable()));
            return;
        }

        golem.endCraftRun();
        golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_GATHER_COOLDOWN.value(), CraftPlanning.COOLDOWN_TICKS);
        golem.reportBlocker(GolemStatus.MISSING_INGREDIENT);
    }
}
