// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.client.hud;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;

import java.util.List;

/**
 * Draws a panel of {@link InfoRow rows} on a translucent background. Also measures it, so overlays can be stacked without fixed offsets.
 */
public final class InfoPanel {

    public static final int PADDING = 3;
    private static final int LINE_HEIGHT = 9;
    private static final int ICON_SIZE = 16;
    private static final int ICON_GAP = 3;
    private static final int MARKER_SIZE = 4;
    private static final int MARKER_GAP = 4;
    private static final int BAR_GAP = 2;
    private static final int BAR_HEIGHT = 3;
    private static final int BAR_WIDTH = 60;
    private static final int BACKGROUND_COLOR = 0xA0000000;
    private static final int BAR_TRACK_COLOR = 0xFF303030;

    private InfoPanel() {
    }

    /**
     * @return the height of the line without its bar.
     */
    private static int contentHeight(InfoRow row) {
        return row.hasItem() ? ICON_SIZE : LINE_HEIGHT;
    }

    private static int rowHeight(InfoRow row) {
        return contentHeight(row) + (row.hasBar() ? BAR_HEIGHT + BAR_GAP : 0);
    }

    /**
     * @return the height of the whole panel, with its padding. Zero for no rows.
     */
    public static int height(List<InfoRow> rows) {
        if (rows.isEmpty()) {
            return 0;
        }
        int height = 2 * PADDING;
        for (InfoRow row : rows) {
            height += rowHeight(row);
        }
        return height;
    }

    /**
     * @return the width of the whole panel, with its padding. Zero for no rows.
     */
    public static int width(Font font, List<InfoRow> rows) {
        if (rows.isEmpty()) {
            return 0;
        }
        int width = 0;
        for (InfoRow row : rows) {
            int rowWidth = font.width(row.text());
            if (row.hasItem()) {
                rowWidth += ICON_SIZE + ICON_GAP;
            }
            if (row.marker() != 0) {
                rowWidth += MARKER_SIZE + MARKER_GAP;
            }
            if (row.hasBar()) {
                rowWidth = Math.max(rowWidth, BAR_WIDTH);
            }
            width = Math.max(width, rowWidth);
        }
        return width + 2 * PADDING;
    }

    /**
     * Draws the panel with its top left corner at the position.
     */
    public static void draw(GuiGraphicsExtractor graphics, Font font, List<InfoRow> rows, int x, int y) {
        if (rows.isEmpty()) {
            return;
        }
        graphics.fill(x, y, x + width(font, rows), y + height(rows), BACKGROUND_COLOR);

        int rowY = y + PADDING;
        for (InfoRow row : rows) {
            int content = contentHeight(row);
            int cursor = x + PADDING;
            if (row.marker() != 0) {
                int markerY = rowY + (content - MARKER_SIZE) / 2;
                graphics.fill(cursor, markerY, cursor + MARKER_SIZE, markerY + MARKER_SIZE, row.marker());
                cursor += MARKER_SIZE + MARKER_GAP;
            }
            if (row.hasItem()) {
                graphics.item(row.item(), cursor, rowY);
                cursor += ICON_SIZE + ICON_GAP;
            }
            graphics.text(font, row.text(), cursor, rowY + (content - LINE_HEIGHT) / 2, row.color(), true);

            if (row.hasBar()) {
                int barY = rowY + content;
                graphics.fill(x + PADDING, barY, x + PADDING + BAR_WIDTH, barY + BAR_HEIGHT, BAR_TRACK_COLOR);
                graphics.fill(x + PADDING, barY, x + PADDING + Math.round(BAR_WIDTH * row.barFraction()), barY + BAR_HEIGHT,
                        ARGB.opaque(row.barColor()));
            }
            rowY += rowHeight(row);
        }
    }
}
