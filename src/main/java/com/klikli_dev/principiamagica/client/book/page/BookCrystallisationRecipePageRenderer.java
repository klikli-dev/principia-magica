// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.client.book.page;

import com.klikli_dev.principiamagica.book.page.BookCrystallisationRecipePage;
import com.klikli_dev.principiamagica.content.kernel.OreKernels;
import com.klikli_dev.principiamagica.content.principle.recipe.CrystallisationRecipe;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * Draws a crystallisation recipe like the JEI crystallisation category: the seed in the input slot (if the recipe
 * takes one), the Imbuing Trough as the station and the result in the background row, then the exact libation chain,
 * the Ka it takes and the time at full light.
 */
public class BookCrystallisationRecipePageRenderer extends PrincipiaRecipePageRenderer<CrystallisationRecipe, BookCrystallisationRecipePage> {

    private static final int KA_Y_OFFSET = CHAIN_Y_OFFSET + CHAIN_HEIGHT + 2;
    private static final int TIME_Y_OFFSET = KA_Y_OFFSET + 10;
    /**
     * The byproduct is a line of text, as the page has no room beside the result. The line is reserved for every recipe, so the pages line up.
     */
    private static final int BYPRODUCT_Y_OFFSET = TIME_Y_OFFSET + 10;

    public BookCrystallisationRecipePageRenderer(BookCrystallisationRecipePage page) {
        super(page);
    }

    @Override
    protected int recipeHeight() {
        return BYPRODUCT_Y_OFFSET + 9;
    }

    @Override
    protected void drawRecipe(GuiGraphicsExtractor guiGraphics, RecipeHolder<CrystallisationRecipe> holder, int y, int mouseX, int mouseY) {
        var recipe = holder.value();

        this.drawBackground(guiGraphics, y);
        recipe.seed().ifPresent(seed -> this.renderIngredient(guiGraphics, BG_X + INPUT_X, y + SLOT_Y, mouseX, mouseY, seed));
        this.renderStation(guiGraphics, BG_X + STATION_X, y + SLOT_Y, mouseX, mouseY, ItemRegistry.IMBUING_TROUGH.get());
        this.renderResult(guiGraphics, BG_X + OUTPUT_X, y + SLOT_Y, mouseX, mouseY, recipe.result());

        this.drawChain(guiGraphics, recipe.chain(), y + CHAIN_Y_OFFSET, mouseX, mouseY);
        this.drawCentered(guiGraphics, Component.translatable("jei.principiamagica.crystallisation.ka", recipe.ka()), y + KA_Y_OFFSET);
        this.drawCentered(guiGraphics, timeAtFullLight(recipe.time()), y + TIME_Y_OFFSET);
        recipe.byproduct().ifPresent(byproduct -> byproduct.available(OreKernels.Side.CLIENT).ifPresent(candidate -> this.drawCentered(guiGraphics,
                Component.translatable("jei.principiamagica.crystallisation.byproduct", Math.round(byproduct.chance() * 100),
                        candidate.create().getHoverName()),
                y + BYPRODUCT_Y_OFFSET)));
    }
}
