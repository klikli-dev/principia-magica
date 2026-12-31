// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.entity.GolemTask;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionCrafts;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveAccess;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveSlateBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.registry.MemoryModuleTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Carries the contents of the slates of a returning production to the storage. An idle golem with an empty pouch walks to a standable spot in front
 * of a slate column of a returning production and takes what it can reach, as far as the storage has room for it, see
 * {@link Productions#returnFromSpot}. The items leave the slate and the production's collected count with them, so they are neither reserved nor
 * collected any more. The pouch's items are then leftovers: the storage takes them back, see {@link ReturnLeftovers}, which goes first.
 * <p>
 * When the storage has no room for what the slates hold, nothing is taken: the golem reports no room, and tries again after a pause.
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
        if (ArchiveAccess.isAccessSpot(level, target)) {
            return ArchiveAccess.displayItem(level, target);
        }
        return blockItem(level, target);
    }

    @Override
    protected BlockPos approachPos(ServerLevel level, GolemEntity golem, BlockPos target) {
        if (ArchiveAccess.isAccessSpot(level, target)) {
            return target;
        }
        return ContainerAccess.standBeside(level, golem, target);
    }

    @Override
    protected boolean mustStandOn(ServerLevel level, GolemEntity golem, BlockPos target) {
        return ArchiveAccess.isAccessSpot(level, target) && ContainerAccess.isStandable(level, golem, target);
    }

    /**
     * The nearest standable spot in front of a slate of a returning production of the golem's workshop that holds an item the storage has room for.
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

        List<CraftContainer> containers = containersOf(level, golem);
        List<BlockPos> candidates = new ArrayList<>();
        for (Production production : Productions.returningFor(level, workshop.get())) {
            if (Productions.hasUnavailableArchive(level, production)) {
                continue;
            }
            for (BlockPos slatePos : production.slates()) {
                if (!level.isLoaded(slatePos) || !(level.getBlockEntity(slatePos) instanceof ArchiveSlateBlockEntity slate) || slate.used() <= 0) {
                    continue;
                }
                for (BlockPos spot : ArchiveAccess.returnSpots(level, golem, slatePos, true)) {
                    if (!isUnreachable(golem, spot) && this.roomFor(level, golem, spot, containers) && !candidates.contains(spot)) {
                        candidates.add(spot);
                    }
                }
            }
        }
        return candidates.stream().min(Comparator.comparingDouble(pos -> pos.distSqr(golem.blockPosition())));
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
     * Takes what the slate column in front of the spot can give to the pouch: the items leave the slates, and the production's collected count
     * goes down with them.
     */
    @Override
    protected void interact(ServerLevel level, GolemEntity golem, BlockPos pos) {
        int moved = this.idle(golem) ? Productions.returnFromSpot(level, golem, pos, containersOf(level, golem)) : 0;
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
     * @return whether the golem is idle: no run, no load and an empty pouch
     */
    private boolean idle(GolemEntity golem) {
        return golem.getCraftRun() == null && golem.getPouch().isEmpty() && !ProductionCrafts.working(golem);
    }

    private static List<CraftContainer> containersOf(ServerLevel level, GolemEntity golem) {
        return Productions.linkedContainers(level, golem);
    }

    /**
     * @return whether the slates in front of the spot hold an item the storage has room for, as far as the pouch takes it
     */
    private static boolean roomFor(ServerLevel level, GolemEntity golem, BlockPos spot, List<CraftContainer> containers) {
        return Productions.returnableFromSpot(level, golem, spot, containers);
    }
}
