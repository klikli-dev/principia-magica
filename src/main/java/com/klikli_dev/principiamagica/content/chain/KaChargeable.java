// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.chain;

import com.klikli_dev.principiamagica.content.principle.recipe.ImbuingRecipe;
import net.minecraft.world.item.ItemStack;

/**
 * An item that holds discrete Ka-funded charges and can be recharged in the Imbuing Trough
 * by {@link ImbuingRecipe.Cost.PerCharge}.
 */
public interface KaChargeable {

    int getCharges(ItemStack stack);

    int getMaxCharges(ItemStack stack);

    ItemStack withCharges(ItemStack stack, int charges);
}
