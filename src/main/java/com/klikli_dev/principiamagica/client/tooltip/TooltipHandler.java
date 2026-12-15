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
 * Adds the tiered item tooltips of this mod: an always-shown one-line summary, a Shift ("more") section with
 * details and a Ctrl ("usage") section with instructions. An item opts in purely by having the lang keys
 * {@code <descriptionId>.tooltip}, {@code <descriptionId>.tooltip.extended} and
 * {@code <descriptionId>.tooltip.usage}; only items of this mod's namespace get the tiers.
 * <p>
 * The summary comes first, then the existing dynamic lines (the offering line, imbued variant and axiom effect
 * lines and the stored libation line, see {@link PrincipleTooltips}), then the Shift and Ctrl sections. The
 * offering line obeys {@link ClientConfig#SHOW_PRINCIPLE_TOOLTIPS}: in {@code WHEN_SHIFT_HELD} mode it joins the
 * Shift section of a mod item instead of showing its own "hold shift" hint, so a tooltip never carries two
 * shift hints. Items of other namespaces keep the plain offering behaviour (line, or its hint while Shift is up).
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
        boolean tooltipExists = modItem && I18n.exists(descriptionId + PrincipiaMagicaConstants.I18n.Tooltip.SUFFIX);
        boolean extendedTooltipExists = modItem && I18n.exists(descriptionId + PrincipiaMagicaConstants.I18n.Tooltip.EXTENDED_SUFFIX);
        boolean usageTooltipExists = modItem && I18n.exists(descriptionId + PrincipiaMagicaConstants.I18n.Tooltip.USAGE_SUFFIX);

        Object[] additionalTooltipData = getAdditionalTooltipData(stack).toArray();

        if (tooltipExists) {
            event.getToolTip().add(Component.translatable(descriptionId + PrincipiaMagicaConstants.I18n.Tooltip.SUFFIX, additionalTooltipData)
                    .withStyle(Style.EMPTY.withColor(ChatFormatting.GRAY)));
        }

        boolean shiftDown = Minecraft.getInstance().hasShiftDown();
        boolean controlDown = Minecraft.getInstance().hasControlDown();
        Optional<Component> chain = ClientReadings.chainText(stack.getItem());
        ClientConfig.PrincipleTooltipMode principleMode = ClientConfig.SHOW_PRINCIPLE_TOOLTIPS.get();
        // In WHEN_SHIFT_HELD mode the offering line belongs to the Shift section, first inside it, instead of
        // getting its own hint/discoverability line above the dynamic lines.
        boolean offeringInMoreSection = chain.isPresent() && extendedTooltipExists && shiftDown
                && principleMode == ClientConfig.PrincipleTooltipMode.WHEN_SHIFT_HELD;
        if (chain.isPresent() && !offeringInMoreSection) {
            switch (principleMode) {
                case ALWAYS -> event.getToolTip().add(offeringLine(chain.get()));
                case WHEN_SHIFT_HELD -> {
                    if (shiftDown) {
                        event.getToolTip().add(offeringLine(chain.get()));
                    } else if (!extendedTooltipExists) {
                        // No Shift section will hint at this, so keep the discoverability line.
                        event.getToolTip().add(Component.translatable(PrincipiaMagicaConstants.I18n.Tooltip.OFFERING_HINT).withStyle(ChatFormatting.DARK_GRAY));
                    }
                }
                case NEVER -> {
                    // No offering line, and no hint.
                }
            }
        }

        PrincipleTooltips.appendDynamicLines(stack, event.getToolTip());

        // The (conditional) literal " "'s are a hack to add newlines between the additional tooltips headings/"show ..." hints and the text.
        // These newlines are conditional because e.g. they should not appear if there are just two "show ..." hints after each other
        if (extendedTooltipExists) {
            if (shiftDown) {
                event.getToolTip().add(Component.literal(" "));
                event.getToolTip().add(Component.translatable(PrincipiaMagicaConstants.I18n.Tooltip.EXTENDED_HEADING, additionalTooltipData));
                if (offeringInMoreSection) {
                    event.getToolTip().add(offeringLine(chain.get()));
                }
                event.getToolTip().add(Component.translatable(descriptionId + PrincipiaMagicaConstants.I18n.Tooltip.EXTENDED_SUFFIX, additionalTooltipData)
                        .withStyle(Style.EMPTY.withColor(ChatFormatting.GRAY)));
            } else {
                event.getToolTip().add(Component.literal(" "));
                event.getToolTip().add(Component.translatable(PrincipiaMagicaConstants.I18n.Tooltip.SHOW_EXTENDED, additionalTooltipData));
            }
        }

        if (usageTooltipExists) {
            if (controlDown) {
                if (!extendedTooltipExists || shiftDown) {
                    event.getToolTip().add(Component.literal(" "));
                }
                event.getToolTip().add(Component.translatable(PrincipiaMagicaConstants.I18n.Tooltip.USAGE_HEADING, additionalTooltipData));
                event.getToolTip().add(Component.translatable(descriptionId + PrincipiaMagicaConstants.I18n.Tooltip.USAGE_SUFFIX, additionalTooltipData)
                        .withStyle(Style.EMPTY.withColor(ChatFormatting.GRAY)));
            } else {
                if (!extendedTooltipExists || shiftDown) {
                    event.getToolTip().add(Component.literal(" "));
                }
                event.getToolTip().add(Component.translatable(PrincipiaMagicaConstants.I18n.Tooltip.SHOW_USAGE, additionalTooltipData));
            }
        }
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

    public static MutableComponent holdShift() {
        return Component.translatable(PrincipiaMagicaConstants.I18n.Tooltip.SHOW_EXTENDED);
    }
}
