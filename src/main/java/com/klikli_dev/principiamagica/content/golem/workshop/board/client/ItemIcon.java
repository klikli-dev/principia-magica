// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * An item in a slot of the board, drawn without taking clicks: a row of a list shows its icon this way. An empty stack draws only the slot.
 */
final class ItemIcon extends AbstractWidget {

    private final ItemStack stack;

    ItemIcon(int x, int y, int size, ItemStack stack) {
        super(x, y, size, size, Component.empty());
        this.stack = stack;
        this.active = false;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int size = this.getWidth();
        GuiStyles.sprite("slot").extractRenderState(graphics, this.getX(), this.getY(), size, size);
        if (!this.stack.isEmpty()) {
            graphics.item(this.stack, this.getX() + 1, this.getY() + 1);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
    }
}
