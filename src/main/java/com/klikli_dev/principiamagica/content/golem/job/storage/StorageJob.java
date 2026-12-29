// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.storage;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.job.GolemJob;
import com.klikli_dev.principiamagica.content.golem.job.SapEffect;
import com.klikli_dev.principiamagica.content.golem.job.WorkTargetFinder;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems.StorageContainer;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.GroupKind;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.registry.MemoryModuleTypeRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Sorts items. The player dumps items into an intake or a catch-all container. The golem empties intake containers first: each item goes to a
 * sorted container that already holds that kind of item and has room for it, else to a catch-all container with room, else it stays. It then
 * moves catch-all items on to a sorted container that holds their kind. Items without such a home stay where they are.
 * <p>
 * The job works on linked containers only: it needs no work zone, and its Sap widens the golem's carry instead of duplicating drops,
 * see {@link SapEffect#CARRY_STACKS}. The shared logistics do not run for it, as nothing here is kept in the hand for a workplace.
 */
public final class StorageJob implements GolemJob {
    public static final ResourceKey<GolemJob> KEY = ResourceKey.create(PrincipiaMagicaRegistries.Keys.GOLEM_JOB, PrincipiaMagica.loc("storage"));

    /**
     * The roles a stylus click cycles through for this job: intake, sorted, then catch-all.
     */
    public static final List<ContainerRole> LINK_ROLES = List.of(ContainerRole.INTAKE, ContainerRole.SORTED, ContainerRole.CATCH_ALL);

    private StorageJob() {
    }

    public static StorageJob create() {
        return new StorageJob();
    }

    @Override
    public String getDescriptionId() {
        return "golem_job." + PrincipiaMagica.MODID + ".storage";
    }

    @Override
    public List<ContainerRole> linkRoles() {
        return LINK_ROLES;
    }

    @Override
    public boolean hasZone() {
        return false;
    }

    @Override
    public boolean sharesLogistics() {
        return false;
    }

    @Override
    public Optional<GroupKind> groupKind() {
        return Optional.of(GroupKind.STORAGE);
    }

    @Override
    public SapEffect sapEffect() {
        return SapEffect.CARRY_STACKS;
    }

    @Override
    public int below() {
        return 0;
    }

    @Override
    public int above() {
        return 0;
    }

    /**
     * The storage job has no work targets in zones. Its behaviours find their containers from the links.
     */
    @Override
    public WorkTargetFinder targetFinder() {
        return new WorkTargetFinder((level, golem, pos) -> false, (level, golem, pos) -> Optional.empty());
    }

    /**
     * Without a usable sorted or catch-all link, the golem has nowhere to sort to. A container with items that the golem cannot reach is
     * reported as such, instead of leaving the golem idle without a reason.
     */
    @Override
    public Optional<GolemStatus> setupProblem(ServerLevel level, GolemEntity golem) {
        Optional<Workplace> workplace = golem.getWorkplace(level);
        if (workplace.map(current -> StorageItems.hasUsableLinks(level, current)).orElse(false)) {
            if (workplace.map(current -> hasUnreachableContainer(level, golem, current)).orElse(false)) {
                return Optional.of(GolemStatus.CONTAINER_UNREACHABLE);
            }

            return workplace.filter(current -> hasStuckIntake(level, golem, current)).map(current -> GolemStatus.INTAKE_STUCK);
        }

        return Optional.of(GolemStatus.NO_STORAGE);
    }

    /**
     * @return true if an intake container holds an item that has no sorted home and no catch-all with room, so it waits there
     */
    private static boolean hasStuckIntake(ServerLevel level, GolemEntity golem, Workplace workplace) {
        for (StorageContainer container : StorageItems.containers(level, workplace, StorageRank.INTAKE)) {
            for (int slot = 0; slot < container.handler().size(); slot++) {
                ItemResource resource = container.handler().getResource(slot);
                if (!resource.isEmpty() && StorageItems.takeable(level, container, resource.toStack()) > 0
                        && !StorageItems.hasDestination(level, golem, workplace, resource.toStack(container.handler().getAmountAsInt(slot)))) {
                    return true;
                }
            }
        }

        return false;
    }

    /**
     * @return true if an intake, sorted or catch-all container holding items is blacklisted as unreachable for the golem. Only a container
     * that the walk fell back to is blacklisted, so this does not fire while the golem is still walking to a side of it.
     */
    private static boolean hasUnreachableContainer(ServerLevel level, GolemEntity golem, Workplace workplace) {
        if (golem.getBrain().getMemory(MemoryModuleTypeRegistry.UNREACHABLE_TARGETS.value()).isEmpty()) {
            return false;
        }

        return Stream.of(StorageRank.INTAKE, StorageRank.SORTED, StorageRank.CATCH_ALL)
                .flatMap(rank -> StorageItems.containers(level, workplace, rank).stream())
                .filter(container -> MoveToAndInteract.isUnreachable(golem, container.pos()))
                .anyMatch(container -> hasItems(container.handler()));
    }

    private static boolean hasItems(ResourceHandler<ItemResource> handler) {
        for (int slot = 0; slot < handler.size(); slot++) {
            if (!handler.getResource(slot).isEmpty()) {
                return true;
            }
        }

        return false;
    }

    @Override
    public List<BehaviorControl<? super GolemEntity>> createJobBehaviours() {
        // Intake is served before the catch-alls are tidied, see the class comment
        return List.of(new CollectSorted(StorageRank.INTAKE), new CollectSorted(), new DeliverSorted());
    }
}
