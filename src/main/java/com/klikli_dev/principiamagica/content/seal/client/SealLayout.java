// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.klikli_dev.principiamagica.content.golem.menu.GolemMenuLayout;

/**
 * The positions of the seal screen, in pure numbers, so the screen and the preview tool draw the same layout.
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
    public static final int PANEL_WIDTH = 252;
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

    // --- Contents: the showcase inset and the hint under it

    public static final Box SHOWCASE = new Box(0, 16, CONTENT_WIDTH, 48);
    public static final int SHOWCASE_ICON_GAP = 8;
    public static final int SHOWCASE_ICON_Y = SHOWCASE.y() + (SHOWCASE.height() - ICON) / 2;
    public static final int SHOWCASE_FIRST_ICON_X = (CONTENT_WIDTH - (2 * ICON + SHOWCASE_ICON_GAP)) / 2;
    public static final int SHOWCASE_SECOND_ICON_X = SHOWCASE_FIRST_ICON_X + ICON + SHOWCASE_ICON_GAP;
    public static final Box MORE_LABEL = new Box(SHOWCASE_SECOND_ICON_X + ICON + PAD, SHOWCASE_ICON_Y + 3,
            SHOWCASE.right() - PAD - (SHOWCASE_SECOND_ICON_X + ICON + PAD), TEXT_HEIGHT);
    public static final Box CONTENTS_HINT = new Box(PAD, 70, CONTENT_WIDTH - 2 * PAD, 48);

    // --- Items: the entry grid and the panel of the selected entry, and the full pages of the tag list and icon picker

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

    /**
     * The area of a full page under its title band: the tag list, or the icon grid. Its inner area is one pad inside.
     */
    public static final Box PAGE = new Box(0, 16, CONTENT_WIDTH, CONTENT_HEIGHT - 16);
    public static final Box PAGE_INNER = new Box(PAD, PAGE.y() + PAD, PAGE.width() - 2 * PAD, PAGE.height() - 2 * PAD);
    public static final int LIST_ROW_HEIGHT = 14;

    public static final int PICKER_COLUMNS = 12;
    public static final int PICKER_ROWS = 5;
    public static final int PICKER_CAPACITY = PICKER_COLUMNS * PICKER_ROWS;
    public static final int PICKER_WIDTH = PICKER_COLUMNS * SLOT;
    public static final int PICKER_X = PAGE_INNER.x() + (PAGE_INNER.width() - PICKER_WIDTH) / 2;
    public static final int PICKER_Y = PAGE_INNER.y();

    /**
     * The buttons of a full page's title band, at the right end of the band, from the right: Back, then Down and Up for a grid.
     */
    public static final Box BACK_BUTTON = new Box(CONTENT_WIDTH - 40, 0, 40, BUTTON_HEIGHT);
    public static final Box DOWN_BUTTON = new Box(BACK_BUTTON.x() - PAD - 34, 0, 34, BUTTON_HEIGHT);
    public static final Box UP_BUTTON = new Box(DOWN_BUTTON.x() - PAD - 34, 0, 34, BUTTON_HEIGHT);

    // --- Attributes: the reference panel, then the candidate column and the rule column

    public static final Box ATTRIBUTE_MODE = new Box(CONTENT_WIDTH - 80, 0, 80, BUTTON_HEIGHT);

    public static final Box REFERENCE_PANEL = new Box(0, 16, CONTENT_WIDTH, 30);
    public static final Box REFERENCE_SLOT = new Box(2 * PAD, REFERENCE_PANEL.y() + (REFERENCE_PANEL.height() - SLOT) / 2, SLOT, SLOT);
    public static final Box REFERENCE_NAME = new Box(REFERENCE_SLOT.right() + PAD, REFERENCE_PANEL.y() + (REFERENCE_PANEL.height() - TEXT_HEIGHT) / 2,
            130, TEXT_HEIGHT);
    public static final Box REFERENCE_COUNT = new Box(REFERENCE_NAME.right() + PAD, REFERENCE_NAME.y(),
            CONTENT_WIDTH - PAD - (REFERENCE_NAME.right() + PAD), TEXT_HEIGHT);

    public static final int COLUMN_GAP = 4;
    public static final int COLUMN_Y = 50;
    public static final Box CANDIDATE_PANEL = new Box(0, COLUMN_Y, 100, CONTENT_HEIGHT - COLUMN_Y);
    public static final Box CANDIDATE_LIST = new Box(CANDIDATE_PANEL.x() + PAD, CANDIDATE_PANEL.y() + PAD,
            CANDIDATE_PANEL.width() - 2 * PAD, 48);
    public static final Box CANDIDATE_ADD = new Box(CANDIDATE_PANEL.x() + PAD, CANDIDATE_PANEL.bottom() - PAD - BUTTON_HEIGHT, 44, BUTTON_HEIGHT);
    public static final Box CANDIDATE_NOT = new Box(CANDIDATE_ADD.right() + PAD, CANDIDATE_ADD.y(), 44, BUTTON_HEIGHT);
    public static final int CANDIDATE_ROW_HEIGHT = 12;

    public static final Box RULE_PANEL = new Box(CANDIDATE_PANEL.right() + COLUMN_GAP, COLUMN_Y,
            CONTENT_WIDTH - CANDIDATE_PANEL.right() - COLUMN_GAP, CONTENT_HEIGHT - COLUMN_Y);
    public static final int RULE_ROWS = 4;
    public static final int RULE_ROW_STEP = 12;
    public static final int RULE_ROW_HEIGHT = 11;
    public static final int RULE_X = RULE_PANEL.x() + PAD;
    public static final int RULE_LABEL_WIDTH = 64;
    public static final int RULE_INVERT_X = RULE_X + RULE_LABEL_WIDTH + 2;
    public static final int RULE_INVERT_WIDTH = 34;
    public static final int RULE_REMOVE_X = RULE_INVERT_X + RULE_INVERT_WIDTH + 2;
    public static final int RULE_REMOVE_WIDTH = RULE_PANEL.right() - PAD - RULE_REMOVE_X;
    public static final int RULE_Y = RULE_PANEL.y() + PAD;
    public static final Box RULE_UP = new Box(RULE_X, RULE_PANEL.bottom() - PAD - BUTTON_HEIGHT, 54, BUTTON_HEIGHT);
    public static final Box RULE_DOWN = new Box(RULE_UP.right() + PAD, RULE_UP.y(), RULE_PANEL.right() - PAD - (RULE_UP.right() + PAD), BUTTON_HEIGHT);

    private SealLayout() {
    }

    /**
     * @return the y of the rule row at the index within the visible rows
     */
    public static int ruleRowY(int visibleIndex) {
        return RULE_Y + visibleIndex * RULE_ROW_STEP;
    }

    /**
     * @return the x of the entry cell at the index of the entry grid, in content coordinates
     */
    public static int gridCellX(int index) {
        return GRID_X + (index % GRID_COLUMNS) * SLOT;
    }

    /**
     * @return the y of the entry cell at the index of the entry grid, in content coordinates
     */
    public static int gridCellY(int index) {
        return GRID_Y + (index / GRID_COLUMNS) * SLOT;
    }

    /**
     * @return the x of the icon cell at the visible index of the icon picker, in content coordinates
     */
    public static int pickerCellX(int index) {
        return PICKER_X + (index % PICKER_COLUMNS) * SLOT;
    }

    /**
     * @return the y of the icon cell at the visible index of the icon picker, in content coordinates
     */
    public static int pickerCellY(int index) {
        return PICKER_Y + (index / PICKER_COLUMNS) * SLOT;
    }
}
