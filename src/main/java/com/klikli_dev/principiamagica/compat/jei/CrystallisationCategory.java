// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jei;

import com.klikli_dev.principiamagica.compat.jei.ingredient.PrincipleSlots;
import com.klikli_dev.principiamagica.content.principle.recipe.CrystallisationRecipe;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * The crystallisation on the Imbuing Trough: the seed in the input slot (if the recipe takes one), the exact libation chain, the Ka it
 * takes, and the result.
 */
public class CrystallisationCategory extends AbstractRecipeCategory<RecipeHolder<CrystallisationRecipe>> {

    public static final int WIDTH = 120;
    public static final int HEIGHT = 62;

    /**
     * The principle slots of the chain, then the Ka and the time, one line each under them.
     */
    private static final int CHAIN_Y = JeiText.SLOT_Y + JeiText.SLOT_SIZE + 3;
    private static final int KA_Y = CHAIN_Y + JeiText.SLOT_SIZE + 2;
    private static final int TIME_Y = KA_Y + 9;

    private final IDrawableStatic arrow;

    public CrystallisationCategory(IGuiHelper guiHelper) {
        super(JeiRecipeTypes.CRYSTALLISATION, Component.translatable("jei.principiamagica.crystallisation"),
                guiHelper.createDrawableItemLike(ItemRegistry.IMBUING_TROUGH.get()), WIDTH, HEIGHT);
        this.arrow = guiHelper.getRecipeArrow();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<CrystallisationRecipe> recipe, IFocusGroup focuses) {
        recipe.value().seed().ifPresent(seed -> builder.addInputSlot(JeiText.INPUT_X, JeiText.SLOT_Y).add(seed));
        builder.addOutputSlot(JeiText.OUTPUT_X, JeiText.SLOT_Y).add(recipe.value().result());
        PrincipleSlots.addChain(builder, RecipeIngredientRole.INPUT, recipe.value().chain(), WIDTH, CHAIN_Y);
    }

    @Override
    public void draw(RecipeHolder<CrystallisationRecipe> recipe, IRecipeSlotsView recipeSlotsView, GuiGraphicsExtractor guiGraphics, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        CrystallisationRecipe crystallisation = recipe.value();

        JeiText.drawArrow(guiGraphics, this.arrow, JeiText.ARROW_X);
        JeiText.drawCentered(guiGraphics, font, Component.translatable("jei.principiamagica.crystallisation.ka", crystallisation.ka()), WIDTH, KA_Y);
        JeiText.drawCentered(guiGraphics, font, JeiText.timeAtFullLight(crystallisation.time()), WIDTH, TIME_Y);
    }
}
