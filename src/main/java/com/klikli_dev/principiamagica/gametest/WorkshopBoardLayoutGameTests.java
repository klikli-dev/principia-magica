// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.client.gui.ChoiceSwitch;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import com.klikli_dev.principiamagica.content.golem.workshop.board.client.OrderBoardLayout;
import com.klikli_dev.principiamagica.content.golem.workshop.board.client.PreviewRequests;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Gametests of the order board's new 212x170 layout, as plain numbers: boxes lie inside content, no two visible boxes overlap,
 * rows fit inside their insets, grid and ingredient strip cells fit, scrolls stay in range, choice switch zones do not overlap,
 * and ingredient overflow counts match.
 */
public class WorkshopBoardLayoutGameTests {

    private static final OrderBoardLayout.Box PANEL = new OrderBoardLayout.Box(0, 0, OrderBoardLayout.PANEL_WIDTH, OrderBoardLayout.PANEL_HEIGHT);

    /**
     * Every box of every page lies inside the content area (which lies inside the 212x170 panel), and the 240x170 screen fits GUI scale 4 at 1920x1080.
     */
    public static void pageBoxesLieInsideTheContent(GameTestHelper helper) {
        OrderBoardLayout.Box content = OrderBoardLayout.CONTENT;
        helper.assertTrue(PANEL.contains(content), "The content area lies inside the panel");
        // 240 x 170 fits GUI scale 4 at 1920x1080 (480x270).
        helper.assertTrue(OrderBoardLayout.WIDTH <= 480 && OrderBoardLayout.HEIGHT <= 270,
                "The screen " + OrderBoardLayout.WIDTH + "x" + OrderBoardLayout.HEIGHT + " fits GUI scale 4 at 1920x1080");

        OrderBoardLayout.Box local = new OrderBoardLayout.Box(0, 0, OrderBoardLayout.CONTENT.width(), OrderBoardLayout.CONTENT.height());
        for (OrderBoardLayout.Box box : List.of(
                OrderBoardLayout.HEADER, OrderBoardLayout.HEADER_BACK, OrderBoardLayout.HEADER_CARTOUCHE,
                OrderBoardLayout.SEARCH_CARTOUCHE, OrderBoardLayout.SEARCH,
                OrderBoardLayout.GRID, OrderBoardLayout.GRID_AREA, OrderBoardLayout.GRID_BAR,
                OrderBoardLayout.QUEUE_INSET, OrderBoardLayout.QUEUE_LIST, OrderBoardLayout.QUEUE_AREA,
                OrderBoardLayout.QUEUE_EMPTY, OrderBoardLayout.QUEUE_EMPTY_2, OrderBoardLayout.CRAFT_HINT,
                OrderBoardLayout.SELECTED_ICON, OrderBoardLayout.SELECTED_NAME, OrderBoardLayout.SELECTED_STOCK,
                OrderBoardLayout.FAVOURITE_BUTTON, OrderBoardLayout.CLOSE_BUTTON, OrderBoardLayout.SELECTED_AMOUNT,
                OrderBoardLayout.ORDER_BUTTON, OrderBoardLayout.TO_PLAYER_SWITCH,
                OrderBoardLayout.INGREDIENT_FRAME, OrderBoardLayout.INGREDIENT_AREA, OrderBoardLayout.PLAN_BUTTON,
                OrderBoardLayout.STOCK_HEAD, OrderBoardLayout.STOCK_ADD_BUTTON, OrderBoardLayout.STOCK_INFO, OrderBoardLayout.STOCK_INSET,
                OrderBoardLayout.STOCK_LIST, OrderBoardLayout.STOCK_AREA,
                OrderBoardLayout.STOCK_EMPTY, OrderBoardLayout.STOCK_EMPTY_2,
                OrderBoardLayout.SETTINGS_TITLE, OrderBoardLayout.MOVE_RECIPES_BUTTON, OrderBoardLayout.SETTINGS_INSET,
                OrderBoardLayout.DELIVERY_LABEL, OrderBoardLayout.DELIVERY_ICON, OrderBoardLayout.DELIVERY_VALUE,
                OrderBoardLayout.DELIVERY_VALUE_UNSET, OrderBoardLayout.DELIVERY_PICK, OrderBoardLayout.DELIVERY_RESET,
                OrderBoardLayout.PICKUP_LABEL, OrderBoardLayout.PICKUP_ICON, OrderBoardLayout.PICKUP_VALUE,
                OrderBoardLayout.PICKUP_VALUE_UNSET, OrderBoardLayout.PICKUP_PICK, OrderBoardLayout.PICKUP_RESET,
                OrderBoardLayout.PRIORITY_LABEL, OrderBoardLayout.PRIORITY_SWITCH,
                OrderBoardLayout.MACHINE_FRAME, OrderBoardLayout.MACHINE_LIST, OrderBoardLayout.MACHINE_LIST_AREA,
                OrderBoardLayout.MACHINE_EMPTY,
                OrderBoardLayout.MACHINE_BACK, OrderBoardLayout.MACHINE_NAME, OrderBoardLayout.MACHINE_INFO_INSET,
                OrderBoardLayout.MACHINE_STATE, OrderBoardLayout.MACHINE_BATCH,
                OrderBoardLayout.MACHINE_SIDES_INSET, OrderBoardLayout.MACHINE_CLEAR, OrderBoardLayout.MACHINE_CLEAR_KEEP,
                OrderBoardLayout.TREE_BACK, OrderBoardLayout.TREE_TITLE, OrderBoardLayout.TREE_INSET,
                OrderBoardLayout.TREE_LIST, OrderBoardLayout.TREE_AREA, OrderBoardLayout.TREE_ARCHIVE,
                OrderBoardLayout.STATUS)) {
            helper.assertTrue(local.contains(box), "Box at " + box.x() + "," + box.y() + " (" + box.width() + "x" + box.height()
                    + ") lies inside the content");
        }
        helper.assertTrue(OrderBoardLayout.SEARCH_CARTOUCHE.contains(OrderBoardLayout.SEARCH), "Search lies inside its cartouche");
        helper.assertTrue(OrderBoardLayout.SETTINGS_INSET.contains(OrderBoardLayout.DELIVERY_LABEL), "Delivery label inside settings inset");
        helper.assertTrue(OrderBoardLayout.SETTINGS_INSET.contains(OrderBoardLayout.DELIVERY_ICON), "Delivery icon inside settings inset");
        helper.assertTrue(OrderBoardLayout.SETTINGS_INSET.contains(OrderBoardLayout.PICKUP_ICON), "Pickup icon inside settings inset");
        helper.assertTrue(OrderBoardLayout.DELIVERY_ICON.width() == OrderBoardLayout.SLOT
                && OrderBoardLayout.DELIVERY_ICON.height() == OrderBoardLayout.SLOT, "Delivery icon uses native slot size");
        helper.assertTrue(OrderBoardLayout.PICKUP_ICON.width() == OrderBoardLayout.SLOT
                && OrderBoardLayout.PICKUP_ICON.height() == OrderBoardLayout.SLOT, "Pickup icon uses native slot size");
        helper.assertTrue(OrderBoardLayout.SETTINGS_INSET.contains(OrderBoardLayout.DELIVERY_RESET), "Delivery reset inside settings inset");
        helper.assertTrue(OrderBoardLayout.SETTINGS_INSET.contains(OrderBoardLayout.PICKUP_RESET), "Pickup reset inside settings inset");
        helper.assertTrue(OrderBoardLayout.SETTINGS_INSET.contains(OrderBoardLayout.PRIORITY_SWITCH), "Priority switch inside settings inset");
        helper.assertTrue(OrderBoardLayout.MACHINE_FRAME.contains(OrderBoardLayout.MACHINE_LIST), "Machine list inside its inset");
        helper.assertTrue(OrderBoardLayout.QUEUE_INSET.contains(OrderBoardLayout.QUEUE_LIST), "Queue list inside its inset");
        helper.assertTrue(OrderBoardLayout.STOCK_INSET.contains(OrderBoardLayout.STOCK_LIST), "Stock list inside its inset");
        helper.assertTrue(OrderBoardLayout.TREE_INSET.contains(OrderBoardLayout.TREE_LIST), "Tree list inside its inset");
        helper.assertTrue(OrderBoardLayout.MACHINE_INFO_INSET.contains(OrderBoardLayout.MACHINE_STATE), "Machine state inside info inset");
        helper.assertTrue(OrderBoardLayout.MACHINE_INFO_INSET.contains(OrderBoardLayout.MACHINE_BATCH), "Machine batch inside info inset");
        helper.assertTrue(OrderBoardLayout.TREE_ARCHIVE.bottom() <= OrderBoardLayout.STATUS.y(), "Tree archive lies above status");
        helper.assertTrue(OrderBoardLayout.MACHINE_LIST.bottom() <= OrderBoardLayout.STATUS.y(), "Machine list lies above status");
        helper.assertTrue(OrderBoardLayout.STOCK_LIST.bottom() <= OrderBoardLayout.STATUS.y(), "Stock list lies above status");
        for (int indent : List.of(0, 1, 3, 6)) {
            int iconRight = OrderBoardLayout.TREE_LIST.x() + OrderBoardLayout.treeIcon(indent) + OrderBoardLayout.SLOT;
            helper.assertTrue(OrderBoardLayout.treeName(indent).x() - iconRight == 3,
                    "Tree name starts 3 px right of icon at indent " + indent);
            helper.assertTrue(OrderBoardLayout.treeHow(indent).x() - iconRight == 3,
                    "Tree how starts 3 px right of icon at indent " + indent);
            helper.assertTrue(OrderBoardLayout.treeName(indent).right() == OrderBoardLayout.TREE_LIST.right(),
                    "Tree name ends at right edge of tree list at indent " + indent);
        }
        helper.succeed();
    }

    private record NamedBox(String name, OrderBoardLayout.Box box) {
    }

    private record PageState(String name, List<NamedBox> boxes) {
    }

    private static NamedBox named(String name, OrderBoardLayout.Box box) {
        return new NamedBox(name, box);
    }

    /**
     * Every state of a page, with all boxes visible together: each box lies inside the content, and no two overlap. Status belongs to every state.
     */
    public static void pageStatesDoNotOverlap(GameTestHelper helper) {
        List<PageState> states = List.of(
                new PageState("craft, queue", List.of(
                        named("SEARCH_CARTOUCHE", OrderBoardLayout.SEARCH_CARTOUCHE),
                        named("GRID_AREA", OrderBoardLayout.GRID_AREA),
                        named("QUEUE_INSET", OrderBoardLayout.QUEUE_INSET))),
                new PageState("craft, empty queue", List.of(
                        named("SEARCH_CARTOUCHE", OrderBoardLayout.SEARCH_CARTOUCHE),
                        named("GRID_AREA", OrderBoardLayout.GRID_AREA),
                        named("QUEUE_EMPTY", OrderBoardLayout.QUEUE_EMPTY),
                        named("QUEUE_EMPTY_2", OrderBoardLayout.QUEUE_EMPTY_2))),
                new PageState("craft, hint", List.of(
                        named("SEARCH_CARTOUCHE", OrderBoardLayout.SEARCH_CARTOUCHE),
                        named("GRID_AREA", OrderBoardLayout.GRID_AREA),
                        named("CRAFT_HINT", OrderBoardLayout.CRAFT_HINT))),
                new PageState("craft, item selected", List.of(
                        named("SEARCH_CARTOUCHE", OrderBoardLayout.SEARCH_CARTOUCHE),
                        named("GRID_AREA", OrderBoardLayout.GRID_AREA),
                        named("SELECTED_ICON", OrderBoardLayout.SELECTED_ICON),
                        named("SELECTED_NAME", OrderBoardLayout.SELECTED_NAME),
                        named("SELECTED_STOCK", OrderBoardLayout.SELECTED_STOCK),
                        named("FAVOURITE_BUTTON", OrderBoardLayout.FAVOURITE_BUTTON),
                        named("CLOSE_BUTTON", OrderBoardLayout.CLOSE_BUTTON),
                        named("SELECTED_AMOUNT", OrderBoardLayout.SELECTED_AMOUNT),
                        named("ORDER_BUTTON", OrderBoardLayout.ORDER_BUTTON),
                        named("TO_PLAYER_SWITCH", OrderBoardLayout.TO_PLAYER_SWITCH),
                        named("INGREDIENT_FRAME", OrderBoardLayout.INGREDIENT_FRAME),
                        named("PLAN_BUTTON", OrderBoardLayout.PLAN_BUTTON))),
                new PageState("plan tree", List.of(
                        named("TREE_BACK", OrderBoardLayout.TREE_BACK),
                        named("TREE_TITLE", OrderBoardLayout.TREE_TITLE),
                        named("TREE_INSET", OrderBoardLayout.TREE_INSET),
                        named("TREE_ARCHIVE", OrderBoardLayout.TREE_ARCHIVE))),
                new PageState("stock, list", List.of(
                        named("STOCK_HEAD", OrderBoardLayout.STOCK_HEAD),
                        named("STOCK_ADD_BUTTON", OrderBoardLayout.STOCK_ADD_BUTTON),
                        named("STOCK_INFO", OrderBoardLayout.STOCK_INFO),
                        named("STOCK_INSET", OrderBoardLayout.STOCK_INSET))),
                new PageState("stock, empty", List.of(
                        named("STOCK_HEAD", OrderBoardLayout.STOCK_HEAD),
                        named("STOCK_ADD_BUTTON", OrderBoardLayout.STOCK_ADD_BUTTON),
                        named("STOCK_INFO", OrderBoardLayout.STOCK_INFO),
                        named("STOCK_EMPTY", OrderBoardLayout.STOCK_EMPTY),
                        named("STOCK_EMPTY_2", OrderBoardLayout.STOCK_EMPTY_2))),
                new PageState("stock, picker", List.of(
                        named("HEADER_BACK", OrderBoardLayout.HEADER_BACK),
                        named("STOCK_PICK_SEARCH_CARTOUCHE", OrderBoardLayout.STOCK_PICK_SEARCH_CARTOUCHE),
                        named("GRID", OrderBoardLayout.GRID))),
                new PageState("settings", List.of(
                        named("SETTINGS_TITLE", OrderBoardLayout.SETTINGS_TITLE),
                        named("MOVE_RECIPES_BUTTON", OrderBoardLayout.MOVE_RECIPES_BUTTON),
                        named("SETTINGS_INSET", OrderBoardLayout.SETTINGS_INSET),
                        named("MACHINE_FRAME", OrderBoardLayout.MACHINE_FRAME))),
                new PageState("settings controls (set)", List.of(
                        named("DELIVERY_LABEL", OrderBoardLayout.DELIVERY_LABEL),
                        named("DELIVERY_ICON", OrderBoardLayout.DELIVERY_ICON),
                        named("DELIVERY_VALUE", OrderBoardLayout.DELIVERY_VALUE),
                        named("DELIVERY_PICK", OrderBoardLayout.DELIVERY_PICK),
                        named("DELIVERY_RESET", OrderBoardLayout.DELIVERY_RESET),
                        named("PICKUP_LABEL", OrderBoardLayout.PICKUP_LABEL),
                        named("PICKUP_ICON", OrderBoardLayout.PICKUP_ICON),
                        named("PICKUP_VALUE", OrderBoardLayout.PICKUP_VALUE),
                        named("PICKUP_PICK", OrderBoardLayout.PICKUP_PICK),
                        named("PICKUP_RESET", OrderBoardLayout.PICKUP_RESET),
                        named("PRIORITY_LABEL", OrderBoardLayout.PRIORITY_LABEL),
                        named("PRIORITY_SWITCH", OrderBoardLayout.PRIORITY_SWITCH))),
                new PageState("settings controls (unset)", List.of(
                        named("DELIVERY_LABEL", OrderBoardLayout.DELIVERY_LABEL),
                        named("DELIVERY_VALUE_UNSET", OrderBoardLayout.DELIVERY_VALUE_UNSET),
                        named("DELIVERY_PICK", OrderBoardLayout.DELIVERY_PICK),
                        named("PICKUP_LABEL", OrderBoardLayout.PICKUP_LABEL),
                        named("PICKUP_VALUE_UNSET", OrderBoardLayout.PICKUP_VALUE_UNSET),
                        named("PICKUP_PICK", OrderBoardLayout.PICKUP_PICK),
                        named("PRIORITY_LABEL", OrderBoardLayout.PRIORITY_LABEL),
                        named("PRIORITY_SWITCH", OrderBoardLayout.PRIORITY_SWITCH))),
                new PageState("settings without machines", List.of(
                        named("SETTINGS_TITLE", OrderBoardLayout.SETTINGS_TITLE),
                        named("MOVE_RECIPES_BUTTON", OrderBoardLayout.MOVE_RECIPES_BUTTON),
                        named("SETTINGS_INSET", OrderBoardLayout.SETTINGS_INSET),
                        named("MACHINE_EMPTY", OrderBoardLayout.MACHINE_EMPTY))),
                new PageState("machine", List.of(
                        named("MACHINE_BACK", OrderBoardLayout.MACHINE_BACK),
                        named("MACHINE_NAME", OrderBoardLayout.MACHINE_NAME),
                        named("MACHINE_INFO_INSET", OrderBoardLayout.MACHINE_INFO_INSET),
                        named("MACHINE_SIDES_INSET", OrderBoardLayout.MACHINE_SIDES_INSET),
                        named("MACHINE_CLEAR", OrderBoardLayout.MACHINE_CLEAR),
                        named("MACHINE_CLEAR_KEEP", OrderBoardLayout.MACHINE_CLEAR_KEEP))));
        for (PageState state : states) {
            assertPageState(helper, state.name(), state.boxes());
        }
        helper.succeed();
    }

    private static void assertPageState(GameTestHelper helper, String state, List<NamedBox> boxes) {
        OrderBoardLayout.Box content = new OrderBoardLayout.Box(0, 0, OrderBoardLayout.CONTENT.width(), OrderBoardLayout.CONTENT.height());
        List<NamedBox> all = new ArrayList<>(boxes);
        all.add(named("STATUS", OrderBoardLayout.STATUS));
        for (NamedBox box : all) {
            helper.assertTrue(content.contains(box.box()),
                    "State '" + state + "': box " + box.name() + " at " + box.box().x() + "," + box.box().y()
                            + " of " + box.box().width() + "x" + box.box().height() + " lies inside the content");
        }
        for (int first = 0; first < all.size(); first++) {
            for (int second = first + 1; second < all.size(); second++) {
                NamedBox a = all.get(first);
                NamedBox b = all.get(second);
                helper.assertTrue(!a.box().overlaps(b.box()),
                        "State '" + state + "': boxes " + a.name() + " and " + b.name() + " do not overlap");
            }
        }
    }

    public static void gridSearchAndQueueDoNotOverlap(GameTestHelper helper) {
        helper.assertTrue(!OrderBoardLayout.GRID.overlaps(OrderBoardLayout.QUEUE_INSET), "Grid and queue do not overlap");
        helper.assertTrue(!OrderBoardLayout.GRID.overlaps(OrderBoardLayout.SELECTED_ICON), "Grid and selected item do not overlap");
        helper.assertTrue(!OrderBoardLayout.SEARCH_CARTOUCHE.overlaps(OrderBoardLayout.GRID), "Search header does not overlap grid");
        helper.assertTrue(OrderBoardLayout.SEARCH_CARTOUCHE.bottom() <= OrderBoardLayout.GRID.y(), "Search sits above grid");
        helper.assertTrue(OrderBoardLayout.QUEUE_INSET.y() >= OrderBoardLayout.GRID.bottom(), "Queue sits below grid");
        helper.succeed();
    }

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

    public static void scrollsStayInTheirRange(GameTestHelper helper) {
        helper.assertTrue(OrderBoardLayout.clampScroll(-3, 10, 6) == 0, "A scroll above the top is zero");
        helper.assertTrue(OrderBoardLayout.clampScroll(9, 10, 6) == 4, "A scroll past the end stops at the last full page");
        helper.assertTrue(OrderBoardLayout.clampScroll(2, 3, 6) == 0, "A list that fits does not scroll");
        helper.assertTrue(OrderBoardLayout.maxScroll(0, 6) == 0, "An empty list does not scroll");
        helper.succeed();
    }

    public static void gridScrollsByWholeRows(GameTestHelper helper) {
        helper.assertTrue(OrderBoardLayout.gridFirst(0, 20) == 0, "The first page starts at the first entry");
        helper.assertTrue(OrderBoardLayout.gridFirst(5, 20) == 0, "Twenty entries fit in three rows, so they do not scroll");
        helper.assertTrue(OrderBoardLayout.gridFirst(20, 100) == 7 * OrderBoardLayout.GRID_COLUMNS,
                "A scroll past the end stops at the last full page of rows");
        helper.assertTrue(OrderBoardLayout.gridFirst(-1, 100) == 0, "A negative scroll is zero");
        helper.succeed();
    }

    public static void rowContentsFitTheirRows(GameTestHelper helper) {
        OrderBoardLayout.Box queueRow = new OrderBoardLayout.Box(0, 0, OrderBoardLayout.QUEUE_LIST.width(), OrderBoardLayout.ROW_HEIGHT);
        assertInside(helper, queueRow, "queue row", OrderBoardLayout.queueIcon(), OrderBoardLayout.queueName(),
                OrderBoardLayout.queueState(), OrderBoardLayout.queueMoveTop(), OrderBoardLayout.queueCancel());
        assertInside(helper, queueRow, "queue record row", OrderBoardLayout.queueIcon(), OrderBoardLayout.queueName(),
                OrderBoardLayout.queueState(), OrderBoardLayout.queueTake());
        OrderBoardLayout.Box stockRow = new OrderBoardLayout.Box(0, 0, OrderBoardLayout.STOCK_LIST.width(), OrderBoardLayout.ROW_HEIGHT);
        assertInside(helper, stockRow, "stock row", OrderBoardLayout.stockIcon(), OrderBoardLayout.stockName(),
                OrderBoardLayout.stockState(), OrderBoardLayout.stockField(), OrderBoardLayout.stockRemove());
        OrderBoardLayout.Box machineRow = new OrderBoardLayout.Box(0, 0, OrderBoardLayout.MACHINE_LIST.width(), OrderBoardLayout.ROW_HEIGHT);
        assertInside(helper, machineRow, "machine row", OrderBoardLayout.listRowIcon(),
                OrderBoardLayout.listRowText(machineRow.width()), OrderBoardLayout.listRowText2(machineRow.width()));
        helper.assertTrue(OrderBoardLayout.ROW_HEIGHT >= OrderBoardLayout.SLOT, "A row is at least as tall as an icon button");
        helper.assertTrue(OrderBoardLayout.QUEUE_LIST.height() == OrderBoardLayout.QUEUE_ROWS * OrderBoardLayout.ROW_HEIGHT,
                "Queue list height matches rows");
        helper.assertTrue(OrderBoardLayout.STOCK_LIST.height() == OrderBoardLayout.STOCK_ROWS * OrderBoardLayout.ROW_HEIGHT,
                "Stock list height matches rows");
        helper.assertTrue(OrderBoardLayout.MACHINE_LIST.height() == OrderBoardLayout.MACHINE_ROWS * OrderBoardLayout.ROW_HEIGHT,
                "Machine list height matches rows");
        helper.assertTrue(OrderBoardLayout.TREE_LIST.height() == OrderBoardLayout.TREE_ROWS * OrderBoardLayout.ROW_HEIGHT,
                "Tree list height matches rows");
        // Verify tree indentation clamps at level 6.
        helper.assertTrue(OrderBoardLayout.treeIcon(6) == OrderBoardLayout.treeIcon(10), "Tree indent clamps at level 6");
        helper.succeed();
    }

    public static void scrollBarsLieBesideTheirViews(GameTestHelper helper) {
        OrderBoardLayout.Box content = new OrderBoardLayout.Box(0, 0, OrderBoardLayout.CONTENT.width(), OrderBoardLayout.CONTENT.height());
        for (OrderBoardLayout.Box area : List.of(OrderBoardLayout.GRID_AREA, OrderBoardLayout.QUEUE_AREA, OrderBoardLayout.STOCK_AREA,
                OrderBoardLayout.MACHINE_LIST_AREA, OrderBoardLayout.TREE_AREA)) {
            helper.assertTrue(content.contains(area), "The area at " + area.x() + "," + area.y() + " lies inside the content");
            helper.assertTrue(area.right() == OrderBoardLayout.CONTENT.width(), "The area ends at the content's right edge");
        }
        helper.assertTrue(OrderBoardLayout.GRID_AREA.contains(OrderBoardLayout.GRID_BAR), "Grid bar lies inside grid inset");
        OrderBoardLayout.Box lastGridCell = new OrderBoardLayout.Box(
                OrderBoardLayout.GRID.x() + OrderBoardLayout.gridCellX(OrderBoardLayout.GRID_COLUMNS - 1),
                OrderBoardLayout.GRID.y() + OrderBoardLayout.gridCellY(0), OrderBoardLayout.SLOT, OrderBoardLayout.SLOT);
        helper.assertTrue(!lastGridCell.overlaps(OrderBoardLayout.GRID_BAR), "Grid bar does not overlap the last grid cell");
        helper.assertTrue(OrderBoardLayout.QUEUE_AREA.contains(OrderBoardLayout.QUEUE_LIST), "Queue list inside its area");
        helper.assertTrue(OrderBoardLayout.STOCK_AREA.contains(OrderBoardLayout.STOCK_LIST), "Stock list inside its area");
        helper.assertTrue(OrderBoardLayout.MACHINE_LIST_AREA.contains(OrderBoardLayout.MACHINE_LIST), "Machine list inside its area");
        helper.assertTrue(OrderBoardLayout.TREE_AREA.contains(OrderBoardLayout.TREE_LIST), "Tree list inside its area");
        helper.succeed();
    }

    public static void statusLineLiesBelowTheViews(GameTestHelper helper) {
        OrderBoardLayout.Box content = new OrderBoardLayout.Box(0, 0, OrderBoardLayout.CONTENT.width(), OrderBoardLayout.CONTENT.height());
        helper.assertTrue(content.contains(OrderBoardLayout.STATUS), "Status line lies inside content");
        for (OrderBoardLayout.Box area : List.of(OrderBoardLayout.GRID_AREA, OrderBoardLayout.QUEUE_AREA, OrderBoardLayout.STOCK_AREA,
                OrderBoardLayout.MACHINE_LIST_AREA, OrderBoardLayout.TREE_AREA,
                OrderBoardLayout.INGREDIENT_AREA)) {
            helper.assertTrue(!OrderBoardLayout.STATUS.overlaps(area), "Status line does not cover area at " + area.x() + "," + area.y());
        }
        helper.succeed();
    }

    public static void previewLiesBetweenGridAndStatus(GameTestHelper helper) {
        OrderBoardLayout.Box content = new OrderBoardLayout.Box(0, 0, OrderBoardLayout.CONTENT.width(), OrderBoardLayout.CONTENT.height());
        helper.assertTrue(content.contains(OrderBoardLayout.INGREDIENT_FRAME), "Ingredient strip lies inside content");
        helper.assertTrue(content.contains(OrderBoardLayout.PLAN_BUTTON), "Plan button lies inside content");
        helper.assertTrue(OrderBoardLayout.INGREDIENT_FRAME.y() >= OrderBoardLayout.GRID.bottom(), "Strip lies below grid");
        helper.assertTrue(OrderBoardLayout.INGREDIENT_FRAME.bottom() <= OrderBoardLayout.STATUS.y(), "Strip lies above status");
        helper.assertTrue(!OrderBoardLayout.INGREDIENT_FRAME.overlaps(OrderBoardLayout.PLAN_BUTTON), "Strip does not overlap plan button");
        OrderBoardLayout.Box stripLocal = new OrderBoardLayout.Box(0, 0, OrderBoardLayout.INGREDIENT_FRAME.width(),
                OrderBoardLayout.INGREDIENT_FRAME.height());
        for (int i = 0; i < OrderBoardLayout.INGREDIENT_CELLS; i++) {
            OrderBoardLayout.Box cell = new OrderBoardLayout.Box(OrderBoardLayout.ingredientCellX(i), OrderBoardLayout.ingredientCellY(),
                    OrderBoardLayout.SLOT, OrderBoardLayout.SLOT);
            helper.assertTrue(stripLocal.contains(cell), "Ingredient cell " + i + " fits inside strip inset");
        }
        helper.succeed();
    }

    /**
     * The choice switch is 62x16, its left icon, slider and right icon areas do not overlap, and clicks select the expected state.
     */
    public static void choiceSwitchZonesAndClicks(GameTestHelper helper) {
        helper.assertTrue(ChoiceSwitch.WIDTH == 62 && ChoiceSwitch.HEIGHT == 16, "ChoiceSwitch is 62x16");
        OrderBoardLayout.Box switchBox = new OrderBoardLayout.Box(0, 0, ChoiceSwitch.WIDTH, ChoiceSwitch.HEIGHT);
        OrderBoardLayout.Box left = new OrderBoardLayout.Box(ChoiceSwitch.LEFT_ICON_X, 0, ChoiceSwitch.ICON_SIZE, ChoiceSwitch.ICON_SIZE);
        OrderBoardLayout.Box slider = new OrderBoardLayout.Box(ChoiceSwitch.SLIDER_X, ChoiceSwitch.SLIDER_Y, ChoiceSwitch.SLIDER_WIDTH,
                ChoiceSwitch.SLIDER_HEIGHT);
        OrderBoardLayout.Box right = new OrderBoardLayout.Box(ChoiceSwitch.RIGHT_ICON_X, 0, ChoiceSwitch.ICON_SIZE, ChoiceSwitch.ICON_SIZE);
        assertInside(helper, switchBox, "choice switch", left, slider, right);

        helper.assertTrue(!ChoiceSwitch.nextState(true, 0), "Left icon selects false");
        helper.assertTrue(!ChoiceSwitch.nextState(false, 15.9), "Left icon edge selects false");
        helper.assertTrue(ChoiceSwitch.nextState(false, ChoiceSwitch.RIGHT_ICON_X), "Right icon selects true");
        helper.assertTrue(ChoiceSwitch.nextState(true, ChoiceSwitch.WIDTH - 1), "Right icon edge selects true");
        helper.assertTrue(ChoiceSwitch.nextState(false, ChoiceSwitch.SLIDER_X + 5), "Slider toggles false to true");
        helper.assertTrue(!ChoiceSwitch.nextState(true, ChoiceSwitch.SLIDER_X + 5), "Slider toggles true to false");
        helper.succeed();
    }

    /**
     * The 9-cell ingredient strip shows all items up to 9, and switches to 8 items plus a "+n" overflow cell above 9.
     */
    public static void ingredientOverflowCounts(GameTestHelper helper) {
        helper.assertTrue(OrderBoardLayout.shownIngredients(0) == 0 && OrderBoardLayout.overflowIngredients(0) == 0, "0 items: no overflow");
        helper.assertTrue(OrderBoardLayout.shownIngredients(5) == 5 && OrderBoardLayout.overflowIngredients(5) == 0, "5 items: no overflow");
        helper.assertTrue(OrderBoardLayout.shownIngredients(9) == 9 && OrderBoardLayout.overflowIngredients(9) == 0, "9 items: all fit");
        helper.assertTrue(OrderBoardLayout.shownIngredients(10) == 8 && OrderBoardLayout.overflowIngredients(10) == 2, "10 items: 8 shown, +2");
        helper.assertTrue(OrderBoardLayout.shownIngredients(14) == 8 && OrderBoardLayout.overflowIngredients(14) == 6, "14 items: 8 shown, +6");
        helper.succeed();
    }

    public static void olderIdenticalOrderIsNotAcceptance(GameTestHelper helper) {
        UUID older = UUID.randomUUID();
        List<WorkshopSnapshot.OrderRow> active = List.of(orderRow(older, Items.DIRT, 3, true));
        helper.assertTrue(OrderBoardLayout.newOrderIndex(active, Set.of(older), new ItemStack(Items.DIRT), 3, true).isEmpty(),
                "An identical older order is not acceptance");
        helper.succeed();
    }

    public static void newOrderIsAcceptance(GameTestHelper helper) {
        UUID older = UUID.randomUUID();
        UUID fresh = UUID.randomUUID();
        List<WorkshopSnapshot.OrderRow> active = List.of(orderRow(older, Items.DIRT, 3, true), orderRow(fresh, Items.DIRT, 3, true));
        helper.assertTrue(OrderBoardLayout.newOrderIndex(active, Set.of(older), new ItemStack(Items.DIRT), 3, true).equals(Optional.of(1)),
                "A new matching order is acceptance at its index");
        helper.assertTrue(OrderBoardLayout.newOrderIndex(active, Set.of(older), new ItemStack(Items.DIRT), 4, true).isEmpty(),
                "A new order with another amount is not acceptance");
        helper.assertTrue(OrderBoardLayout.newOrderIndex(active, Set.of(older), new ItemStack(Items.DIRT), 3, false).isEmpty(),
                "A new order with another toPlayer is not acceptance");
        helper.assertTrue(OrderBoardLayout.newOrderIndex(active, Set.of(older), new ItemStack(Items.STONE), 3, true).isEmpty(),
                "A new order with another item is not acceptance");
        helper.succeed();
    }

    public static void queueScrollShowsRowsWithoutRecords(GameTestHelper helper) {
        int total = 6;
        for (int row : List.of(0, 2, total - 1)) {
            int scroll = OrderBoardLayout.queueScrollForRow(row, total, OrderBoardLayout.QUEUE_ROWS);
            helper.assertTrue(OrderBoardLayout.queueRowIndex(0, row) == row, "Without records the queue row is the active index");
            helper.assertTrue(scroll <= row && row < scroll + OrderBoardLayout.QUEUE_ROWS, "Scroll " + scroll + " shows row " + row);
        }
        helper.assertTrue(OrderBoardLayout.queueScrollForRow(0, total, OrderBoardLayout.QUEUE_ROWS) == 0, "The first row needs no scroll");
        helper.assertTrue(OrderBoardLayout.queueScrollForRow(total - 1, total, OrderBoardLayout.QUEUE_ROWS)
                == OrderBoardLayout.maxScroll(total, OrderBoardLayout.QUEUE_ROWS), "The last row needs the last scroll");
        helper.succeed();
    }

    public static void queueScrollShowsRowsWithRecords(GameTestHelper helper) {
        int records = 2;
        int active = 6;
        int total = records + active;
        for (int activeIndex : List.of(0, 3, active - 1)) {
            int row = OrderBoardLayout.queueRowIndex(records, activeIndex);
            int scroll = OrderBoardLayout.queueScrollForRow(row, total, OrderBoardLayout.QUEUE_ROWS);
            helper.assertTrue(scroll <= row && row < scroll + OrderBoardLayout.QUEUE_ROWS, "Scroll " + scroll + " shows row " + row);
        }
        helper.assertTrue(OrderBoardLayout.queueRowIndex(records, 0) == records, "The first active row follows the records");
        helper.assertTrue(OrderBoardLayout.queueScrollForRow(OrderBoardLayout.queueRowIndex(records, active - 1), total,
                OrderBoardLayout.QUEUE_ROWS) == OrderBoardLayout.maxScroll(total, OrderBoardLayout.QUEUE_ROWS),
                "The last row needs the last scroll");
        helper.succeed();
    }

    public static void previewRequestsAskAfterDebounceAndAgainAfterEmpty(GameTestHelper helper) {
        PreviewRequests previews = new PreviewRequests();
        ItemStack torch = new ItemStack(Items.TORCH);
        previews.want(torch, 3, 0);
        helper.assertTrue(previews.due(PreviewRequests.DEBOUNCE_TICKS - 1) == null, "A preview is not asked for before the debounce");
        PreviewRequests.Ask ask = previews.due(PreviewRequests.DEBOUNCE_TICKS);
        helper.assertTrue(ask != null && ask.amount() == 3 && ItemStack.isSameItemSameComponents(ask.item(), torch) && ask.item().getCount() == 1,
                "The preview is asked for after the debounce, for one of the item and the amount");
        previews.want(ItemStack.EMPTY, 0, PreviewRequests.DEBOUNCE_TICKS);
        helper.assertTrue(previews.due(PreviewRequests.DEBOUNCE_TICKS + PreviewRequests.REFRESH_TICKS) == null,
                "No preview is asked for after the wanted item is empty, not even on refresh");
        previews.want(torch, 3, 100);
        helper.assertTrue(previews.due(100 + PreviewRequests.DEBOUNCE_TICKS - 1) == null,
                "The same item is debounced again after being empty");
        PreviewRequests.Ask again = previews.due(100 + PreviewRequests.DEBOUNCE_TICKS);
        helper.assertTrue(again != null && again.amount() == 3 && ItemStack.isSameItemSameComponents(again.item(), torch),
                "The same item is asked for again after being empty");
        helper.succeed();
    }

    public static void insetTextContrastMeetsMinimum(GameTestHelper helper) {
        double secondaryContrast = wcagContrast(GuiStyles.INSET_COLOR, GuiStyles.INSET_SECONDARY);
        double problemContrast = wcagContrast(GuiStyles.INSET_COLOR, GuiStyles.INSET_PROBLEM);
        helper.assertTrue(secondaryContrast >= 3.5,
                "INSET_SECONDARY contrast against INSET_COLOR is " + secondaryContrast + ", expected >= 3.5");
        helper.assertTrue(problemContrast >= 3.5,
                "INSET_PROBLEM contrast against INSET_COLOR is " + problemContrast + ", expected >= 3.5");
        double tooltipSecondary = wcagContrast(0xFF100010, GuiStyles.EXPLANATION_COLOR);
        double tooltipProblem = wcagContrast(0xFF100010, GuiStyles.MISSING_COLOR);
        helper.assertTrue(tooltipSecondary >= 4.5,
                "EXPLANATION_COLOR contrast on dark tooltip is " + tooltipSecondary + ", expected >= 4.5");
        helper.assertTrue(tooltipProblem >= 4.5,
                "MISSING_COLOR contrast on dark tooltip is " + tooltipProblem + ", expected >= 4.5");
        helper.succeed();
    }

    private static double wcagContrast(int a, int b) {
        double la = relativeLuminance(a);
        double lb = relativeLuminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static double relativeLuminance(int argb) {
        double r = linearize(((argb >> 16) & 0xFF) / 255.0);
        double g = linearize(((argb >> 8) & 0xFF) / 255.0);
        double b = linearize((argb & 0xFF) / 255.0);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double linearize(double channel) {
        return channel <= 0.03928 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4);
    }

    private static WorkshopSnapshot.OrderRow orderRow(UUID id, Item item, int amount, boolean toPlayer) {
        return new WorkshopSnapshot.OrderRow(id, new ItemStack(item), amount, 0, Optional.empty(),
                OrderAccounting.State.QUEUED, List.of(), toPlayer, Optional.empty(), false);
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
