// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;

/**
 * One workshop-wide keep-in-stock target saved on a {@link Workshop}.
 * Counts across all linked containers of the workshop (each physical container once).
 *
 * @param item   the exact item (with components), always stored as a stack of 1
 * @param amount the total target amount to keep across the workshop (1 to {@link #MAX_AMOUNT})
 */
public record StockTarget(ItemStack item, int amount) {

    /**
     * The maximum amount a single stock target can keep across a workshop.
     */
    public static final int MAX_AMOUNT = 4096;

    /**
     * The maximum number of stock targets a single workshop keeps.
     */
    public static final int MAX_TARGETS = 64;

    public static final Codec<StockTarget> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStack.CODEC.fieldOf("item").forGetter(StockTarget::item),
            Codec.intRange(1, MAX_AMOUNT).fieldOf("amount").forGetter(StockTarget::amount)
    ).apply(instance, StockTarget::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, StockTarget> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC, StockTarget::item,
            ByteBufCodecs.VAR_INT, StockTarget::amount,
            StockTarget::new
    );

    public StockTarget {
        item = item.isEmpty() ? ItemStack.EMPTY : item.copyWithCount(1);
    }

    /**
     * @return whether this target matches the given item with identical components
     */
    public boolean matches(ItemStack other) {
        return !other.isEmpty() && ItemStack.isSameItemSameComponents(this.item, other);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof StockTarget that
                && this.amount == that.amount
                && ItemStack.isSameItemSameComponents(this.item, that.item);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.item.getItem(), this.amount);
    }
}
