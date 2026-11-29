// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jei;

import com.klikli_dev.principiamagica.content.principle.recipe.CrystallisationRecipe;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * The crystallisation on the Drying Slab: the seed in the input slot (if the recipe takes one), the exact libation chain, the Ka it
 * takes, and the result.
 */
public class CrystallisationCategory extends AbstractRecipeCategory<RecipeHolder<CrystallisationRecipe>> {

    public static final int WIDTH = 120;
    public static final int HEIGHT = 50;

    private static final int CHAIN_Y = 21;
    private static final int KA_Y = 30;
    private static final int TIME_Y = 39;

    private final IDrawableStatic arrow;

    public CrystallisationCategory(IGuiHelper guiHelper) {
        super(JeiRecipeTypes.CRYSTALLISATION, Component.translatable("jei.principiamagica.crystallisation"),
                guiHelper.createDrawableItemLike(ItemRegistry.DRYING_SLAB.get()), WIDTH, HEIGHT);
        this.arrow = guiHelper.getRecipeArrow();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<CrystallisationRecipe> recipe, IFocusGroup focuses) {
        recipe.value().seed().ifPresent(seed -> builder.addInputSlot(JeiText.INPUT_X, JeiText.SLOT_Y).add(seed));
        builder.addOutputSlot(JeiText.OUTPUT_X, JeiText.SLOT_Y).add(recipe.value().result());
    }

    @Override
    public void draw(RecipeHolder<CrystallisationRecipe> recipe, IRecipeSlotsView recipeSlotsView, GuiGraphicsExtractor guiGraphics, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        CrystallisationRecipe crystallisation = recipe.value();

        JeiText.drawArrow(guiGraphics, this.arrow, JeiText.ARROW_X);
        JeiText.drawCentered(guiGraphics, font, Component.translatable("jei.principiamagica.crystallisation.chain", crystallisation.chain().text()), WIDTH, CHAIN_Y);
        JeiText.drawCentered(guiGraphics, font, Component.translatable("jei.principiamagica.crystallisation.ka", crystallisation.ka()), WIDTH, KA_Y);
        JeiText.drawCentered(guiGraphics, font, JeiText.timeAtFullLight(crystallisation.time()), WIDTH, TIME_Y);
    }
}
