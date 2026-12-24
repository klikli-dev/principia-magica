// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.entity.GolemTask;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems.StorageContainer;
import com.klikli_dev.principiamagica.registry.MemoryModuleTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Crafts one item of the run, sitting down beside the stock container. Each craft takes {@link CraftPlanning#CRAFT_TICKS} at full work speed. The
 * golem sits with the craft animation, which is the task's animation, see {@link com.klikli_dev.principiamagica.content.golem.entity.GolemAnimations}.
 * <p>
 * When the pouch cannot craft, the run goes back to gathering. When the batch is done, it moves on to the deliver stage. When the stock container
 * is gone, the run ends and the pouch stays with the golem, to be returned to storage.
 */
public class CraftOnce extends MoveToAndInteract {

    public CraftOnce() {
        super(Map.of(MemoryModuleTypeRegistry.CRAFT_CRAFT_COOLDOWN.value(), MemoryStatus.VALUE_ABSENT), 1.0F);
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
     * A craft takes nothing from the container: the golem only sits beside it. The container is not reserved, so storage golems and other crafters
     * can use it while this golem crafts.
     */
    @Override
    protected boolean reserveTarget() {
        return false;
    }

    @Override
    protected int breakTicks(ServerLevel level, GolemEntity golem, BlockPos target) {
        return CraftPlanning.CRAFT_TICKS;
    }

    @Override
    protected Optional<BlockPos> findTarget(ServerLevel level, GolemEntity golem) {
        CraftRun run = golem.getCraftRun();
        if (run == null || run.tablet().isEmpty() || run.stage() != CraftStage.CRAFT || run.crafts() <= 0 || !this.canCraftOnce(level, golem, run)) {
            return Optional.empty();
        }

        return CraftPlanning.stockOf(level, golem, run.purpose()).map(StorageContainer::pos);
    }

    /**
     * @return true if the pouch holds the ingredients of the next craft
     */
    private boolean canCraftOnce(ServerLevel level, GolemEntity golem, CraftRun run) {
        return CraftPlanning.shortfall(level, golem, run.withCrafts(1)).achievable() > 0;
    }

    @Override
    protected boolean isTargetValid(ServerLevel level, GolemEntity golem, BlockPos pos) {
        CraftRun run = golem.getCraftRun();
        return run != null && run.stage() == CraftStage.CRAFT && run.crafts() > 0 && level.isLoaded(pos)
                && CraftPlanning.stockOf(level, golem, run.purpose()).isPresent();
    }

    @Override
    protected void interact(ServerLevel level, GolemEntity golem, BlockPos pos) {
        CraftRun run = golem.getCraftRun();
        if (run == null) {
            return;
        }

        switch (CraftPlanning.craftOnce(level, golem, run)) {
            case CRAFTED -> {
                int crafts = run.crafts() - 1;
                CraftStage stage = crafts == 0 ? CraftStage.DELIVER : CraftStage.CRAFT;
                golem.setCraftRun(run.withCrafts(crafts).withStage(stage));
            }
            case MISSING -> golem.setCraftRun(run.withStage(CraftStage.GATHER));
            case NO_ROOM -> {
                golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_CRAFT_COOLDOWN.value(), CraftPlanning.COOLDOWN_TICKS);
                golem.reportBlocker(GolemStatus.NO_ROOM);
            }
            case RECIPE_GONE -> {
                golem.endCraftRun();
                golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_CRAFT_COOLDOWN.value(), CraftPlanning.COOLDOWN_TICKS);
                golem.reportBlocker(GolemStatus.RECIPE_GONE);
            }
        }
    }

    /**
     * Nothing to craft at the moment. A finished batch moves to the deliver stage. A pouch that cannot craft sends the run back to gathering. A stock
     * container that is gone ends the run.
     */
    @Override
    protected void onNoTarget(ServerLevel level, GolemEntity golem) {
        CraftRun run = golem.getCraftRun();
        // A machine run is fed by FeedMachine, not crafted from the pouch
        if (run == null || run.tablet().isEmpty() || run.stage() != CraftStage.CRAFT) {
            return;
        }

        if (run.crafts() <= 0) {
            golem.setCraftRun(run.withStage(CraftStage.DELIVER));
            return;
        }

        switch (CraftPlanning.stockState(level, golem, run.purpose(), run.result())) {
            // Unloaded: the run keeps its pouch and its claim, and waits for the chunk to load
            case PAUSED -> {
            }
            // Full: the run waits until the container has room for the result
            case FULL -> golem.reportBlocker(GolemStatus.STORAGE_FULL);
            case GONE -> {
                golem.endCraftRun();
                golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_CRAFT_COOLDOWN.value(), CraftPlanning.COOLDOWN_TICKS);
                golem.reportBlocker(GolemStatus.CONTAINER_UNREACHABLE);
            }
            case PRESENT -> {
                if (this.canCraftOnce(level, golem, run)) {
                    golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_CRAFT_COOLDOWN.value(), CraftPlanning.COOLDOWN_TICKS);
                } else {
                    golem.setCraftRun(run.withStage(CraftStage.GATHER));
                }
            }
        }
    }
}
