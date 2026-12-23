// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.widget.ItemIconWidget;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.seal.SealDisplay;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * The Contents page: what the seal shows on its face, the first kinds of the container. The page only displays; it has no edits. The icons come
 * from the seal's display, which the server refreshes while the container changes.
 */
final class SealContentsPage extends SealPage {

    SealContentsPage(SealScreen screen, ContentRect bounds, StyleContext style) {
        super(screen, bounds, style, Component.translatable("gui.principiamagica.seal.tab.contents"), GuiStyles.sprite("icon_seal_contents"));
        this.addTitle(Component.translatable("gui.principiamagica.seal.contents.title"), SealLayout.TITLE_WIDTH);

        this.addFrame(SealLayout.SHOWCASE);

        SealDisplay display = screen.display();
        List<ItemStack> icons = display.icons();
        int[] iconX = {SealLayout.SHOWCASE_FIRST_ICON_X, SealLayout.SHOWCASE_SECOND_ICON_X};
        for (int index = 0; index < icons.size() && index < SealDisplay.MAX_ICONS; index++) {
            ItemStack icon = icons.get(index);
            this.add(new ItemIconWidget(this.x(iconX[index]), this.y(SealLayout.SHOWCASE_ICON_Y), SealLayout.ICON, () -> icon));
        }

        if (display.more()) {
            Component more = Component.translatable("gui.principiamagica.seal.contents.more");
            this.addText(SealLayout.MORE_LABEL, more, more);
        }

        SealLayout.Box hint = SealLayout.CONTENTS_HINT;
        Component text = Component.translatable(screen.held() ? "gui.principiamagica.seal.contents.held_hint" : "gui.principiamagica.seal.contents.hint");
        this.add(new LabelWidget(this.x(hint.x()), this.y(hint.y()), hint.width(), hint.height(), () -> text)
                .withStyle(style));
    }
}
