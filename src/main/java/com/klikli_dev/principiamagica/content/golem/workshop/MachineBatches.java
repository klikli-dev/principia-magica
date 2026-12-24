// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/**
 * The rules of machine batches that the accounting and the golems share: how much a workshop's batches claim for an order or for a stock target.
 * A batch's claim is counted with the golems' claims, and only there: the golem that handed its crafts to the machine no longer claims them, so
 * {@link OrderAccounting} and the stock planning count each result once.
 */
public final class MachineBatches {

    private MachineBatches() {
    }

    /**
     * @return how many results of the order the batches of the workshop still owe: the claims of the batches made for the order
     */
    public static int claimedForOrder(ServerLevel level, UUID workshop, UUID order) {
        int total = 0;
        for (MachineBatch batch : Workshops.of(level).batchesOf(workshop)) {
            if (batch.purpose() instanceof CraftPurpose.Order owned && owned.order().equals(order)) {
                total += batch.claim();
            }
        }
        return total;
    }

    /**
     * @return how many of the kind the batches of the workshop still owe to the container's stock target: the claims of the batches made for the
     * container, of the kind
     */
    public static int claimedForStock(ServerLevel level, UUID workshop, BlockPos container, ItemStack kind) {
        int total = 0;
        for (MachineBatch batch : Workshops.of(level).batchesOf(workshop)) {
            if (batch.purpose() instanceof CraftPurpose.Stock stock && stock.container().equals(container)
                    && StorageItems.sameKind(batch.recipe().result(), kind)) {
                total += batch.claim();
            }
        }
        return total;
    }
}
