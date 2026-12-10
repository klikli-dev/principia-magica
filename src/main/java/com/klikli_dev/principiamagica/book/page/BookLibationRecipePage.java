// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.book.page;

import com.klikli_dev.modonomicon.data.BookPageType;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.libation.Offerings;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import org.jspecify.annotations.Nullable;

/**
 * A book page showing what an offering dissolves into in the Libation Slab, see {@link Offerings}. Dissolution is not a
 * recipe but data map data, so the first "recipe" key of this page holds the offering item's id instead.
 */
public class BookLibationRecipePage extends PrincipiaRecipePage<Recipe<?>> {

    public static final Identifier ID = PrincipiaMagica.loc("libation_recipe");
    public static final MapCodec<BookLibationRecipePage> CODEC = codec(BookLibationRecipePage::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, BookLibationRecipePage> STREAM_CODEC = streamCodec(BookLibationRecipePage::new);

    public BookLibationRecipePage(JsonDataHolder common) {
        super(common);
    }

    public BookLibationRecipePage(NetworkDataHolder common) {
        super(common);
    }

    @Override
    protected ItemStack outputForTabIcon(@Nullable Recipe<?> recipe, @Nullable ResourceKey<Recipe<?>> recipeKey) {
        if (recipeKey == null) {
            return ItemStack.EMPTY;
        }
        var item = BuiltInRegistries.ITEM.getValue(recipeKey.identifier());
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    @Override
    public BookPageType<?> type() {
        return PrincipiaBookPageTypes.LIBATION_RECIPE;
    }
}
