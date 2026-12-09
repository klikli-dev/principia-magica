// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.client.principle;

import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.golem.item.AxiomItem;
import com.klikli_dev.principiamagica.content.golem.spec.AxiomEffects;
import com.klikli_dev.principiamagica.content.readings.client.ClientReadings;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TooltipDisplay;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Lists the libation stored in block items (vessels, troughs, slabs, phials) in their tooltip: the chain, the volume and the Ka.
 * Vanilla only shows the components it knows about, so the libation line is added here.
 */
public final class PrincipleTooltips {

    private PrincipleTooltips() {
    }

    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        // What an item dissolves into: its chain once the player has read it, otherwise only the number of links
        ClientReadings.chainText(stack.getItem()).ifPresent(chain ->
                event.getToolTip().add(Component.translatable("tooltip.principiamagica.offering", chain)));
        TooltipDisplay display = stack.getOrDefault(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT);
        if (display.shows(DataComponentRegistry.IMBUEMENT.get())) {
            Imbuement imbuement = stack.get(DataComponentRegistry.IMBUEMENT.get());
            if (imbuement != null) {
                // Axioms say what their potency and modifiers do to a golem, other imbued items list the imbuement.
                event.getToolTip().addAll(stack.getItem() instanceof AxiomItem ? AxiomEffects.tooltip(imbuement) : imbuement.tooltip());
            }
        }
        if (!display.shows(DataComponentRegistry.STORED_LIBATION.get())) {
            return;
        }
        Libation libation = stack.get(DataComponentRegistry.STORED_LIBATION.get());
        if (libation == null || libation.isEmpty()) {
            return;
        }
        event.getToolTip().add(Component.translatable("tooltip.principiamagica.libation", libation.chain().text(), libation.volume(), libation.ka()));
    }
}
