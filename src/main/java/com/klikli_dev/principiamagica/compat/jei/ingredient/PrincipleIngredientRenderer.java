// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jei.ingredient;

import com.klikli_dev.principiamagica.client.principle.PrincipleRenderer;
import com.klikli_dev.principiamagica.content.principle.Principle;
import mezz.jei.api.ingredients.IIngredientRenderer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.TooltipFlag;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class PrincipleIngredientRenderer implements IIngredientRenderer<Holder<Principle>> {

    @Override
    @SuppressWarnings("removal")
    public void render(GuiGraphicsExtractor graphics, Holder<Principle> ingredient) {
        PrincipleRenderer.renderIcon(graphics, ingredient, 0, 0);
    }

    /**
     * The name, the description, the grade and weight, the polarity of a compound, the opposite and the union it is formed from.
     */
    @Override
    @SuppressWarnings("removal")
    public List<Component> getTooltip(Holder<Principle> ingredient, TooltipFlag tooltipFlag) {
        Principle principle = ingredient.value();

        List<Component> tooltip = new ArrayList<>();
        tooltip.add(principle.prefixedName());
        tooltip.add(Component.translatable(principle.getDescriptionId() + ".description").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("jei.principiamagica.principle.grade",
                        Component.translatable("jei.principiamagica.principle.grade." + principle.grade().name().toLowerCase(Locale.ROOT)),
                        principle.weight())
                .withStyle(ChatFormatting.DARK_GRAY));
        principle.polarity().ifPresent(polarity -> tooltip.add(Component.translatable("jei.principiamagica.principle.polarity",
                        Component.translatable("jei.principiamagica.principle.polarity." + polarity.name().toLowerCase(Locale.ROOT)))
                .withStyle(ChatFormatting.DARK_GRAY)));
        principle.opposite().ifPresent(opposite -> tooltip.add(Component.translatable("jei.principiamagica.principle.opposite",
                        PrincipleRenderer.displayName(opposite))
                .withStyle(ChatFormatting.DARK_GRAY)));
        if (!principle.components().isEmpty()) {
            tooltip.add(union(principle));
        }
        return tooltip;
    }

    private static Component union(Principle principle) {
        MutableComponent parts = Component.empty();
        for (int i = 0; i < principle.components().size(); i++) {
            if (i > 0) {
                parts.append(" + ");
            }
            parts.append(PrincipleRenderer.displayName(principle.components().get(i)));
        }
        return Component.translatable("jei.principiamagica.principle.union", parts).withStyle(ChatFormatting.DARK_GRAY);
    }

    @Override
    public int getWidth() {
        return PrincipleRenderer.ICON_SIZE;
    }

    @Override
    public int getHeight() {
        return PrincipleRenderer.ICON_SIZE;
    }
}
