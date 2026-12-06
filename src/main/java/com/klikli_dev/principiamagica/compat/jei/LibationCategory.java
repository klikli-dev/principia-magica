// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jei;

import com.klikli_dev.principiamagica.compat.jei.ingredient.PrincipleSlots;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.chain.Settling;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.libation.slab.LibationSlabBlockEntity;
import com.klikli_dev.principiamagica.registry.FluidRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Dissolution in the Libation Slab: an item and water in, the libation it makes out. Reads the offerings data map, see {@link Dissolution}.
 */
public class LibationCategory extends AbstractRecipeCategory<Dissolution> {

    public static final int WIDTH = 140;
    public static final int HEIGHT = 52;

    private static final int WATER_X = JeiText.inputX(JeiText.INPUT_X, 1);
    /**
     * The principle slots of the yielded libation, then its Ka and volume, one line each under the row of slots.
     */
    private static final int CHAIN_Y = JeiText.SLOT_Y + JeiText.SLOT_SIZE + 3;
    private static final int KA_Y = CHAIN_Y + JeiText.SLOT_SIZE + 2;

    private final IDrawableStatic plus;
    private final IDrawableStatic arrow;

    public LibationCategory(IGuiHelper guiHelper) {
        super(JeiRecipeTypes.DISSOLUTION, Component.translatable("jei.principiamagica.libation"),
                guiHelper.createDrawableItemLike(ItemRegistry.LIBATION_SLAB.get()), WIDTH, HEIGHT);
        this.plus = guiHelper.getRecipePlusSign();
        this.arrow = guiHelper.getRecipeArrow();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Dissolution recipe, IFocusGroup focuses) {
        Libation dissolved = recipe.offering().dissolve();
        builder.addInputSlot(JeiText.INPUT_X, JeiText.SLOT_Y).add(VanillaTypes.ITEM_STACK, recipe.item());
        builder.addInputSlot(WATER_X, JeiText.SLOT_Y).add(NeoForgeTypes.FLUID_STACK,
                new FluidStack(Fluids.WATER, LibationSlabBlockEntity.waterCost(dissolved)));
        IRecipeSlotBuilder output = builder.addOutputSlot(JeiText.OUTPUT_X, JeiText.SLOT_Y);
        Libation yielded = yielded(dissolved);
        if (!yielded.isEmpty()) {
            output.add(NeoForgeTypes.FLUID_STACK, FluidRegistry.resourceFor(yielded.chain()).toStack(yielded.volume()));
            // The fluid is named just "Libation" by the game, so the tooltip names the chain, as the item tooltips do.
            output.addRichTooltipCallback((view, tooltip) -> tooltip.add(Component.translatable("tooltip.principiamagica.libation",
                    yielded.chain().text(), yielded.volume(), yielded.ka())));
            PrincipleSlots.addChain(builder, RecipeIngredientRole.OUTPUT, yielded.chain(), WIDTH, CHAIN_Y);
        }
    }

    /**
     * Under the output: the chain of the yielded libation, then the exact Ka it yields, with the volume it is in mB (Ka divided by the
     * weight, rounded down). An item that yields nothing says so.
     */
    @Override
    public void draw(Dissolution recipe, IRecipeSlotsView recipeSlotsView, GuiGraphicsExtractor guiGraphics, double mouseX, double mouseY) {
        JeiText.drawPlus(guiGraphics, this.plus, JeiText.INPUT_X, WATER_X, JeiText.SLOT_Y);
        JeiText.drawArrow(guiGraphics, this.arrow, JeiText.ARROW_X);
        Font font = Minecraft.getInstance().font;
        Libation yielded = yielded(recipe.offering().dissolve());
        if (yielded.isEmpty()) {
            JeiText.drawCentered(guiGraphics, font, Component.translatable("jei.principiamagica.libation.no_yield"), WIDTH, CHAIN_Y);
            return;
        }
        JeiText.drawCentered(guiGraphics, font, Component.translatable("jei.principiamagica.libation.ka", yielded.ka(), yielded.volume()),
                WIDTH, KA_Y);
    }

    /**
     * The libation the offering yields in an empty slab, which is what the slab settles it to. An offering the vessel limits refuse, like
     * rotten flesh, yields nothing, as does one the slab would refuse.
     */
    private static Libation yielded(Libation dissolved) {
        return Settling.offer(Libation.EMPTY, dissolved, VesselLimits.T1) instanceof Outcome.Ok<Settling.Settled> ok
                ? ok.value().libation()
                : Libation.EMPTY;
    }
}
