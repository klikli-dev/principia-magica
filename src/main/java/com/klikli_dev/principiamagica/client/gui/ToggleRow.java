// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.client.gui;

import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.widget.ToggleSwitch;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * One row of an on/off option list, in the golem's look: the option's name on the left, its switch on the right. The name is cut before the
 * switch, never behind it. The row itself is the list's, which takes the click, so the switch only draws.
 */
public final class ToggleRow {

    /**
     * The gap between the row's left edge and the name, and between the name and the switch.
     */
    public static final int LABEL_MARGIN = 4;
    /**
     * The gap between the switch and the row's right edge.
     */
    public static final int SWITCH_MARGIN = 2;

    private ToggleRow() {
    }

    /**
     * Draws the row: the label and the switch, which is on or off, and hovered when the mouse is over the row.
     *
     * @param graphics  the graphics to draw on
     * @param style     the style that holds the switch's sprites
     * @param label     the option's name
     * @param on        whether the option is on
     * @param x         the row's left edge
     * @param y         the row's top edge
     * @param width     the row's width
     * @param height    the row's height
     * @param hovered   whether the mouse is over the row
     * @param textColor the colour of the name
     */
    public static void draw(GuiGraphicsExtractor graphics, StyleContext style, Component label, boolean on, int x, int y, int width, int height,
                            boolean hovered, int textColor) {
        Font font = Minecraft.getInstance().font;
        int switchX = x + width - ToggleSwitch.WIDTH - SWITCH_MARGIN;
        int switchY = y + (height - ToggleSwitch.HEIGHT) / 2;

        String shown = font.plainSubstrByWidth(label.getString(), switchX - x - LABEL_MARGIN * 2);
        graphics.text(font, shown, x + LABEL_MARGIN, y + (height - 8) / 2, textColor, false);

        ToggleSwitch.extract(graphics, style, switchX, switchY, on, hovered);
    }
}
