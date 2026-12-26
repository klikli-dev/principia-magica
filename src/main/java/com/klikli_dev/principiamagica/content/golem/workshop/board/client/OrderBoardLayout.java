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
     * The summary of a production's plan, in place of the ingredient preview: a line of its steps with the button that opens the tree, three groups
     * of items, each a label over a row of cells, and the silo space.
     */
    public static final Box PLAN_BUTTON = new Box(CONTENT.width() - 48, GRID.bottom() + 1, 48, BUTTON_HEIGHT);
    public static final Box PLAN_HEAD = new Box(0, PREVIEW_HEAD.y(), PLAN_BUTTON.x() - 4, TEXT_HEIGHT);
    public static final Box PLAN_STOCK = new Box(0, PLAN_BUTTON.bottom() + 1, 5 * SLOT, TEXT_HEIGHT + 2 + SLOT);
    public static final Box PLAN_MAKE = new Box(PLAN_STOCK.right() + 4, PLAN_STOCK.y(), 5 * SLOT, PLAN_STOCK.height());
    public static final Box PLAN_MISSING = new Box(PLAN_MAKE.right() + 4, PLAN_STOCK.y(), CONTENT.width() - PLAN_MAKE.right() - 4, PLAN_STOCK.height());
    public static final Box PLAN_SILO = new Box(0, PLAN_STOCK.bottom() + 1, CONTENT.width(), TEXT_HEIGHT);

    /**
     * The tree of a plan, which takes the whole page: the button back, the title, the rows that scroll, and the silo space above the status line.
     */
    public static final Box TREE_BACK = new Box(0, 0, 48, BUTTON_HEIGHT);
    public static final Box TREE_TITLE = new Box(TREE_BACK.right() + 4, (BUTTON_HEIGHT - TEXT_HEIGHT) / 2, CONTENT.width() - TREE_BACK.right() - 4,
            TEXT_HEIGHT);
    public static final int TREE_ROWS = 8;
    public static final Box TREE_LIST = new Box(0, TREE_BACK.bottom() + 3, LIST.width(), TREE_ROWS * ROW_HEIGHT);
    public static final Box TREE_AREA = new Box(0, TREE_LIST.y(), CONTENT.width(), TREE_LIST.height());
    public static final Box TREE_SILO = new Box(0, CONTENT.height() - 2 * TEXT_HEIGHT - 2, CONTENT.width(), TEXT_HEIGHT);
    /**
     * How far a row of the tree is moved in for each level, and the width of its column of how the item comes to be.
     */
    public static final int TREE_INDENT = 10;
    public static final int TREE_HOW_WIDTH = 56;

    /**
     * @return the left edge of the icon of a tree row of the level
     */
    public static int treeIcon(int indent) {
        return indent * TREE_INDENT;
    }

    /**
     * @return the box of the count and name of a tree row of the level, in the first row
     */
    public static Box treeName(int indent) {
        int left = treeIcon(indent) + SLOT + 3;
        return new Box(left, TREE_LIST.y() + ROW_TEXT_Y, treeHow().x() - 3 - left, TEXT_HEIGHT);
    }

    /**
     * @return the box of how the item of a tree row comes to be, in the first row
     */
    public static Box treeHow() {
        return new Box(TREE_LIST.width() - TREE_HOW_WIDTH, TREE_LIST.y() + ROW_TEXT_Y, TREE_HOW_WIDTH, TEXT_HEIGHT);
    }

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
     * The width of {@link #orderMaking}: the longest "Collecting 9999 of 9999".
     */
    private static final int ORDER_MAKING_WIDTH = 120;

    /**
     * The state of an order whose production counts, "Crafting x of y": wider than {@link #orderState}, so the word and the numbers are never cut. A row
     * without the mark of an order to the player takes its room too.
     *
     * @param marked whether the row has the mark, see {@link #orderMark}
     */
    public static Box orderMaking(int rowWidth, boolean marked) {
        int right = rowWidth - 2 * SLOT - 2 - (marked ? MARK_WIDTH + 2 : 0);
        return new Box(right - ORDER_MAKING_WIDTH, ROW_TEXT_Y, ORDER_MAKING_WIDTH, TEXT_HEIGHT);
    }

    /**
     * The name of an order whose production counts, in the room left of {@link #orderMaking}.
     */
    public static Box orderNameMaking(int rowWidth, boolean marked) {
        Box name = orderName();
        return new Box(name.x(), ROW_TEXT_Y, orderMaking(rowWidth, marked).x() - 2 - name.x(), TEXT_HEIGHT);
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
    /**
     * The name of a target that is made in several steps: shorter, so the state beside it has room, see {@link #standingMaking}.
     */
    public static Box standingNameMaking() {
        return new Box(2, ROW_TEXT_Y, 70, TEXT_HEIGHT);
    }

    /**
     * The state of the production of a target, in place of the stock: it takes the room of the stock and part of the name.
     */
    public static Box standingMaking() {
        Box name = standingNameMaking();
        return new Box(name.right() + 2, ROW_TEXT_Y, standingStock().right() - name.right() - 2, TEXT_HEIGHT);
    }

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
