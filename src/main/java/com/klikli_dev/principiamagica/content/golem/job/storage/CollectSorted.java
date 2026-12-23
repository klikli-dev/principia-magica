// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.storage;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemTask;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems.Home;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems.StorageContainer;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.registry.MemoryModuleTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.Map;
import java.util.Optional;

/**
 * Takes items from a catch-all container into the golem's carry, for every item that has a sorted home with room. Fills the whole carry in
 * one visit, as several kinds if the container holds them. The items it takes are carried to their homes by {@link DeliverSorted}.
 */
public class CollectSorted extends MoveToAndInteract {
    private static final int PAUSE_TICKS = 2;
    private static final int IDLE_COOLDOWN_TICKS = 100;

    private @Nullable Container openContainer;

    public CollectSorted() {
        super(Map.of(
                MemoryModuleTypeRegistry.STORAGE_PAUSE.value(), MemoryStatus.VALUE_ABSENT,
                MemoryModuleTypeRegistry.STORAGE_COLLECT_COOLDOWN.value(), MemoryStatus.VALUE_ABSENT
        ), 0.6F);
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
    protected Optional<BlockPos> findTarget(ServerLevel level, GolemEntity golem) {
        if (!StorageCarry.hasFreeSlot(golem)) {
            return Optional.empty();
        }

        return golem.getWorkplace(level).flatMap(workplace -> StorageItems.containers(level, workplace, StorageRank.CATCH_ALL).stream()
                .filter(container -> isAvailable(level, golem, container.pos()))
                .filter(container -> this.hasCollectable(level, golem, workplace, container))
                .map(StorageContainer::pos)
                .min(Comparator.comparingDouble(pos -> pos.distSqr(golem.blockPosition()))));
    }

    /**
     * @return true if the container holds an item the golem can carry and that has a sorted home with room
     */
    private boolean hasCollectable(ServerLevel level, GolemEntity golem, Workplace workplace, StorageContainer container) {
        for (int slot = 0; slot < container.handler().size(); slot++) {
            ItemResource resource = container.handler().getResource(slot);
            if (resource.isEmpty()) {
                continue;
            }

            ItemStack stack = resource.toStack();
            int room = StorageCarry.room(golem, stack);
            if (room > 0 && StorageItems.home(level, golem, workplace, stack, Math.min(room, container.handler().getAmountAsInt(slot)), container.key()).isPresent()) {
                return true;
            }
        }

        return false;
    }

    @Override
    protected boolean isTargetValid(ServerLevel level, GolemEntity golem, BlockPos pos) {
        return level.isLoaded(pos) && StorageCarry.hasFreeSlot(golem) && this.catchAllHandler(level, golem, pos) != null;
    }

    private @Nullable ResourceHandler<ItemResource> catchAllHandler(ServerLevel level, GolemEntity golem, BlockPos pos) {
        return golem.getWorkplace(level)
                .flatMap(workplace -> ContainerAccess.linkAt(workplace, pos, role -> StorageRank.ofRole(role) == StorageRank.CATCH_ALL))
                .map(link -> ContainerAccess.itemHandler(level, link))
                .orElse(null);
    }

    /**
     * Idle: nothing to collect, so the catch-all containers are only rescanned after a while. A full carry skips the scan altogether.
     */
    @Override
    protected void onNoTarget(ServerLevel level, GolemEntity golem) {
        if (StorageCarry.hasFreeSlot(golem)) {
            golem.getBrain().setMemory(MemoryModuleTypeRegistry.STORAGE_COLLECT_COOLDOWN.value(), IDLE_COOLDOWN_TICKS);
        }
    }

    @Override
    protected void startInteraction(ServerLevel level, GolemEntity golem, BlockPos pos) {
        this.openContainer = ContainerAccess.containerAt(level, pos);
        if (this.openContainer != null) {
            golem.setOpenedContainerPos(pos);
            this.openContainer.startOpen(golem);
        }
    }

    @Override
    protected void stopInteraction(ServerLevel level, GolemEntity golem, BlockPos pos) {
        if (this.openContainer != null) {
            this.openContainer.stopOpen(golem);
            this.openContainer = null;
        }
        golem.setOpenedContainerPos(null);
    }

    @Override
    protected void interact(ServerLevel level, GolemEntity golem, BlockPos pos) {
        Workplace workplace = golem.getWorkplace(level).orElse(null);
        ContainerLink link = workplace == null ? null : ContainerAccess.linkAt(workplace, pos, role -> StorageRank.ofRole(role) == StorageRank.CATCH_ALL).orElse(null);
        ResourceHandler<ItemResource> handler = link == null ? null : ContainerAccess.itemHandler(level, link);
        if (workplace == null || handler == null) {
            golem.getBrain().setMemory(MemoryModuleTypeRegistry.STORAGE_COLLECT_COOLDOWN.value(), IDLE_COOLDOWN_TICKS);
            return;
        }

        BlockPos key = StorageItems.canonical(level, pos);
        int moved = 0;
        for (int slot = 0; slot < handler.size(); slot++) {
            ItemResource resource = handler.getResource(slot);
            if (resource.isEmpty()) {
                continue;
            }

            ItemStack template = resource.toStack();
            int room = StorageCarry.room(golem, template);
            if (room <= 0) {
                continue;
            }

            // The amount is capped by the carry and by the room of the home, so everything taken has a place to go.
            int amount = Math.min(room, handler.getAmountAsInt(slot));
            Optional<Home> home = StorageItems.home(level, golem, workplace, template, amount, key);
            if (home.isEmpty()) {
                continue;
            }

            amount = Math.min(amount, home.get().room());
            try (Transaction transaction = Transaction.openRoot()) {
                int extracted = handler.extract(slot, resource, amount, transaction);
                if (extracted > 0) {
                    // The room was checked above, so the whole extracted amount fits into the carry.
                    StorageCarry.insert(golem, resource.toStack(extracted));
                    transaction.commit();
                    moved += extracted;
                }
            }
        }

        if (moved > 0) {
            golem.getBrain().setMemory(MemoryModuleTypeRegistry.STORAGE_PAUSE.value(), PAUSE_TICKS);
        } else {
            golem.getBrain().setMemory(MemoryModuleTypeRegistry.STORAGE_COLLECT_COOLDOWN.value(), IDLE_COOLDOWN_TICKS);
        }
    }
}
