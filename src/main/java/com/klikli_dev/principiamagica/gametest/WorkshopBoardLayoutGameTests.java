// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.board.client.OrderBoardLayout;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * Gametests of the order board's layout, as plain numbers: the boxes of each page lie inside the content area, the grid and the order panel do
 * not overlap, the grid's cells fit in the grid, and the scrolls stay in their range.
 */
public class WorkshopBoardLayoutGameTests {

    private static final OrderBoardLayout.Box PANEL = new OrderBoardLayout.Box(0, 0, OrderBoardLayout.PANEL_WIDTH, OrderBoardLayout.PANEL_HEIGHT);

    /**
     * Every box of every page lies inside the content area, which lies inside the panel.
     */
    public static void pageBoxesLieInsideTheContent(GameTestHelper helper) {
        OrderBoardLayout.Box content = OrderBoardLayout.CONTENT;
        helper.assertTrue(PANEL.contains(content), "The content area lies inside the panel");
        // The page boxes are relative to the content area, so they are compared with a box at its origin.
        content = new OrderBoardLayout.Box(0, 0, OrderBoardLayout.CONTENT.width(), OrderBoardLayout.CONTENT.height());
        helper.assertTrue(content.contains(OrderBoardLayout.SEARCH), "The search lies inside the content");
        helper.assertTrue(content.contains(OrderBoardLayout.GRID), "The grid lies inside the content");
        helper.assertTrue(content.contains(OrderBoardLayout.ORDER_PANEL), "The order panel lies inside the content");
        helper.assertTrue(content.contains(OrderBoardLayout.LIST), "The list lies inside the content");
        for (int row = 0; row < 5; row++) {
            helper.assertTrue(content.contains(OrderBoardLayout.settingsRow(row)), "Settings row " + row + " lies inside the content");
        }
        helper.succeed();
    }

    /**
     * The grid and the order panel beside it do not overlap, and the search sits above the grid.
     */
    public static void gridOrderPanelAndSearchDoNotOverlap(GameTestHelper helper) {
        helper.assertTrue(!OrderBoardLayout.GRID.overlaps(OrderBoardLayout.ORDER_PANEL), "The grid and the order panel do not overlap");
        helper.assertTrue(OrderBoardLayout.GRID.right() <= OrderBoardLayout.ORDER_PANEL.x(), "The order panel is beside the grid");
        helper.assertTrue(!OrderBoardLayout.SEARCH.overlaps(OrderBoardLayout.GRID), "The search does not overlap the grid");
        helper.assertTrue(OrderBoardLayout.SEARCH.bottom() <= OrderBoardLayout.GRID.y(), "The search sits above the grid");
        helper.succeed();
    }

    /**
     * Each grid cell lies inside the grid's box, and the cells do not overlap one another.
     */
    public static void gridCellsFitTheGrid(GameTestHelper helper) {
        OrderBoardLayout.Box grid = new OrderBoardLayout.Box(0, 0, OrderBoardLayout.GRID.width(), OrderBoardLayout.GRID.height());
        OrderBoardLayout.Box previous = null;
        for (int row = 0; row < OrderBoardLayout.GRID_ROWS; row++) {
            for (int column = 0; column < OrderBoardLayout.GRID_COLUMNS; column++) {
                OrderBoardLayout.Box cell = new OrderBoardLayout.Box(OrderBoardLayout.gridCellX(column), OrderBoardLayout.gridCellY(row),
                        OrderBoardLayout.SLOT, OrderBoardLayout.SLOT);
                helper.assertTrue(grid.contains(cell), "Cell " + column + "," + row + " lies inside the grid");
                helper.assertTrue(previous == null || !previous.overlaps(cell), "Cells do not overlap at " + column + "," + row);
                previous = cell;
            }
        }
        helper.assertTrue(OrderBoardLayout.gridCapacity() == OrderBoardLayout.GRID_COLUMNS * OrderBoardLayout.GRID_ROWS,
                "The grid holds one entry per cell");
        helper.succeed();
    }

    /**
     * A scroll is clamped to the list: below zero it is zero, above the last full page it stops at the last page.
     */
    public static void scrollsStayInTheirRange(GameTestHelper helper) {
        helper.assertTrue(OrderBoardLayout.clampScroll(-3, 10, 6) == 0, "A scroll above the top is zero");
        helper.assertTrue(OrderBoardLayout.clampScroll(9, 10, 6) == 4, "A scroll past the end stops at the last full page");
        helper.assertTrue(OrderBoardLayout.clampScroll(2, 3, 6) == 0, "A list that fits does not scroll");
        helper.assertTrue(OrderBoardLayout.maxScroll(0, 6) == 0, "An empty list does not scroll");
        helper.succeed();
    }

    /**
     * The grid's first entry is a whole row, clamped so the last rows stay in view.
     */
    public static void gridScrollsByWholeRows(GameTestHelper helper) {
        helper.assertTrue(OrderBoardLayout.gridFirst(0, 20) == 0, "The first page starts at the first entry");
        helper.assertTrue(OrderBoardLayout.gridFirst(5, 20) == 0, "Twenty entries fit in three rows, so they do not scroll");
        helper.assertTrue(OrderBoardLayout.gridFirst(20, 100) == 8 * OrderBoardLayout.GRID_COLUMNS,
                "A scroll past the end stops at the last full page of rows");
        helper.assertTrue(OrderBoardLayout.gridFirst(-1, 100) == 0, "A negative scroll is zero");
        helper.succeed();
    }
}
