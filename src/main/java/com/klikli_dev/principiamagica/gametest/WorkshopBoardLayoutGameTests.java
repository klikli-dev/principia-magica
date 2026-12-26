// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.board.client.OrderBoardLayout;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.List;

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
        List<OrderBoardLayout.Box> plan = List.of(OrderBoardLayout.PLAN_HEAD, OrderBoardLayout.PLAN_BUTTON, OrderBoardLayout.PLAN_STOCK,
                OrderBoardLayout.PLAN_MAKE, OrderBoardLayout.PLAN_MISSING, OrderBoardLayout.PLAN_SILO, OrderBoardLayout.STATUS);
        for (int first = 0; first < plan.size(); first++) {
            helper.assertTrue(content.contains(plan.get(first)) && !plan.get(first).overlaps(OrderBoardLayout.GRID),
                    "Plan box " + first + " lies inside the content, below the grid");
            for (int second = first + 1; second < plan.size(); second++) {
                helper.assertTrue(!plan.get(first).overlaps(plan.get(second)), "Plan boxes " + first + " and " + second + " do not overlap");
            }
        }
        List<OrderBoardLayout.Box> tree = List.of(OrderBoardLayout.TREE_BACK, OrderBoardLayout.TREE_TITLE, OrderBoardLayout.TREE_AREA,
                OrderBoardLayout.TREE_SILO, OrderBoardLayout.STATUS);
        for (int first = 0; first < tree.size(); first++) {
            helper.assertTrue(content.contains(tree.get(first)), "Tree box " + first + " lies inside the content");
            for (int second = first + 1; second < tree.size(); second++) {
                helper.assertTrue(!tree.get(first).overlaps(tree.get(second)), "Tree boxes " + first + " and " + second + " do not overlap");
            }
        }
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

    /**
     * Every box of an order row and of a standing row lies inside the row, and no two of the boxes of a row overlap: the text is cut to its box,
     * and the buttons never reach the next row.
     */
    public static void rowContentsFitTheirRows(GameTestHelper helper) {
        OrderBoardLayout.Box row = new OrderBoardLayout.Box(0, 0, OrderBoardLayout.LIST.width(), OrderBoardLayout.ROW_HEIGHT);
        assertInside(helper, row, "order row", OrderBoardLayout.orderName(), OrderBoardLayout.orderState(row.width()),
                OrderBoardLayout.orderCancel(row.width()), OrderBoardLayout.orderMoveTop(row.width()));
        for (boolean marked : new boolean[]{false, true}) {
            assertInside(helper, row, "order row of a production", OrderBoardLayout.orderNameMaking(row.width(), marked),
                    OrderBoardLayout.orderMaking(row.width(), marked), OrderBoardLayout.orderCancel(row.width()),
                    OrderBoardLayout.orderMoveTop(row.width()));
        }
        helper.assertTrue(!OrderBoardLayout.orderMaking(row.width(), true).overlaps(OrderBoardLayout.orderMark(row.width())),
                "The mark stays beside the count of a production");
        assertInside(helper, row, "standing row", OrderBoardLayout.standingName(), OrderBoardLayout.standingStock(),
                OrderBoardLayout.standingField());
        assertInside(helper, row, "standing row of a production", OrderBoardLayout.standingNameMaking(), OrderBoardLayout.standingMaking(),
                OrderBoardLayout.standingField());
        helper.assertTrue(OrderBoardLayout.ROW_HEIGHT >= OrderBoardLayout.SLOT, "A row is at least as tall as an icon button");
        helper.assertTrue(OrderBoardLayout.LIST.height() == OrderBoardLayout.LIST_ROWS * OrderBoardLayout.ROW_HEIGHT,
                "The list is as tall as its rows");
        helper.succeed();
    }

    /**
     * The bar of each scroll lies beside its view, not over it, and inside the content area.
     */
    public static void scrollBarsLieBesideTheirViews(GameTestHelper helper) {
        OrderBoardLayout.Box content = new OrderBoardLayout.Box(0, 0, OrderBoardLayout.CONTENT.width(), OrderBoardLayout.CONTENT.height());
        helper.assertTrue(content.contains(OrderBoardLayout.LIST_AREA), "The list with its bar lies inside the content");
        helper.assertTrue(content.contains(OrderBoardLayout.GRID_AREA), "The grid with its bar lies inside the content");
        helper.assertTrue(OrderBoardLayout.LIST_AREA.right() == OrderBoardLayout.CONTENT.width(), "The list's bar sits at the content's right edge");
        helper.assertTrue(OrderBoardLayout.LIST_AREA.contains(OrderBoardLayout.LIST), "The list lies inside its area");
        helper.assertTrue(OrderBoardLayout.GRID_AREA.contains(OrderBoardLayout.GRID), "The grid lies inside its area");
        helper.assertTrue(!OrderBoardLayout.GRID.overlaps(OrderBoardLayout.GRID_BAR), "The grid's bar does not cover the grid");
        helper.assertTrue(!OrderBoardLayout.GRID_BAR.overlaps(OrderBoardLayout.ORDER_PANEL), "The grid's bar does not cover the order panel");
        helper.assertTrue(OrderBoardLayout.GRID_BAR.bottom() <= OrderBoardLayout.GRID_AREA.bottom(), "The grid's bar is as tall as the grid");
        helper.succeed();
    }

    /**
     * The status line lies below the lists and the grid, so a refusal never covers a row or a cell.
     */
    public static void statusLineLiesBelowTheViews(GameTestHelper helper) {
        OrderBoardLayout.Box content = new OrderBoardLayout.Box(0, 0, OrderBoardLayout.CONTENT.width(), OrderBoardLayout.CONTENT.height());
        helper.assertTrue(content.contains(OrderBoardLayout.STATUS), "The status line lies inside the content");
        helper.assertTrue(!OrderBoardLayout.STATUS.overlaps(OrderBoardLayout.LIST_AREA), "The status line does not cover the list");
        helper.assertTrue(!OrderBoardLayout.STATUS.overlaps(OrderBoardLayout.GRID_AREA), "The status line does not cover the grid");
        helper.assertTrue(!OrderBoardLayout.STATUS.overlaps(OrderBoardLayout.ORDER_PANEL), "The status line does not cover the order panel");
        helper.succeed();
    }

    /**
     * The ingredient preview lies between the grid and the status line, inside the content, and its bar lies beside its cells.
     */
    public static void previewLiesBetweenGridAndStatus(GameTestHelper helper) {
        OrderBoardLayout.Box content = new OrderBoardLayout.Box(0, 0, OrderBoardLayout.CONTENT.width(), OrderBoardLayout.CONTENT.height());
        helper.assertTrue(content.contains(OrderBoardLayout.PREVIEW_HEAD), "The preview's line lies inside the content");
        helper.assertTrue(content.contains(OrderBoardLayout.PREVIEW_AREA), "The preview's ingredients lie inside the content");
        helper.assertTrue(OrderBoardLayout.PREVIEW_HEAD.y() >= OrderBoardLayout.GRID.bottom(), "The preview's line lies below the grid");
        helper.assertTrue(OrderBoardLayout.PREVIEW_AREA.y() >= OrderBoardLayout.PREVIEW_HEAD.bottom(), "The ingredients lie below the preview's line");
        helper.assertTrue(OrderBoardLayout.PREVIEW_AREA.bottom() <= OrderBoardLayout.STATUS.y(), "The ingredients lie above the status line");
        helper.assertTrue(!OrderBoardLayout.PREVIEW_AREA.overlaps(OrderBoardLayout.ORDER_PANEL), "The ingredients do not cover the order panel");
        helper.assertTrue(OrderBoardLayout.PREVIEW_AREA.right() == OrderBoardLayout.GRID_BAR.right(), "The ingredients' bar sits at the grid's bar's edge");
        helper.assertTrue(OrderBoardLayout.gridCellX(OrderBoardLayout.GRID_COLUMNS - 1) + OrderBoardLayout.SLOT <= OrderBoardLayout.PREVIEW_AREA.width(),
                "The ingredient cells fit beside the bar");
        helper.succeed();
    }

    private static void assertInside(GameTestHelper helper, OrderBoardLayout.Box row, String name, OrderBoardLayout.Box... boxes) {
        for (int index = 0; index < boxes.length; index++) {
            helper.assertTrue(row.contains(boxes[index]), name + " box " + index + " lies inside the row");
            for (int other = index + 1; other < boxes.length; other++) {
                helper.assertTrue(!boxes[index].overlaps(boxes[other]), name + " boxes " + index + " and " + other + " do not overlap");
            }
        }
    }
}
