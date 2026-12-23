// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.item;

/**
 * The positions of the Recipe Tablet screen, in pixels from its top left corner. Pure numbers, so the screen, the menu and the layout tests
 * share one set of them.
 * <p>
 * From the top: the title, the 3x3 grid of cells with the result to its right and the clear button under the result, the note lines, then the
 * player's inventory, rows of nine slots, the hotbar last.
 */
public final class RecipeTabletLayout {

    public static final int WIDTH = 176;
    public static final int HEIGHT = 202;

    /**
     * The size of a cell, a slot or the result, in pixels.
     */
    public static final int SLOT = 18;

    public static final int TITLE_Y = 6;

    public static final int GRID_X = 30;
    public static final int GRID_Y = 20;
    public static final int GRID_SIZE = 3;
    public static final int CELLS = GRID_SIZE * GRID_SIZE;

    public static final int ARROW_X = 96;
    public static final int RESULT_X = 116;
    public static final int RESULT_Y = 38;

    public static final int CLEAR_X = 104;
    public static final int CLEAR_Y = 62;
    public static final int CLEAR_WIDTH = 60;
    public static final int CLEAR_HEIGHT = 18;

    public static final int NOTE_X = 8;
    public static final int NOTE_Y = 84;
    public static final int NOTE_WIDTH = 160;
    public static final int NOTE_LINES = 3;
    public static final int LINE_HEIGHT = 9;

    public static final int PLAYER_X = 8;
    public static final int PLAYER_COLUMNS = 9;
    public static final int PLAYER_ROWS = 3;
    public static final int MAIN_Y = 126;
    public static final int HOTBAR_Y = 184;

    private RecipeTabletLayout() {
    }

    /**
     * @return the left edge of the cell at the index, cells in row order
     */
    public static int cellX(int index) {
        return GRID_X + (index % GRID_SIZE) * SLOT;
    }

    /**
     * @return the top edge of the cell at the index, cells in row order
     */
    public static int cellY(int index) {
        return GRID_Y + (index / GRID_SIZE) * SLOT;
    }

    /**
     * @return the left edge of the player's inventory column
     */
    public static int playerX(int column) {
        return PLAYER_X + column * SLOT;
    }

    /**
     * @return the top edge of the player's inventory row
     */
    public static int mainY(int row) {
        return MAIN_Y + row * SLOT;
    }
}
