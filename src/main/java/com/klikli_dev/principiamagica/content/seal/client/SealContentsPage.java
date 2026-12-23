// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.widget.ItemIconWidget;

import com.klikli_dev.codedefinedgui.api.widget.LabelWidget;
import com.klikli_dev.principiamagica.content.seal.SealDisplay;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * The Contents page: what the seal shows on its face, which is the first kinds of the container. The page only displays; it has no edits.
 * The icons come from the seal's display, which the server refreshes while the container changes.
 */
final class SealContentsPage extends SealPage {

    private static final int ICON_SIZE = 16;
    private static final int ICON_Y = 32;
    private static final int FIRST_ICON_X = 8;
    private static final int SECOND_ICON_X = 34;

    SealContentsPage(SealScreen screen, ContentRect bounds, StyleContext style) {
        super(screen, bounds, style, Component.translatable("gui.principiamagica.seal.tab.contents"), new ItemStack(Items.CHEST));
        this.addTitle(Component.translatable("gui.principiamagica.seal.contents.title"));

        List<ItemStack> icons = screen.display().icons();
        for (int index = 0; index < icons.size() && index < SealDisplay.MAX_ICONS; index++) {
            ItemStack icon = icons.get(index);
            this.add(new ItemIconWidget(this.x(index == 0 ? FIRST_ICON_X : SECOND_ICON_X), this.y(ICON_Y), ICON_SIZE, () -> icon));
        }

        if (screen.display().more()) {
            this.add(new LabelWidget(this.x(56), this.y(ICON_Y + 4), 40, 10, () -> Component.translatable("gui.principiamagica.seal.contents.more"))
                    .withStyle(style)
                    .withMaxLines(1));
        }

        this.add(new LabelWidget(this.x(0), this.y(56), this.bounds.width(), 40, () -> Component.translatable("gui.principiamagica.seal.contents.hint"))
                .withStyle(style));
    }
}
