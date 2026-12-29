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
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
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
 * Takes items out of a source container into the golem's carry, when they have a place to go. Fills the whole carry in one visit, as several
 * kinds if the container holds them. The items it takes are carried on by {@link DeliverSorted}. The sources are:
 * <ul>
 * <li>{@link StorageRank#INTAKE}: every item that has a sorted home, else a catch-all container with room. An intake never takes items back.</li>
 * <li>{@link StorageRank#CATCH_ALL}: every item that has a sorted home with room. Items there only move on for a sorted home. The same behaviour
 * also takes misplaced items out of sealed sorted containers, when they have a sorted home with room or a catch-all with room. Items a seal
 * admits stay.</li>
 * </ul>
 */
public class CollectSorted extends MoveToAndInteract {
    private static final int PAUSE_TICKS = 2;
    private static final int IDLE_COOLDOWN_TICKS = 100;

    private final StorageRank source;
    private final MemoryModuleType<Integer> cooldown;
    private @Nullable Container openContainer;

    /**
     * Collects from the catch-all containers.
     */
    public CollectSorted() {
        this(StorageRank.CATCH_ALL);
    }

    /**
     * @param source the rank of the containers the golem takes items from: intake, catch-all, or sorted (only sealed ones are sources)
     */
    public CollectSorted(StorageRank source) {
        super(Map.of(
                MemoryModuleTypeRegistry.STORAGE_PAUSE.value(), MemoryStatus.VALUE_ABSENT,
                cooldownOf(source), MemoryStatus.VALUE_ABSENT
        ), 1.0F); // full walking speed: storage trips are meant to be convenient, see DeliverSorted
        this.source = source;
        this.cooldown = cooldownOf(source);
    }

    /**
     * Each source has its own cooldown, so an idle intake does not hold back the catch-all tidying, and the other way round. Sealed
     * containers share the catch-all cooldown.
     */
    private static MemoryModuleType<Integer> cooldownOf(StorageRank source) {
        return source == StorageRank.INTAKE
                ? MemoryModuleTypeRegistry.STORAGE_INTAKE_COOLDOWN.value()
                : MemoryModuleTypeRegistry.STORAGE_COLLECT_COOLDOWN.value();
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

        return golem.getWorkplace(level).flatMap(workplace -> sourceContainers(level, workplace).stream()
                .filter(container -> isAvailable(level, golem, container.pos()))
                .filter(container -> this.hasCollectable(level, golem, workplace, container))
                .map(StorageContainer::pos)
                .min(Comparator.comparingDouble(pos -> pos.distSqr(golem.blockPosition()))));
    }

    /**
     * The containers this behaviour takes from. The catch-all behaviour also takes from sealed sorted containers, for their misplaced items.
     * They share its cooldown: a second behaviour with its own cooldown would never run while the catch-all one sits idle.
     */
    private List<StorageContainer> sourceContainers(ServerLevel level, Workplace workplace) {
        List<StorageContainer> containers = StorageItems.containers(level, workplace, this.source);
        if (this.source != StorageRank.CATCH_ALL) {
            return containers;
        }

        return Stream.concat(containers.stream(), StorageItems.containers(level, workplace, StorageRank.SORTED).stream()
                .filter(container -> !container.filters().isEmpty())).toList();
    }

    /**
     * @return true if the container holds an item the golem can carry, and that has a place to go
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

            int amount = Math.min(Math.min(room, container.handler().getAmountAsInt(slot)), StorageItems.takeable(level, container, stack));
            if (amount > 0 && destinationRoom(level, golem, workplace, container, stack, amount) > 0) {
                return true;
            }
        }

        return false;
    }

    /**
     * How much of the stack, up to the amount, can leave the container for a destination. Zero if the item stays. An intake item or a
     * misplaced item needs a sorted home, or else a catch-all with room. A catch-all item needs a sorted home. Admitted items stay.
     */
    private static int destinationRoom(ServerLevel level, GolemEntity golem, Workplace workplace, StorageContainer container, ItemStack stack, int amount) {
        return switch (StorageItems.rankOf(level, container, stack)) {
            case INTAKE, MISPLACED -> StorageItems.destination(level, golem, workplace, stack, amount, container.key(), true).map(Home::room).orElse(0);
            case CATCH_ALL -> StorageItems.destination(level, golem, workplace, stack, amount, container.key(), false).map(Home::room).orElse(0);
            default -> 0;
        };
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
     * @return true if the link role is this behaviour's source: its rank, and for the catch-all behaviour also a sorted container
     */
    private boolean isSource(ContainerRole role) {
        StorageRank rank = StorageRank.ofRole(role);
        return rank == this.source || (this.source == StorageRank.CATCH_ALL && rank == StorageRank.SORTED);
    }

    /**
     * Idle: nothing to collect, so the containers are only rescanned after a while. A full carry skips the scan altogether.
     */
    @Override
    protected void onNoTarget(ServerLevel level, GolemEntity golem) {
        if (StorageCarry.hasFreeSlot(golem)) {
            golem.getBrain().setMemory(this.cooldown, IDLE_COOLDOWN_TICKS);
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
            golem.getBrain().setMemory(this.cooldown, IDLE_COOLDOWN_TICKS);
            return;
        }

        StorageContainer container = StorageItems.containerOf(level, link, StorageRank.ofRole(link.role()), handler);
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

            // The amount is capped by the carry, by what the container may give and by the room of the destination, so everything taken has a
            // place to go.
            int amount = Math.min(Math.min(room, handler.getAmountAsInt(slot)), StorageItems.takeable(level, container, template));
            amount = Math.min(amount, destinationRoom(level, golem, workplace, container, template, amount));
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
            golem.getBrain().setMemory(this.cooldown, IDLE_COOLDOWN_TICKS);
        }
    }
}
