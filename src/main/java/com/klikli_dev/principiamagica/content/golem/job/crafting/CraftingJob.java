// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.GolemJob;
import com.klikli_dev.principiamagica.content.golem.job.SapEffect;
import com.klikli_dev.principiamagica.content.golem.job.WorkTargetFinder;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageJob;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;

import java.util.List;
import java.util.Optional;

/**
 * Crafts the item of a Recipe Tablet, the golem being the crafter. It gathers the ingredients from the linked containers into its pouch, sits down
 * near a container and crafts one item at a time, then delivers the results to the container whose seal keeps that item in stock.
 * <p>
 * The job shares its container links with the other golems of a shared storage, like the storage job, but not the shared logistics: its
 * own behaviours move the items. The roles are the storage roles, so a golem can join a storage with the storage golems.
 */
public final class CraftingJob implements GolemJob {
    public static final ResourceKey<GolemJob> KEY = ResourceKey.create(PrincipiaMagicaRegistries.Keys.GOLEM_JOB, PrincipiaMagica.loc("crafting"));

    /**
     * The roles a stylus click cycles through for this job: the storage roles, as the containers are shared with storage golems.
     */
    public static final List<ContainerRole> LINK_ROLES = StorageJob.LINK_ROLES;

    private CraftingJob() {
    }

    public static CraftingJob create() {
        return new CraftingJob();
    }

    @Override
    public String getDescriptionId() {
        return "golem_job." + PrincipiaMagica.MODID + ".crafting";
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

    /**
     * Sap does nothing for crafting yet: the pouch has a fixed size.
     */
    @Override
    public SapEffect sapEffect() {
        return SapEffect.NONE;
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
     * The crafting job has no work targets in zones: its behaviours find their containers from the links.
     */
    @Override
    public WorkTargetFinder targetFinder() {
        return new WorkTargetFinder((level, golem, pos) -> false, (level, golem, pos) -> Optional.empty());
    }

    @Override
    public List<BehaviorControl<? super GolemEntity>> createJobBehaviours() {
        return List.of();
    }
}
