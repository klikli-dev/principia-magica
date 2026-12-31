// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jei;

import com.klikli_dev.principiamagica.compat.jei.ingredient.PrincipleSlots;
import com.klikli_dev.principiamagica.content.meridian.recipe.MeridianRecipe;
import com.klikli_dev.principiamagica.content.meridian.recipe.MeridianStep;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * JEI recipe category for Meridian Dais optical rituals: shows the centerpiece, output, sky requirement, base Isfet,
 * and ordered step rows (each with its Principle Chain and ordered Lens Stand items).
 */
public class MeridianCategory extends AbstractRecipeCategory<RecipeHolder<MeridianRecipe>> {

    public static final int WIDTH = 160;
    public static final int HEIGHT = 104;

    private static final int HEADER_Y = 4;
    private static final int STEP_START_Y = 46;
    private static final int STEP_ROW_H = 22;

    private final IDrawableStatic arrow;

    public MeridianCategory(IGuiHelper guiHelper) {
        super(JeiRecipeTypes.MERIDIAN, Component.translatable("jei.principiamagica.meridian"),
                guiHelper.createDrawableItemLike(ItemRegistry.MERIDIAN_DAIS.get()), WIDTH, HEIGHT);
        this.arrow = guiHelper.getRecipeArrow();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<MeridianRecipe> recipeHolder, IFocusGroup focuses) {
        MeridianRecipe recipe = recipeHolder.value();
        builder.addInputSlot(14, HEADER_Y + 2).add(recipe.centerpiece());
        ItemStack out = recipe.displayResult();
        if (!out.isEmpty()) {
            builder.addOutputSlot(WIDTH - 32, HEADER_Y + 2).add(out);
        }

        int shown = Math.min(2, recipe.steps().size());
        for (int i = 0; i < shown; i++) {
            MeridianStep step = recipe.steps().get(i);
            int y = STEP_START_Y + i * STEP_ROW_H;
            PrincipleSlots.addChain(builder, RecipeIngredientRole.INPUT, step.chain(), 72, y);
            int itemX = 80;
            for (Ingredient item : step.items()) {
                builder.addInputSlot(itemX, y).add(item);
                itemX += 18;
            }
        }
    }

    @Override
    public void draw(RecipeHolder<MeridianRecipe> recipeHolder, IRecipeSlotsView recipeSlotsView,
                     GuiGraphicsExtractor guiGraphics, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        MeridianRecipe recipe = recipeHolder.value();
        this.arrow.draw(guiGraphics, WIDTH / 2 - 12, HEADER_Y + 2);
        Component meta = Component.translatable("jei.principiamagica.meridian.meta",
                recipe.skyRequirement().displayName(), recipe.baseIsfet());
        JeiText.drawCentered(guiGraphics, font, meta, WIDTH, 25);
        JeiText.drawCentered(guiGraphics, font, Component.translatable("jei.principiamagica.meridian.each_step_own_ray"), WIDTH, 35);
        for (int i = 0; i < Math.min(2, recipe.steps().size()); i++) {
            MeridianStep step = recipe.steps().get(i);
            int y = STEP_START_Y + i * STEP_ROW_H + 5;
            guiGraphics.text(font, Component.literal((i + 1) + "."), 2, y, 0xFF6A5D4D, false);
            guiGraphics.text(font, Component.literal(step.ka() + " Ka"), WIDTH - 36, y, 0xFF6A5D4D, false);
        }
    }
}
