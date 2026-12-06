// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.principle.recipe;

import com.klikli_dev.principiamagica.content.chain.Libation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

/**
 * The input of a {@link CrystallisationRecipe}: the item in the input slot of the Imbuing Trough (the seed, may be empty) and the
 * libation in its tank.
 *
 * @param seed     the item in the input slot, empty if there is none.
 * @param libation the libation the crystal grows in.
 */
public record CrystallisationInput(ItemStack seed, Libation libation) implements RecipeInput {

    /**
     * The input is empty only without a libation. A recipe without a seed needs the libation alone, so an empty input slot must not
     * stop the lookup, which skips empty inputs.
     */
    @Override
    public boolean isEmpty() {
        return this.libation.isEmpty();
    }

    @Override
    public ItemStack getItem(int index) {
        return index == 0 ? this.seed : ItemStack.EMPTY;
    }

    @Override
    public int size() {
        return 1;
    }
}
