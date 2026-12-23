// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.storage;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.job.GolemJob;
import com.klikli_dev.principiamagica.content.golem.job.SapEffect;
import com.klikli_dev.principiamagica.content.golem.job.WorkTargetFinder;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;

import java.util.List;
import java.util.Optional;

/**
 * Sorts items. The player dumps items into a catch-all container, and the golem moves each item it can to a sorted container that
 * already holds that kind of item and has room for it. Items without such a home stay where they are.
 * <p>
 * The job works on linked containers only: it needs no work zone, and its Sap widens the golem's carry instead of duplicating drops,
 * see {@link SapEffect#CARRY_STACKS}. The shared logistics do not run for it, as nothing here is kept in the hand for a workplace.
 */
public final class StorageJob implements GolemJob {
    public static final ResourceKey<GolemJob> KEY = ResourceKey.create(PrincipiaMagicaRegistries.Keys.GOLEM_JOB, PrincipiaMagica.loc("storage"));

    /**
     * The roles a stylus click cycles through for this job: sorted, then catch-all.
     */
    public static final List<ContainerRole> LINK_ROLES = List.of(ContainerRole.SORTED, ContainerRole.CATCH_ALL);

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
    public boolean sharesStorage() {
        return true;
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
     * Without a usable sorted or catch-all link, the golem has nowhere to sort to.
     */
    @Override
    public Optional<GolemStatus> setupProblem(ServerLevel level, GolemEntity golem) {
        return golem.getWorkplace(level).map(workplace -> StorageItems.hasUsableLinks(level, workplace)).orElse(false)
                ? Optional.empty()
                : Optional.of(GolemStatus.NO_STORAGE);
    }

    @Override
    public List<BehaviorControl<? super GolemEntity>> createJobBehaviours() {
        return List.of(new CollectSorted(), new DeliverSorted());
    }
}
