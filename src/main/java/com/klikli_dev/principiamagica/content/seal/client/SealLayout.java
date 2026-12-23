// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.klikli_dev.principiamagica.content.golem.menu.GolemMenuLayout;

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

    // --- Screen: the tab rail, the main panel and the player inventory below it

    public static final int RAIL_WIDTH = GolemMenuLayout.RAIL_WIDTH;
    public static final int PANEL_X = RAIL_WIDTH;
    public static final int PANEL_Y = 0;
    /**
     * The panel's width: with the rail, the screen is 316 pixels wide, which fits Minecraft's smallest GUI size of 320 by 240.
     */
    public static final int PANEL_WIDTH = 288;
    public static final int PANEL_HEIGHT = 144;

    public static final int INVENTORY_PANEL_WIDTH = 176;
    public static final int INVENTORY_PANEL_HEIGHT = 90;
    public static final int INVENTORY_PANEL_X = PANEL_X + (PANEL_WIDTH - INVENTORY_PANEL_WIDTH) / 2;
    public static final int INVENTORY_PANEL_Y = PANEL_Y + PANEL_HEIGHT + 6;

    /**
     * The whole screen: the rail and the panel side by side, and the inventory panel below.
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
     * The buttons of a full page's title band, at the right end of the band: Back.
     */
    public static final Box BACK_BUTTON = new Box(CONTENT_WIDTH - 40, 0, 40, BUTTON_HEIGHT);

    /**
     * The area of a full page under its title band: the icon picker and the display chooser. Its inner area is one pad inside.
     */
    public static final Box PAGE = new Box(0, 16, CONTENT_WIDTH, CONTENT_HEIGHT - 16);
    public static final Box PAGE_INNER = new Box(PAD, PAGE.y() + PAD, PAGE.width() - 2 * PAD, PAGE.height() - 2 * PAD);
    public static final int LIST_ROW_HEIGHT = 14;

    // --- The scrolling item grid: the icon picker and the display chooser

    /**
     * The gap between the cells of a scrolling grid and its scrollbar, and the scrollbar's width.
     */
    public static final int SCROLL_GAP = 4;
    public static final int SCROLL_BAR_WIDTH = 4;
    public static final int PICKER_COLUMNS = 11;
    public static final int PICKER_ROWS = 5;
    public static final int PICKER_WIDTH = PICKER_COLUMNS * SLOT + SCROLL_GAP + SCROLL_BAR_WIDTH;
    /**
     * The scrolling grid is centred in the page, with its scrollbar at the right.
     */
    public static final int PICKER_X = PAGE_INNER.x() + (PAGE_INNER.width() - PICKER_WIDTH) / 2;
    public static final int PICKER_Y = PAGE_INNER.y();

    // --- Items: the entry grid and the panel of the selected entry, and the tag list

    /**
     * The Any and Exact toggle, at the right end of the title band.
     */
    public static final Box ITEMS_MODE = new Box(CONTENT_WIDTH - 68, 0, 68, BUTTON_HEIGHT);

    public static final int GRID_COLUMNS = 9;
    public static final int GRID_ROWS = 2;
    public static final int GRID_CAPACITY = GRID_COLUMNS * GRID_ROWS;
    public static final int GRID_WIDTH = GRID_COLUMNS * SLOT;
    public static final int GRID_HEIGHT = GRID_ROWS * SLOT;
    /**
     * The inset of the entry grid, with {@link #PAD} pixels around the slots on all four sides.
     */
    public static final Box GRID_INSET = new Box((CONTENT_WIDTH - GRID_WIDTH - 2 * PAD) / 2, 18, GRID_WIDTH + 2 * PAD, GRID_HEIGHT + 2 * PAD);
    public static final int GRID_X = GRID_INSET.x() + PAD;
    public static final int GRID_Y = GRID_INSET.y() + PAD;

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

    /**
     * The panel of the selected entry, with its inner area one pad inside.
     */
    public static final Box DETAIL = new Box(0, 66, CONTENT_WIDTH, CONTENT_HEIGHT - 66);
    public static final Box DETAIL_INNER = new Box(DETAIL.x() + PAD, DETAIL.y() + PAD, DETAIL.width() - 2 * PAD, DETAIL.height() - 2 * PAD);
    public static final Box DETAIL_ICON = new Box(DETAIL_INNER.x(), DETAIL_INNER.y(), ICON, ICON);
    public static final Box DETAIL_NAME = new Box(DETAIL_INNER.x() + ICON + PAD, DETAIL_INNER.y(),
            DETAIL_INNER.width() - ICON - PAD, TEXT_HEIGHT);
    public static final Box DETAIL_MATCH = new Box(DETAIL_NAME.x(), DETAIL_INNER.y() + TEXT_HEIGHT + 2, DETAIL_NAME.width(), TEXT_HEIGHT);
    /**
     * The actions sit on the bottom pad of the detail panel.
     */
    public static final int ACTION_Y = DETAIL_INNER.bottom() - BUTTON_HEIGHT;
    public static final Box ACTION_MODE = new Box(DETAIL_INNER.x(), ACTION_Y, 56, BUTTON_HEIGHT);
    public static final Box ACTION_TAG = new Box(ACTION_MODE.right() + PAD, ACTION_Y, 56, BUTTON_HEIGHT);
    public static final Box ACTION_ICON = new Box(ACTION_TAG.right() + PAD, ACTION_Y, 56, BUTTON_HEIGHT);
    public static final Box ACTION_REMOVE = new Box(ACTION_ICON.right() + PAD, ACTION_Y, DETAIL_INNER.right() - (ACTION_ICON.right() + PAD), BUTTON_HEIGHT);

    // --- Attributes: the reference panel with the display choice, then the candidate column and the rule column

    public static final Box ATTRIBUTE_MODE = new Box(CONTENT_WIDTH - 80, 0, 80, BUTTON_HEIGHT);

    public static final Box REFERENCE_PANEL = new Box(0, 16, CONTENT_WIDTH, 26);
    public static final Box REFERENCE_SLOT = new Box(2 * PAD, REFERENCE_PANEL.y() + (REFERENCE_PANEL.height() - SLOT) / 2, SLOT, SLOT);
    public static final Box REFERENCE_NAME = new Box(REFERENCE_SLOT.right() + PAD, REFERENCE_PANEL.y() + 3, 136, TEXT_HEIGHT);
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

    // --- The display chooser: the search, the container option, a hint, and the grid of items that pass the rules

    /**
     * The search box at the top of the chooser, under its title band.
     */
    public static final Box CHOOSER_SEARCH = new Box(PAD, PAGE_INNER.y(), CONTENT_WIDTH - 2 * PAD, BUTTON_HEIGHT);
    /**
     * The container option, always offered. It is as tall as an icon, so the icon is not cut.
     */
    public static final Box CHOOSER_OPTION = new Box(PAD, CHOOSER_SEARCH.bottom() + 2, CONTENT_WIDTH - 2 * PAD, ICON);
    /**
     * One line of hint: why nothing can be picked, or that a held seal has no container to show.
     */
    public static final Box CHOOSER_HINT = new Box(PAD, CHOOSER_OPTION.bottom() + 2, CONTENT_WIDTH - 2 * PAD, TEXT_HEIGHT);
    public static final int CHOOSER_ROWS = 3;
    public static final Box CHOOSER_GRID = new Box(PICKER_X, CHOOSER_HINT.bottom() + 2, PICKER_WIDTH, CHOOSER_ROWS * SLOT);

    private SealLayout() {
    }
}
