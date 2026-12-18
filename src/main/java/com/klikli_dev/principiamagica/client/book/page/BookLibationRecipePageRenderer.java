// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.client.book.page;

import com.klikli_dev.modonomicon.fluid.NeoFluidHolder;
import com.klikli_dev.principiamagica.book.page.BookLibationRecipePage;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.chain.Settling;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.libation.Offerings;
import com.klikli_dev.principiamagica.content.libation.slab.LibationSlabBlockEntity;
import com.klikli_dev.principiamagica.registry.FluidRegistry;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jspecify.annotations.Nullable;

/**
 * Draws what an offering dissolves into in the Libation Slab, like the JEI libation category: the offering and the
 * water in the background row's first slots, the yielded libation in the output slot, then the chain of the yielded
 * libation and its Ka and volume. The page's first recipe key holds the offering item's id, see {@link BookLibationRecipePage}.
 *
 * <p>This is the only renderer of these pages that does not resolve a recipe: the holder passed to
 * {@link #drawRecipe} is always null and the offering is read from the key instead, see {@link #hasRecipe}.
 */
public class BookLibationRecipePageRenderer extends PrincipiaRecipePageRenderer<Recipe<?>, BookLibationRecipePage> {

    private static final int KA_Y_OFFSET = CHAIN_Y_OFFSET + CHAIN_HEIGHT + 2;

    public BookLibationRecipePageRenderer(BookLibationRecipePage page) {
        super(page);
    }

    @Override
    protected int recipeHeight() {
        return KA_Y_OFFSET + 9;
    }

    @Override
    protected void drawRecipe(GuiGraphicsExtractor guiGraphics, RecipeHolder<Recipe<?>> holder, int y, int mouseX, int mouseY) {
        var item = this.offeringItem();
        if (item == null) {
            return;
        }
        var offering = Offerings.get(item).orElse(null);
        if (offering == null) {
            return;
        }

        Libation dissolved = offering.dissolve();
        Libation yielded = yielded(dissolved);

        this.drawBackground(guiGraphics, y);
        this.parentScreen.renderItemStack(guiGraphics, BG_X + INPUT_X, y + SLOT_Y, mouseX, mouseY, new ItemStack(item));
        // Modonomicon draws fluids 18x18, so they go one pixel up and left of the item position to fill the slot.
        // The capacity is the stack's own amount, so the slot is drawn full, like in JEI.
        var water = new FluidStack(Fluids.WATER, LibationSlabBlockEntity.waterCost(dissolved));
        this.parentScreen.renderFluidStack(guiGraphics, BG_X + STATION_X - 1, y + SLOT_Y - 1, mouseX, mouseY,
                new NeoFluidHolder(water), water.getAmount());
        if (!yielded.isEmpty()) {
            var libation = FluidRegistry.resourceFor(yielded.chain()).toStack(yielded.volume());
            this.parentScreen.renderFluidStack(guiGraphics, BG_X + OUTPUT_X - 1, y + SLOT_Y - 1, mouseX, mouseY,
                    new NeoFluidHolder(libation), libation.getAmount());
        }

        if (yielded.isEmpty()) {
            this.drawCentered(guiGraphics, Component.translatable("jei.principiamagica.libation.no_yield"), y + CHAIN_Y_OFFSET);
            return;
        }
        this.drawChain(guiGraphics, yielded.chain(), y + CHAIN_Y_OFFSET, mouseX, mouseY);
        this.drawCentered(guiGraphics, Component.translatable("jei.principiamagica.libation.ka", yielded.ka(), yielded.volume()), y + KA_Y_OFFSET);
    }

    /**
     * The libation pages have no recipe holder to resolve, so the base renderer's missing-recipe fallback must not
     * trigger for them; the offering item alone decides whether the block can be drawn.
     */
    @Override
    protected boolean hasRecipe(@Nullable ResourceKey<Recipe<?>> recipeKey) {
        return this.offeringItem() != null;
    }

    private @Nullable Item offeringItem() {
        var key = this.page.getRecipeKey1();
        return key == null ? null : BuiltInRegistries.ITEM.getValue(key.identifier());
    }

    /**
     * The libation the offering yields in an empty slab, which is what the slab settles it to. An offering the vessel
     * limits refuse yields nothing, as does one the slab would refuse. The same computation as the JEI libation category.
     */
    private static Libation yielded(Libation dissolved) {
        return Settling.offer(Libation.EMPTY, dissolved, VesselLimits.T1) instanceof Outcome.Ok<Settling.Settled> ok
                ? ok.value().libation()
                : Libation.EMPTY;
    }
}
