// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.principiamagica.content.golem.menu.GolemMenuLayout;

/**
 * The order board screen's layout, as plain numbers: no client classes, so the layout can be tested on the server. The screen is one panel
 * beside the tab rail, in the golem's look. Its pages are laid out in the panel's content area, with boxes relative to the content.
 */
public final class OrderBoardLayout {

    /**
     * A box in content-relative coordinates.
     *
     * @param x      the left edge
     * @param y      the top edge
     * @param width  the width
     * @param height the height
     */
    public record Box(int x, int y, int width, int height) {
        public int right() {
            return this.x + this.width;
        }

        public int bottom() {
            return this.y + this.height;
        }

        /**
         * @return true if the other box lies inside this one, its edges included
         */
        public boolean contains(Box other) {
            return other.x >= this.x && other.y >= this.y && other.right() <= this.right() && other.bottom() <= this.bottom();
        }

        /**
         * @return true if the two boxes share any area
         */
        public boolean overlaps(Box other) {
            return other.x < this.right() && this.x < other.right() && other.y < this.bottom() && this.y < other.bottom();
        }
    }

    public static final int RAIL_WIDTH = GolemMenuLayout.RAIL_WIDTH;
    public static final int PANEL_X = RAIL_WIDTH;
    public static final int PANEL_Y = 0;
    public static final int PANEL_WIDTH = 288;
    public static final int PANEL_HEIGHT = 208;
    public static final int WIDTH = PANEL_X + PANEL_WIDTH;
    public static final int HEIGHT = PANEL_HEIGHT;

    /**
     * The panel's inner margin, and the content area inside it.
     */
    public static final int PAD = 10;
    public static final Box CONTENT = new Box(PAD, PAD, PANEL_WIDTH - 2 * PAD, PANEL_HEIGHT - 2 * PAD);

    /**
     * A row of a list holds one icon button of a slot's size, so a row is as tall as a slot and the buttons never overlap the next row.
     */
    public static final int SLOT = 18;
    public static final int ROW_HEIGHT = SLOT;

    /**
     * The gap above the first row of the machine list, so the first row is not cut off at the top of the list.
     */
    public static final int LIST_TOP = 2;
    public static final int BUTTON_HEIGHT = 14;
    /**
     * The width of the take button of a waiting record in the orders list, at the row's right edge.
     */
    public static final int TAKE_WIDTH = 36;
    public static final int TEXT_HEIGHT = 9;
    /**
     * The width of a scroll bar, and the gap beside it.
     */
    public static final int SCROLL_WIDTH = 6;
    public static final int SCROLL_GAP = 2;
    /**
     * The search field, across the top of the content area, which the craft page uses.
     */
    public static final Box SEARCH = new Box(0, 0, CONTENT.width(), BUTTON_HEIGHT);
    /**
     * The line under the search: the notice that the grid lists only part of what the workshop makes.
     */
    public static final Box NOTE = new Box(0, SEARCH.bottom() + 2, CONTENT.width(), TEXT_HEIGHT);

    /**
     * The craft grid: eight columns of slots, the rows scroll, with a scroll bar beside it.
     */
    public static final int GRID_COLUMNS = 8;
    public static final int GRID_ROWS = 5;
    public static final Box GRID = new Box(0, NOTE.bottom() + 3, GRID_COLUMNS * SLOT + 4, GRID_ROWS * SLOT + 4);
    public static final Box GRID_BAR = new Box(GRID.right() + SCROLL_GAP, GRID.y(), SCROLL_WIDTH, GRID.height());
    /**
     * The grid with its scroll bar: the box the wheel scrolls the grid in.
     */
    public static final Box GRID_AREA = new Box(GRID.x(), GRID.y(), GRID_BAR.right() - GRID.x(), GRID.height());

    /**
     * The order panel beside the grid: the item's name, the amount, the stock, and the order button.
     */
    public static final Box ORDER_PANEL = new Box(GRID_BAR.right() + 2, GRID.y(), CONTENT.width() - GRID_BAR.right() - 2, GRID.height());

    /**
     * The rows of the lists: the orders and the standing orders, from the top of the content area, with a scroll bar at their right.
     */
    // the rows fill the content down to the status line, with a gap of two pixels above it
    public static final int LIST_ROWS = (CONTENT.height() - TEXT_HEIGHT - 2) / ROW_HEIGHT;
    public static final Box LIST = new Box(0, 0, CONTENT.width() - SCROLL_WIDTH - SCROLL_GAP, LIST_ROWS * ROW_HEIGHT);
    /**
     * The list with its scroll bar: the box the wheel scrolls the list in, and the bar is drawn at its right edge.
     */
    public static final Box LIST_AREA = new Box(0, 0, CONTENT.width(), LIST.height());

    /**
     * The status line at the foot of the content area: the server's reason for a refused action, or the preview's note about a waiting order.
     */
    public static final Box STATUS = new Box(0, CONTENT.height() - TEXT_HEIGHT, CONTENT.width(), TEXT_HEIGHT);

    /**
     * The ingredient preview under the craft grid: a line of what the crafts make, then the ingredients, two rows of cells that scroll, with the
     * bar at the grid's bar's place.
     */
    public static final int PREVIEW_ROWS = 2;
    public static final Box PREVIEW_HEAD = new Box(0, GRID.bottom() + 4, CONTENT.width(), TEXT_HEIGHT);
    public static final Box PREVIEW_AREA = new Box(0, PREVIEW_HEAD.bottom() + 3, GRID_BAR.right(), PREVIEW_ROWS * SLOT + 4);

    /**
     * The settings' rows, each a full-width button or a text line, one under another from the top of the content area.
     */
    public static final int SETTINGS_ROW = 20;

    /**
     * @return the box of a settings row, the rows stacked from the top of the content area
     */
    public static Box settingsRow(int row) {
        return new Box(0, SETTINGS_ROW + row * (BUTTON_HEIGHT + 4), CONTENT.width(), BUTTON_HEIGHT);
    }

    /**
     * The top of a line of text in a row, which centres the line in the row.
     */
    public static final int ROW_TEXT_Y = (ROW_HEIGHT - TEXT_HEIGHT) / 2;
    /**
     * The top of a field in a row, which centres a field of the button's height in the row.
     */
    public static final int ROW_FIELD_Y = (ROW_HEIGHT - BUTTON_HEIGHT) / 2;

    /**
     * @return the box moved down by the amount, for a box of a row placed in the list
     */
    public static Box at(Box box, int dy) {
        return new Box(box.x(), box.y() + dy, box.width(), box.height());
    }

    /**
     * The name of an order in its row: the item, and how much is delivered of how much.
     */
    public static Box orderName() {
        return new Box(2, ROW_TEXT_Y, 100, TEXT_HEIGHT);
    }

    /**
     * The width of the mark of an order to the player, see {@link #orderMark}.
     */
    public static final int MARK_WIDTH = 24;

    /**
     * The state of an order in its row: what it does, or that it is finished. It is cut to the width left by the name, the mark and the two buttons.
     */
    public static Box orderState(int rowWidth) {
        int left = orderName().right() + 2;
        return new Box(left, ROW_TEXT_Y, rowWidth - left - 2 * SLOT - 2 - MARK_WIDTH - 2, TEXT_HEIGHT);
    }

    /**
     * The mark of an order to the player: a short "You" at the row's right, left of the buttons.
     */
    public static Box orderMark(int rowWidth) {
        return new Box(rowWidth - 2 * SLOT - 2 - MARK_WIDTH, ROW_TEXT_Y, MARK_WIDTH, TEXT_HEIGHT);
    }

    /**
     * The cancel button of an open order, at the row's right edge.
     */
    public static Box orderCancel(int rowWidth) {
        return new Box(rowWidth - 2 * SLOT, 0, SLOT, SLOT);
    }

    /**
     * The move-to-top button of an open order that is not the first, at the row's right edge.
     */
    public static Box orderMoveTop(int rowWidth) {
        return new Box(rowWidth - SLOT, 0, SLOT, SLOT);
    }

    /**
     * The name of a standing target: the container's block.
     */
    public static Box standingName() {
        return new Box(2, ROW_TEXT_Y, 116, TEXT_HEIGHT);
    }

    /**
     * The stock of a standing target: what its container holds of the target amount.
     */
    public static Box standingStock() {
        Box name = standingName();
        return new Box(name.right() + 2, ROW_TEXT_Y, 74, TEXT_HEIGHT);
    }

    /**
     * The amount field of a standing target, after the stock.
     */
    public static Box standingField() {
        Box stock = standingStock();
        return new Box(stock.right() + 4, ROW_FIELD_Y, 40, BUTTON_HEIGHT);
    }

    /**
     * @return the left edge of the grid cell of the column, relative to the grid's box
     */
    public static int gridCellX(int column) {
        return 2 + column * SLOT;
    }

    /**
     * @return the top edge of the grid cell of the row, relative to the grid's box
     */
    public static int gridCellY(int row) {
        return 2 + row * SLOT;
    }

    /**
     * @return how many entries the grid shows at once
     */
    public static int gridCapacity() {
        return GRID_COLUMNS * GRID_ROWS;
    }

    /**
     * @return the index of the first entry the grid shows, for a scroll in rows, clamped to the entries there are
     */
    public static int gridFirst(int scrollRows, int entries) {
        int rows = (entries + GRID_COLUMNS - 1) / GRID_COLUMNS;
        return Math.max(0, Math.min(scrollRows, Math.max(0, rows - GRID_ROWS))) * GRID_COLUMNS;
    }

    /**
     * @return the largest scroll of a list of the entries, so that the last entries are shown at its end; zero if they all fit
     */
    public static int maxScroll(int entries, int visible) {
        return Math.max(0, entries - visible);
    }

    /**
     * @return the scroll clamped to the list's range
     */
    public static int clampScroll(int scroll, int entries, int visible) {
        return Math.max(0, Math.min(scroll, maxScroll(entries, visible)));
    }
}
