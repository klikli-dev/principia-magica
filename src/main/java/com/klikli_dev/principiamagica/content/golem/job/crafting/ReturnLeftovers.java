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
import com.klikli_dev.principiamagica.content.golem.workshop.MachineFuel;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionCrafts;
import com.klikli_dev.principiamagica.registry.MemoryModuleTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.item.ItemStack;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Returns what the pouch holds to the storage, when no run needs it: ingredients left over from a batch, remainders, and results that have no
 * stock target any more. Each leftover goes to the best home the storage offers, in this order: a sorted container that admits it, a catch-all,
 * the intake, and as the last resort any linked container with room. See {@link CraftPlanning#returnTier}.
 * <p>
 * The return comes before any new run, so a golem never starts a run with leftovers of an earlier one. Leftovers no container has room for stay in
 * the pouch, and the golem reports no room until one fits.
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

        return golem.getWorkplace(level).flatMap(workplace -> {
            List<StorageContainer> containers = CraftPlanning.linked(level, workplace);
            return containers.stream()
                    .filter(container -> isAvailable(level, golem, container.pos()))
                    .filter(container -> CraftPlanning.offeredTier(level, containers, container, golem.getPouch()) != CraftPlanning.NO_TIER)
                    .min(Comparator.<StorageContainer>comparingInt(container -> CraftPlanning.offeredTier(level, containers, container, golem.getPouch()))
                            .thenComparingDouble(container -> container.pos().distSqr(golem.blockPosition())))
                    .map(StorageContainer::pos);
        });
    }

    /**
     * @return true if the golem holds leftovers and no run is open: during a run the pouch is the run's own. The fuel a golem brings to a machine
     * is not a leftover while the claim lasts, see {@link FuelMachine}.
     */
    private boolean hasLeftovers(GolemEntity golem) {
        // The raw items a golem carries for a production are not leftovers: see CollectForProduction
        return golem.getCraftRun() == null && golem.getLoad() == null && !golem.getPouch().isEmpty() && !MachineFuel.carries(golem.getUUID())
                && !ProductionCrafts.working(golem);
    }

    @Override
    protected boolean isTargetValid(ServerLevel level, GolemEntity golem, BlockPos pos) {
        return level.isLoaded(pos) && this.hasLeftovers(golem) && this.linkedAt(level, golem, pos).isPresent();
    }

    private Optional<StorageContainer> linkedAt(ServerLevel level, GolemEntity golem, BlockPos pos) {
        return golem.getWorkplace(level).flatMap(workplace -> CraftPlanning.linked(level, workplace).stream()
                .filter(container -> container.pos().equals(pos))
                .findFirst());
    }

    @Override
    protected void interact(ServerLevel level, GolemEntity golem, BlockPos pos) {
        Optional<StorageContainer> container = this.linkedAt(level, golem, pos);
        if (container.isEmpty() || !this.hasLeftovers(golem)) {
            this.cooldown(golem);
            return;
        }

        List<StorageContainer> containers = golem.getWorkplace(level).map(workplace -> CraftPlanning.linked(level, workplace)).orElse(List.of());
        StorageContainer target = container.get();
        int moved = CraftPlanning.returnInto(target, golem.getPouch(), stack -> {
            int best = CraftPlanning.bestReturnTier(level, containers, stack);
            return best != CraftPlanning.NO_TIER && CraftPlanning.returnTier(level, target, stack) == best;
        });
        if (moved == 0) {
            this.cooldown(golem);
        } else {
            // Items that reached storage can be a place's ingredients or stock now: the golems of the workshop look again
            RunChooser.wakeScope(level, golem);
        }
    }

    private void cooldown(GolemEntity golem) {
        golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_RETURN_COOLDOWN.value(), CraftPlanning.COOLDOWN_TICKS);
    }

    /**
     * Nothing takes the leftovers right now. The golem reports no room only when no linked container has room for any of them, and rescans only
     * now and then.
     */
    @Override
    protected void onNoTarget(ServerLevel level, GolemEntity golem) {
        if (!this.hasLeftovers(golem)) {
            return;
        }

        this.cooldown(golem);
        boolean anyRoom = golem.getWorkplace(level).map(workplace -> CraftPlanning.linked(level, workplace).stream()
                        .anyMatch(container -> CraftPlanning.offeredTier(level, CraftPlanning.linked(level, workplace), container, golem.getPouch()) != CraftPlanning.NO_TIER))
                .orElse(false);
        if (!anyRoom) {
            golem.reportBlocker(GolemStatus.NO_ROOM);
        }
    }
}
