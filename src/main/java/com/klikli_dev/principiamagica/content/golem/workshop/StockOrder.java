// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;

/**
 * The hidden order of a stock target that is made in several steps, see {@link StockProductions}. It is not one of the workshop's orders: it is not
 * listed, counted against the order limit, prioritised, messaged or kept when finished. It exists so that its production finds an order, see
 * {@link Workshop#order}, and it is removed with its production.
 *
 * @param order     the order of the production: the item made, how many, and the container as its target
 * @param container the canonical position of the sorted container that keeps the target
 * @param item      the item of the target, as the seal names it, a stack of one
 * @param target    how many the container kept when the order was made
 */
public record StockOrder(Order order, BlockPos container, ItemStack item, int target) {

    public static final Codec<StockOrder> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Order.CODEC.fieldOf("order").forGetter(StockOrder::order),
            BlockPos.CODEC.fieldOf("container").forGetter(StockOrder::container),
            ItemStack.CODEC.fieldOf("item").forGetter(StockOrder::item),
            Codec.intRange(1, Integer.MAX_VALUE).fieldOf("target").forGetter(StockOrder::target)
    ).apply(instance, StockOrder::new));

    public StockOrder {
        item = item.copyWithCount(1);
        container = container.immutable();
    }

    public StockOrder withOrder(Order updated) {
        return new StockOrder(updated, this.container, this.item, this.target);
    }

    /**
     * Stacks compare by their item and components, so a stock order compares by value, as {@link Order} does.
     */
    @Override
    public boolean equals(Object other) {
        return other instanceof StockOrder that
                && this.order.equals(that.order)
                && this.container.equals(that.container)
                && ItemStack.isSameItemSameComponents(this.item, that.item)
                && this.target == that.target;
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.order, this.container, this.item.getItem(), this.target);
    }
}
