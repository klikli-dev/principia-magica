// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageRank;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The standing orders of a workshop: the stock targets of its sorted containers' seals. A standing order keeps an amount of an item in its container,
 * and the golems craft it whenever the container falls short, see {@link CraftPlanning#findGoal}. The targets are set through the seals, with
 * SealEdits; this only lists them.
 */
public final class StandingOrders {

    /**
     * One standing order: an item the container keeps, and how many.
     *
     * @param container the canonical position of the sorted container
     * @param kind      the item, a stack of one
     * @param amount    how many the container keeps
     */
    public record Standing(BlockPos container, ItemStack kind, int amount) {
    }

    private StandingOrders() {
    }

    /**
     * @return the standing orders of the workshop's sorted containers, in container order, then in the order of the seals' entries. Empty if the
     * workshop has no loaded golem to read its links from.
     */
    public static List<Standing> list(ServerLevel level, Workshop workshop) {
        List<Standing> standing = new ArrayList<>();
        for (var golem : OrderAccounting.loadedGolems(level, workshop)) {
            Optional<Workplace> place = golem.getWorkplace(level);
            if (place.isEmpty()) {
                continue;
            }

            for (StorageItems.StorageContainer container : StorageItems.containers(level, place.get(), StorageRank.SORTED)) {
                for (SealConfig filter : container.filters()) {
                    List<ItemStack> slots = SealConfig.itemSlots(filter.items());
                    for (int index = 0; index < slots.size(); index++) {
                        int amount = filter.stockAt(index);
                        if (!slots.get(index).isEmpty() && amount > 0) {
                            standing.add(new Standing(container.key(), slots.get(index).copyWithCount(1), amount));
                        }
                    }
                }
            }
            break;
        }
        return List.copyOf(standing);
    }
}
