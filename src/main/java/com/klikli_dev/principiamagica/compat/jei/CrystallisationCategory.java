// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jei;

import com.klikli_dev.principiamagica.compat.jei.ingredient.PrincipleSlots;
import com.klikli_dev.principiamagica.content.kernel.OreKernels;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.List;
import java.util.Optional;

/**
 * The crystallisation on the Imbuing Trough: the seed in the input slot (if the recipe takes one), the exact libation chain, the Ka it
 * takes, and the result.
 */
public class CrystallisationCategory extends AbstractRecipeCategory<RecipeHolder<CrystallisationRecipe>> {

    public static final int WIDTH = 120;

    /**
     * The byproduct slot, right of the result. Its chance is a label directly under the slot, centred on it, in the row above the chain.
     */
    private static final int BYPRODUCT_X = JeiText.OUTPUT_X + JeiText.SLOT_SIZE + 2;
    private static final int BYPRODUCT_LABEL_Y = JeiText.SLOT_Y + JeiText.SLOT_SIZE + 1;
    private static final int BYPRODUCT_LABEL_HEIGHT = 9;

    /**
     * The principle slots of the chain, then the Ka and the time, one line each under them. The rows start below the byproduct label, so the
     * label never overlaps them.
     */
    private static final int CHAIN_Y = BYPRODUCT_LABEL_Y + BYPRODUCT_LABEL_HEIGHT + 2;
    private static final int KA_Y = CHAIN_Y + JeiText.SLOT_SIZE + 2;
    private static final int TIME_Y = KA_Y + 9;
    public static final int HEIGHT = TIME_Y + 10;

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
        byproductOf(recipe.value()).ifPresent(candidates ->
                builder.addOutputSlot(BYPRODUCT_X, JeiText.SLOT_Y).addItemStacks(candidates));
        PrincipleSlots.addChain(builder, RecipeIngredientRole.INPUT, recipe.value().chain(), WIDTH, CHAIN_Y);
    }

    @Override
    public void draw(RecipeHolder<CrystallisationRecipe> recipe, IRecipeSlotsView recipeSlotsView, GuiGraphicsExtractor guiGraphics, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        CrystallisationRecipe crystallisation = recipe.value();

        JeiText.drawArrow(guiGraphics, this.arrow, JeiText.ARROW_X);
        JeiText.drawCentered(guiGraphics, font, Component.translatable("jei.principiamagica.crystallisation.ka", crystallisation.ka()), WIDTH, KA_Y);
        JeiText.drawCentered(guiGraphics, font, JeiText.timeAtFullLight(crystallisation.time()), WIDTH, TIME_Y);

        crystallisation.byproduct().ifPresent(byproduct -> {
            if (byproductOf(crystallisation).isPresent()) {
                Component chance = Component.translatable("jei.principiamagica.crystallisation.chance", Math.round(byproduct.chance() * 100));
                int x = BYPRODUCT_X + JeiText.SLOT_SIZE / 2 - font.width(chance) / 2;
                guiGraphics.text(font, chance, x, BYPRODUCT_LABEL_Y, JeiText.TEXT_COLOR, false);
            }
        });
    }

    /**
     * @return the stacks of the byproduct that the recipe can make now, or empty if it has no byproduct or none is available.
     */
    private static Optional<List<ItemStack>> byproductOf(CrystallisationRecipe recipe) {
        return recipe.byproduct()
                .map(byproduct -> byproduct.availableCandidates(OreKernels.Side.CLIENT).stream().map(ItemStackTemplate::create).toList())
                .filter(candidates -> !candidates.isEmpty());
    }
}
