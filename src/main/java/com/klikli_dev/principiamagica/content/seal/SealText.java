// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * The text that describes a seal's configuration, for the item tooltip. The mode is read with {@link SealConfig#effectiveMode()}, so a seal
 * whose Items or Attributes have no entries says Contents, which is what it does.
 */
public final class SealText {

    private SealText() {
    }

    /**
     * @return the tooltip lines of the configuration, one per fact
     */
    public static List<Component> lines(SealConfig config) {
        List<Component> lines = new ArrayList<>();
        switch (config.effectiveMode()) {
            case CONTENTS -> lines.add(Component.translatable("tooltip.principiamagica.clay_seal.contents").withStyle(ChatFormatting.GRAY));
            case ITEMS -> {
                lines.add(Component.translatable("tooltip.principiamagica.clay_seal.items", config.entries().size()).withStyle(ChatFormatting.GRAY));
                if (config.respectComponents()) {
                    lines.add(Component.translatable("tooltip.principiamagica.clay_seal.exact").withStyle(ChatFormatting.GRAY));
                }
            }
            case ATTRIBUTES -> lines.add(Component.translatable("tooltip.principiamagica.clay_seal.attributes", config.attributes().rules().size())
                    .withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }
}
