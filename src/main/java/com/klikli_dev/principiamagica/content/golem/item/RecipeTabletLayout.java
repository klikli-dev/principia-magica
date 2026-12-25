// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.item;

import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;

/**
 * The positions of the Recipe Tablet screen, in pixels from its top left corner. Pure numbers, so the screen, the menu and the layout tests
 * share one set of them.
 * <p>
 * From the top: the two form tabs, Crafting and Machine. The crafting form: the 3x3 grid of cells with the result to its right and the clear button
 * under the result, then the note lines. The machine form, in the same space: the machine cell with its tie, the row of up to nine input cells, the
 * amount row for the selected cell, the output cell, the time limit button, and the note lines. Then the player's inventory, rows of nine slots, the
 * hotbar last.
 */
public final class RecipeTabletLayout {

    public static final int WIDTH = 176;
    public static final int HEIGHT = 226;

    /**
     * The size of a cell, a slot or the result, in pixels.
     */
    public static final int SLOT = 18;

    /**
     * The form tabs: Crafting on the left, Machine on the right, both at the top.
     */
    public static final int TABS_Y = 4;
    public static final int TAB_HEIGHT = 14;
    public static final int TAB_WIDTH = 80;
    public static final int CRAFTING_TAB_X = 8;
    public static final int MACHINE_TAB_X = 88;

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

    /**
     * The machine form: the machine cell at the left of the name, the tie line under the name, the input row, the amount row, the output row with its
     * label, the time limit button, and the note lines.
     */
    public static final int MACHINE_X = 8;
    public static final int MACHINE_Y = 20;
    public static final int NAME_X = 30;
    public static final int NAME_Y = 22;
    public static final int TIE_Y = 31;
    public static final int TIE_BUTTON_X = 158;
    public static final int TIE_BUTTON_Y = 30;
    public static final int TIE_BUTTON_SIZE = 12;

    public static final int INPUT_X = 8;
    public static final int INPUT_Y = 42;
    public static final int INPUTS = MachineRecipe.MAX_INPUTS;

    /**
     * The distance between two input cells. Nine cells of the slot's size would reach past the right inner edge of the frame, so neighbouring cells share
     * their edge: the frame lines of the cells touch, and the row ends inside the margin the other elements keep.
     */
    public static final int INPUT_PITCH = 17;

    public static final int AMOUNT_Y = 62;
    public static final int AMOUNT_BUTTON = 14;
    public static final int MINUS_X = 8;
    public static final int COUNT_X = 24;
    public static final int COUNT_WIDTH = 36;
    public static final int PLUS_X = 62;
    public static final int SELECTED_X = 82;
    public static final int SELECTED_WIDTH = 88;

    public static final int OUTPUT_X = 8;
    public static final int OUTPUT_Y = 82;
    public static final int OUTPUT_TEXT_X = 30;
    public static final int OUTPUT_TEXT_Y = 86;
    public static final int OUTPUT_TEXT_WIDTH = 136;

    public static final int TIME_X = 8;
    public static final int TIME_Y = 102;
    public static final int TIME_WIDTH = 160;
    public static final int TIME_HEIGHT = 14;

    public static final int MACHINE_NOTE_X = 8;
    public static final int MACHINE_NOTE_Y = 120;
    public static final int MACHINE_NOTE_WIDTH = 160;
    public static final int MACHINE_NOTE_LINES = 2;

    public static final int PLAYER_X = 8;
    public static final int PLAYER_COLUMNS = 9;
    public static final int PLAYER_ROWS = 3;
    public static final int MAIN_Y = 146;
    public static final int HOTBAR_Y = 204;

    private RecipeTabletLayout() {
    }

    /**
     * @return the left edge of the machine's input cell at the index, cells in one row
     */
    public static int inputX(int index) {
        return INPUT_X + index * INPUT_PITCH;
    }

    /**
     * @return the left edge of the form tab
     */
    public static int tabX(boolean machine) {
        return machine ? MACHINE_TAB_X : CRAFTING_TAB_X;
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
