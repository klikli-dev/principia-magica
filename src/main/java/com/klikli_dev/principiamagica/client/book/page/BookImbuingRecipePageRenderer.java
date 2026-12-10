// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.client.book.page;

import com.klikli_dev.principiamagica.book.page.BookImbuingRecipePage;
import com.klikli_dev.principiamagica.content.principle.recipe.ImbuingRecipe;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * Draws an imbuing recipe like the JEI imbuing category: the item to imbue, the Imbuing Trough as the station and the
 * result in the background row, then the core chain the libation must start with, the Ka cost and the time.
 */
public class BookImbuingRecipePageRenderer extends PrincipiaRecipePageRenderer<ImbuingRecipe, BookImbuingRecipePage> {

    private static final int COST_Y_OFFSET = CHAIN_Y_OFFSET + CHAIN_HEIGHT + 2;
    private static final int TIME_Y_OFFSET = COST_Y_OFFSET + 10;

    public BookImbuingRecipePageRenderer(BookImbuingRecipePage page) {
        super(page);
    }

    @Override
    protected int recipeHeight() {
        return TIME_Y_OFFSET + 9;
    }

    @Override
    protected void drawRecipe(GuiGraphicsExtractor guiGraphics, RecipeHolder<ImbuingRecipe> holder, int y, int mouseX, int mouseY) {
        var recipe = holder.value();

        this.drawBackground(guiGraphics, y);
        this.renderIngredient(guiGraphics, BG_X + INPUT_X, y + SLOT_Y, mouseX, mouseY, recipe.input());
        this.renderStation(guiGraphics, BG_X + STATION_X, y + SLOT_Y, mouseX, mouseY, ItemRegistry.IMBUING_TROUGH.get());
        this.renderResult(guiGraphics, BG_X + OUTPUT_X, y + SLOT_Y, mouseX, mouseY, recipe.result());

        this.drawChain(guiGraphics, recipe.core(), y + CHAIN_Y_OFFSET, mouseX, mouseY);
        this.drawCentered(guiGraphics, cost(recipe.cost()), y + COST_Y_OFFSET);
        this.drawCentered(guiGraphics, time(recipe.time()), y + TIME_Y_OFFSET);
    }

    /**
     * @return the cost of the recipe: a fixed Ka per item, or Ka per restored charge. The same texts as the JEI
     * imbuing category.
     */
    private static Component cost(ImbuingRecipe.Cost cost) {
        return switch (cost) {
            case ImbuingRecipe.Cost.PerItem perItem ->
                    Component.translatable("jei.principiamagica.imbuing.cost_per_item", perItem.ka());
            case ImbuingRecipe.Cost.PerCharge perCharge ->
                    Component.translatable("jei.principiamagica.imbuing.cost_per_charge", perCharge.kaPerCharge());
        };
    }
}
