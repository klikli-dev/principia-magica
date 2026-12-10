// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.book.page;

import com.klikli_dev.modonomicon.data.BookPageType;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.principle.recipe.CrystallisationRecipe;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import org.jspecify.annotations.Nullable;

/**
 * A book page showing a crystallisation recipe in the Imbuing Trough, see {@link CrystallisationRecipe}. Rendered by the
 * client-side crystallisation page renderer. The recipe is resolved by its key, as custom recipes have no {@code RecipeDisplay}.
 */
public class BookCrystallisationRecipePage extends PrincipiaRecipePage<CrystallisationRecipe> {

    public static final Identifier ID = PrincipiaMagica.loc("crystallisation_recipe");
    public static final MapCodec<BookCrystallisationRecipePage> CODEC = codec(BookCrystallisationRecipePage::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, BookCrystallisationRecipePage> STREAM_CODEC = streamCodec(BookCrystallisationRecipePage::new);

    public BookCrystallisationRecipePage(JsonDataHolder common) {
        super(common);
    }

    public BookCrystallisationRecipePage(NetworkDataHolder common) {
        super(common);
    }

    @Override
    protected ItemStack outputForTabIcon(@Nullable Recipe<?> recipe, @Nullable ResourceKey<Recipe<?>> recipeKey) {
        return recipe instanceof CrystallisationRecipe crystallisation ? crystallisation.result().create() : ItemStack.EMPTY;
    }

    @Override
    public BookPageType<?> type() {
        return PrincipiaBookPageTypes.CRYSTALLISATION_RECIPE;
    }
}
