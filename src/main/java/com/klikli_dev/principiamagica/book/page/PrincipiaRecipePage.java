// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.book.page;

import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.entries.BookContentEntry;
import com.klikli_dev.modonomicon.book.page.BookRecipePage;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Base of the book pages for the mod's own recipe types. Unlike Modonomicon's built-in recipe pages these recipes provide no
 * {@code RecipeDisplay}, so the tab icon and the titles are derived from the recipe itself instead of a display entry. The
 * networked display entries of {@link BookRecipePage} stay empty; clients resolve the recipe by its key when rendering.
 */
public abstract class PrincipiaRecipePage<T extends Recipe<?>> extends BookRecipePage<T> {

    protected PrincipiaRecipePage(JsonDataHolder common) {
        super(common);
    }

    protected PrincipiaRecipePage(NetworkDataHolder common) {
        super(common);
    }

    /**
     * @return the recipe holder for the key in the level's recipe manager, or null if there is none.
     */
    public static @Nullable RecipeHolder<?> resolveRecipe(Level level, @Nullable ResourceKey<Recipe<?>> key) {
        if (key == null) {
            return null;
        }
        if (level.recipeAccess() instanceof RecipeManager recipeManager) {
            return recipeManager.byKey(key).orElse(null);
        }
        return null;
    }

    /**
     * @return the item shown as this page's tab icon and title: the recipe result, or the offering item for libation pages.
     */
    protected abstract ItemStack outputForTabIcon(@Nullable Recipe<?> recipe, @Nullable ResourceKey<Recipe<?>> recipeKey);

    @Override
    public void build(Level level, BookContentEntry parentEntry, int pageNum) {
        this.attach(parentEntry, pageNum);

        if (this.recipeKey1 == null && this.recipeKey2 != null) {
            this.recipeKey1 = this.recipeKey2;
            this.recipeKey2 = null;
        }

        var holder1 = resolveRecipe(level, this.recipeKey1);
        var holder2 = resolveRecipe(level, this.recipeKey2);

        this.tabIcon = this.outputForTabIcon(holder1 == null ? null : holder1.value(), this.recipeKey1);

        if (this.title1.isEmpty() && !this.tabIcon.isEmpty()) {
            this.title1 = titled(this.tabIcon);
        }

        var output2 = this.outputForTabIcon(holder2 == null ? null : holder2.value(), this.recipeKey2);
        if (this.title2.isEmpty() && !output2.isEmpty()) {
            this.title2 = titled(output2);
        }

        if (this.title1.equals(this.title2)) {
            this.title2 = BookTextHolder.EMPTY;
        }
    }

    private BookTextHolder titled(ItemStack output) {
        return new BookTextHolder(output.getHoverName().copy()
                .withStyle(Style.EMPTY
                        .withBold(true)
                        .withColor(this.getParentEntry().getBook().themeData().palette().defaultTitleColor())));
    }
}
