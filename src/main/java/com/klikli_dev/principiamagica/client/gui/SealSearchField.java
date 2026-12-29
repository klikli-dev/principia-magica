// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * A search field where a right click clears the text, refreshing results through the responder, and keeps focus so typing can continue at once.
 * Draws both typed text and hint without a drop shadow, since {@link EditBox} always draws its own hint with a shadow.
 */
public final class SealSearchField extends EditBox {

    private static final int RIGHT_BUTTON = 1;
    private @Nullable Component hintText;

    public SealSearchField(int x, int y, int width, int height, Component message) {
        super(Minecraft.getInstance().font, x, y, width, height, message);
        this.setTextShadow(false);
    }

    @Override
    public void setHint(Component hint) {
        this.hintText = hint;
        super.setHint(Component.empty());
    }

    @Override
    public void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractWidgetRenderState(graphics, mouseX, mouseY, partialTick);
        if (this.isVisible() && this.hintText != null && this.getValue().isEmpty() && !this.isFocused()) {
            Font font = Minecraft.getInstance().font;
            int drawX = this.getX() + (this.isBordered() ? 4 : 0);
            int drawY = this.isBordered() ? this.getY() + (this.height - 8) / 2 : this.getY();
            graphics.text(font, this.hintText, drawX, drawY, GuiStyles.TEXT_SECONDARY, false);
        }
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
