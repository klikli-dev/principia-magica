// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/**
 * An amount drawn at the bottom right of a slot, like a stack count. It takes no clicks: the slot beneath it does. Amounts of a thousand and more
 * are cut to whole thousands, such as 4k, so the number fits the slot; the full amount is in the slot's tooltip or field.
 */
public final class AmountBadge extends AbstractWidget {

    private static final int TEXT_COLOR = 0xFFFFFFFF;

    private final String text;

    /**
     * @param x      the left edge of the slot
     * @param y      the top edge of the slot
     * @param size   the slot's size
     * @param amount the amount to show
     */
    public AmountBadge(int x, int y, int size, int amount) {
        super(x, y, size, size, Component.empty());
        this.text = shortText(amount);
    }

    /**
     * @return the amount as the badge shows it: the number, or whole thousands with a k
     */
    public static String shortText(int amount) {
        return amount < 1000 ? Integer.toString(amount) : (amount / 1000) + "k";
    }

    /**
     * A badge never takes a click or a hover: the slot under it does.
     */
    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return false;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        Font font = Minecraft.getInstance().font;
        int textX = this.getX() + this.getWidth() - font.width(this.text) - 1;
        int textY = this.getY() + this.getHeight() - 8;
        graphics.text(font, this.text, textX, textY, TEXT_COLOR, true);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
    }
}
