// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;

/**
 * A golem's claim on the stock of a container, or on an order, while its run is open. Kept in the shared storage per member, so the other golems
 * of the storage see the items that are on their way, and an unloaded golem's claim still counts. A golem that runs alone keeps its claim in its
 * run only.
 * <p>
 * The PRINCIPIA-4 form of a claim names the container alone, and loads as a stock purpose of that container.
 *
 * @param purpose   what the items are for, see {@link CraftPurpose}
 * @param result    the item, a stack of one
 * @param remaining how many of the item are still owed for the purpose
 */
public record CraftClaim(CraftPurpose purpose, ItemStack result, int remaining) {

    /**
     * The largest remaining amount a claim keeps. Anything above it is clamped when the claim is made, so every claim saves and loads.
     */
    public static final int MAX_REMAINING = 4096;

    /**
     * The PRINCIPIA-4 form, read only: the container of a stock purpose.
     */
    private record Legacy(BlockPos container, ItemStack result, int remaining) {

        private static final Codec<Legacy> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("container").forGetter(Legacy::container),
                ItemStack.OPTIONAL_CODEC.fieldOf("result").forGetter(Legacy::result),
                Codec.intRange(0, MAX_REMAINING).fieldOf("remaining").forGetter(Legacy::remaining)
        ).apply(instance, Legacy::new));
    }

    private static final Codec<CraftClaim> CURRENT = RecordCodecBuilder.create(instance -> instance.group(
            CraftPurpose.CODEC.fieldOf("purpose").forGetter(CraftClaim::purpose),
            ItemStack.OPTIONAL_CODEC.fieldOf("result").forGetter(CraftClaim::result),
            Codec.intRange(0, MAX_REMAINING).fieldOf("remaining").forGetter(CraftClaim::remaining)
    ).apply(instance, CraftClaim::new));

    /**
     * Writes the purpose form. Reads the purpose form, or the PRINCIPIA-4 form with the container alone.
     */
    public static final Codec<CraftClaim> CODEC = CURRENT.withAlternative(Legacy.CODEC.xmap(
            legacy -> new CraftClaim(new CraftPurpose.Stock(legacy.container()), legacy.result(), legacy.remaining()),
            claim -> new Legacy(claim.container(), claim.result(), claim.remaining())));

    public CraftClaim {
        result = result.isEmpty() ? ItemStack.EMPTY : result.copyWithCount(1);
        remaining = Math.max(0, Math.min(remaining, MAX_REMAINING));
    }

    /**
     * @return the canonical position of the container the claim is for, see {@link CraftPurpose#container()}
     */
    public BlockPos container() {
        return this.purpose.container();
    }

    /**
     * An item stack compares by identity in a record, so the claim compares its item by kind and components, see {@link ItemStack#isSameItemSameComponents}.
     */
    @Override
    public boolean equals(Object other) {
        return other instanceof CraftClaim that
                && this.purpose.equals(that.purpose)
                && this.remaining == that.remaining
                && ItemStack.isSameItemSameComponents(this.result, that.result);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.purpose, this.result.getItem(), this.remaining);
    }
}
