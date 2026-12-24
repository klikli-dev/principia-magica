// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.storage;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.entity.GolemTask;
import com.klikli_dev.principiamagica.content.golem.job.crafting.RunChooser;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems.StorageContainer;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.registry.MemoryModuleTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Carries the golem's items to their sorted homes. A sorted container takes the carried stacks it already holds the kind of. Only when no
 * sorted container has room for a carried stack does the golem return it to a catch-all container, which is the fallback that keeps the
 * carry free. Items never move back into the sorted containers from a catch-all, so every move is to a strictly better rank.
 * <p>
 * An intake container is never a destination, with one exception: a carried stack with no sorted home and no catch-all with room goes back to
 * an intake container with room. It is not collected from there again unless such a place appears.
 */
public class DeliverSorted extends MoveToAndInteract {
    private static final int PAUSE_TICKS = 2;
    private static final int IDLE_COOLDOWN_TICKS = 100;

    public DeliverSorted() {
        super(Map.of(
                MemoryModuleTypeRegistry.STORAGE_PAUSE.value(), MemoryStatus.VALUE_ABSENT,
                MemoryModuleTypeRegistry.STORAGE_DELIVER_COOLDOWN.value(), MemoryStatus.VALUE_ABSENT
        ), 1.0F); // storage trips walk at full speed, other jobs keep the work speed of 0.6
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
        if (StorageCarry.isEmpty(golem)) {
            return Optional.empty();
        }

        return golem.getWorkplace(level).flatMap(workplace -> {
            Optional<BlockPos> sorted = nearestAccepting(level, golem, workplace, StorageItems.containers(level, workplace, StorageRank.SORTED), false);
            if (sorted.isPresent()) {
                return sorted;
            }

            Optional<BlockPos> catchAll = nearestAccepting(level, golem, workplace, StorageItems.containers(level, workplace, StorageRank.CATCH_ALL), true);
            if (catchAll.isPresent()) {
                return catchAll;
            }

            // Last resort: a carried stack with nowhere else to go returns to an intake container, which the golem does not collect it from again
            // unless a place for it appears. Intake never takes anything else.
            return StorageItems.containers(level, workplace, StorageRank.INTAKE).stream()
                    .filter(container -> isAvailable(level, golem, container.pos()))
                    .filter(container -> acceptsAsReturn(level, golem, workplace, container))
                    .map(StorageContainer::pos)
                    .min(Comparator.comparingDouble(pos -> pos.distSqr(golem.blockPosition())));
        });
    }

    /**
     * @return true if the intake takes a carried stack that has no sorted home and no catch-all with room
     */
    private static boolean acceptsAsReturn(ServerLevel level, GolemEntity golem, Workplace workplace, StorageContainer container) {
        for (int slot = 0; slot < golem.carrySlotCount(); slot++) {
            ItemStack stack = golem.getCarriedSlot(slot);
            if (!stack.isEmpty() && simulate(container.handler(), stack) > 0 && !StorageItems.hasDestination(level, golem, workplace, stack)) {
                return true;
            }
        }

        return false;
    }

    /**
     * @param fallback true for the catch-all containers: only stacks no sorted container has room for are accepted there
     */
    private static Optional<BlockPos> nearestAccepting(ServerLevel level, GolemEntity golem, Workplace workplace, List<StorageContainer> containers, boolean fallback) {
        return containers.stream()
                .filter(container -> isAvailable(level, golem, container.pos()))
                .filter(container -> accepts(level, golem, workplace, container, fallback))
                .map(StorageContainer::pos)
                .min(Comparator.comparingDouble(pos -> pos.distSqr(golem.blockPosition())));
    }

    private static boolean accepts(ServerLevel level, GolemEntity golem, Workplace workplace, StorageContainer container, boolean fallback) {
        for (int slot = 0; slot < golem.carrySlotCount(); slot++) {
            ItemStack stack = golem.getCarriedSlot(slot);
            if (stack.isEmpty() || !StorageItems.accepts(level, container, stack)) {
                continue;
            }

            if (simulate(container.handler(), stack) > 0 && (!fallback || !StorageItems.hasSortedRoom(level, golem, workplace, stack))) {
                return true;
            }
        }

        return false;
    }

    private static int simulate(ResourceHandler<ItemResource> handler, ItemStack stack) {
        return StorageItems.simulateInsert(handler, stack, stack.getCount());
    }

    @Override
    protected boolean isTargetValid(ServerLevel level, GolemEntity golem, BlockPos pos) {
        return level.isLoaded(pos) && !StorageCarry.isEmpty(golem) && this.destinationHandler(level, golem, pos) != null;
    }

    private ResourceHandler<ItemResource> destinationHandler(ServerLevel level, GolemEntity golem, BlockPos pos) {
        return golem.getWorkplace(level)
                .flatMap(workplace -> ContainerAccess.linkAt(workplace, pos, role -> StorageRank.ofRole(role) != null))
                .map(link -> ContainerAccess.itemHandler(level, link))
                .orElse(null);
    }

    /**
     * Nothing takes the carried items right now: the golem holds them, reports the full storage and rescans only after a while.
     */
    @Override
    protected void onNoTarget(ServerLevel level, GolemEntity golem) {
        if (!StorageCarry.isEmpty(golem)) {
            golem.getBrain().setMemory(MemoryModuleTypeRegistry.STORAGE_DELIVER_COOLDOWN.value(), IDLE_COOLDOWN_TICKS);
            golem.reportBlocker(GolemStatus.STORAGE_FULL);
        }
    }

    @Override
    protected void interact(ServerLevel level, GolemEntity golem, BlockPos pos) {
        Workplace workplace = golem.getWorkplace(level).orElse(null);
        ContainerLink link = workplace == null ? null : ContainerAccess.linkAt(workplace, pos, role -> StorageRank.ofRole(role) != null).orElse(null);
        ResourceHandler<ItemResource> handler = link == null ? null : ContainerAccess.itemHandler(level, link);
        if (workplace == null || handler == null) {
            golem.getBrain().setMemory(MemoryModuleTypeRegistry.STORAGE_DELIVER_COOLDOWN.value(), IDLE_COOLDOWN_TICKS);
            return;
        }

        StorageRank rank = StorageRank.ofRole(link.role());
        StorageItems.StorageContainer target = StorageItems.containerOf(level, link, rank, handler);
        int moved = 0;
        for (int slot = 0; slot < golem.carrySlotCount(); slot++) {
            ItemStack stack = golem.getCarriedSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }

            if (rank == StorageRank.INTAKE) {
                // An intake only takes what has nowhere else to go, see acceptsAsReturn
                if (StorageItems.hasDestination(level, golem, workplace, stack)) {
                    continue;
                }
            } else if (!StorageItems.accepts(level, target, stack)) {
                continue;
            }

            // A catch-all only takes what no sorted container has room for, see the class comment.
            if (rank == StorageRank.CATCH_ALL && StorageItems.hasSortedRoom(level, golem, workplace, stack)) {
                continue;
            }

            try (Transaction transaction = Transaction.openRoot()) {
                int inserted = handler.insert(ItemResource.of(stack), stack.getCount(), transaction);
                if (inserted > 0) {
                    transaction.commit();
                    golem.setCarriedSlot(slot, stack.copyWithCount(stack.getCount() - inserted));
                    moved += inserted;
                }
            }
        }

        if (moved > 0) {
            // Items that reached storage can be a place's ingredients or stock now: the golems of the workshop look again
            RunChooser.wakeScope(level, golem);
            golem.getBrain().setMemory(MemoryModuleTypeRegistry.STORAGE_PAUSE.value(), PAUSE_TICKS);
        } else {
            golem.getBrain().setMemory(MemoryModuleTypeRegistry.STORAGE_DELIVER_COOLDOWN.value(), IDLE_COOLDOWN_TICKS);
            golem.reportBlocker(GolemStatus.STORAGE_FULL);
        }
    }
}
