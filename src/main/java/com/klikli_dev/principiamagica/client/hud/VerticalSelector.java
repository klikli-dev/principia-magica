// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.client.hud;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * A reusable three-slot vertical selector strip, drawn in the shared HUD style: previous, selected, next.
 * Each entry has an optional icon and name on the left and optional detail and direction text on the right, joined
 * with middle dots, so the Casting Stylus lens selector and the Passage anchor selector (name, distance, direction)
 * share the same renderer.
 */
public final class VerticalSelector {

    /**
     * The height of one slot row in GUI pixels.
     */
    public static final int ROW_HEIGHT = 14;
    public static final int VISIBLE_SLOTS = 3;

    private VerticalSelector() {
    }

    /**
     * One selectable row. {@code icon} may be empty; {@code detail} (for example a distance) and {@code direction}
     * are optional trailing texts aligned to the right edge and separated by middle dots.
     */
    public record Entry(ItemStack icon, Component name, @Nullable Component detail, @Nullable Component direction,
                        int nameColor) {

        public static Entry of(ItemStack icon, Component name) {
            return new Entry(icon, name, null, null, 0);
        }

        public static Entry of(ItemStack icon, Component name, @Nullable Component detail, @Nullable Component direction,
                               int nameColor) {
            return new Entry(icon, name, detail, direction, nameColor);
        }

        public boolean hasIcon() {
            return !this.icon.isEmpty();
        }
    }

    /**
     * The three entries of the strip around the selected index, each nullable when there is no entry in that slot.
     */
    public record Window(@Nullable Entry previous, @Nullable Entry selected, @Nullable Entry next) {
    }

    public static Window window(List<Entry> entries, int selectedIndex) {
        if (entries.isEmpty()) {
            return new Window(null, null, null);
        }
        int index = Math.clamp(selectedIndex, 0, entries.size() - 1);
        Entry previous = entries.size() > 1 ? entries.get(Math.floorMod(index - 1, entries.size())) : null;
        Entry selected = entries.get(index);
        Entry next = entries.size() > 1 ? entries.get(Math.floorMod(index + 1, entries.size())) : null;
        return new Window(previous, selected, next);
    }

    /**
     * @return the panel width in GUI pixels that shows this entry complete, including the shared panel padding.
     */
    public static int preferredWidth(Font font, Entry entry) {
        int width = 2 * InfoPanel.PADDING + InfoPanel.PADDING
                + (entry.hasIcon() ? InfoPanel.ICON_SIZE + InfoPanel.ICON_GAP : 0)
                + font.width(entry.name())
                + InfoPanel.PADDING;
        String trailing = trailingText(entry);
        if (!trailing.isEmpty()) {
            width += InfoPanel.ICON_GAP + font.width(" \u00B7 " + trailing);
        }
        return width;
    }

    /**
     * Draws the three rows with the given alpha and ease, the selected row highlighted.
     */
    public static void draw(GuiGraphicsExtractor graphics, Font font, int x, int y, int width, float alpha,
                            Window window, int selectedColor) {
        if (alpha <= 0.0F) {
            return;
        }
        int visibleRows = Math.max(1, Math.min(VISIBLE_SLOTS,
                Math.round(VISIBLE_SLOTS * alpha)));
        int rowY = y;
        if (visibleRows == 1) {
            drawRow(graphics, font, x, rowY, width, alpha, window.selected(), true, selectedColor);
            return;
        }
        if (visibleRows == 2) {
            drawRow(graphics, font, x, rowY, width, alpha, window.previous(), false, selectedColor);
            rowY += ROW_HEIGHT;
            drawRow(graphics, font, x, rowY, width, alpha, window.selected(), true, selectedColor);
            return;
        }
        drawRow(graphics, font, x, rowY, width, alpha, window.previous(), false, selectedColor);
        rowY += ROW_HEIGHT;
        drawRow(graphics, font, x, rowY, width, alpha, window.selected(), true, selectedColor);
        rowY += ROW_HEIGHT;
        drawRow(graphics, font, x, rowY, width, alpha, window.next(), false, selectedColor);
    }

    private static void drawRow(GuiGraphicsExtractor graphics, Font font, int x, int y, int width, float alpha,
                                @Nullable Entry entry, boolean selected, int selectedColor) {
        if (entry == null) {
            return;
        }
        int baseColor = entry.nameColor() != 0
                ? entry.nameColor()
                : (selected ? selectedColor : InfoRow.NEUTRAL_COLOR);
        int textColor = withAlpha(baseColor, alpha);
        if (selected) {
            int highlight = withAlpha(ARGB.color(255, 255, 255, 255), alpha * 0.10F);
            graphics.fill(x, y, x + width, y + ROW_HEIGHT - 1, highlight);
        }

        int cursor = x + InfoPanel.PADDING;
        if (entry.hasIcon()) {
            graphics.item(entry.icon(), cursor, y - 1);
            cursor += InfoPanel.ICON_SIZE + InfoPanel.ICON_GAP;
        }

        String trailing = trailingText(entry);
        String trailingWithSeparator = trailing.isEmpty() ? "" : " \u00B7 " + trailing;
        int trailingWidth = trailingWithSeparator.isEmpty() ? 0 : font.width(trailingWithSeparator);

        int availableNameWidth = Math.max(8, x + width - InfoPanel.PADDING - trailingWidth - cursor
                - (trailingWidth > 0 ? InfoPanel.ICON_GAP : 0));
        String name = ellipsize(font, entry.name().getString(), availableNameWidth);
        int textY = y + (ROW_HEIGHT - InfoPanel.LINE_HEIGHT) / 2;
        InfoPanel.drawText(graphics, font, name, cursor, textY, textColor);

        if (!trailingWithSeparator.isEmpty()) {
            int trailingX = x + width - InfoPanel.PADDING - trailingWidth;
            int trailingColor = entry.nameColor() != 0 ? entry.nameColor() : InfoRow.NEUTRAL_COLOR;
            InfoPanel.drawText(graphics, font, trailingWithSeparator, trailingX, textY,
                    withAlpha(trailingColor, alpha));
        }
    }

    private static String trailingText(Entry entry) {
        StringBuilder builder = new StringBuilder();
        if (entry.detail() != null) {
            builder.append(entry.detail().getString());
        }
        if (entry.direction() != null) {
            if (!builder.isEmpty()) {
                builder.append(" \u00B7 ");
            }
            builder.append(entry.direction().getString());
        }
        return builder.toString();
    }

    /**
     * Shortens text to the width with an ellipsis, so trailing distance and direction stay visible.
     */
    private static String ellipsize(Font font, String text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "\u2026";
        int ellipsisWidth = font.width(ellipsis);
        if (maxWidth <= ellipsisWidth) {
            return font.plainSubstrByWidth(ellipsis, maxWidth);
        }
        return font.plainSubstrByWidth(text, maxWidth - ellipsisWidth) + ellipsis;
    }

    private static int withAlpha(int color, float alpha) {
        int a = (color >>> 24) & 0xFF;
        int scaled = Math.clamp(Math.round(a * Math.clamp(alpha, 0.0F, 1.0F)), 0, 255);
        return (color & 0x00FFFFFF) | (scaled << 24);
    }
}
