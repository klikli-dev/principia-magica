// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.client.book.page;

import com.klikli_dev.principiamagica.book.page.BookDryingRecipePage;
import com.klikli_dev.principiamagica.content.principle.recipe.DryingRecipe;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * Draws a drying recipe like the JEI drying category: the wet item, the Drying Slab as the station and the dried
 * result in the background row, then the time at full light.
 */
public class BookDryingRecipePageRenderer extends PrincipiaRecipePageRenderer<DryingRecipe, BookDryingRecipePage> {

    private static final int TIME_Y_OFFSET = CHAIN_Y_OFFSET;

    public BookDryingRecipePageRenderer(BookDryingRecipePage page) {
        super(page);
    }

    @Override
    protected int recipeHeight() {
        return TIME_Y_OFFSET + 9;
    }

    @Override
    protected void drawRecipe(GuiGraphicsExtractor guiGraphics, RecipeHolder<DryingRecipe> holder, int y, int mouseX, int mouseY) {
        var recipe = holder.value();

        this.drawBackground(guiGraphics, y);
        this.renderIngredient(guiGraphics, BG_X + INPUT_X, y + SLOT_Y, mouseX, mouseY, recipe.ingredient());
        this.renderStation(guiGraphics, BG_X + STATION_X, y + SLOT_Y, mouseX, mouseY, ItemRegistry.DRYING_SLAB.get());
        this.renderResult(guiGraphics, BG_X + OUTPUT_X, y + SLOT_Y, mouseX, mouseY, recipe.result());

        this.drawCentered(guiGraphics, timeAtFullLight(recipe.time()), y + TIME_Y_OFFSET);
    }
}
