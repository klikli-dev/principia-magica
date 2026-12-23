// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

/**
 * A golem's claim on the stock of a container while its run is open. Kept in the shared storage per member, so the other golems of the storage
 * see the items that are on their way, and an unloaded golem's claim still counts. A golem that runs alone keeps its claim in its run only.
 *
 * @param container the canonical position of the container the items are for
 * @param result    the item, a stack of one
 * @param remaining how many of the item are still owed to the container
 */
public record CraftClaim(BlockPos container, ItemStack result, int remaining) {

    /**
     * The largest remaining amount a claim keeps. Anything above it is clamped when the claim is made, so every claim saves and loads.
     */
    public static final int MAX_REMAINING = 4096;

    public static final Codec<CraftClaim> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.fieldOf("container").forGetter(CraftClaim::container),
            ItemStack.OPTIONAL_CODEC.fieldOf("result").forGetter(CraftClaim::result),
            Codec.intRange(0, MAX_REMAINING).fieldOf("remaining").forGetter(CraftClaim::remaining)
    ).apply(instance, CraftClaim::new));

    public CraftClaim {
        result = result.isEmpty() ? ItemStack.EMPTY : result.copyWithCount(1);
        remaining = Math.max(0, Math.min(remaining, MAX_REMAINING));
    }
}
