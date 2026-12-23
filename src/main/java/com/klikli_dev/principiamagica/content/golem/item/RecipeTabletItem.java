// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.item;

import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipe;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * A Recipe Tablet: one crafting recipe, written on it with a Stylus, or dragged onto it from JEI. Give it to a crafting golem to make the golem
 * craft the recipe. The recipe itself is kept in the {@link DataComponentRegistry#RECIPE_TABLET} component, see {@link TabletRecipe}.
 */
public class RecipeTabletItem extends Item {

    public RecipeTabletItem(Properties properties) {
        super(properties);
    }

    /**
     * @return the tablet's recipe, or {@link TabletRecipe#EMPTY} if the tablet is blank
     */
    public static TabletRecipe recipeOf(ItemStack stack) {
        return stack.getOrDefault(DataComponentRegistry.RECIPE_TABLET.get(), TabletRecipe.EMPTY);
    }

    /**
     * @return true if the stack is a tablet with a written recipe, i.e. one that has the component
     */
    public static boolean isWritten(ItemStack stack) {
        return stack.has(DataComponentRegistry.RECIPE_TABLET.get());
    }
}
