// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jei;

import com.klikli_dev.principiamagica.compat.jei.ingredient.PrincipleSlots;
import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.chain.Imbuing;
import com.klikli_dev.principiamagica.content.principle.recipe.ImbuingRecipe;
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
 * The imbuing: the input item, the core the libation must start with, what the libation costs in Ka, and the result.
 */
public class ImbuingCategory extends AbstractRecipeCategory<RecipeHolder<ImbuingRecipe>> {

    public static final int WIDTH = 120;
    public static final int HEIGHT = 62;

    /**
     * The principle slots of the core, then the cost and the time, one line each under them.
     */
    private static final int CORE_Y = JeiText.SLOT_Y + JeiText.SLOT_SIZE + 3;
    private static final int COST_Y = CORE_Y + JeiText.SLOT_SIZE + 2;
    private static final int TIME_Y = COST_Y + 9;

    private final IDrawableStatic arrow;

    public ImbuingCategory(IGuiHelper guiHelper) {
        super(JeiRecipeTypes.IMBUING, Component.translatable("jei.principiamagica.imbuing"),
                guiHelper.createDrawableItemLike(ItemRegistry.IMBUING_TROUGH.get()), WIDTH, HEIGHT);
        this.arrow = guiHelper.getRecipeArrow();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<ImbuingRecipe> recipe, IFocusGroup focuses) {
        builder.addInputSlot(JeiText.INPUT_X, JeiText.SLOT_Y).add(recipe.value().input());
        builder.addOutputSlot(JeiText.OUTPUT_X, JeiText.SLOT_Y).add(recipe.value().result());
        PrincipleSlots.addChain(builder, RecipeIngredientRole.INPUT, recipe.value().core(), WIDTH, CORE_Y);
    }

    @Override
    public void draw(RecipeHolder<ImbuingRecipe> recipe, IRecipeSlotsView recipeSlotsView, GuiGraphicsExtractor guiGraphics, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        ImbuingRecipe imbuing = recipe.value();

        JeiText.drawArrow(guiGraphics, this.arrow, JeiText.ARROW_X);
        JeiText.drawCentered(guiGraphics, font, cost(imbuing.cost()), WIDTH, COST_Y);
        JeiText.drawCentered(guiGraphics, font, JeiText.time(imbuing.time()), WIDTH, TIME_Y);
    }

    /**
     * @return the cost of the recipe: a fixed Ka per item, or Ka per potency level up to the highest potency at T1.
     */
    private static Component cost(ImbuingRecipe.Cost cost) {
        return switch (cost) {
            case ImbuingRecipe.Cost.PerItem perItem ->
                    Component.translatable("jei.principiamagica.imbuing.cost_per_item", perItem.ka());
            case ImbuingRecipe.Cost.PerPotency perPotency ->
                    Component.translatable("jei.principiamagica.imbuing.cost_per_potency", perPotency.kaPerLevel(),
                            Imbuement.roman(Math.min(perPotency.maxPotency(), Imbuing.T1_MAX_POTENCY)));
            case ImbuingRecipe.Cost.PerCharge perCharge ->
                    Component.translatable("jei.principiamagica.imbuing.cost_per_charge", perCharge.kaPerCharge());
        };
    }
}
