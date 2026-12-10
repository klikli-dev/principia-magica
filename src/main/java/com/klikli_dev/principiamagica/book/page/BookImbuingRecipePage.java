// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.book.page;

import com.klikli_dev.modonomicon.data.BookPageType;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.principle.recipe.ImbuingRecipe;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import org.jspecify.annotations.Nullable;

/**
 * A book page showing an imbuing recipe in the Imbuing Trough, see {@link ImbuingRecipe}. Rendered by the client-side
 * imbuing page renderer. The recipe is resolved by its key, as custom recipes have no {@code RecipeDisplay}.
 */
public class BookImbuingRecipePage extends PrincipiaRecipePage<ImbuingRecipe> {

    public static final Identifier ID = PrincipiaMagica.loc("imbuing_recipe");
    public static final MapCodec<BookImbuingRecipePage> CODEC = codec(BookImbuingRecipePage::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, BookImbuingRecipePage> STREAM_CODEC = streamCodec(BookImbuingRecipePage::new);

    public BookImbuingRecipePage(JsonDataHolder common) {
        super(common);
    }

    public BookImbuingRecipePage(NetworkDataHolder common) {
        super(common);
    }

    @Override
    protected ItemStack outputForTabIcon(@Nullable Recipe<?> recipe, @Nullable ResourceKey<Recipe<?>> recipeKey) {
        return recipe instanceof ImbuingRecipe imbuing ? imbuing.result().create() : ItemStack.EMPTY;
    }

    @Override
    public BookPageType<?> type() {
        return PrincipiaBookPageTypes.IMBUING_RECIPE;
    }
}
