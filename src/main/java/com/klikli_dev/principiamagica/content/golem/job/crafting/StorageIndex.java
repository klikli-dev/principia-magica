// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workshop.TickCost;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The containers of one crafting workplace as one run choice sees them. The containers are resolved once, and each container's kinds are summed once,
 * so the lookups of the choice (the claims-free delivery, the stock goals and the plan's pool) share them. It is built for one call and dropped with
 * it: nothing here outlives the call, so a query never sees what an earlier call saw.
 * <p>
 * A double chest is one container. Linked twice, it is a source if one of its links supplies, and a destination if one deposits.
 */
public final class StorageIndex {
    /**
     * How many times any index resolved its links. Only the server thread resolves, so a plain counter is enough; the gametests read it to bound
     * the work of a snapshot build.
     */
    private static long scans;

    private final ServerLevel level;
    private final Workplace workplace;
    private final Map<BlockPos, List<ItemStack>> kinds = new HashMap<>();
    private List<CraftContainer> linked;
    private List<ItemStack> surplus;

    public StorageIndex(ServerLevel level, Workplace workplace) {
        this.level = level;
        this.workplace = workplace;
        if (!workplace.links().isEmpty()) {
            TickCost.count(TickCost.Work.STORAGE_INDEX, workplace.links().getFirst().pos());
        }
    }

    /**
     * @return how many times any index resolved its links so far
     */
    public static long scans() {
        return scans;
    }

    public ServerLevel level() {
        return this.level;
    }

    public Workplace workplace() {
        return this.workplace;
    }

    /**
     * @return every usable container of the workplace's supply and deposit links, one per canonical position, in link order. Links in unloaded chunks,
     * links without an item handler and links of other roles are skipped.
     */
    public List<CraftContainer> linked() {
        if (this.linked == null) {
            this.linked = this.resolve();
        }
        return this.linked;
    }

    /**
     * @return the linked containers items may be taken from
     */
    public List<CraftContainer> supplies() {
        return this.linked().stream().filter(CraftContainer::supply).toList();
    }

    /**
     * @return the linked containers results go into
     */
    public List<CraftContainer> deposits() {
        return this.linked().stream().filter(CraftContainer::deposit).toList();
    }

    /**
     * @return the linked container at the canonical position, whatever its role
     */
    public Optional<CraftContainer> linkedAt(BlockPos key) {
        return this.linked().stream().filter(container -> container.key().equals(key)).findFirst();
    }

    private List<CraftContainer> resolve() {
        scans++;
        Map<BlockPos, CraftContainer> found = new LinkedHashMap<>();
        for (ContainerLink link : this.workplace.links()) {
            if (!link.role().canSupply() && !link.role().canDeposit() || !this.level.isLoaded(link.pos())) {
                continue;
            }

            var handler = ContainerAccess.itemHandler(this.level, link);
            if (handler == null) {
                continue;
            }

            BlockPos key = StorageItems.canonical(this.level, link.pos());
            CraftContainer known = found.get(key);
            if (known == null) {
                found.put(key, new CraftContainer(link.pos(), key, link.role().canSupply(), link.role().canDeposit(), handler,
                        StorageItems.filtersOf(this.level, key)));
            } else {
                found.put(key, new CraftContainer(known.pos(), key, known.supply() || link.role().canSupply(),
                        known.deposit() || link.role().canDeposit(), known.handler(), known.filters()));
            }
        }
        return List.copyOf(found.values());
    }

    /**
     * @return what every supply container may give, see {@link CraftPlanning#surplus}, computed once for this index. Callers copy what they use:
     * {@link CraftPlanner#pool} copies its stacks, so the list is never changed.
     */
    public List<ItemStack> surplus() {
        if (this.surplus == null) {
            List<ItemStack> stacks = new ArrayList<>();
            for (CraftContainer container : this.supplies()) {
                stacks.addAll(CraftPlanning.surplus(this.level, container, this.kindsOf(container)));
            }
            this.surplus = List.copyOf(stacks);
        }
        return this.surplus;
    }

    /**
     * @return one stack per kind the container holds, with the amount it holds of the kind, summed once for this index
     */
    public List<ItemStack> kindsOf(CraftContainer container) {
        return this.kinds.computeIfAbsent(container.key(), key -> CraftPlanning.kindsOf(container));
    }
}
