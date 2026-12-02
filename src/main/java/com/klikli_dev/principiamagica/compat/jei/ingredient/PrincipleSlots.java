// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jei.ingredient;

import com.klikli_dev.principiamagica.compat.jei.JeiText;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Link;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Recipe slots for the principles of a chain, so that JEI can look up the recipes of a principle and show it as an ingredient.
 */
public final class PrincipleSlots {

    private PrincipleSlots() {
    }

    /**
     * Adds one principle slot per link of the chain, centred in a row of the given width. A link that repeats its principle says so in
     * its tooltip.
     *
     * @param role  the role of the chain in the recipe: input or output.
     * @param chain the chain whose links are shown.
     * @param width the width of the recipe area, to centre the row in.
     * @param y     the y of the row.
     */
    public static void addChain(IRecipeLayoutBuilder builder, RecipeIngredientRole role, Chain chain, int width, int y) {
        List<Link> links = chain.links();
        int startX = (width - links.size() * JeiText.SLOT_SIZE) / 2 + 1;
        for (int index = 0; index < links.size(); index++) {
            Link link = links.get(index);
            IRecipeSlotBuilder slot = builder.addSlot(role, startX + index * JeiText.SLOT_SIZE, y);
            slot.add(PrincipleIngredientType.INSTANCE, link.principle());
            if (link.multiplicity() > 1) {
                slot.addRichTooltipCallback((view, tooltip) -> tooltip.add(
                        Component.translatable("jei.principiamagica.principle.multiplicity", link.multiplicity()).withStyle(ChatFormatting.DARK_GRAY)));
            }
        }
    }
}
