// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.principiamagica.content.golem.menu.GolemMenuLayout;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The order board screen's layout, as plain numbers: no client classes, so the layout can be tested on the server.
 * Panel 212 x 170 (golem panel width), tab rail unchanged. Content box is (12, 9, 188, 152).
 * Every page has header (0,0,188,17), body from y 20, status line (0,143,188,9), 3 px between zones and insets.
 */
public final class OrderBoardLayout {

    /**
     * A box in content-relative coordinates.
     */
    /**
     * @return true if the other box lies inside this one, its edges included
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
    public static final int PANEL_WIDTH = 212;
    public static final int PANEL_HEIGHT = 170;
    public static final int WIDTH = PANEL_X + PANEL_WIDTH;
    public static final int HEIGHT = PANEL_HEIGHT;

    public static final Box CONTENT = new Box(12, 9, 188, 152);

    public static final int SLOT = 18;
    public static final int ROW_HEIGHT = SLOT;
    public static final int ICON_BUTTON = 16;
    public static final int BUTTON_HEIGHT = 14;
    public static final int TEXT_HEIGHT = 9;
    public static final int INSET_PAD = 2;
    public static final int SCROLL_WIDTH = 6;
    public static final int SCROLL_GAP = 2;
    public static final int SWITCH_WIDTH = 62;
    public static final int SWITCH_HEIGHT = 16;

    // Header zones
    public static final Box HEADER = new Box(0, 0, CONTENT.width(), 17);
    public static final Box HEADER_BACK = new Box(0, 0, ICON_BUTTON, ICON_BUTTON);
    public static final Box HEADER_CARTOUCHE = new Box(19, 0, 169, 17);

    // Status line at the foot of the content area.
    public static final Box STATUS = new Box(0, 143, CONTENT.width(), TEXT_HEIGHT);

    // Craft tab: search inside cartouche, 10x3 grid inside inset, lower area (0, 81, 188, 60).
    public static final Box SEARCH_CARTOUCHE = HEADER;
    public static final Box SEARCH = new Box(6, 5, 176, TEXT_HEIGHT);
    public static final int GRID_COLUMNS = 10;
    public static final int GRID_ROWS = 3;
    public static final Box GRID = new Box(0, 20, CONTENT.width(), GRID_ROWS * SLOT + 2 * INSET_PAD);
    /**
     * The bar sits at x=182..188 inside the grid inset (0px right pad instead of 2px) because 2 + 10*18 + 6 = 188 exactly.
     */
    public static final Box GRID_BAR = new Box(GRID.right() - SCROLL_WIDTH, GRID.y() + INSET_PAD, SCROLL_WIDTH, GRID_ROWS * SLOT);
    public static final Box GRID_AREA = GRID;

    // Queue (nothing selected): inset (0, 81, 188, 58), 3 rows of 18, row width 178.
    public static final int QUEUE_ROWS = 3;
    public static final Box QUEUE_INSET = new Box(0, 81, CONTENT.width(), QUEUE_ROWS * ROW_HEIGHT + 2 * INSET_PAD);
    public static final Box QUEUE_LIST = new Box(INSET_PAD, QUEUE_INSET.y() + INSET_PAD,
            CONTENT.width() - INSET_PAD - SCROLL_WIDTH - INSET_PAD, QUEUE_ROWS * ROW_HEIGHT);
    public static final Box QUEUE_AREA = QUEUE_INSET;
    public static final Box QUEUE_EMPTY = new Box(0, 102, CONTENT.width(), TEXT_HEIGHT);
    public static final Box QUEUE_EMPTY_2 = new Box(0, 112, CONTENT.width(), TEXT_HEIGHT);
    public static final Box CRAFT_HINT = new Box(0, 98, CONTENT.width(), 3 * TEXT_HEIGHT);

    // Selected item lower area.
    public static final Box SELECTED_ICON = new Box(0, 81, SLOT, SLOT);
    public static final Box SELECTED_NAME = new Box(21, 81, 128, TEXT_HEIGHT);
    public static final Box SELECTED_STOCK = new Box(21, 90, 128, TEXT_HEIGHT);
    public static final Box FAVOURITE_BUTTON = new Box(151, 81, SLOT, SLOT);
    public static final Box CLOSE_BUTTON = new Box(170, 81, SLOT, SLOT);
    public static final Box SELECTED_AMOUNT = new Box(0, 102, 36, BUTTON_HEIGHT);
    public static final Box ORDER_BUTTON = new Box(40, 102, 82, BUTTON_HEIGHT);
    public static final Box TO_PLAYER_SWITCH = new Box(126, 101, SWITCH_WIDTH, SWITCH_HEIGHT);

    // Ingredient strip: inset (0, 119, 166, 22), 9 cells, no scrolling. Plan button beside it.
    public static final int INGREDIENT_CELLS = 9;
    public static final Box INGREDIENT_FRAME = new Box(0, 119, INGREDIENT_CELLS * SLOT + 2 * INSET_PAD, SLOT + 2 * INSET_PAD);
    public static final Box INGREDIENT_AREA = INGREDIENT_FRAME;
    public static final Box PLAN_BUTTON = new Box(170, 121, SLOT, SLOT);

    // Plan page: back button + cartouche, inset (0, 20, 188, 112), 6 rows, archive line below.
    public static final Box TREE_BACK = HEADER_BACK;
    public static final Box TREE_TITLE = HEADER_CARTOUCHE;
    public static final int TREE_ROWS = 6;
    public static final Box TREE_INSET = new Box(0, 20, CONTENT.width(), TREE_ROWS * ROW_HEIGHT + 2 * INSET_PAD);
    public static final Box TREE_LIST = new Box(INSET_PAD, TREE_INSET.y() + INSET_PAD,
            CONTENT.width() - INSET_PAD - SCROLL_WIDTH - INSET_PAD, TREE_ROWS * ROW_HEIGHT);
    public static final Box TREE_AREA = TREE_INSET;
    public static final Box TREE_ARCHIVE = new Box(0, 134, CONTENT.width(), TEXT_HEIGHT);
    /**
     * How far a row of the plan tree is indented per level, clamped at {@link #TREE_MAX_LEVEL}.
     */
    public static final int TREE_INDENT = 6;
    public static final int TREE_MAX_LEVEL = 6;

    /**
     * @return the left edge of the icon of a tree row of the level, relative to {@link #TREE_LIST}
     */
    public static int treeIcon(int indent) {
        return Math.min(Math.max(0, indent), TREE_MAX_LEVEL) * TREE_INDENT;
    }

    /**
     * @return the box of the count and name (line 1) of a tree row at the given indent, in the first row
     */
    public static Box treeName(int indent) {
        int left = TREE_LIST.x() + treeIcon(indent) + SLOT + 3;
        return new Box(left, TREE_LIST.y(), TREE_LIST.right() - left, TEXT_HEIGHT);
    }

    /**
     * @return the box of how the item is made (line 2) of a tree row at the given indent, in the first row
     */
    public static Box treeHow(int indent) {
        int left = TREE_LIST.x() + treeIcon(indent) + SLOT + 3;
        return new Box(left, TREE_LIST.y() + TEXT_HEIGHT, TREE_LIST.right() - left, TEXT_HEIGHT);
    }

    // Stock tab: cartouche + add button + info icon, inset (0, 20, 188, 112), 6 rows.
    public static final Box STOCK_HEAD = new Box(0, 0, 152, 17);
    public static final Box STOCK_ADD_BUTTON = new Box(155, 0, ICON_BUTTON, ICON_BUTTON);
    public static final Box STOCK_INFO = new Box(176, 2, 12, 12);
    public static final Box STOCK_PICK_SEARCH_CARTOUCHE = HEADER_CARTOUCHE;
    public static final Box STOCK_PICK_SEARCH = new Box(HEADER_CARTOUCHE.x() + 6, 5, HEADER_CARTOUCHE.width() - 12, TEXT_HEIGHT);
    public static final int STOCK_ROWS = 6;
    public static final Box STOCK_INSET = new Box(0, 20, CONTENT.width(), STOCK_ROWS * ROW_HEIGHT + 2 * INSET_PAD);
    public static final Box STOCK_LIST = new Box(INSET_PAD, STOCK_INSET.y() + INSET_PAD,
            CONTENT.width() - INSET_PAD - SCROLL_WIDTH - INSET_PAD, STOCK_ROWS * ROW_HEIGHT);
    public static final Box STOCK_AREA = STOCK_INSET;
    public static final Box STOCK_EMPTY = new Box(0, 44, CONTENT.width(), 2 * TEXT_HEIGHT);
    public static final Box STOCK_EMPTY_2 = new Box(0, 68, CONTENT.width(), 2 * TEXT_HEIGHT);

    // Settings tab: cartouche + move recipes button, settings inset (0, 20, 188, 56), machines inset (0, 79, 188, 58).
    public static final Box SETTINGS_TITLE = new Box(0, 0, 68, 17);
    public static final Box MOVE_RECIPES_BUTTON = new Box(71, 1, 117, BUTTON_HEIGHT);
    public static final Box SETTINGS_INSET = new Box(0, 20, CONTENT.width(), 56);
    public static final Box DELIVERY_LABEL = new Box(6, 26, 56, TEXT_HEIGHT);
    public static final Box DELIVERY_ICON = new Box(63, 22, SLOT, SLOT);
    public static final Box DELIVERY_VALUE = new Box(82, 26, 62, TEXT_HEIGHT);
    public static final Box DELIVERY_VALUE_UNSET = new Box(64, 26, 80, TEXT_HEIGHT);
    public static final Box DELIVERY_PICK = new Box(148, 23, ICON_BUTTON, ICON_BUTTON);
    public static final Box DELIVERY_RESET = new Box(166, 23, ICON_BUTTON, ICON_BUTTON);

    public static final Box PICKUP_LABEL = new Box(6, 44, 56, TEXT_HEIGHT);
    public static final Box PICKUP_ICON = new Box(63, 40, SLOT, SLOT);
    public static final Box PICKUP_VALUE = new Box(82, 44, 62, TEXT_HEIGHT);
    public static final Box PICKUP_VALUE_UNSET = new Box(64, 44, 80, TEXT_HEIGHT);
    public static final Box PICKUP_PICK = new Box(148, 41, ICON_BUTTON, ICON_BUTTON);
    public static final Box PICKUP_RESET = new Box(166, 41, ICON_BUTTON, ICON_BUTTON);

    public static final Box PRIORITY_LABEL = new Box(6, 61, 112, TEXT_HEIGHT);
    public static final Box PRIORITY_SWITCH = new Box(120, 58, SWITCH_WIDTH, SWITCH_HEIGHT);

    public static final int MACHINE_ROWS = 3;
    public static final Box MACHINE_FRAME = new Box(0, 79, CONTENT.width(), MACHINE_ROWS * ROW_HEIGHT + 2 * INSET_PAD);
    public static final Box MACHINE_LIST = new Box(INSET_PAD, MACHINE_FRAME.y() + INSET_PAD,
            CONTENT.width() - INSET_PAD - SCROLL_WIDTH - INSET_PAD, MACHINE_ROWS * ROW_HEIGHT);
    public static final Box MACHINE_LIST_AREA = MACHINE_FRAME;
    public static final Box MACHINE_EMPTY = new Box(0, 99, CONTENT.width(), 2 * TEXT_HEIGHT);

    // Machine page: back + cartouche, info inset (state + batch), sides inset (3x2 grid), clear row.
    public static final Box MACHINE_BACK = HEADER_BACK;
    public static final Box MACHINE_NAME = HEADER_CARTOUCHE;
    public static final Box MACHINE_INFO_INSET = new Box(0, 20, CONTENT.width(), 25);
    public static final Box MACHINE_STATE = new Box(6, 23, 176, TEXT_HEIGHT);
    public static final Box MACHINE_BATCH = new Box(6, 33, 176, TEXT_HEIGHT);
    public static final Box MACHINE_SIDES_INSET = new Box(0, 48, CONTENT.width(), 42);
    public static final int SIDES_X = 6;
    public static final int SIDES_Y = 52;
    public static final int SIDES_COL_WIDTH = 88;
    public static final int SIDE_ROW_HEIGHT = 12;
    public static final int SIDE_SYMBOL = 7;
    public static final int SIDE_TEXT_X = 10;
    public static final int CLEAR_ROW_Y = 95;
    public static final Box MACHINE_CLEAR = new Box(0, CLEAR_ROW_Y, 92, BUTTON_HEIGHT);
    public static final Box MACHINE_CLEAR_KEEP = new Box(96, CLEAR_ROW_Y, 92, BUTTON_HEIGHT);

    /**
     * @return the box moved down by the amount, for a box of a row placed in a list
     */
    public static Box at(Box box, int dy) {
        return new Box(box.x(), box.y() + dy, box.width(), box.height());
    }

    // Queue rows (relative to QUEUE_LIST, width 178, height 18).
    public static Box queueIcon() {
        return new Box(0, 0, SLOT, SLOT);
    }

    public static Box queueName() {
        return new Box(21, 0, 122, TEXT_HEIGHT);
    }

    public static Box queueState() {
        return new Box(21, TEXT_HEIGHT, 122, TEXT_HEIGHT);
    }

    public static Box queueMoveTop() {
        return new Box(145, 1, ICON_BUTTON, ICON_BUTTON);
    }

    public static Box queueCancel() {
        return new Box(162, 1, ICON_BUTTON, ICON_BUTTON);
    }

    public static Box queueTake() {
        return new Box(162, 1, ICON_BUTTON, ICON_BUTTON);
    }

    // Stock rows (relative to STOCK_LIST, width 178, height 18).
    public static Box stockIcon() {
        return new Box(0, 0, SLOT, SLOT);
    }

    public static Box stockName() {
        return new Box(21, 0, 99, TEXT_HEIGHT);
    }

    public static Box stockState() {
        return new Box(21, TEXT_HEIGHT, 99, TEXT_HEIGHT);
    }

    public static Box stockField() {
        return new Box(122, 2, 36, BUTTON_HEIGHT);
    }

    public static Box stockRemove() {
        return new Box(160, 1, ICON_BUTTON, ICON_BUTTON);
    }

    // Machine list rows (relative to MACHINE_LIST, width 178, height 18).
    public static Box listRowIcon() {
        return new Box(0, 0, SLOT, SLOT);
    }

    public static Box listRowText(int rowWidth) {
        return new Box(SLOT + 3, 0, rowWidth - SLOT - 5, TEXT_HEIGHT);
    }

    public static Box listRowText2(int rowWidth) {
        return new Box(SLOT + 3, TEXT_HEIGHT, rowWidth - SLOT - 5, TEXT_HEIGHT);
    }

    public static int gridCellX(int column) {
        return INSET_PAD + column * SLOT;
    }

    public static int gridCellY(int row) {
        return INSET_PAD + row * SLOT;
    }

    public static int ingredientCellX(int index) {
        return INSET_PAD + index * SLOT;
    }

    public static int ingredientCellY() {
        return INSET_PAD;
    }

    /**
     * @return how many ingredient cells show real items (all when total <= 9, else 8 so the 9th cell is "+n")
     */
    public static int shownIngredients(int total) {
        return total > INGREDIENT_CELLS ? INGREDIENT_CELLS - 1 : total;
    }

    /**
     * @return how many entries the overflow "+n" cell represents, or 0 if everything fits
     */
    public static int overflowIngredients(int total) {
        return total > INGREDIENT_CELLS ? total - (INGREDIENT_CELLS - 1) : 0;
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

    /**
     * @return the index in {@code active} of the first order that is new since {@code knownIds} was taken and matches the item, amount and
     * toPlayer, or empty when no such order is there: an identical order that was already active is not acceptance
     */
    public static Optional<Integer> newOrderIndex(List<WorkshopSnapshot.OrderRow> active, Set<UUID> knownIds, ItemStack item, int amount,
                                                  boolean toPlayer) {
        for (int index = 0; index < active.size(); index++) {
            WorkshopSnapshot.OrderRow order = active.get(index);
            if (!knownIds.contains(order.id()) && order.amount() == amount && order.toPlayer() == toPlayer
                    && ItemStack.isSameItemSameComponents(order.result(), item)) {
                return Optional.of(index);
            }
        }
        return Optional.empty();
    }

    /**
     * @return the queue row of an active order: the waiting records come first, then the active orders
     */
    public static int queueRowIndex(int recordCount, int activeIndex) {
        return recordCount + activeIndex;
    }

    /**
     * @return the first row to show so that {@code rowIndex} is visible in a list of {@code total} rows showing {@code visible} at a time
     */
    public static int queueScrollForRow(int rowIndex, int total, int visible) {
        return clampScroll(rowIndex, total, visible);
    }
}
