// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.book.page;

import com.klikli_dev.modonomicon.data.BookPageType;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.principle.recipe.DryingRecipe;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import org.jspecify.annotations.Nullable;

/**
 * A book page showing a drying recipe on the Drying Slab, see {@link DryingRecipe}. Rendered by the client-side drying
 * page renderer. The recipe is resolved by its key, as custom recipes have no {@code RecipeDisplay}.
 */
public class BookDryingRecipePage extends PrincipiaRecipePage<DryingRecipe> {

    public static final Identifier ID = PrincipiaMagica.loc("drying_recipe");
    public static final MapCodec<BookDryingRecipePage> CODEC = codec(BookDryingRecipePage::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, BookDryingRecipePage> STREAM_CODEC = streamCodec(BookDryingRecipePage::new);

    public BookDryingRecipePage(JsonDataHolder common) {
        super(common);
    }

    public BookDryingRecipePage(NetworkDataHolder common) {
        super(common);
    }

    @Override
    protected ItemStack outputForTabIcon(@Nullable Recipe<?> recipe, @Nullable ResourceKey<Recipe<?>> recipeKey) {
        return recipe instanceof DryingRecipe drying ? drying.result().create() : ItemStack.EMPTY;
    }

    @Override
    public BookPageType<?> type() {
        return PrincipiaBookPageTypes.DRYING_RECIPE;
    }
}
