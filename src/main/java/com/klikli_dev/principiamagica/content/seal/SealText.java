// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal;

import com.klikli_dev.codedefinedgui.premade.filter.list.ListFilterMode;
import com.klikli_dev.principiamagica.content.seal.SealConfig.AttributeSettings;
import com.klikli_dev.principiamagica.content.seal.SealConfig.ItemsSettings;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * The text that describes a seal's configuration, for the item tooltip and Jade. A seal whose filter has nothing set says it shows its
 * container, which is what it does. The lines are the kind's own, see {@link SealKind#tooltipKey}.
 */
public final class SealText {

    private SealText() {
    }

    /**
     * @return the tooltip lines of the configuration, one per fact
     */
    public static List<Component> lines(SealConfig config) {
        boolean deny = config instanceof ItemsSettings items && items.items().mode() == ListFilterMode.DENY;
        boolean respectData = config instanceof ItemsSettings items && items.items().respectDataComponents();
        return lines(config.filters(), config.kind(), count(config), deny, respectData, false);
    }

    /**
     * @return the number the filter's line counts: the entries of an item seal, the rules of an attribute seal, and nothing when the seal does not
     * filter
     */
    public static int count(SealConfig config) {
        if (!config.filters()) {
            return 0;
        }

        return switch (config) {
            case ItemsSettings items -> (int) SealConfig.itemSlots(items.items()).stream().filter(stack -> !stack.isEmpty()).count();
            case AttributeSettings attributes -> attributes.attributes().rules().size();
        };
    }

    /**
     * The lines for a filter with its count and options, as the server sends them to Jade, which has no config.
     *
     * @param filters     whether the seal filters at all, see {@link SealConfig#filters()}
     * @param kind        the kind of the seal
     * @param count       the number {@link #count} gives
     * @param deny        whether the Items filter denies its entries instead of allowing them
     * @param respectData whether the Items filter matches the data components of its entries
     * @param placed      whether the seal is placed, so that it shows its container now; an item is not placed, and shows its container once it is
     *                    placed
     * @return the lines, one per fact
     */
    public static List<Component> lines(boolean filters, SealKind kind, int count, boolean deny, boolean respectData, boolean placed) {
        List<Component> lines = new ArrayList<>();
        if (!filters) {
            String key = kind.tooltipKey(placed ? "contents" : "contents.held");
            lines.add(Component.translatable(key).withStyle(ChatFormatting.GRAY));
            return lines;
        }

        switch (kind) {
            case ITEMS -> {
                lines.add(Component.translatable(deny ? kind.tooltipKey("items.deny") : kind.tooltipKey("items"), count)
                        .withStyle(ChatFormatting.GRAY));
                if (respectData) {
                    lines.add(Component.translatable(kind.tooltipKey("respect_data")).withStyle(ChatFormatting.GRAY));
                }
            }
            case ATTRIBUTES -> lines.add(Component.translatable(kind.tooltipKey("attributes"), count).withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }
}
