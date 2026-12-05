// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jei;

import com.klikli_dev.principiamagica.content.chain.Offering;
import net.minecraft.world.item.ItemStack;

/**
 * A JEI entry of the Libation Slab: an item and what it dissolves into, read from the offerings data map.
 *
 * @param item     the item, one of the stack.
 * @param offering what the item dissolves into.
 */
public record Dissolution(ItemStack item, Offering offering) {
}
