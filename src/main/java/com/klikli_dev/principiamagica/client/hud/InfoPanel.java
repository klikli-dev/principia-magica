// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.client.hud;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/**
 * Lays out and draws a panel of {@link InfoRow rows} on a translucent background. A row whose text is wider than the panel allows wraps
 * onto more lines, so a panel never runs past the edge of the screen. Layout is computed first, so overlays can be stacked by their
 * measured sizes instead of fixed offsets.
 */
public final class InfoPanel {

    public static final int PADDING = 3;
    /**
     * The gap kept between a panel and the edge of the screen.
     */
    public static final int EDGE_MARGIN = 4;
    public static final int LINE_HEIGHT = 9;
    public static final int ICON_SIZE = 16;
    public static final int ICON_GAP = 3;
    public static final int MARKER_SIZE = 4;
    public static final int MARKER_GAP = 4;
    public static final int BAR_GAP = 2;
    public static final int BAR_HEIGHT = 3;
    public static final int BAR_WIDTH = 60;
    /**
     * The narrowest text a wrapped line may get, so a row beside a large icon still wraps into readable lines.
     */
    private static final int MIN_TEXT_WIDTH = 24;
    public static final int BACKGROUND_COLOR = 0xA0000000;
    public static final int BAR_TRACK_COLOR = 0xFF303030;

    private InfoPanel() {
    }

    /**
     * The measured and wrapped form of a panel, ready to draw.
     */
    public static final class Layout {

        private final Font font;
        private final List<RowLayout> rows;
        private final int width;
        private final int height;

        private Layout(Font font, List<RowLayout> rows, int width, int height) {
            this.font = font;
            this.rows = rows;
            this.width = width;
            this.height = height;
        }

        /**
         * @return the width of the whole panel with its padding, zero for no rows.
         */
        public int width() {
            return this.width;
        }

        /**
         * @return the height of the whole panel with its padding, zero for no rows.
         */
        public int height() {
            return this.height;
        }

        /**
         * Draws the panel with its top left corner at the position.
         */
        public void draw(GuiGraphicsExtractor graphics, int x, int y) {
            if (this.height == 0) {
                return;
            }
            graphics.fill(x, y, x + this.width, y + this.height, BACKGROUND_COLOR);
            this.drawRows(graphics, x, y);
        }

        /**
         * Draws only the panel's rows (with panel padding, without background fill).
         */
        public void drawRows(GuiGraphicsExtractor graphics, int x, int y) {
            if (this.height == 0) {
                return;
            }

            int rowY = y + PADDING;
            for (RowLayout layout : this.rows) {
                InfoRow row = layout.row();
                int cursor = x + PADDING;
                if (row.marker() != 0) {
                    int markerY = rowY + (layout.content() - MARKER_SIZE) / 2;
                    graphics.fill(cursor, markerY, cursor + MARKER_SIZE, markerY + MARKER_SIZE, row.marker());
                    cursor += MARKER_SIZE + MARKER_GAP;
                }
                if (row.hasItem()) {
                    graphics.item(row.item(), cursor, rowY);
                    cursor += ICON_SIZE + ICON_GAP;
                }
                int textY = rowY + (layout.content() - layout.textHeight()) / 2;
                for (int line = 0; line < layout.lines().size(); line++) {
                    graphics.text(this.font, layout.lines().get(line), cursor, textY + line * LINE_HEIGHT, row.color(), true);
                }

                if (row.hasBar()) {
                    int barY = rowY + layout.content();
                    graphics.fill(x + PADDING, barY, x + PADDING + BAR_WIDTH, barY + BAR_HEIGHT, BAR_TRACK_COLOR);
                    graphics.fill(x + PADDING, barY, x + PADDING + Math.round(BAR_WIDTH * row.barFraction()), barY + BAR_HEIGHT,
                            ARGB.opaque(row.barColor()));
                }
                rowY += layout.height();
            }
        }
    }

    /**
     * One row, wrapped: its text lines and the sizes of its parts.
     */
    private record RowLayout(InfoRow row, List<FormattedCharSequence> lines, int textHeight, int content, int height) {
    }

    /**
     * Draws the shared borderless translucent panel background.
     */
    public static void drawBackground(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
        graphics.fill(x, y, x + width, y + height, BACKGROUND_COLOR);
    }

    /**
     * Draws one line of shadowed panel text.
     */
    public static void drawText(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int color) {
        graphics.text(font, text, x, y, color, true);
    }

    /**
     * Draws one line of shadowed panel text.
     */
    public static void drawText(GuiGraphicsExtractor graphics, Font font, FormattedCharSequence text, int x, int y, int color) {
        graphics.text(font, text, x, y, color, true);
    }

    /**
     * Draws the shared bar track with a fill of the given fraction in the given ARGB colour.
     */
    public static void drawBar(GuiGraphicsExtractor graphics, int x, int y, int width, int height, float fraction, int fillColor) {
        graphics.fill(x, y, x + width, y + height, BAR_TRACK_COLOR);
        int fillWidth = Math.round(width * Math.clamp(fraction, 0.0F, 1.0F));
        if (fillWidth > 0) {
            graphics.fill(x, y, x + fillWidth, y + height, fillColor);
        }
    }

    /**
     * Lays out the rows so that the panel is at most {@code maxWidth} wide. Text that does not fit wraps onto more lines.
     *
     * @param maxWidth the widest the whole panel may be, including its padding.
     */
    public static Layout layout(Font font, List<InfoRow> rows, int maxWidth) {
        if (rows.isEmpty()) {
            return new Layout(font, List.of(), 0, 0);
        }

        int innerWidth = Math.max(maxWidth - 2 * PADDING, MIN_TEXT_WIDTH);
        List<RowLayout> layouts = new ArrayList<>();
        int width = 0;
        int height = 2 * PADDING;
        for (InfoRow row : rows) {
            int prefix = (row.marker() != 0 ? MARKER_SIZE + MARKER_GAP : 0) + (row.hasItem() ? ICON_SIZE + ICON_GAP : 0);
            int textWidth = Math.max(innerWidth - prefix, MIN_TEXT_WIDTH);
            List<FormattedCharSequence> lines = wrap(font, row, textWidth);

            int textHeight = lines.size() * LINE_HEIGHT;
            int content = row.hasItem() ? Math.max(textHeight, ICON_SIZE) : textHeight;
            int rowHeight = content + (row.hasBar() ? BAR_HEIGHT + BAR_GAP : 0);

            int rowWidth = prefix;
            for (FormattedCharSequence line : lines) {
                rowWidth = Math.max(rowWidth, prefix + font.width(line));
            }
            if (row.hasBar()) {
                rowWidth = Math.max(rowWidth, BAR_WIDTH);
            }
            width = Math.max(width, rowWidth);
            height += rowHeight;
            layouts.add(new RowLayout(row, lines, textHeight, content, rowHeight));
        }
        return new Layout(font, layouts, Math.min(width + 2 * PADDING, maxWidth), height);
    }

    /**
     * @return the text of the row split into lines that fit the width. Never empty, so every row takes a line.
     */
    private static List<FormattedCharSequence> wrap(Font font, InfoRow row, int width) {
        List<FormattedCharSequence> lines = font.split(row.text(), width);
        return lines.isEmpty() ? List.of(FormattedCharSequence.EMPTY) : lines;
    }

    /**
     * Moves the x of a panel so that the whole panel is on the screen, as far as the panel allows.
     *
     * @param anchorX    the x the panel would start at.
     * @param panelWidth the width of the panel.
     * @param screenWidth the width of the screen in GUI pixels.
     * @return the x to draw the panel at.
     */
    public static int clampX(int anchorX, int panelWidth, int screenWidth) {
        int maxX = screenWidth - EDGE_MARGIN - panelWidth;
        return Math.max(EDGE_MARGIN, Math.min(anchorX, maxX));
    }
}
