// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * The search field of the display chooser. A right click on it clears the text, which refreshes the results through the responder, and the field
 * keeps its focus, so the search can be typed again at once.
 */
final class SealSearchField extends EditBox {

    private static final int RIGHT_BUTTON = 1;

    SealSearchField(int x, int y, int width, int height, Component message) {
        super(Minecraft.getInstance().font, x, y, width, height, message);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == RIGHT_BUTTON && this.isMouseOver(event.x(), event.y())) {
            this.setFocused(true);
            this.setValue("");
            return true;
        }

        return super.mouseClicked(event, doubleClick);
    }
}
