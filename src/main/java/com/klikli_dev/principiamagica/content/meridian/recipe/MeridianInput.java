// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.recipe;

import com.klikli_dev.principiamagica.content.meridian.optics.OpticalNetwork;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

/**
 * Input context for matching a {@link MeridianRecipe} against the centerpiece item and live optical network.
 */
public record MeridianInput(ItemStack centerpiece, OpticalNetwork network, boolean greatWork, int electrumObeliskPairs) implements RecipeInput {

    public MeridianInput(ItemStack centerpiece, OpticalNetwork network) {
        this(centerpiece, network, false, 0);
    }

    @Override
    public ItemStack getItem(int index) {
        return index == 0 ? this.centerpiece : ItemStack.EMPTY;
    }

    @Override
    public int size() {
        return 1;
    }

    @Override
    public boolean isEmpty() {
        return this.centerpiece.isEmpty();
    }
}
