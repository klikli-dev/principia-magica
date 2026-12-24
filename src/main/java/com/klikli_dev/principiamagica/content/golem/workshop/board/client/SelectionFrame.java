// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/**
 * The frame of the chosen option of a row of buttons: a one pixel outline in the grid's selection colour, drawn over the option's button. An
 * outline, not a filled sprite, so the option's label stays readable under it, and it takes no clicks.
 */
final class SelectionFrame extends AbstractWidget {

    SelectionFrame(int x, int y, int width, int height) {
        super(x, y, width, height, Component.empty());
        this.active = false;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = this.getX();
        int y = this.getY();
        int right = x + this.getWidth();
        int bottom = y + this.getHeight();
        graphics.fill(x, y, right, y + 1, OrderBoardCell.SELECTED);
        graphics.fill(x, bottom - 1, right, bottom, OrderBoardCell.SELECTED);
        graphics.fill(x, y, x + 1, bottom, OrderBoardCell.SELECTED);
        graphics.fill(right - 1, y, right, bottom, OrderBoardCell.SELECTED);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
    }
}
