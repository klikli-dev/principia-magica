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
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineFuel;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionCrafts;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.silo.SiloBlockEntity;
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
 * Carries the contents of the silos of a returning production to the storage. An idle golem with an empty pouch takes what the nearest silo of a
 * returning production holds, as far as the storage has room for it, see {@link Productions#returnFromSilo}. The items leave the silo and the
 * production's collected count with them, so they are neither reserved nor collected any more. The pouch's items are then leftovers: the storage takes
 * them back, see {@link ReturnLeftovers}, which goes first.
 * <p>
 * When the storage has no room for what the silos hold, nothing is taken: the golem reports no room, and tries again after a pause.
 */
public class ReturnProduction extends MoveToAndInteract {

    public ReturnProduction() {
        super(Map.of(MemoryModuleTypeRegistry.CRAFT_PRODUCTION_RETURN_COOLDOWN.value(), MemoryStatus.VALUE_ABSENT), 1.0F);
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

    /**
     * The nearest loaded silo of a returning production of the golem's workshop that holds an item the storage has room for.
     */
    @Override
    protected Optional<BlockPos> findTarget(ServerLevel level, GolemEntity golem) {
        if (!this.idle(golem) || !Productions.hasAnyProduction(level)) {
            return Optional.empty();
        }

        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        if (workshop.isEmpty()) {
            return Optional.empty();
        }

        List<StorageContainer> containers = containersOf(level, golem);
        return Productions.returningFor(level, workshop.get()).stream()
                .flatMap(production -> silosOf(level, production).stream())
                .filter(pos -> !isUnreachable(golem, pos) && this.roomFor(level, golem, pos, containers))
                .min(Comparator.comparingDouble(pos -> pos.distSqr(golem.blockPosition())));
    }

    @Override
    protected int checkTicks() {
        return LOOK_TICKS;
    }

    @Override
    protected boolean isTargetValid(ServerLevel level, GolemEntity golem, BlockPos pos) {
        return level.isLoaded(pos) && this.idle(golem) && this.roomFor(level, golem, pos, containersOf(level, golem));
    }

    /**
     * Takes what the silo can give to the pouch: the items leave the silo, and the production's collected count goes down with them.
     */
    @Override
    protected void interact(ServerLevel level, GolemEntity golem, BlockPos pos) {
        int moved = this.idle(golem) ? Productions.returnFromSilo(level, golem, pos, containersOf(level, golem)) : 0;
        if (moved == 0) {
            this.cooldown(golem);
        }
    }

    /**
     * Nothing can be taken right now. A returning production that holds items the storage has no room for reports no room, and the golem rescans only
     * now and then.
     */
    @Override
    protected void onNoTarget(ServerLevel level, GolemEntity golem) {
        this.cooldown(golem);
        if (!this.idle(golem)) {
            return;
        }

        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        if (workshop.isPresent() && Productions.heldUnstored(level, workshop.get(), containersOf(level, golem)) > 0) {
            golem.reportBlocker(GolemStatus.NO_ROOM);
        }
    }

    private void cooldown(GolemEntity golem) {
        golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_PRODUCTION_RETURN_COOLDOWN.value(), CraftPlanning.COOLDOWN_TICKS);
    }

    /**
     * @return whether the golem is idle: no run, no load and an empty pouch, and no fuel for a machine
     */
    private boolean idle(GolemEntity golem) {
        return golem.getCraftRun() == null && golem.getLoad() == null && golem.getPouch().isEmpty() && !MachineFuel.carries(golem.getUUID())
                && !ProductionCrafts.working(golem);
    }

    private static List<StorageContainer> containersOf(ServerLevel level, GolemEntity golem) {
        return Productions.linkedContainers(level, golem);
    }

    /**
     * @return the loaded silos of the production that hold items
     */
    private static List<BlockPos> silosOf(ServerLevel level, Production production) {
        return production.silos().stream()
                .filter(pos -> level.isLoaded(pos) && level.getBlockEntity(pos) instanceof SiloBlockEntity silo && silo.used() > 0)
                .toList();
    }

    /**
     * @return whether the silo at the position holds an item the storage has room for, as far as the pouch takes it
     */
    private static boolean roomFor(ServerLevel level, GolemEntity golem, BlockPos pos, List<StorageContainer> containers) {
        return Productions.returnableFrom(level, golem, pos, containers);
    }
}
