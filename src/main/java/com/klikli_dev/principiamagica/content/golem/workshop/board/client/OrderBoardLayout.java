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
    public static final int PANEL_HEIGHT = 144;
    public static final int WIDTH = PANEL_X + PANEL_WIDTH;
    public static final int HEIGHT = PANEL_HEIGHT;

    /**
     * The panel's inner margin, and the content area inside it.
     */
    public static final int PAD = 8;
    public static final Box CONTENT = new Box(PAD, PAD, PANEL_WIDTH - 2 * PAD, PANEL_HEIGHT - 2 * PAD);

    public static final int SLOT = 18;
    public static final int ROW_HEIGHT = 16;
    public static final int BUTTON_HEIGHT = 14;
    public static final int TEXT_HEIGHT = 9;
    /**
     * The search field, across the top of the content area, which the craft page and the list pages use.
     */
    public static final Box SEARCH = new Box(0, 0, CONTENT.width(), BUTTON_HEIGHT);

    /**
     * The craft grid: eight columns of slots, the rows scroll.
     */
    public static final int GRID_COLUMNS = 8;
    public static final int GRID_ROWS = 5;
    public static final Box GRID = new Box(0, 20, GRID_COLUMNS * SLOT + 4, GRID_ROWS * SLOT + 4);

    /**
     * The order panel beside the grid: the item's name, the amount, the stock, and the order button.
     */
    public static final Box ORDER_PANEL = new Box(GRID.right() + 6, 20, CONTENT.width() - GRID.right() - 6, GRID.height());

    /**
     * The rows of the lists: the orders and the standing orders.
     */
    public static final int LIST_ROWS = 6;
    public static final Box LIST = new Box(0, 20, CONTENT.width(), LIST_ROWS * ROW_HEIGHT);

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
