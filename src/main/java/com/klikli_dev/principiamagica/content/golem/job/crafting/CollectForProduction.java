// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemTask;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems.StorageContainer;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionCrafts;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Amount;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionLoad;
import com.klikli_dev.principiamagica.registry.MemoryModuleTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.item.ItemStack;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Carries the raw items of a started production from the storage into its silos. A golem with an empty pouch and no run takes the items of the first
 * production of its workshop, in the order of the workshop's orders, that still has raw items to collect in a loaded, reachable container: it
 * claims them first, see {@link Productions#claim}, then walks to the container and takes them, see {@link Productions#take}. Then it walks to the
 * silo with room, nearest first, and puts them in, see {@link Productions#deliver}. Items no silo has room for go back to the storage as leftovers.
 * <p>
 * Each leg is one run of this behaviour: a golem with a claim walks to the container, a golem with a load walks to a silo.
 */
public class CollectForProduction extends MoveToAndInteract {

    public CollectForProduction() {
        super(Map.of(MemoryModuleTypeRegistry.CRAFT_COLLECT_COOLDOWN.value(), MemoryStatus.VALUE_ABSENT), 1.0F);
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

    /**
     * A golem with a load looks for a silo of its production with room. A golem without one claims items of a production first.
     */
    @Override
    protected Optional<BlockPos> findTarget(ServerLevel level, GolemEntity golem) {
        ProductionLoad load = golem.getLoad();
        if (load != null) {
            return collectingOf(level, load.order())
                    .flatMap(production -> Productions.siloWithRoom(level, production, golem));
        }

        if (golem.getCraftRun() != null || !golem.getPouch().isEmpty() || !Productions.hasAnyProduction(level)
                || ProductionCrafts.working(level, golem.getUUID())) {
            return Optional.empty();
        }

        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        if (workshop.isEmpty()) {
            return Optional.empty();
        }

        for (Production production : Productions.collectingFor(level, workshop.get())) {
            Optional<BlockPos> container = claimIn(level, golem, production);
            if (container.isPresent()) {
                return container;
            }
        }
        return Optional.empty();
    }

    /**
     * Claims the nearest container of the production that holds a kind the production still needs, and a silo to bring it to, see
     * {@link Productions#claim}.
     *
     * @return the container of the claim, if one was made
     */
    private static Optional<BlockPos> claimIn(ServerLevel level, GolemEntity golem, Production production) {
        Optional<BlockPos> silo = Productions.siloWithRoom(level, production, golem)
                .filter(pos -> !isUnreachable(golem, pos));
        if (silo.isEmpty()) {
            return Optional.empty();
        }

        List<StorageContainer> containers = Productions.containersOf(level, production).stream()
                .filter(container -> isAvailable(level, golem, container.pos()))
                .sorted(Comparator.comparingDouble(container -> container.pos().distSqr(golem.blockPosition())))
                .toList();
        for (StorageContainer container : containers) {
            for (Amount amount : Productions.inStorage(production)) {
                ItemStack kind = amount.item();
                int count = Math.min(CraftPlanning.countKind(container.handler(), kind),
                        Math.min(Productions.takeableBy(level, container, kind, production.order()),
                                Math.min(Productions.claimable(level, production.order(), kind, golem.getUUID()), golem.getPouch().room(kind))));
                if (count > 0 && Productions.claim(level, golem.getUUID(), production.order(), kind, count, container.pos(), silo.get())) {
                    return Optional.of(container.pos());
                }
            }
        }
        return Optional.empty();
    }

    @Override
    protected boolean isTargetValid(ServerLevel level, GolemEntity golem, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return false;
        }

        ProductionLoad load = golem.getLoad();
        if (load != null) {
            return collectingOf(level, load.order()).isPresent() && Productions.siloHasRoom(level, load.order(), pos);
        }
        return Productions.claimOf(golem.getUUID()).map(claim -> claim.container().equals(pos)).orElse(false);
    }

    /**
     * A golem with a load puts it into the silo, and the rest waits for the next silo. A golem with a claim takes its items out of the container. A
     * golem whose delivery takes nothing returns its load as leftovers, so it never walks to the same silo again.
     */
    @Override
    protected void interact(ServerLevel level, GolemEntity golem, BlockPos pos) {
        if (golem.getLoad() != null) {
            if (Productions.deliver(level, golem, pos) == 0) {
                Productions.returnAsLeftovers(level, golem);
            }
            return;
        }

        Optional<StorageContainer> container = Productions.claimOf(golem.getUUID())
                .flatMap(claim -> collectingOf(level, claim.order()))
                .stream()
                .flatMap(production -> Productions.containersOf(level, production).stream())
                .filter(found -> found.pos().equals(pos))
                .findFirst();
        container.ifPresent(found -> Productions.take(level, golem, found));
        if (container.isEmpty()) {
            Productions.dropClaim(golem.getUUID());
        }
    }

    /**
     * Each leg is one run: a golem with a claim keeps it on the walk, see {@link Productions#progressClaim}.
     */
    @Override
    protected void tick(ServerLevel level, GolemEntity golem, long timestamp) {
        Productions.progressClaim(level, golem.getUUID());
        super.tick(level, golem, timestamp);
    }

    /**
     * Nothing to do now. A golem with a load and no silo with room, and no silo in an unloaded chunk that may get room, returns the load as leftovers.
     * Otherwise it waits, and rescans only now and then.
     */
    @Override
    protected void onNoTarget(ServerLevel level, GolemEntity golem) {
        ProductionLoad load = golem.getLoad();
        if (load != null) {
            boolean mayGetRoom = collectingOf(level, load.order()).map(production -> Productions.hasUnloadedSilo(level, production)).orElse(false);
            if (!mayGetRoom) {
                Productions.returnAsLeftovers(level, golem);
                return;
            }
        }

        golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_COLLECT_COOLDOWN.value(), CraftPlanning.COOLDOWN_TICKS);
    }

    /**
     * @return the production of the order, if it is collecting
     */
    private static Optional<Production> collectingOf(ServerLevel level, UUID order) {
        return Productions.of(level, order).filter(production -> production.stage() == Production.Stage.COLLECTING);
    }
}
