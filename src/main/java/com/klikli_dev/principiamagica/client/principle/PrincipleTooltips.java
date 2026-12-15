// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.client.principle;

import com.klikli_dev.principiamagica.ClientConfig;
import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.chain.ImbuementStrength;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.golem.item.AxiomItem;
import com.klikli_dev.principiamagica.content.golem.spec.AxiomEffects;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.readings.client.ClientReadings;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TooltipDisplay;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Lists the libation stored in block items (vessels, troughs, slabs, phials) in their tooltip: the chain, the volume and the Ka.
 * Vanilla only shows the components it knows about, so the libation line is added here.
 * <p>
 * An imbued variant lists its extra principles, and for every primal present the effect the variant has for it, under
 * {@code tooltip.principiamagica.<item>.<primal>}; axioms instead say what their extra principles do to a golem. A base
 * variant carries no imbuement and shows nothing extra.
 * <p>
 * The generic offering line (what an item dissolves into) is the only line controlled by
 * {@link ClientConfig#SHOW_PRINCIPLE_TOOLTIPS}: players who have the mod only as part of a modpack can hide it, or
 * show it only while Shift is held. The imbuement, axiom effect and stored libation lines are not affected.
 */
public final class PrincipleTooltips {

    private static final List<ResourceKey<Principle>> PRIMALS = List.of(
            ImbuementStrength.SILT, ImbuementStrength.GLEAM, ImbuementStrength.SAP, ImbuementStrength.ASH);

    private PrincipleTooltips() {
    }

    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        // What an item dissolves into: its chain once the player has read it, otherwise only the number of links.
        // The client config may hide this line, or show it only while Shift is held, with a hint line instead.
        ClientReadings.chainText(stack.getItem()).ifPresent(chain -> {
            switch (ClientConfig.SHOW_PRINCIPLE_TOOLTIPS.get()) {
                case ALWAYS -> event.getToolTip().add(Component.translatable("tooltip.principiamagica.offering", chain));
                case WHEN_SHIFT_HELD -> {
                    if (Minecraft.getInstance().hasShiftDown()) {
                        event.getToolTip().add(Component.translatable("tooltip.principiamagica.offering", chain));
                    } else {
                        event.getToolTip().add(Component.translatable("tooltip.principiamagica.offering.hint").withStyle(ChatFormatting.DARK_GRAY));
                    }
                }
                case NEVER -> {
                    // No offering line, and no hint.
                }
            }
        });
        TooltipDisplay display = stack.getOrDefault(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT);
        if (display.shows(DataComponentRegistry.IMBUEMENT.get())) {
            Imbuement imbuement = stack.get(DataComponentRegistry.IMBUEMENT.get());
            if (imbuement != null) {
                event.getToolTip().addAll(isAxiom(stack.getItem()) ? AxiomEffects.tooltip(imbuement) : variantTooltip(stack, imbuement));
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

    private static boolean isAxiom(Item item) {
        return item instanceof AxiomItem
                || item == ItemRegistry.WET_AXIOM_OF_HARVEST.get()
                || item == ItemRegistry.WET_AXIOM_OF_FELLING.get();
    }

    /**
     * @return the extra principles of the variant, then for every primal it contains the item's effect line for that primal,
     * where the item has one.
     */
    private static List<Component> variantTooltip(ItemStack stack, Imbuement imbuement) {
        List<Component> lines = new ArrayList<>(imbuement.tooltip());
        String itemName = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        for (ResourceKey<Principle> primal : PRIMALS) {
            if (ImbuementStrength.strength(imbuement, primal) > 0) {
                String key = "tooltip.principiamagica." + itemName + "." + primal.identifier().getPath();
                if (I18n.exists(key)) {
                    lines.add(Component.translatable(key).withStyle(ChatFormatting.GRAY));
                }
            }
        }
        return lines;
    }
}
