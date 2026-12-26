// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

/**
 * The positions of the seal screen, in pure numbers, so the screen and the layout tests use the same layout.
 * <p>
 * The seal screen uses the golem's look with a larger panel. The panel's bevel sits inside its sprite border: 8 pixels from the left, top and right
 * edges and 6 from the bottom. The inner area is what remains inside the bevel, and {@link #CONTENT} is the inner area with {@link #PAD} pixels
 * on every side. Every part of a page sits inside the content area, and every box that holds other parts keeps {@link #PAD} pixels to its own edge.
 * <p>
 * Coordinates of a page are relative to the content area's top left corner, unless a name says it is absolute. The screen and its menu use the
 * absolute positions of the player's inventory, which the seal's menu takes from here.
 */
public final class SealLayout {

    /**
     * A rectangle in content coordinates.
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

        public boolean overlaps(Box other) {
            return this.x < other.right() && other.x < this.right() && this.y < other.bottom() && other.y < this.bottom();
        }

        public boolean contains(Box other) {
            return other.x >= this.x && other.y >= this.y && other.right() <= this.right() && other.bottom() <= this.bottom();
        }
    }

    // --- Screen: the main panel, centred, and the player inventory below it, centred too

    public static final int PANEL_X = 0;
    public static final int PANEL_Y = 0;
    /**
     * The panel's width: the screen is as wide as the panel, which fits Minecraft's smallest GUI size of 320 by 240.
     */
    public static final int PANEL_WIDTH = 288;
    public static final int PANEL_HEIGHT = 144;

    public static final int INVENTORY_PANEL_WIDTH = 176;
    public static final int INVENTORY_PANEL_HEIGHT = 90;
    public static final int INVENTORY_PANEL_X = PANEL_X + (PANEL_WIDTH - INVENTORY_PANEL_WIDTH) / 2;
    public static final int INVENTORY_PANEL_Y = PANEL_Y + PANEL_HEIGHT + 6;

    /**
     * The whole screen: the panel, and the inventory panel below it.
     */
    public static final int WIDTH = PANEL_X + PANEL_WIDTH;
    public static final int HEIGHT = INVENTORY_PANEL_Y + INVENTORY_PANEL_HEIGHT;

    public static final int PLAYER_COLUMNS = 9;
    public static final int PLAYER_MAIN_ROWS = 3;
    /**
     * Vanilla's 7 pixel padding of the inventory panel: the first items sit at 8.
     */
    public static final int PLAYER_INVENTORY_X = INVENTORY_PANEL_X + 8;
    public static final int PLAYER_MAIN_Y = INVENTORY_PANEL_Y + 8;

    // --- Frame and padding

    public static final int SLOT = 18;
    public static final int ICON = 16;
    public static final int PLAYER_HOTBAR_Y = PLAYER_MAIN_Y + PLAYER_MAIN_ROWS * SLOT + 4;
    /**
     * The padding between the inner edge of the panel and the content, and between a box and the parts it holds.
     */
    public static final int PAD = 4;
    public static final int INNER_LEFT = 8;
    public static final int INNER_TOP = 8;
    public static final int INNER_RIGHT = 8;
    public static final int INNER_BOTTOM = 6;
    public static final int BUTTON_HEIGHT = 12;
    public static final int TEXT_HEIGHT = 9;
    public static final int TITLE_TEXT_Y = 2;

    public static final Box CONTENT = new Box(INNER_LEFT + PAD, INNER_TOP + PAD,
            PANEL_WIDTH - INNER_LEFT - INNER_RIGHT - 2 * PAD, PANEL_HEIGHT - INNER_TOP - INNER_BOTTOM - 2 * PAD);
    public static final int CONTENT_WIDTH = CONTENT.width();
    public static final int CONTENT_HEIGHT = CONTENT.height();

    /**
     * The title band at the top of every page. Its buttons, if any, share the band's row.
     */
    public static final Box TITLE_BAND = new Box(0, 0, CONTENT_WIDTH, BUTTON_HEIGHT);
    public static final int TITLE_WIDTH = 140;
    /**
     * The Items page's info icon at the right end of the title band, which explains keeping items in stock. The page's title stops a pad before it.
     */
    public static final int INFO_SIZE = 12;
    public static final Box INFO_ICON = new Box(CONTENT_WIDTH - INFO_SIZE, (BUTTON_HEIGHT - INFO_SIZE) / 2, INFO_SIZE, INFO_SIZE);
    public static final int ITEMS_TITLE_WIDTH = INFO_ICON.x() - PAD;

    /**
     * The buttons of a full page's title band, at the right end of the band: Back.
     */
    public static final Box BACK_BUTTON = new Box(CONTENT_WIDTH - 40, 0, 40, BUTTON_HEIGHT);

    /**
     * The area of a full page under its title band: the display chooser. Its inner area is one pad inside.
     */
    public static final Box PAGE = new Box(0, 16, CONTENT_WIDTH, CONTENT_HEIGHT - 16);
    public static final Box PAGE_INNER = new Box(PAD, PAGE.y() + PAD, PAGE.width() - 2 * PAD, PAGE.height() - 2 * PAD);
    // --- The scrolling item grid of the display chooser

    /**
     * The gap between the cells of a scrolling grid and its scrollbar, and the scrollbar's width.
     */
    public static final int SCROLL_GAP = 4;
    public static final int SCROLL_BAR_WIDTH = 4;
    public static final int PICKER_COLUMNS = 11;
    public static final int PICKER_WIDTH = PICKER_COLUMNS * SLOT + SCROLL_GAP + SCROLL_BAR_WIDTH;
    /**
     * The scrolling grid is centred in the page, with its scrollbar at the right.
     */
    public static final int PICKER_X = PAGE_INNER.x() + (PAGE_INNER.width() - PICKER_WIDTH) / 2;

    // --- Items: the entry grid and the two switches of the library's list filter: one centred column, as wide as the grid's inset.

    public static final int GRID_COLUMNS = 9;
    public static final int GRID_ROWS = 2;
    public static final int GRID_CAPACITY = GRID_COLUMNS * GRID_ROWS;
    public static final int GRID_WIDTH = GRID_COLUMNS * SLOT;
    public static final int GRID_HEIGHT = GRID_ROWS * SLOT;

    /**
     * The padding of the options inset, and the height of a row of it: one switch row each, the golem's list rows.
     */
    public static final int OPTION_PAD = 2;
    public static final int OPTION_ROW_HEIGHT = 16;
    /**
     * The height of the options inset: two rows, with {@link #OPTION_PAD} pixels of padding around them.
     */
    public static final int OPTIONS_HEIGHT = 2 * OPTION_ROW_HEIGHT + 2 * OPTION_PAD;
    /**
     * The gap between the grid's inset and the options' inset.
     */
    public static final int ITEMS_GAP = 4;

    /**
     * The free area of the Items page: from under the title band to the content's bottom.
     */
    public static final int ITEMS_TOP = TITLE_BAND.bottom() + PAD;
    /**
     * The height of the group of grid inset, gap, options inset, gap and keep-in-stock row, which is centred in the free area: 100 pixels, so the
     * grid sits at 19, the options at 67 and the stock row at 107 in a content of 122 pixels. The row is kept on every page, so the group does not
     * move when an entry is selected.
     */
    public static final int ITEMS_GROUP_HEIGHT = (GRID_HEIGHT + 2 * PAD) + ITEMS_GAP + OPTIONS_HEIGHT + ITEMS_GAP + BUTTON_HEIGHT;
    public static final int ITEMS_GROUP_TOP = ITEMS_TOP + (CONTENT_HEIGHT - ITEMS_TOP - ITEMS_GROUP_HEIGHT) / 2;

    /**
     * The inset of the entry grid, with {@link #PAD} pixels around the slots on all four sides. It is centred in the free area of the page.
     */
    public static final Box GRID_INSET = new Box((CONTENT_WIDTH - GRID_WIDTH - 2 * PAD) / 2, ITEMS_GROUP_TOP, GRID_WIDTH + 2 * PAD, GRID_HEIGHT + 2 * PAD);
    public static final int GRID_X = GRID_INSET.x() + PAD;
    public static final int GRID_Y = GRID_INSET.y() + PAD;

    /**
     * The inset of the two switches, under the grid, as wide as the grid's inset.
     */
    public static final Box OPTIONS_INSET = new Box(GRID_INSET.x(), GRID_INSET.bottom() + ITEMS_GAP, GRID_INSET.width(), OPTIONS_HEIGHT);
    /**
     * The rows of the switches, inside the inset.
     */
    public static final Box OPTIONS_LIST = new Box(OPTIONS_INSET.x() + OPTION_PAD, OPTIONS_INSET.y() + OPTION_PAD, OPTIONS_INSET.width() - 2 * OPTION_PAD,
            2 * OPTION_ROW_HEIGHT);

    /**
     * The keep-in-stock row under the switches, for the entry a right click selects on an allow list: its label, the amount field and the Clear
     * button at the row's right end. With no entry selected, the row is empty. It is a gap under the switches.
     */
    public static final Box STOCK_ROW = new Box(0, OPTIONS_INSET.bottom() + ITEMS_GAP, CONTENT_WIDTH, BUTTON_HEIGHT);
    public static final Box STOCK_CLEAR = new Box(CONTENT_WIDTH - 44, STOCK_ROW.y(), 44, BUTTON_HEIGHT);
    public static final Box STOCK_FIELD = new Box(STOCK_CLEAR.x() - PAD - 40, STOCK_ROW.y(), 40, BUTTON_HEIGHT);
    public static final Box STOCK_LABEL = new Box(0, STOCK_ROW.y(), STOCK_FIELD.x() - PAD, BUTTON_HEIGHT);

    /**
     * @return the content-relative x of the entry grid's slot with the index, which fills the grid row by row
     */
    public static int gridCellX(int index) {
        return GRID_X + (index % GRID_COLUMNS) * SLOT;
    }

    /**
     * @return the content-relative y of the entry grid's slot with the index, which fills the grid row by row
     */
    public static int gridCellY(int index) {
        return GRID_Y + (index / GRID_COLUMNS) * SLOT;
    }

    // --- Attributes: the reference panel with the display choice, then the candidate column and the rule column

    public static final Box ATTRIBUTE_MODE = new Box(CONTENT_WIDTH - 80, 0, 80, BUTTON_HEIGHT);

    public static final Box REFERENCE_PANEL = new Box(0, 16, CONTENT_WIDTH, 26);
    public static final Box REFERENCE_SLOT = new Box(2 * PAD, REFERENCE_PANEL.y() + (REFERENCE_PANEL.height() - SLOT) / 2, SLOT, SLOT);
    public static final Box REFERENCE_NAME = new Box(REFERENCE_SLOT.right() + PAD, REFERENCE_PANEL.y() + 3, 108, TEXT_HEIGHT);
    public static final Box REFERENCE_COUNT = new Box(REFERENCE_NAME.x(), REFERENCE_PANEL.y() + 14, REFERENCE_NAME.width(), TEXT_HEIGHT);
    /**
     * The display choice: the item or the container the seal shows, a button at the right of the reference panel. Its height fits the icon.
     */
    public static final Box DISPLAY_CHOICE = new Box(REFERENCE_NAME.right() + PAD * 2, REFERENCE_PANEL.y() + 2,
            CONTENT_WIDTH - PAD - (REFERENCE_NAME.right() + PAD * 2), REFERENCE_PANEL.height() - 4);

    /**
     * The two columns below the reference panel. Both end with a row of buttons on the bottom pad.
     */
    public static final int COLUMN_GAP = 4;
    public static final int COLUMN_Y = REFERENCE_PANEL.bottom() + PAD;
    public static final Box CANDIDATE_PANEL = new Box(0, COLUMN_Y, 120, CONTENT_HEIGHT - COLUMN_Y);
    public static final Box CANDIDATE_LIST = new Box(CANDIDATE_PANEL.x() + PAD, CANDIDATE_PANEL.y() + PAD,
            CANDIDATE_PANEL.width() - 2 * PAD, 52);
    public static final Box CANDIDATE_ADD = new Box(CANDIDATE_PANEL.x() + PAD, CANDIDATE_PANEL.bottom() - PAD - BUTTON_HEIGHT, 44, BUTTON_HEIGHT);
    public static final Box CANDIDATE_NOT = new Box(CANDIDATE_ADD.right() + PAD, CANDIDATE_ADD.y(), 44, BUTTON_HEIGHT);
    public static final int CANDIDATE_ROW_HEIGHT = 12;

    public static final Box RULE_PANEL = new Box(CANDIDATE_PANEL.right() + COLUMN_GAP, COLUMN_Y,
            CONTENT_WIDTH - CANDIDATE_PANEL.right() - COLUMN_GAP, CONTENT_HEIGHT - COLUMN_Y);
    /**
     * The rule list scrolls with the wheel and its scrollbar. Below it, the selected rule's Is or Is not and Remove share one row, and Remove all
     * clears every rule on the row under them.
     */
    public static final Box RULE_LIST = new Box(RULE_PANEL.x() + PAD, RULE_PANEL.y() + PAD, RULE_PANEL.width() - 2 * PAD, 36);
    public static final int RULE_ROW_HEIGHT = 12;
    public static final Box RULE_INVERT = new Box(RULE_PANEL.x() + PAD, RULE_LIST.bottom() + PAD, 66, BUTTON_HEIGHT);
    public static final Box RULE_REMOVE = new Box(RULE_INVERT.right() + PAD, RULE_INVERT.y(), RULE_PANEL.right() - PAD - (RULE_INVERT.right() + PAD),
            BUTTON_HEIGHT);
    public static final Box RULE_CLEAR = new Box(RULE_PANEL.x() + PAD, RULE_INVERT.bottom() + PAD, RULE_PANEL.width() - 2 * PAD, BUTTON_HEIGHT);

    // --- The display chooser: the search, then the grid of items that pass the rules

    /**
     * The search box at the top of the chooser, under its title band.
     */
    public static final Box CHOOSER_SEARCH = new Box(PAD, PAGE_INNER.y(), CONTENT_WIDTH - 2 * PAD, BUTTON_HEIGHT);
    /**
     * The rows the chooser's grid shows. The grid sits a pad under the search box.
     */
    public static final int CHOOSER_ROWS = 4;
    public static final Box CHOOSER_GRID = new Box(PICKER_X, CHOOSER_SEARCH.bottom() + PAD, PICKER_WIDTH, CHOOSER_ROWS * SLOT);

    private SealLayout() {
    }
}
