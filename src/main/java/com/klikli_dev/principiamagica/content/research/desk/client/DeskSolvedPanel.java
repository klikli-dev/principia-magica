// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.desk.client;

import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskLayout;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskLayout.Rect;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * The solved panel of the Scribe's Desk: the stamp, and two lines beside it that say the papyrus is solved and how to read it. It takes the
 * lower area when the seshta is solved, in place of the probe, candidate and readings columns. It has no input.
 */
final class DeskSolvedPanel {

    private final Font font;

    DeskSolvedPanel(Font font) {
        this.font = font;
    }

    /**
     * Draws the stamp centred in the lower area, and its two lines centred against the stamp. The lines are centred in their rectangle with
     * the font's own line height, so a different font metric still centres them.
     */
    void draw(GuiGraphicsExtractor graphics) {
        Rect stamp = ScribesDeskLayout.STAMP;
        DeskSprites.SOLVED_STAMP.extractRenderState(graphics, stamp.x(), stamp.y(), stamp.width(), stamp.height());

        Rect text = ScribesDeskLayout.SOLVED_TEXT;
        int blockHeight = 2 * this.font.lineHeight + ScribesDeskLayout.SOLVED_LINE_GAP;
        int y = text.y() + (text.height() - blockHeight) / 2;
        int secondY = y + this.font.lineHeight + ScribesDeskLayout.SOLVED_LINE_GAP;
        graphics.text(this.font, Component.translatable("gui.principiamagica.scribes_desk.solved"), text.x(), y, GuiStyles.TEXT_PRIMARY, false);
        graphics.text(this.font, Component.translatable("gui.principiamagica.scribes_desk.solved_hint"), text.x(), secondY, GuiStyles.TEXT_SECONDARY,
                false);
    }
}
