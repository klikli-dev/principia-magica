// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * The text that describes a seal's configuration, for the item tooltip and Jade. The mode is read with {@link SealConfig#effectiveMode()}, so
 * a seal whose Items or Attributes have no entries says Contents, which is what it does.
 */
public final class SealText {

    private SealText() {
    }

    /**
     * @return the tooltip lines of the configuration, one per fact
     */
    public static List<Component> lines(SealConfig config) {
        return lines(config.effectiveMode(), count(config), config.respectComponents());
    }

    /**
     * @return the number the mode's line counts: the entries of Items, the rules of Attributes, and nothing for Contents
     */
    public static int count(SealConfig config) {
        return switch (config.effectiveMode()) {
            case CONTENTS -> 0;
            case ITEMS -> config.entries().size();
            case ATTRIBUTES -> config.attributes().rules().size();
        };
    }

    /**
     * The lines for a mode with its count and the component option, as the server sends them to Jade, which has no config.
     *
     * @return the lines, one per fact
     */
    public static List<Component> lines(SealMode mode, int count, boolean exact) {
        List<Component> lines = new ArrayList<>();
        switch (mode) {
            case CONTENTS -> lines.add(Component.translatable("tooltip.principiamagica.clay_seal.contents").withStyle(ChatFormatting.GRAY));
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
