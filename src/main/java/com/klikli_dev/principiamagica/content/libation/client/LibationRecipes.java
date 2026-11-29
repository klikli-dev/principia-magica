// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.client.recipe.ClientRecipes;
import com.klikli_dev.principiamagica.content.principle.recipe.DryingRecipe;
import com.klikli_dev.principiamagica.registry.RecipeTypeRegistry;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.Optional;

/**
 * Recipes of the client-side HUD and effects, looked up in the recipes synced from the server.
 * Only drying remains: libation dissolution reads the offerings data map, and curing and steeping are stubbed.
 */
public final class LibationRecipes {

    private LibationRecipes() {
    }

    public static Optional<DryingRecipe> drying(ItemStack stack) {
        for (RecipeHolder<DryingRecipe> holder : ClientRecipes.byType(RecipeTypeRegistry.DRYING.get())) {
            if (holder.value().ingredient().test(stack)) {
                return Optional.of(holder.value());
            }
        }
        return Optional.empty();
    }
}
