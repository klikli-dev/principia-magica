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
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.registry.MemoryModuleTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.Optional;

/**
 * Puts the results of a finished batch into the container the run is for. The run ends when the pouch holds no more results of it. A full
 * container keeps the results in the pouch, with the status "no room", until it has room.
 * <p>
 * If the container is gone, the run ends at once: its results stay in the pouch and go back to the storage with the other leftovers.
 */
public class DeliverCrafted extends MoveToAndInteract {

    public DeliverCrafted() {
        super(Map.of(MemoryModuleTypeRegistry.CRAFT_DELIVER_COOLDOWN.value(), MemoryStatus.VALUE_ABSENT), 1.0F);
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
        CraftRun run = golem.getCraftRun();
        if (run == null || run.stage() != CraftStage.DELIVER) {
            return Optional.empty();
        }

        if (golem.getPouch().count(stack -> ItemStack.isSameItemSameComponents(stack, run.result())) == 0) {
            golem.endCraftRun();
            return Optional.empty();
        }

        // An order that is gone or finished ends the run: its results go back to storage as leftovers.
        if (CraftPlanning.endIfOrderGone(level, golem)) {
            return Optional.empty();
        }

        // A gone container ends the run, and the golem says so. An unloaded one is paused: the results stay in the pouch until the chunk loads.
        CraftPlanning.TargetState state = CraftPlanning.stockState(level, golem, run.purpose(), run.result());
        if (state == CraftPlanning.TargetState.GONE) {
            golem.endCraftRun();
            golem.reportBlocker(GolemStatus.CONTAINER_UNREACHABLE);
            return Optional.empty();
        }

        // A full container keeps the run and its results in the pouch, and says so until it has room
        if (state == CraftPlanning.TargetState.FULL) {
            golem.reportBlocker(GolemStatus.STORAGE_FULL);
            return Optional.empty();
        }

        // An automatic order's place was chosen when the run started, and its seal may have changed since: the results go to a place that takes
        // them now, or back to storage with the other leftovers
        Optional<Order> automatic = CraftPlanning.automaticOrder(level, golem, run.purpose());
        if (automatic.isPresent()) {
            Optional<StorageContainer> current = CraftPlanning.stockOf(level, golem, run.purpose());
            if (current.isPresent() && StorageItems.accepts(level, current.get(), run.result())) {
                return current.map(StorageContainer::pos);
            }

            Optional<StorageContainer> other = CraftPlanning.automaticPlace(level, golem, automatic.get(), run.result());
            if (other.isEmpty()) {
                golem.endCraftRun();
                return Optional.empty();
            }

            golem.setCraftRun(new CraftRun(run.stage(), new CraftPurpose.Order(automatic.get().id(), other.get().key()), run.tablet(), run.crafts()));
            golem.syncCraftClaim();
            return Optional.of(other.get().pos());
        }

        return CraftPlanning.stockOf(level, golem, run.purpose()).map(StorageContainer::pos);
    }

    @Override
    protected boolean isTargetValid(ServerLevel level, GolemEntity golem, BlockPos pos) {
        CraftRun run = golem.getCraftRun();
        return run != null && run.stage() == CraftStage.DELIVER && level.isLoaded(pos)
                && CraftPlanning.stockOf(level, golem, run.purpose()).isPresent();
    }

    @Override
    protected void interact(ServerLevel level, GolemEntity golem, BlockPos pos) {
        CraftRun run = golem.getCraftRun();
        Optional<StorageContainer> stock = run == null ? Optional.empty() : CraftPlanning.stockOf(level, golem, run.purpose());
        if (run == null || stock.isEmpty()) {
            return;
        }

        // Only a place the player chose ignores its seal: an order's target or the workshop's delivery place. A stock run, and an automatic order,
        // keep the seal rule at the moment of delivery
        boolean sealed = CraftPlanning.automaticOrder(level, golem, run.purpose()).isPresent() || !(run.purpose() instanceof CraftPurpose.Order);
        int moved = CraftPlanning.deliverInto(level, stock.get(), golem.getPouch(), run.result(), CraftPlanning.deliveryLimit(level, golem, run.purpose()),
                sealed);
        if (moved > 0) {
            RunChooser.wakeScope(level, golem);
            CraftPlanning.recordDelivered(level, golem, run.purpose(), moved);
            if (golem.getPouch().count(stack -> ItemStack.isSameItemSameComponents(stack, run.result())) == 0) {
                golem.endCraftRun();
            } else if (CraftPlanning.endIfOrderGone(level, golem)) {
                // The order is finished: the rest of the results are surplus, and go back to storage
                return;
            } else {
                golem.syncCraftClaim();
            }
            return;
        }

        golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_DELIVER_COOLDOWN.value(), CraftPlanning.COOLDOWN_TICKS);
        golem.reportBlocker(GolemStatus.NO_ROOM);
    }

    /**
     * The stock container has no room for the results right now, so the golem waits and rescans later.
     */
    @Override
    protected void onNoTarget(ServerLevel level, GolemEntity golem) {
        CraftRun run = golem.getCraftRun();
        if (run != null && run.stage() == CraftStage.DELIVER) {
            golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_DELIVER_COOLDOWN.value(), CraftPlanning.COOLDOWN_TICKS);
        }
    }
}
