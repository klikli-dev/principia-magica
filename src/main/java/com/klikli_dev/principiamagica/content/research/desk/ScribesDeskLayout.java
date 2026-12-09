// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.desk;

import com.klikli_dev.codedefinedgui.api.layout.LayoutSpec;

import java.util.ArrayList;
import java.util.List;

/**
 * Static geometry of the Scribe's Desk, relative to the screen's left and top edge, which is what vanilla slots use.
 * <p>
 * The screen is 320 by 264 scaled pixels, which fits GUI scale 3 on a 1080p screen with room for the vanilla margins. It is two panels, as
 * in the golem GUI: the upper panel, and the player inventory panel below it with a gap of {@link #PANEL_GAP}.
 * <p>
 * Both panels have a nine-slice border of {@link #BORDER} pixels. Nothing is drawn into a border: all content lies inside the content inset
 * of its panel, which is the border plus {@link #PADDING} pixels on every side. The one exception is the info button, in the corner, see
 * {@link #cornerRects}. {@link #contentRects} and {@link #inventoryRects} list the
 * rectangles, and a GameTest checks each lies inside its inset.
 * <p>
 * The lists that can overflow are scroll areas, see {@link #scrollAreas}: the seshta row, the probe log, the candidate grid and the readings.
 * Each is clipped to its area and has a scrollbar in the same look.
 * <p>
 * Slot coordinates are item positions, the 18x18 slot frames are drawn one pixel before them, see {@code GolemSlotWidgets}.
 */
public final class ScribesDeskLayout {

    /**
     * An axis-aligned rectangle, relative to the screen.
     */
    public record Rect(int x, int y, int width, int height) {

        public int right() {
            return this.x + this.width;
        }

        public int bottom() {
            return this.y + this.height;
        }

        /**
         * @return true if this rectangle lies inside the other one, edges included.
         */
        public boolean insideOf(Rect outer) {
            return this.x >= outer.x && this.y >= outer.y && this.right() <= outer.right() && this.bottom() <= outer.bottom();
        }

        /**
         * @return this rectangle shrunk by the amount on every side.
         */
        public Rect inset(int amount) {
            return new Rect(this.x + amount, this.y + amount, this.width - 2 * amount, this.height - 2 * amount);
        }
    }

    public static final int WIDTH = 320;
    public static final int HEIGHT = 264;

    public static final int SLOT_SIZE = 18;

    /**
     * The nine-slice border of the panels, see the {@code golem/panel} sprite, and the padding inside it.
     */
    public static final int BORDER = 8;
    public static final int PADDING = 4;
    public static final int INSET = BORDER + PADDING;

    /**
     * The upper panel, and the inventory panel below it, separated by {@link #PANEL_GAP}.
     */
    public static final int PANEL_WIDTH = WIDTH;
    public static final int PANEL_HEIGHT = 160;
    public static final int PANEL_GAP = 4;

    /**
     * Everything in the upper panel must lie inside this rectangle.
     */
    public static final Rect CONTENT = new Rect(INSET, INSET, PANEL_WIDTH - 2 * INSET, PANEL_HEIGHT - 2 * INSET);

    /**
     * The title band, centred at the top of the content.
     */
    public static final Rect TITLE = new Rect((WIDTH - 128) / 2, INSET, 128, 14);

    /**
     * The info button, in the top right corner of the upper panel. It is {@link #BORDER_GAP} pixels inside the innermost pixel of the border, on
     * the top and on the right. So it sits in the border's padding band, outside the content, see {@link #cornerRects}. It opens the tutorial.
     */
    public static final int INFO_SIZE = 12;
    public static final int BORDER_GAP = 2;
    public static final Rect INFO_BUTTON = new Rect(PANEL_WIDTH - BORDER - BORDER_GAP - INFO_SIZE, BORDER + BORDER_GAP, INFO_SIZE, INFO_SIZE);

    /**
     * The tutorial layer, see ScribesDeskTutorialScreen, covers the content of the upper panel. Its frame is a nine-slice with a border of 6 pixels, and the text sits 4
     * pixels inside the border, so the text is 10 pixels from the edge. The body holds the heading and the wrapped text, the glyph row on the
     * reading page sits at its bottom. The buttons and the page indicator sit in a row at the bottom.
     */
    public static final int TUTORIAL_TEXT_INSET = 10;
    public static final Rect TUTORIAL_FRAME = CONTENT;

    /**
     * The title band of the tutorial, the same band as the desk's title, centred at the top of the frame.
     */
    public static final Rect TUTORIAL_TITLE = new Rect(CONTENT.x() + (CONTENT.width() - 128) / 2, CONTENT.y() + TUTORIAL_TEXT_INSET, 128, 14);
    public static final int NAV_SIZE = 14;
    public static final Rect TUTORIAL_PREV = new Rect(CONTENT.x() + TUTORIAL_TEXT_INSET, CONTENT.bottom() - TUTORIAL_TEXT_INSET - NAV_SIZE, NAV_SIZE,
            NAV_SIZE);
    public static final Rect TUTORIAL_NEXT = new Rect(CONTENT.right() - TUTORIAL_TEXT_INSET - NAV_SIZE, CONTENT.bottom() - TUTORIAL_TEXT_INSET - NAV_SIZE,
            NAV_SIZE, NAV_SIZE);
    public static final Rect TUTORIAL_PAGE = new Rect(TUTORIAL_PREV.right() + 4, TUTORIAL_PREV.y() + 3, TUTORIAL_NEXT.x() - TUTORIAL_PREV.right() - 8, 9);

    /**
     * The body of the page: the wrapped text, from under the title band down to 4 pixels above the buttons.
     */
    public static final Rect TUTORIAL_BODY = new Rect(CONTENT.x() + TUTORIAL_TEXT_INSET, TUTORIAL_TITLE.bottom() + 6,
            CONTENT.width() - 2 * TUTORIAL_TEXT_INSET, TUTORIAL_PREV.y() - 4 - (TUTORIAL_TITLE.bottom() + 6));

    /**
     * @return the rectangle moved to a screen position: the layout's rectangles are relative to the screen's top left, and the screen's origin is
     * at (x, y). Draws and hit tests both use this, so they agree.
     */
    public static Rect translate(Rect rect, int x, int y) {
        return new Rect(rect.x() + x, rect.y() + y, rect.width(), rect.height());
    }

    /**
     * @return true if the point lies in the rectangle, the left and top edges included, the right and bottom edges excluded.
     */
    public static boolean contains(Rect rect, double x, double y) {
        return x >= rect.x() && x < rect.right() && y >= rect.y() && y < rect.bottom();
    }

    /**
     * The seshta row is a horizontal scroll area: cartouches of 22 pixels, one every 24 pixels, with the mark glyph 9 pixels below each.
     * Nine cartouches fit, a longer seshta scrolls.
     */
    public static final int CARTOUCHE_SIZE = 22;
    public static final int CARTOUCHE_STEP = 24;
    public static final int CARTOUCHE_Y = 28;
    public static final int GLYPH_SIZE = 9;
    public static final int GLYPH_Y = CARTOUCHE_Y + CARTOUCHE_SIZE + 2;
    /**
     * The papyrus's frame, 22 pixels, at the left of the seshta row. The papyrus is the subject of the seshta, so it has its own frame, not a slot
     * of the offering kind. The cartouches start 4 pixels right of it and end before the offering slot.
     */
    public static final Rect SESHTA_PAPYRUS = new Rect(INSET, CARTOUCHE_Y, 22, 22);
    public static final Rect SESHTA = new Rect(SESHTA_PAPYRUS.right() + 4, CARTOUCHE_Y, 224, GLYPH_Y + GLYPH_SIZE - CARTOUCHE_Y);

    /**
     * The hint of an empty papyrus slot: beside the slot, on the papyrus's row, and as tall as the slot, so a one or two line block centres on it.
     */
    public static final Rect PAPYRUS_HINT = new Rect(SESHTA.x(), SESHTA_PAPYRUS.y(), SESHTA.width(), SESHTA_PAPYRUS.height());
    public static final Rect SESHTA_SCROLLBAR = new Rect(INSET, SESHTA.bottom() + 1, SESHTA.width(), 2);

    /**
     * The horizontal separator between the seshta row and the lower area.
     */
    public static final Rect SEPARATOR_H = new Rect(INSET, SESHTA_SCROLLBAR.bottom() + 2, CONTENT.width(), 3);

    /**
     * The papyrus slot sits inside {@link #SESHTA_PAPYRUS}, 3 pixels in, so its item is inside the frame. The offering slot and the action button stay
     * at the top right, right of the seshta row. Slots are item positions, the button is 20x20.
     */
    public static final int PAPYRUS_X = SESHTA_PAPYRUS.x() + 3;
    public static final int PAPYRUS_Y = SESHTA_PAPYRUS.y() + 3;
    public static final int OFFERING_X = 268;
    public static final int OFFERING_Y = 30;
    public static final int ACTION_X = 288;
    public static final int ACTION_Y = 28;
    public static final int ACTION_SIZE = 20;

    /**
     * The lower area, below the separator, down to the bottom of the content. Every list in it has four rows of 16 pixels.
     */
    public static final int LOWER_Y = SEPARATOR_H.bottom() + 3;
    public static final int LOWER_BOTTOM = CONTENT.bottom();
    public static final int LIST_Y = LOWER_Y + 12;
    public static final int ROW_PITCH = 16;
    public static final int LIST_ROWS = 4;
    public static final int LIST_HEIGHT = LIST_ROWS * ROW_PITCH;
    public static final int HEADER_Y = LOWER_Y;

    /**
     * The empty-state hints of the lower columns: the probe list's, the candidates' and the readings'. They share one inset from the column's
     * left edge and one top, so they line up across the columns, see {@link #hintArea}.
     */
    public static final int HINT_INSET = 2;
    public static final int HINT_Y = LIST_Y + 2;
    public static final int HINT_LINE_HEIGHT = 9;

    /**
     * @return the area of an empty-state hint in a lower column: the column's left edge plus {@link #HINT_INSET}, from {@link #HINT_Y} down to
     * the bottom of the lower area.
     */
    public static Rect hintArea(Rect column) {
        return new Rect(column.x() + HINT_INSET, HINT_Y, column.width() - 2 * HINT_INSET, LOWER_BOTTOM - HINT_Y);
    }

    /**
     * The probe column, on the left: the probe list, headed "Probes". It lists the probes of the selected gap, newest first. A row is the
     * source (the item, or the chain of a libation), the glyph of its mark and the mark's word. The rows scroll down, see {@link #PROBE_AREA}.
     */
    /**
     * The scrollbar rule shared by every list that scrolls down or sideways: its bar is 2 pixels thick, at the right edge of a vertical list
     * (or the bottom of a horizontal one), with a 2 pixel gap to the content. The content of a list is its width minus the bar and the gap,
     * so no scrollbar overlaps the content.
     */
    public static final int BAR_THICKNESS = 2;
    public static final int BAR_GAP = 2;
    public static final int BAR_RESERVE = BAR_THICKNESS + BAR_GAP;

    /**
     * @return the width of the content of a vertical list, which leaves room for its scrollbar and the gap.
     */
    public static int contentWidth(Rect list) {
        return list.width() - BAR_RESERVE;
    }

    /**
     * @return the lane of the vertical scrollbar of a list: the bar's 2 pixels at the list's right edge, the full height of the list.
     */
    public static Rect verticalBar(Rect list) {
        return new Rect(list.right() - BAR_THICKNESS, list.y(), BAR_THICKNESS, list.height());
    }

    public static final int PROBE_X = INSET;
    public static final int PROBE_WIDTH = 96;
    public static final Rect PROBE_COLUMN = new Rect(PROBE_X, LOWER_Y, PROBE_WIDTH, LOWER_BOTTOM - LOWER_Y);
    public static final Rect HEADER_PROBES = new Rect(PROBE_X, HEADER_Y, PROBE_WIDTH, 9);
    public static final int PROBE_ICON = 12;

    /**
     * The rows of the probe list: exactly {@link #LIST_ROWS} rows, so no row is cut at the bottom.
     */
    public static final Rect PROBE_AREA = new Rect(PROBE_X, HEADER_PROBES.bottom(), PROBE_WIDTH, LIST_ROWS * ROW_PITCH);

    /**
     * The width of a probe row. It stops short of the list's vertical scrollbar, see {@link #verticalBar}.
     */
    public static final int PROBE_ROW_WIDTH = contentWidth(PROBE_AREA);

    /**
     * The rectangle of a probe row whose top edge is at the screen y. The row is one pitch high. Drawn inside {@link #PROBE_AREA}, its frame
     * lies inside the scissor of the rows, so the frame is never clipped.
     *
     * @return the rectangle of the row.
     */
    public static Rect probeRow(int y) {
        return new Rect(PROBE_AREA.x(), y, PROBE_ROW_WIDTH, ROW_PITCH);
    }

    /**
     * The offset that shows an item along a scroll axis: the item is moved into view with the least change, and the offset stays in range.
     *
     * @param offset   the current offset.
     * @param start    the start of the item along the whole list.
     * @param size     the size of the item.
     * @param viewport the size of the visible part.
     * @param length   the size of the whole list.
     * @return the new offset, within 0 and the largest offset of the list.
     */
    public static int revealOffset(int offset, int start, int size, int viewport, int length) {
        int max = Math.max(0, length - viewport);
        int next = offset;
        if (start < offset) {
            next = start;
        } else if (start + size > offset + viewport) {
            next = start + size - viewport;
        }
        return Math.clamp(next, 0, max);
    }

    /**
     * The first separator, between the probe table and the candidates.
     */
    public static final Rect SEPARATOR_PROBES = new Rect(110, LOWER_Y, 2, LOWER_BOTTOM - LOWER_Y);

    /**
     * The candidate column, in the middle: the grid of the selected gap, 6 columns of 17 pixels.
     */
    public static final int CANDIDATE_X = 114;
    public static final int CANDIDATE_WIDTH = 106;
    public static final int CANDIDATE_COLUMNS = 6;
    public static final int CANDIDATE_CELL = 16;
    public static final int CANDIDATE_STEP_X = 17;
    public static final Rect CANDIDATE_COLUMN = new Rect(CANDIDATE_X, LOWER_Y, CANDIDATE_WIDTH, LOWER_BOTTOM - LOWER_Y);
    public static final Rect HEADER_CANDIDATES = new Rect(CANDIDATE_X, HEADER_Y, CANDIDATE_WIDTH, 10);
    public static final Rect CANDIDATE_AREA = new Rect(CANDIDATE_X, LIST_Y, CANDIDATE_WIDTH, LIST_HEIGHT);

    /**
     * The second separator, between the candidates and the readings.
     */
    public static final Rect SEPARATOR_READINGS = new Rect(220, LOWER_Y, 2, LOWER_BOTTOM - LOWER_Y);

    /**
     * The legend of the mark glyphs: four glyphs, right aligned on the probe header line, in the probe column. Like the rest of the probe
     * content, it is only drawn while the seshta is open.
     */
    public static final int LEGEND_STEP = 12;
    public static final Rect LEGEND = new Rect(PROBE_COLUMN.x() + contentWidth(PROBE_COLUMN) - (3 * LEGEND_STEP + GLYPH_SIZE),
            HEADER_PROBES.y(), 3 * LEGEND_STEP + GLYPH_SIZE, GLYPH_SIZE);

    /**
     * The readings column, on the right: a header, then rows of 86 by 16 that show four at a time.
     */
    public static final int READINGS_X = 224;
    public static final int READINGS_WIDTH = 84;
    public static final Rect READINGS_COLUMN = new Rect(READINGS_X, LOWER_Y, READINGS_WIDTH, LOWER_BOTTOM - LOWER_Y);
    public static final Rect HEADER_READINGS = new Rect(READINGS_X, HEADER_Y, READINGS_WIDTH, 10);
    public static final Rect READINGS_AREA = new Rect(READINGS_X, LIST_Y, READINGS_WIDTH, LIST_HEIGHT);

    /**
     * A reading row is 14 pixels high, and a 2 pixel gap separates it from the next row, so two rows never share a border. The pitch of the
     * list is still {@link #ROW_PITCH}. The icons are 12 pixels, 1 pixel from the top and bottom of the row, and 14 pixels apart.
     */
    public static final int READING_ROW_HEIGHT = 14;
    public static final int READING_ROW_GAP = ROW_PITCH - READING_ROW_HEIGHT;
    public static final int READING_ROW_WIDTH = contentWidth(READINGS_AREA);
    public static final int READING_ICON = 12;
    public static final int READING_ICON_TOP = (READING_ROW_HEIGHT - READING_ICON) / 2;
    public static final int READING_ICON_LEFT = 4;
    public static final int READING_ICON_STEP = 14;
    public static final int READING_ICON_MAX = 4;
    /**
     * The solved panel fills the lower area. Its stamp is centred vertically in it, with the two text lines beside it, centred against the stamp.
     * The text rectangle reserves two lines of the vanilla font, {@link #SOLVED_LINE_HEIGHT}, and a gap, so the drawn lines centre in it.
     */
    public static final Rect SOLVED_AREA = new Rect(INSET, LOWER_Y, CONTENT.width(), LOWER_BOTTOM - LOWER_Y);
    public static final int STAMP_SIZE = 32;
    public static final Rect STAMP = new Rect(SOLVED_AREA.x(), SOLVED_AREA.y() + (SOLVED_AREA.height() - STAMP_SIZE) / 2, STAMP_SIZE, STAMP_SIZE);
    public static final int SOLVED_TEXT_GAP = 8;
    public static final int SOLVED_LINE_HEIGHT = 9;
    public static final int SOLVED_LINE_GAP = 2;
    public static final int SOLVED_TEXT_HEIGHT = 2 * SOLVED_LINE_HEIGHT + SOLVED_LINE_GAP;
    public static final Rect SOLVED_TEXT = new Rect(STAMP.right() + SOLVED_TEXT_GAP, STAMP.y() + (STAMP_SIZE - SOLVED_TEXT_HEIGHT) / 2,
            SOLVED_AREA.right() - STAMP.right() - SOLVED_TEXT_GAP, SOLVED_TEXT_HEIGHT);

    /**
     * The player inventory panel, centred below the upper panel. Its content inset is the same border plus padding as the upper panel, so
     * the 9 by 4 grid of slots lies inside it.
     */
    public static final int INVENTORY_PANEL_WIDTH = 186;
    public static final int INVENTORY_PANEL_HEIGHT = 100;
    public static final int INVENTORY_PANEL_X = (WIDTH - INVENTORY_PANEL_WIDTH) / 2;
    public static final int INVENTORY_PANEL_Y = PANEL_HEIGHT + PANEL_GAP;
    public static final Rect INVENTORY_PANEL = new Rect(INVENTORY_PANEL_X, INVENTORY_PANEL_Y, INVENTORY_PANEL_WIDTH, INVENTORY_PANEL_HEIGHT);
    public static final Rect INVENTORY_CONTENT = INVENTORY_PANEL.inset(INSET);

    /**
     * The first slot of the 9 by 3 main grid and of the hotbar. The item positions are one pixel inside the inset, so the frames lie inside.
     */
    public static final int PLAYER_INVENTORY_X = INVENTORY_CONTENT.x() + 1;
    public static final int PLAYER_MAIN_Y = INVENTORY_CONTENT.y() + 1;
    public static final int PLAYER_HOTBAR_Y = PLAYER_MAIN_Y + 3 * SLOT_SIZE + 4;

    public static final int PLAYER_MAIN_ROWS = 3;
    public static final int PLAYER_COLUMNS = 9;

    public static final LayoutSpec LAYOUT = LayoutSpec.create(root -> {
        root.group("main", main -> {
            main.node("papyrus").at(PAPYRUS_X, PAPYRUS_Y).size(SLOT_SIZE, SLOT_SIZE);
            main.node("offering").at(OFFERING_X, OFFERING_Y).size(SLOT_SIZE, SLOT_SIZE);
        });

        root.group("player", player -> {
            for (int i = 0; i < PLAYER_MAIN_ROWS * PLAYER_COLUMNS; i++) {
                int row = i / PLAYER_COLUMNS;
                int column = i % PLAYER_COLUMNS;
                player.node("slot_" + (i + PLAYER_COLUMNS))
                        .at(PLAYER_INVENTORY_X + column * SLOT_SIZE, PLAYER_MAIN_Y + row * SLOT_SIZE)
                        .size(SLOT_SIZE, SLOT_SIZE);
            }
            for (int column = 0; column < PLAYER_COLUMNS; column++) {
                player.node("hotbar_" + column).at(PLAYER_INVENTORY_X + column * SLOT_SIZE, PLAYER_HOTBAR_Y).size(SLOT_SIZE, SLOT_SIZE);
            }
        });
    });

    private ScribesDeskLayout() {
    }

    /**
     * @return the frame of the item slot at the item position, one pixel before it, 18 pixels wide.
     */
    public static Rect slotFrame(int x, int y) {
        return new Rect(x - 1, y - 1, SLOT_SIZE, SLOT_SIZE);
    }

    /**
     * @return the cartouche of the seshta position, in the unscrolled seshta row.
     */
    public static Rect cartouche(int position) {
        return new Rect(SESHTA.x() + position * CARTOUCHE_STEP, CARTOUCHE_Y, CARTOUCHE_SIZE, CARTOUCHE_SIZE);
    }

    /**
     * @return the rectangles of the upper panel's content. Each must lie inside {@link #CONTENT}.
     */
    public static List<Rect> contentRects() {
        List<Rect> rects = new ArrayList<>();
        rects.add(TITLE);
        rects.add(SESHTA);
        rects.add(SESHTA_SCROLLBAR);
        rects.add(SESHTA_PAPYRUS);
        rects.add(new Rect(OFFERING_X - 1, OFFERING_Y - 1, SLOT_SIZE, SLOT_SIZE));
        rects.add(new Rect(ACTION_X, ACTION_Y, ACTION_SIZE, ACTION_SIZE));
        rects.add(LEGEND);
        rects.add(SEPARATOR_H);
        rects.add(HEADER_PROBES);
        rects.add(PROBE_AREA);
        rects.add(SEPARATOR_PROBES);
        rects.add(HEADER_CANDIDATES);
        rects.add(CANDIDATE_AREA);
        rects.add(SEPARATOR_READINGS);
        rects.add(HEADER_READINGS);
        rects.add(READINGS_AREA);
        rects.add(TUTORIAL_FRAME);
        rects.add(TUTORIAL_TITLE);
        rects.add(TUTORIAL_BODY);
        rects.add(PAPYRUS_HINT);
        rects.add(TUTORIAL_PREV);
        rects.add(TUTORIAL_NEXT);
        rects.add(TUTORIAL_PAGE);
        rects.add(SOLVED_AREA);
        rects.add(STAMP);
        rects.add(SOLVED_TEXT);
        return rects;
    }

    /**
     * @return the rectangles in the corners of the upper panel. These are the one exception to {@link #contentRects}: they sit in the border's
     * padding band, outside the content inset, and must lie inside the border, which is the panel inset by {@link #BORDER}.
     */
    public static List<Rect> cornerRects() {
        return List.of(INFO_BUTTON);
    }

    /**
     * @return the columns of the lower area. They must not overlap each other, see the layout GameTest.
     */
    public static List<Rect> columns() {
        return List.of(PROBE_COLUMN, CANDIDATE_COLUMN, READINGS_COLUMN);
    }

    /**
     * @return the scroll areas of the upper panel: each one is clipped to its rectangle, and its scrollbar lies inside the content.
     */
    public static List<Rect> scrollAreas() {
        return List.of(SESHTA, PROBE_AREA, CANDIDATE_AREA, READINGS_AREA);
    }
    /**
     * @return the rectangles of the inventory panel's content: the main grid and the hotbar, each slot frame included.
     */
    public static List<Rect> inventoryRects() {
        List<Rect> rects = new ArrayList<>();
        for (int row = 0; row < PLAYER_MAIN_ROWS; row++) {
            for (int column = 0; column < PLAYER_COLUMNS; column++) {
                rects.add(slotFrame(PLAYER_INVENTORY_X + column * SLOT_SIZE, PLAYER_MAIN_Y + row * SLOT_SIZE));
            }
        }
        for (int column = 0; column < PLAYER_COLUMNS; column++) {
            rects.add(slotFrame(PLAYER_INVENTORY_X + column * SLOT_SIZE, PLAYER_HOTBAR_Y));
        }
        return rects;
    }
}
