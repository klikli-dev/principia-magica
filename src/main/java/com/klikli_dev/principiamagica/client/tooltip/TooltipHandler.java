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
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorColor;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorIcon;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Adds the tooltip lines of this mod's items. An item opts in to a summary by having the lang key
 * {@code <descriptionId>.tooltip}; the summary is shown on every tooltip of the item. An item that implements
 * {@link StackTooltipItem} gives the key of its summary per stack instead.
 * <p>
 * The lines are, in order: the summary, the offering line (see below), then the dynamic lines of
 * {@link PrincipleTooltips}: the imbuement and axiom effect lines and the stored libation line.
 * <p>
 * The offering line obeys {@link ClientConfig#SHOW_PRINCIPLE_TOOLTIPS}: {@code ALWAYS} shows it, {@code WHEN_SHIFT_HELD}
 * shows it while Shift is held and otherwise a "Hold Shift for principles" hint, and {@code NEVER} shows neither.
 * <p>
 * Tooltip text cannot contain line breaks: a {@code \n} inside one line is drawn as a box. So every line of an item of
 * this mod that contains a line break, whether the summary or a line from another source such as the guide book's line, is
 * split into one tooltip line per segment, each keeping the style of the original line.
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

        String summaryKey = summaryKey(stack, descriptionId);
        if (modItem && I18n.exists(summaryKey)) {
            Object[] additionalTooltipData = getAdditionalTooltipData(stack).toArray();
            tooltip.add(Component.translatable(summaryKey, additionalTooltipData)
                    .withStyle(Style.EMPTY.withColor(ChatFormatting.GRAY)));
        }

        if (stack.is(ItemRegistry.TRAVEL_ANCHOR.get())) {
            String iconId = stack.get(DataComponentRegistry.ANCHOR_ICON.get());
            PassageAnchorIcon icon = PassageAnchorIcon.fromId(iconId);
            if (!icon.isDefault()) {
                tooltip.add(Component.translatable("tooltip.principiamagica.travel_anchor.icon", icon.displayName())
                        .withStyle(ChatFormatting.GRAY));
            }
            Integer storedColor = stack.get(DataComponentRegistry.ANCHOR_COLOR.get());
            if (storedColor != null && !PassageAnchorColor.isDefault(storedColor)) {
                int normalized = PassageAnchorColor.normalize(storedColor);
                DyeColor dye = PassageAnchorColor.matchingDye(normalized);
                Component colorLabel = dye != null
                        ? PassageAnchorColor.dyeName(dye)
                        : Component.literal(PassageAnchorColor.formatHex(normalized));
                tooltip.add(Component.translatable("tooltip.principiamagica.travel_anchor.color", colorLabel)
                        .withStyle(ChatFormatting.GRAY));
            }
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

        if (modItem) {
            splitMultiLineTooltips(tooltip);
        }
    }

    /**
     * @return the key of the summary line of the stack: the key the item gives for the stack, see {@link StackTooltipItem}, or else
     * {@code <descriptionId>.tooltip}.
     */
    private static String summaryKey(ItemStack stack, String descriptionId) {
        if (stack.getItem() instanceof StackTooltipItem item) {
            return item.summaryKey(stack);
        }
        return descriptionId + PrincipiaMagicaConstants.I18n.Tooltip.SUFFIX;
    }

    private static Component offeringLine(Component chain) {
        return Component.translatable(PrincipiaMagicaConstants.I18n.Tooltip.OFFERING, chain);
    }

    /**
     * Replaces every line whose text contains a line break by one line per segment, each keeping the style of the
     * original line. Lines are replaced in place, so the order of the tooltip is kept.
     */
    private static void splitMultiLineTooltips(List<Component> tooltip) {
        List<Component> lines = new ArrayList<>(tooltip.size());
        for (Component line : tooltip) {
            String text = line.getString();
            if (!text.contains("\n")) {
                lines.add(line);
                continue;
            }
            for (String segment : text.split("\n", -1)) {
                lines.add(Component.literal(segment).setStyle(line.getStyle()));
            }
        }
        tooltip.clear();
        tooltip.addAll(lines);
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
