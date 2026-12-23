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
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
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
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Takes items out of storage into the golem's carry, when they have a better home:
 * <ul>
 * <li>from a catch-all container, every item that has a sorted home with room;</li>
 * <li>from a sealed sorted container, every misplaced item its seals do not admit, when it has a sorted home with room or a catch-all with
 * room. The items it takes are carried on by {@link DeliverSorted}.</li>
 * </ul>
 * It fills the whole carry in one visit, as several kinds if the container holds them.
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
    protected BlockPos approachPos(ServerLevel level, GolemEntity golem, BlockPos target) {
        return ContainerAccess.standBeside(level, golem, target);
    }

    @Override
    protected Optional<BlockPos> findTarget(ServerLevel level, GolemEntity golem) {
        if (!StorageCarry.hasFreeSlot(golem)) {
            return Optional.empty();
        }

        return golem.getWorkplace(level).flatMap(workplace -> {
            Stream<StorageContainer> catchAll = StorageItems.containers(level, workplace, StorageRank.CATCH_ALL).stream();
            Stream<StorageContainer> sealed = StorageItems.containers(level, workplace, StorageRank.SORTED).stream()
                    .filter(container -> !container.filters().isEmpty());
            return Stream.concat(catchAll, sealed)
                    .filter(container -> isAvailable(level, golem, container.pos()))
                    .filter(container -> this.hasCollectable(level, golem, workplace, container))
                    .map(StorageContainer::pos)
                    .min(Comparator.comparingDouble(pos -> pos.distSqr(golem.blockPosition())));
        });
    }

    /**
     * @return true if the container holds an item the golem can carry, and that has a destination: a sorted home with room, and for a
     * misplaced item also a catch-all with room
     */
    private boolean hasCollectable(ServerLevel level, GolemEntity golem, Workplace workplace, StorageContainer container) {
        for (int slot = 0; slot < container.handler().size(); slot++) {
            ItemResource resource = container.handler().getResource(slot);
            if (resource.isEmpty()) {
                continue;
            }

            ItemStack stack = resource.toStack();
            int room = StorageCarry.room(golem, stack);
            if (room <= 0) {
                continue;
            }

            int amount = Math.min(room, container.handler().getAmountAsInt(slot));
            if (this.destinationRoom(level, golem, workplace, container, stack, amount) > 0) {
                return true;
            }
        }

        return false;
    }

    /**
     * How much of the stack, up to the amount, can leave the container for a destination. Zero if the item stays. A catch-all item needs a
     * sorted home. A misplaced item needs a sorted home, or else a catch-all with room. Other items stay.
     */
    private static int destinationRoom(ServerLevel level, GolemEntity golem, Workplace workplace, StorageContainer container, ItemStack stack, int amount) {
        StorageRank rank = StorageItems.rankOf(level, container, stack);
        if (rank == StorageRank.CATCH_ALL) {
            return StorageItems.home(level, golem, workplace, stack, amount, container.key()).map(Home::room).orElse(0);
        }

        if (rank == StorageRank.MISPLACED) {
            int sorted = StorageItems.home(level, golem, workplace, stack, amount, container.key()).map(Home::room).orElse(0);
            return sorted > 0 ? sorted : StorageItems.catchAllRoom(level, golem, workplace, stack, amount, container.key());
        }

        return 0;
    }

    @Override
    protected boolean isTargetValid(ServerLevel level, GolemEntity golem, BlockPos pos) {
        return level.isLoaded(pos) && StorageCarry.hasFreeSlot(golem) && this.sourceHandler(level, golem, pos) != null;
    }

    private @Nullable ResourceHandler<ItemResource> sourceHandler(ServerLevel level, GolemEntity golem, BlockPos pos) {
        return golem.getWorkplace(level)
                .flatMap(workplace -> ContainerAccess.linkAt(workplace, pos, role -> this.isSource(role)))
                .map(link -> ContainerAccess.itemHandler(level, link))
                .orElse(null);
    }

    /**
     * Catch-all containers, and sorted containers, which are only sources when a seal filters them.
     */
    private boolean isSource(ContainerRole role) {
        return StorageRank.ofRole(role) != null;
    }

    /**
     * Idle: nothing to collect, so the containers are only rescanned after a while. A full carry skips the scan altogether.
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
        ContainerLink link = workplace == null ? null : ContainerAccess.linkAt(workplace, pos, role -> this.isSource(role)).orElse(null);
        ResourceHandler<ItemResource> handler = link == null ? null : ContainerAccess.itemHandler(level, link);
        if (workplace == null || handler == null) {
            golem.getBrain().setMemory(MemoryModuleTypeRegistry.STORAGE_COLLECT_COOLDOWN.value(), IDLE_COOLDOWN_TICKS);
            return;
        }

        StorageContainer source = StorageItems.containerOf(level, link, StorageRank.ofRole(link.role()), handler);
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

            // The amount is capped by the carry and by the room of the destination, so everything taken has a place to go.
            int amount = Math.min(room, handler.getAmountAsInt(slot));
            amount = Math.min(amount, this.destinationRoom(level, golem, workplace, source, template, amount));
            if (amount <= 0) {
                continue;
            }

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
