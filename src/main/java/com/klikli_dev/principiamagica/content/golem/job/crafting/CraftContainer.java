// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.klikli_dev.principiamagica.content.seal.SealConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

import java.util.List;

/**
 * A linked container as the crafting golems see it, see {@link StorageIndex}: where they take items from and where they put items into. The crafting
 * golems use the roles of the other work jobs: a supply container is a source, a deposit container is a destination, and one linked for both is both.
 * <ul>
 * <li>Source: ingredients, the raw materials of productions and fuel come from it, and leftovers go back into it first.</li>
 * <li>Destination: results go into it, and it keeps the stock targets of its seals.</li>
 * </ul>
 *
 * @param pos     the position of the link the container was found by, which is the position the golem walks to
 * @param key     the canonical position: the same for both halves of a double chest
 * @param supply  whether the golems may take items from it
 * @param deposit whether results go into it
 * @param handler the item handler of the container
 * @param filters the filtering seals of the container, empty if none filters. Several combine with any.
 */
public record CraftContainer(BlockPos pos, BlockPos key, boolean supply, boolean deposit, ResourceHandler<ItemResource> handler,
                             List<SealConfig> filters) {

    /**
     * @return whether a filtering seal decides what the container takes
     */
    public boolean sealed() {
        return !this.filters.isEmpty();
    }

    /**
     * @return whether the golems may put the stack into the container on their own: its filtering seals admit it, or it has none. A place the player
     * chose takes items whatever its seals say.
     */
    public boolean admits(Level level, ItemStack stack) {
        return this.filters.isEmpty() || SealConfig.anyMatches(this.filters, stack, level);
    }
}
