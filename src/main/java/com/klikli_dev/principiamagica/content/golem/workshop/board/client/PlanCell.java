// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * One item of a production's plan: its icon in a slot, a number in the corner if it has one, and a tooltip. A cell without an item shows its text,
 * which counts the items that did not fit. The cell takes no clicks.
 */
final class PlanCell extends AbstractWidget {

    private final ItemStack stack;
    private final String text;
    private final int colour;

    /**
     * @param stack   the item, or empty for a cell of text only
     * @param text    the number in the corner, empty for none
     * @param colour  the number's colour
     * @param tooltip the cell's tooltip
     */
    PlanCell(int x, int y, ItemStack stack, String text, int colour, Component tooltip) {
        super(x, y, OrderBoardLayout.SLOT, OrderBoardLayout.SLOT, Component.empty());
        this.stack = stack;
        this.text = text;
        this.colour = colour;
        this.active = false;
        this.setTooltip(Tooltip.create(tooltip));
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int size = this.getWidth();
        GuiStyles.sprite("slot").extractRenderState(graphics, this.getX(), this.getY(), size, size);
        if (!this.stack.isEmpty()) {
            graphics.item(this.stack, this.getX() + 1, this.getY() + 1);
        }
        if (!this.text.isEmpty()) {
            graphics.text(Minecraft.getInstance().font, this.text, this.getX() + size - 1 - Minecraft.getInstance().font.width(this.text),
                    this.getY() + size - 9, this.colour, true);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
    }
}
