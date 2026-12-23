// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * The text that describes a seal's configuration, for the item tooltip and Jade. A seal whose selected filter has nothing set says it shows its
 * container, which is what it does.
 */
public final class SealText {

    private SealText() {
    }

    /**
     * @return the tooltip lines of the configuration, one per fact
     */
    public static List<Component> lines(SealConfig config) {
        return lines(config.filters(), config.mode(), count(config), config.respectComponents());
    }

    /**
     * @return the number the selected filter's line counts: the entries of Items, the rules of Attributes, and nothing when the seal does not filter
     */
    public static int count(SealConfig config) {
        if (!config.filters()) {
            return 0;
        }

        return switch (config.mode()) {
            case ITEMS -> config.entries().size();
            case ATTRIBUTES -> config.attributes().rules().size();
        };
    }

    /**
     * The lines for a filter with its count and the component option, as the server sends them to Jade, which has no config.
     *
     * @param filters whether the seal filters at all, see {@link SealConfig#filters()}
     * @param mode    the selected filter
     * @param count   the number {@link #count} gives
     * @param exact   the component option
     * @return the lines, one per fact
     */
    public static List<Component> lines(boolean filters, SealMode mode, int count, boolean exact) {
        List<Component> lines = new ArrayList<>();
        if (!filters) {
            lines.add(Component.translatable("tooltip.principiamagica.clay_seal.contents").withStyle(ChatFormatting.GRAY));
            return lines;
        }

        switch (mode) {
            case ITEMS -> {
                lines.add(Component.translatable("tooltip.principiamagica.clay_seal.items", count).withStyle(ChatFormatting.GRAY));
                if (exact) {
                    lines.add(Component.translatable("tooltip.principiamagica.clay_seal.exact").withStyle(ChatFormatting.GRAY));
                }
            }
            case ATTRIBUTES -> lines.add(Component.translatable("tooltip.principiamagica.clay_seal.attributes", count).withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }
}
