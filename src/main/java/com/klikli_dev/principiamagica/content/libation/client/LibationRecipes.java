// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.client.recipe.ClientRecipes;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.principle.recipe.CrystallisationRecipe;
import com.klikli_dev.principiamagica.content.principle.recipe.DryingRecipe;
import com.klikli_dev.principiamagica.content.principle.recipe.ImbuingRecipe;
import com.klikli_dev.principiamagica.registry.RecipeTypeRegistry;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.Optional;

/**
 * Recipes of the client-side HUD and effects, looked up in the recipes synced from the server.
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

    /**
     * @return the imbuing recipe that takes the item and whose plan the item and the libation allow. The plan needs the item too, as
     * a charge recipe only takes an item that can hold charges.
     */
    public static Optional<ImbuingRecipe> imbuing(ItemStack stack, Libation libation) {
        for (RecipeHolder<ImbuingRecipe> holder : ClientRecipes.byType(RecipeTypeRegistry.IMBUING.get())) {
            if (holder.value().acceptsItem(stack) && holder.value().plan(stack, libation) instanceof Outcome.Ok<?>) {
                return Optional.of(holder.value());
            }
        }
        return Optional.empty();
    }

    /**
     * @return the crystallisation recipe for the libation and the seed in the input slot.
     */
    public static Optional<CrystallisationRecipe> crystallisation(ItemStack seed, Libation libation) {
        for (RecipeHolder<CrystallisationRecipe> holder : ClientRecipes.byType(RecipeTypeRegistry.CRYSTALLISATION.get())) {
            CrystallisationRecipe recipe = holder.value();
            if (recipe.chain().equals(libation.chain()) && recipe.acceptsSeed(seed) && recipe.plan(libation) instanceof Outcome.Ok<?>) {
                return Optional.of(recipe);
            }
        }
        return Optional.empty();
    }
}
