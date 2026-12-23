// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.entity.GolemTask;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems.StorageContainer;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.registry.MemoryModuleTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.item.ItemStack;

import java.util.Comparator;
import java.util.Map;
import java.util.Optional;

/**
 * Returns what the pouch holds to the storage, when no run needs it: ingredients left over from a batch, remainders, and results that have no
 * stock target any more. Only a sorted or catch-all container takes items, and only those it admits, see {@link StorageItems#accepts}.
 * <p>
 * Items the storage cannot take stay in the pouch, and the golem reports no room until one fits.
 */
public class ReturnLeftovers extends MoveToAndInteract {

    public ReturnLeftovers() {
        super(Map.of(MemoryModuleTypeRegistry.CRAFT_RETURN_COOLDOWN.value(), MemoryStatus.VALUE_ABSENT), 1.0F);
    }

    @Override
    protected GolemTask.TaskType taskType() {
        return GolemTask.TaskType.DELIVER;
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
        if (!this.hasLeftovers(golem)) {
            return Optional.empty();
        }

        return golem.getWorkplace(level).flatMap(workplace -> CraftPlanning.returnTargets(level, workplace).stream()
                .filter(container -> isAvailable(level, golem, container.pos()))
                .filter(container -> this.accepts(level, golem, container))
                .map(StorageContainer::pos)
                .min(Comparator.comparingDouble(pos -> pos.distSqr(golem.blockPosition()))));
    }

    /**
     * @return true if the golem holds leftovers and no run is open: during a run the pouch is the run's own
     */
    private boolean hasLeftovers(GolemEntity golem) {
        return golem.getCraftRun() == null && !golem.getPouch().isEmpty();
    }

    private boolean accepts(ServerLevel level, GolemEntity golem, StorageContainer container) {
        for (int slot = 0; slot < CraftPouch.SIZE; slot++) {
            ItemStack stack = golem.getPouch().get(slot);
            if (!stack.isEmpty() && StorageItems.accepts(level, container, stack) && CraftPlanning.simulateInto(level, container, stack) > 0) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected boolean isTargetValid(ServerLevel level, GolemEntity golem, BlockPos pos) {
        return level.isLoaded(pos) && this.hasLeftovers(golem) && golem.getWorkplace(level)
                .map(workplace -> CraftPlanning.returnTargets(level, workplace).stream().anyMatch(container -> container.pos().equals(pos)))
                .orElse(false);
    }

    @Override
    protected void interact(ServerLevel level, GolemEntity golem, BlockPos pos) {
        Optional<Workplace> workplace = golem.getWorkplace(level);
        Optional<StorageContainer> container = workplace.flatMap(current -> CraftPlanning.returnTargets(level, current).stream()
                .filter(candidate -> candidate.pos().equals(pos))
                .findFirst());
        if (container.isEmpty()) {
            golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_RETURN_COOLDOWN.value(), CraftPlanning.COOLDOWN_TICKS);
            return;
        }

        if (CraftPlanning.returnInto(level, container.get(), golem.getPouch()) == 0) {
            golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_RETURN_COOLDOWN.value(), CraftPlanning.COOLDOWN_TICKS);
        }
    }

    /**
     * Nothing takes the leftovers right now: the golem reports no room and rescans only now and then.
     */
    @Override
    protected void onNoTarget(ServerLevel level, GolemEntity golem) {
        if (this.hasLeftovers(golem)) {
            golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_RETURN_COOLDOWN.value(), CraftPlanning.COOLDOWN_TICKS);
            golem.reportBlocker(GolemStatus.NO_ROOM);
        }
    }
}
