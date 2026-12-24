// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.StorageIndex;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import net.minecraft.server.level.ServerLevel;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The lookups one evaluation of a workshop makes, shared by all of its orders: each golem's recipe sources and the storage index of its workplace
 * are resolved once and then read by every order. One is made per snapshot build, per preview and per call of the order queries, and dropped with
 * it. Nothing here outlives that evaluation, so a later query reads the storage as it is then.
 */
public final class WorkshopLookups {
    private final ServerLevel level;
    private final Map<UUID, List<WorkshopRecipes.Source>> sources = new HashMap<>();
    private final Map<UUID, Optional<StorageIndex>> storage = new HashMap<>();
    /** The indexes by workplace: an index is a function of the level and the workplace, so golems with equal workplaces share one. */
    private final Map<Workplace, StorageIndex> indexes = new HashMap<>();

    public WorkshopLookups(ServerLevel level) {
        this.level = level;
    }

    public ServerLevel level() {
        return this.level;
    }

    /**
     * @return the recipe sources of the golem, see {@link WorkshopRecipes#sourcesFor}, resolved once for this evaluation
     */
    public List<WorkshopRecipes.Source> sourcesOf(GolemEntity golem) {
        return this.sources.computeIfAbsent(golem.getUUID(), id -> WorkshopRecipes.sourcesFor(this.level, golem));
    }

    /**
     * @return the storage index of the golem's workplace, or empty if the golem has no workplace
     */
    public Optional<StorageIndex> storageOf(GolemEntity golem) {
        return this.storage.computeIfAbsent(golem.getUUID(),
                id -> golem.getWorkplace(this.level).map(place -> this.indexes.computeIfAbsent(place, p -> new StorageIndex(this.level, p))));
    }
}
