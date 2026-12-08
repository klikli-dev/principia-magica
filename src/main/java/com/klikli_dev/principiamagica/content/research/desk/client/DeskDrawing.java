// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.desk.client;

import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.client.principle.PrincipleRenderer;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskLayout;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskLayout.Rect;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * The drawing the Scribe's Desk parts share: centred text, outlines, the empty-state hint of a lower column, and principles and items drawn
 * at a scale. The helpers only draw. The parts decide what is drawn, where, and what their tooltips say.
 */
final class DeskDrawing {

    private DeskDrawing() {
    }

    /**
     * Draws the text with its centre at {@code centreX}, its top at {@code y}.
     */
    static void centred(GuiGraphicsExtractor graphics, Font font, Component text, int y, int color, int centreX) {
        graphics.text(font, text, centreX - font.width(text) / 2, y, color, false);
    }

    /**
     * Draws a one pixel outline just outside a square.
     */
    static void outline(GuiGraphicsExtractor graphics, int x, int y, int size, int color) {
        outline(graphics, x, y, size, size, color);
    }

    /**
     * Draws a one pixel outline just outside a rectangle.
     */
    static void outline(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int color) {
        graphics.fill(x - 1, y - 1, x + width + 1, y, color);
        graphics.fill(x - 1, y + height, x + width + 1, y + height + 1, color);
        graphics.fill(x - 1, y, x, y + height, color);
        graphics.fill(x + width, y, x + width + 1, y + height, color);
    }

    /**
     * Draws the title of a lower column in its header, one pixel under the top of the header rectangle.
     */
    static void header(GuiGraphicsExtractor graphics, Font font, Rect header, Component title) {
        graphics.text(font, title, header.x(), header.y() + 1, GuiStyles.TEXT_PRIMARY, false);
    }

    /**
     * Draws an empty-state hint of a lower column. Every hint of the lower columns comes through here, so they share the colour, the wrapping,
     * the top left alignment and the position, see {@link ScribesDeskLayout#hintArea}. The text is clipped to the hint's area.
     */
    static void hint(GuiGraphicsExtractor graphics, Font font, Component text, Rect column) {
        Rect area = ScribesDeskLayout.hintArea(column);
        List<FormattedCharSequence> lines = font.split(text, area.width());
        graphics.enableScissor(area.x(), area.y(), area.right(), area.bottom());
        for (int line = 0; line < lines.size(); line++) {
            graphics.text(font, lines.get(line), area.x(), area.y() + line * ScribesDeskLayout.HINT_LINE_HEIGHT, GuiStyles.TEXT_SECONDARY, false);
        }
        graphics.disableScissor();
    }

    /**
     * Draws an item scaled to the size, with its top left corner at the position, the same way as {@link #principleSmall}.
     */
    static void itemSmall(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y, int size) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(size / 16F, size / 16F);
        graphics.item(stack, 0, 0);
        graphics.pose().popMatrix();
    }

    /**
     * Draws a principle icon scaled to the size, with its top left corner at the position. The pose scale keeps the icon's pixels.
     */
    static void principleSmall(GuiGraphicsExtractor graphics, Holder<Principle> principle, int x, int y, int size) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(size / (float) PrincipleRenderer.ICON_SIZE, size / (float) PrincipleRenderer.ICON_SIZE);
        PrincipleRenderer.renderIcon(graphics, principle, 0, 0);
        graphics.pose().popMatrix();
    }

    /**
     * Draws a principle icon inside a cartouche, shifted half a pixel to the right. The principle icon art sits half a pixel left within its
     * own 16x16 canvas, so the icon at its integer position looks off-centre. The shift compensates for the principle icon sizes, and applies
     * to the icon draw only: the frame, the mark and the ruled-out overlay stay where they are.
     */
    static void principleInCartouche(GuiGraphicsExtractor graphics, Holder<Principle> principle, int x, int y) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(0.5F, 0.0F);
        PrincipleRenderer.renderIcon(graphics, principle, x, y);
        graphics.pose().popMatrix();
    }
}
