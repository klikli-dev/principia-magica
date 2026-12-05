// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.principle.recipe;

import com.klikli_dev.principiamagica.content.chain.Libation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

/**
 * The input of an {@link ImbuingRecipe}: the item in the input slot of the Imbuing Trough and the libation in its tank.
 *
 * @param item      the item to imbue.
 * @param libation  the libation the item is imbued in.
 */
public record ImbuingInput(ItemStack item, Libation libation) implements RecipeInput {

    @Override
    public ItemStack getItem(int index) {
        return index == 0 ? this.item : ItemStack.EMPTY;
    }

    @Override
    public int size() {
        return 1;
    }
}
