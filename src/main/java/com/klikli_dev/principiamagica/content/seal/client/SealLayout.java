// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

/**
 * The positions of the seal screen's parts, in the coordinates of the content area of the main panel: 204 by 126 pixels, inside the golem
 * screen's panel. Pure numbers, so the screen and the preview tool draw the same layout, and a test checks that no two parts overlap and
 * that every panel keeps the same padding on all sides.
 * <p>
 * Every panel is a separate box. A slot grid sits in an inset with {@link #PAD} pixels on each side. The player inventory is not here: it is
 * the golem screen's own inventory panel.
 */
public final class SealLayout {

    public static final int CONTENT_WIDTH = 204;
    public static final int CONTENT_HEIGHT = 126;
    /**
     * The padding between a panel's edge and its content, on every side.
     */
    public static final int PAD = 4;
    public static final int SLOT = 18;
    public static final int ICON = 16;
    public static final int BUTTON_HEIGHT = 12;
    public static final int TITLE_HEIGHT = 10;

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

    private SealLayout() {
    }

    /**
     * The whole content area.
     */
    public static final Box CONTENT = new Box(0, 0, CONTENT_WIDTH, CONTENT_HEIGHT);

    // --- Title row, shared by the pages

    public static final Box TITLE = new Box(0, 4, CONTENT_WIDTH, TITLE_HEIGHT);

    // --- Contents: the showcase inset and the hint under it

    /**
     * The inset that holds the two icons of the seal's display. Its icons are centred, with equal padding above and below.
     */
    public static final Box SHOWCASE = new Box(0, 15, CONTENT_WIDTH, 44);
    public static final int SHOWCASE_ICON_GAP = 8;
    public static final int SHOWCASE_ICON_Y = SHOWCASE.y() + (SHOWCASE.height() - ICON) / 2;
    public static final int SHOWCASE_FIRST_ICON_X = (CONTENT_WIDTH - (2 * ICON + SHOWCASE_ICON_GAP)) / 2;
    public static final int SHOWCASE_SECOND_ICON_X = SHOWCASE_FIRST_ICON_X + ICON + SHOWCASE_ICON_GAP;
    public static final Box CONTENTS_HINT = new Box(PAD, 64, CONTENT_WIDTH - 2 * PAD, 56);

    // --- Items: the entry grid, then the detail panel of the selected entry

    public static final int GRID_COLUMNS = 9;
    public static final int GRID_ROWS = 2;
    public static final int GRID_CAPACITY = GRID_COLUMNS * GRID_ROWS;
    public static final int GRID_WIDTH = GRID_COLUMNS * SLOT;
    public static final int GRID_HEIGHT = GRID_ROWS * SLOT;
    /**
     * The inset of the entry grid: {@link #PAD} pixels around the slots on all four sides.
     */
    public static final Box GRID_INSET = new Box((CONTENT_WIDTH - GRID_WIDTH - 2 * PAD) / 2, 16, GRID_WIDTH + 2 * PAD, GRID_HEIGHT + 2 * PAD);
    public static final int GRID_X = GRID_INSET.x() + PAD;
    public static final int GRID_Y = GRID_INSET.y() + PAD;

    public static final Box DETAIL = new Box(0, 63, CONTENT_WIDTH, CONTENT_HEIGHT - 63);
    /**
     * The left column of the detail panel: the icon and name of the selected entry, and its actions.
     */
    public static final Box DETAIL_LEFT = new Box(PAD, DETAIL.y() + PAD, 96, DETAIL.height() - 2 * PAD);
    public static final int DETAIL_ICON_X = DETAIL_LEFT.x();
    public static final int DETAIL_ICON_Y = DETAIL_LEFT.y();
    public static final Box DETAIL_LABEL = new Box(DETAIL_LEFT.x() + ICON + PAD, DETAIL_LEFT.y(), DETAIL_LEFT.width() - ICON - PAD, ICON);
    public static final int DETAIL_ROW_1 = DETAIL.y() + 21;
    public static final int DETAIL_ROW_2 = DETAIL.y() + 34;
    public static final int DETAIL_ROW_3 = DETAIL.y() + 47;
    public static final Box MODE_BUTTON = new Box(DETAIL_LEFT.x(), DETAIL_ROW_1, 52, BUTTON_HEIGHT);
    public static final Box REMOVE_BUTTON = new Box(DETAIL_LEFT.x() + 56, DETAIL_ROW_1, 40, BUTTON_HEIGHT);
    public static final Box CHOOSE_TAG_BUTTON = new Box(DETAIL_LEFT.x(), DETAIL_ROW_2, 96, BUTTON_HEIGHT);
    public static final Box CHOOSE_ICON_BUTTON = new Box(DETAIL_LEFT.x(), DETAIL_ROW_3, 96, BUTTON_HEIGHT);

    /**
     * The right column of the detail panel: the tag chooser or the icon picker, or a hint when neither is open.
     */
    public static final Box DETAIL_RIGHT = new Box(102, DETAIL.y() + PAD, CONTENT_WIDTH - 102 - PAD, DETAIL.height() - 2 * PAD);
    public static final Box TAG_LIST = new Box(DETAIL_RIGHT.x(), DETAIL_RIGHT.y(), DETAIL_RIGHT.width(), 40);
    public static final int PICKER_COLUMNS = 5;
    public static final int PICKER_ROWS = 2;
    public static final int PICKER_CAPACITY = PICKER_COLUMNS * PICKER_ROWS;
    public static final int PICKER_X = DETAIL_RIGHT.x() + (DETAIL_RIGHT.width() - PICKER_COLUMNS * SLOT) / 2;
    public static final int PICKER_Y = DETAIL_RIGHT.y();
    public static final int NAV_Y = DETAIL_RIGHT.bottom() - BUTTON_HEIGHT;
    public static final int NAV_BUTTON_WIDTH = (DETAIL_RIGHT.width() - 2 * PAD) / 3;
    /**
     * Back, previous and next share the bottom row of the right column, one third each.
     */
    public static final Box NAV_PREVIOUS = new Box(DETAIL_RIGHT.x(), NAV_Y, NAV_BUTTON_WIDTH, BUTTON_HEIGHT);
    public static final Box NAV_NEXT = new Box(DETAIL_RIGHT.x() + NAV_BUTTON_WIDTH + PAD / 2, NAV_Y, NAV_BUTTON_WIDTH, BUTTON_HEIGHT);
    public static final Box NAV_BACK = new Box(DETAIL_RIGHT.x() + 2 * (NAV_BUTTON_WIDTH + PAD / 2), NAV_Y, NAV_BUTTON_WIDTH, BUTTON_HEIGHT);
    public static final Box DETAIL_HINT = new Box(DETAIL_RIGHT.x(), DETAIL_RIGHT.y(), DETAIL_RIGHT.width(), DETAIL_RIGHT.height());

    // --- Attributes: the reference panel, the candidate list and the rule list

    public static final Box REFERENCE_PANEL = new Box(0, 15, CONTENT_WIDTH, 30);
    public static final Box REFERENCE_SLOT = new Box(PAD + 2, REFERENCE_PANEL.y() + (REFERENCE_PANEL.height() - SLOT) / 2, SLOT, SLOT);
    public static final Box MODE_ATTRIBUTE = new Box(REFERENCE_SLOT.right() + PAD + 2, REFERENCE_PANEL.y() + 8, 110, 14);
    public static final Box SUMMARY = new Box(CONTENT_WIDTH - PAD - 2 - 42, REFERENCE_PANEL.y() + 7, 42, 16);

    public static final Box CANDIDATE_PANEL = new Box(0, 48, 100, 78);
    public static final Box CANDIDATE_LIST = new Box(CANDIDATE_PANEL.x() + PAD, CANDIDATE_PANEL.y() + PAD, CANDIDATE_PANEL.width() - 2 * PAD, 54);
    public static final Box ADD_BUTTON = new Box(CANDIDATE_PANEL.x() + PAD, CANDIDATE_PANEL.bottom() - PAD - BUTTON_HEIGHT, 44, BUTTON_HEIGHT);
    public static final Box ADD_INVERTED_BUTTON = new Box(ADD_BUTTON.right() + PAD, ADD_BUTTON.y(), 44, BUTTON_HEIGHT);

    public static final Box RULE_PANEL = new Box(104, 48, 100, 78);
    public static final int RULE_ROWS = 4;
    public static final int RULE_ROW_STEP = 14;
    public static final int RULE_X = RULE_PANEL.x() + PAD;
    public static final int RULE_LABEL_WIDTH = 52;
    public static final int RULE_INVERT_X = RULE_X + RULE_LABEL_WIDTH + 2;
    public static final int RULE_INVERT_WIDTH = 20;
    public static final int RULE_SMALL_WIDTH = 16;
    public static final int RULE_REMOVE_X = RULE_PANEL.right() - PAD - RULE_SMALL_WIDTH;
    public static final int RULE_Y = RULE_PANEL.y() + PAD;
    public static final int RULE_SCROLL_Y = RULE_PANEL.bottom() - PAD - BUTTON_HEIGHT;
    public static final Box RULE_UP = new Box(RULE_X, RULE_SCROLL_Y, 40, BUTTON_HEIGHT);
    public static final Box RULE_DOWN = new Box(RULE_UP.right() + 4, RULE_SCROLL_Y, 40, BUTTON_HEIGHT);

    /**
     * @return the y of the rule row at the index within the visible rows
     */
    public static int ruleRowY(int visibleIndex) {
        return RULE_Y + visibleIndex * RULE_ROW_STEP;
    }

    /**
     * @return the x of the item cell at the index of the entry grid
     */
    public static int gridCellX(int index) {
        return GRID_X + (index % GRID_COLUMNS) * SLOT;
    }

    /**
     * @return the y of the item cell at the index of the entry grid
     */
    public static int gridCellY(int index) {
        return GRID_Y + (index / GRID_COLUMNS) * SLOT;
    }

    /**
     * @return the x of the picker cell at the index of the icon picker
     */
    public static int pickerCellX(int index) {
        return PICKER_X + (index % PICKER_COLUMNS) * SLOT;
    }

    /**
     * @return the y of the picker cell at the index of the icon picker
     */
    public static int pickerCellY(int index) {
        return PICKER_Y + (index / PICKER_COLUMNS) * SLOT;
    }
}
