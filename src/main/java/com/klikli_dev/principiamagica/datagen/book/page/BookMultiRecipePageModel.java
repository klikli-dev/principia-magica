// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.page;

import com.klikli_dev.modonomicon.api.datagen.book.BookTextHolderModel;
import com.klikli_dev.modonomicon.api.datagen.book.page.BookRecipePageModel;
import com.klikli_dev.modonomicon.book.page.BookPage;
import com.klikli_dev.modonomicon.book.page.BookRecipePage;
import com.klikli_dev.principiamagica.book.page.BookMultiRecipePage;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.Recipe;

/**
 * The datagen model of the {@code principiamagica:multi_recipe} page: the inherited first two recipe keys and titles, plus a
 * third, encoded under {@code title3} and {@code recipe_id_3} by the page's own codec.
 */
public class BookMultiRecipePageModel extends BookRecipePageModel<BookMultiRecipePageModel> {

    protected BookTextHolderModel title3 = new BookTextHolderModel("");
    protected String recipeId3 = "";

    protected BookMultiRecipePageModel() {
        super(BookMultiRecipePage.ID);
    }

    public static BookMultiRecipePageModel create() {
        return new BookMultiRecipePageModel();
    }

    @Override
    public BookPage toBookPage(Provider provider) {
        var common = new BookRecipePage.JsonDataHolder(
                this.title1.toBookTextHolder(),
                this.recipeId1 != null && !this.recipeId1.isEmpty() ? ResourceKey.create(Registries.RECIPE, Identifier.parse(this.recipeId1)) : null,
                this.title2.toBookTextHolder(),
                this.recipeId2 != null && !this.recipeId2.isEmpty() ? ResourceKey.create(Registries.RECIPE, Identifier.parse(this.recipeId2)) : null,
                this.text.toBookTextHolder(),
                this.autoScale,
                this.allowPageSplit,
                this.id,
                this.condition(provider),
                this.associatedItems
        );
        ResourceKey<Recipe<?>> key3 = this.recipeId3 != null && !this.recipeId3.isEmpty()
                ? ResourceKey.create(Registries.RECIPE, Identifier.parse(this.recipeId3))
                : null;
        return new BookMultiRecipePage(common, this.title3.toBookTextHolder(), key3);
    }

    @Override
    protected BookPage createPage(BookRecipePage.JsonDataHolder common) {
        return new BookMultiRecipePage(common);
    }

    public BookMultiRecipePageModel withTitle3(String title) {
        this.title3 = new BookTextHolderModel(title);
        return this;
    }

    public BookMultiRecipePageModel withTitle3(Component title) {
        this.title3 = new BookTextHolderModel(title);
        return this;
    }

    public BookMultiRecipePageModel withRecipeId3(String recipeId) {
        this.recipeId3 = recipeId;
        return this;
    }

    public BookMultiRecipePageModel withRecipeId3(Identifier recipeId) {
        this.recipeId3 = recipeId.toString();
        return this;
    }
}
