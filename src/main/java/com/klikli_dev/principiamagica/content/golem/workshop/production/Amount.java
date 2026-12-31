// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.production;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;

/**
 * A count of one exact item: the item with its components, and how many of it. The item is kept as a stack of one, so its count is only the
 * {@code count} field: an item stack holds at most 99, a plan's count may be larger.
 *
 * @param item  the item with its components, a stack of one, or empty
 * @param count how many, from 1 to {@link ProductionLimits#MAX_COUNT}
 */
public record Amount(ItemStack item, int count) {

    public static final Codec<Amount> CODEC = RecordCodecBuilder.<Amount>create(instance -> instance.group(
            ItemStack.CODEC.fieldOf("item").forGetter(Amount::item),
            Codec.intRange(1, ProductionLimits.MAX_COUNT).fieldOf("count").forGetter(Amount::count)
    ).apply(instance, (item, count) -> new Amount(item, count))).validate(
            amount -> amount.item().isEmpty() ? DataResult.error(() -> "An amount names no item") : DataResult.success(amount));

    public Amount {
        item = item == null || item.isEmpty() ? ItemStack.EMPTY : item.copyWithCount(1);
    }

    /**
     * Two amounts are equal by their exact item, its components and the count. Item stacks compare by identity in the game, so comparing the record
     * fields directly would make two amounts loaded from a save unequal to the ones saved.
     */
    @Override
    public boolean equals(Object other) {
        return other instanceof Amount amount && this.count == amount.count
                && ItemStack.isSameItemSameComponents(this.item, amount.item);
    }

    @Override
    public int hashCode() {
        return 31 * this.count + ItemStack.hashItemAndComponents(this.item);
    }
}
