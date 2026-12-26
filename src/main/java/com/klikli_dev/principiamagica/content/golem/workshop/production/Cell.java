// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.production;

import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * One ingredient cell of a {@link Method}: the items that may fill it, and how many one craft takes.
 * <p>
 * Stock fills a cell by {@link #accepts}: any stock item that the predicate accepts, in stock order. A cell with a tag holds the tag's items as its
 * {@link #options}, and the planner crafts the first option that can be made. The options are the items the planner may craft, so they are concrete
 * stacks; the predicate decides what the stock may hold.
 *
 * @param accepts   which stock items may fill the cell
 * @param options   the items the planner may craft into the cell, in order of preference; at least one, and each a stack of one
 * @param count     how many items one craft takes from the cell, from 1 to 64
 * @param remainder what one item taken from the cell leaves behind, a stack or empty; null if nothing is left behind
 */
public record Cell(Predicate<ItemStack> accepts, List<ItemStack> options, int count, Function<ItemStack, ItemStack> remainder) {

    public Cell {
        options = List.copyOf(options == null ? List.of() : options.stream().map(option -> option.copyWithCount(1)).toList());
        remainder = remainder == null ? stack -> ItemStack.EMPTY : remainder;
    }

    /**
     * @return what one item taken from the cell leaves behind, or empty; the item is one of the stock stacks or the options
     */
    public ItemStack remainderOf(ItemStack taken) {
        return this.remainder.apply(taken);
    }

    /**
     * @return what is wrong with the cell, or empty if it is a cell a plan can use
     */
    public Optional<String> problem() {
        if (this.accepts == null) {
            return Optional.of("a cell accepts no items");
        }
        if (this.count < 1 || this.count > 64) {
            return Optional.of("a cell takes 1 to 64 items per craft");
        }
        if (this.options.isEmpty() || this.options.size() > ProductionLimits.MAX_OPTIONS) {
            return Optional.of("a cell has 1 to " + ProductionLimits.MAX_OPTIONS + " options");
        }
        if (this.options.stream().anyMatch(ItemStack::isEmpty)) {
            return Optional.of("a cell option is empty");
        }
        return Optional.empty();
    }
}
