// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems.StorageContainer;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageRank;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The storage of one workplace as one run choice sees it. Each rank's containers are resolved once, and each container's kinds are summed once, so
 * the lookups of the choice (the claims-free delivery, the stock goals and the plan's pool) share them. It is built for one call and dropped with
 * it: nothing here outlives the call, so a query never sees what an earlier call saw.
 */
public final class StorageIndex {
    private final ServerLevel level;
    private final Workplace workplace;
    private final Map<StorageRank, List<StorageContainer>> ranks = new EnumMap<>(StorageRank.class);
    private final Map<BlockPos, List<ItemStack>> kinds = new HashMap<>();
    private List<StorageContainer> linked;
    private List<ItemStack> surplus;

    /**
     * How many indexes were built, for the gametests: the cost of the reservations is counted in builds, see {@link #builds}.
     */
    private static long builds;

    public StorageIndex(ServerLevel level, Workplace workplace) {
        this.level = level;
        this.workplace = workplace;
        builds++;
    }

    /**
     * @return how many indexes were built on the server so far, for the gametests
     */
    public static long builds() {
        return builds;
    }

    public ServerLevel level() {
        return this.level;
    }

    public Workplace workplace() {
        return this.workplace;
    }

    /**
     * @return the usable containers of the rank, resolved once for this index, see {@link StorageItems#containers}
     */
    public List<StorageContainer> containers(StorageRank rank) {
        return this.ranks.computeIfAbsent(rank, found -> StorageItems.containers(this.level, this.workplace, found));
    }

    /**
     * @return the linked containers of the intake, sorted and catch-all ranks, one per canonical position: a double chest linked to two ranks is one
     * container, found in the first rank that holds it
     */
    public List<StorageContainer> linked() {
        if (this.linked == null) {
            List<StorageContainer> containers = new ArrayList<>();
            Set<BlockPos> keys = new HashSet<>();
            for (StorageRank rank : List.of(StorageRank.INTAKE, StorageRank.SORTED, StorageRank.CATCH_ALL)) {
                for (StorageContainer container : containers(rank)) {
                    if (keys.add(container.key())) {
                        containers.add(container);
                    }
                }
            }
            this.linked = List.copyOf(containers);
        }
        return this.linked;
    }

    /**
     * @return the container at the canonical position: the linked one of the storage ranks if there is one, else a loaded container of the workplace
     * with another role, such as a supply, deposit or both container. A workshop's delivery place may be any of them, see
     * {@link CraftPlanning#deliveryFor}. Such a container is held as an intake container: it takes no sorted or catch-all items, see
     * {@link StorageItems#accepts}, and an order delivers into it only when it is the wanted place.
     */
    public Optional<StorageContainer> linkedAt(BlockPos key) {
        Optional<StorageContainer> found = linked().stream().filter(container -> container.key().equals(key)).findFirst();
        if (found.isPresent()) {
            return found;
        }

        for (ContainerLink link : this.workplace.links()) {
            if (StorageRank.ofRole(link.role()) != null || !this.level.isLoaded(link.pos()) || !StorageItems.canonical(this.level, link.pos()).equals(key)) {
                continue;
            }

            var handler = ContainerAccess.itemHandler(this.level, link);
            if (handler != null) {
                return Optional.of(StorageItems.containerOf(this.level, link, StorageRank.INTAKE, handler));
            }
        }
        return Optional.empty();
    }

    /**
     * @return the surplus of every linked container, see {@link CraftPlanning#surplus}, computed once for this index. Callers copy what they use:
     * {@link CraftPlanner#pool} copies its stacks, so the list is never changed.
     */
    public List<ItemStack> surplus() {
        if (this.surplus == null) {
            List<ItemStack> stacks = new ArrayList<>();
            for (StorageContainer container : linked()) {
                stacks.addAll(CraftPlanning.surplus(this.level, container, kindsOf(container)));
            }
            this.surplus = List.copyOf(stacks);
        }
        return this.surplus;
    }

    /**
     * @return one stack per kind the container holds, with the amount it holds of the kind, summed once for this index
     */
    public List<ItemStack> kindsOf(StorageContainer container) {
        return this.kinds.computeIfAbsent(container.key(), key -> CraftPlanning.kindsOf(container));
    }
}
