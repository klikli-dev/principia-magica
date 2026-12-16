// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.client.tooltip;

import com.google.common.collect.ImmutableList;
import com.klikli_dev.principiamagica.ClientConfig;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.PrincipiaMagicaConstants;
import com.klikli_dev.principiamagica.client.principle.PrincipleTooltips;
import com.klikli_dev.principiamagica.content.readings.client.ClientReadings;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Adds the tooltip lines of this mod's items. An item opts in to a summary by having the lang key
 * {@code <descriptionId>.tooltip}; the summary is shown on every tooltip of the item.
 * <p>
 * The lines are, in order: the summary, the offering line (see below), then the dynamic lines of
 * {@link PrincipleTooltips}: the imbuement and axiom effect lines and the stored libation line.
 * <p>
 * The offering line obeys {@link ClientConfig#SHOW_PRINCIPLE_TOOLTIPS}: {@code ALWAYS} shows it, {@code WHEN_SHIFT_HELD}
 * shows it while Shift is held and otherwise a "Hold Shift for principles" hint, and {@code NEVER} shows neither.
 */
public final class TooltipHandler {
    private static final Map<Item, TooltipDataProvider> tooltipDataProviders = new HashMap<>();

    private TooltipHandler() {
    }

    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        var itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        boolean modItem = PrincipiaMagica.MODID.equals(itemId.getNamespace());
        String descriptionId = stack.getItem().getDescriptionId();
        List<Component> tooltip = event.getToolTip();

        if (modItem && I18n.exists(descriptionId + PrincipiaMagicaConstants.I18n.Tooltip.SUFFIX)) {
            Object[] additionalTooltipData = getAdditionalTooltipData(stack).toArray();
            tooltip.add(Component.translatable(descriptionId + PrincipiaMagicaConstants.I18n.Tooltip.SUFFIX, additionalTooltipData)
                    .withStyle(Style.EMPTY.withColor(ChatFormatting.GRAY)));
        }

        Optional<Component> chain = ClientReadings.chainText(stack.getItem());
        if (chain.isPresent()) {
            switch (ClientConfig.SHOW_PRINCIPLE_TOOLTIPS.get()) {
                case ALWAYS -> tooltip.add(offeringLine(chain.get()));
                case WHEN_SHIFT_HELD -> {
                    if (Minecraft.getInstance().hasShiftDown()) {
                        tooltip.add(offeringLine(chain.get()));
                    } else {
                        tooltip.add(Component.translatable(PrincipiaMagicaConstants.I18n.Tooltip.OFFERING_HINT).withStyle(ChatFormatting.DARK_GRAY));
                    }
                }
                case NEVER -> {
                    // No offering line, and no hint.
                }
            }
        }

        PrincipleTooltips.appendDynamicLines(stack, tooltip);
    }

    private static Component offeringLine(Component chain) {
        return Component.translatable(PrincipiaMagicaConstants.I18n.Tooltip.OFFERING, chain);
    }

    /**
     * Allows to provide additional {@link MutableComponent}s as parameter to the main tooltip
     * {@link MutableComponent}s of an item.
     */
    public static void registerTooltipDataProvider(Item item, TooltipDataProvider provider) {
        tooltipDataProviders.put(item, provider);
    }

    public static List<MutableComponent> getAdditionalTooltipData(ItemStack stack) {
        var provider = tooltipDataProviders.get(stack.getItem());
        if (provider != null) {
            return provider.getTooltipData(stack);
        }
        return ImmutableList.of();
    }
}
