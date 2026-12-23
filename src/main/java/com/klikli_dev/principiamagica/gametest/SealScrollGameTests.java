// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.codedefinedgui.api.widget.ScrollListWidget;
import com.klikli_dev.principiamagica.content.seal.client.SealItemGrid;
import com.klikli_dev.principiamagica.content.seal.client.SealLayout;
import com.klikli_dev.principiamagica.content.seal.client.SealScrollKeeper;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * The scroll of the seal screen's lists and grids. A rebuild of the screen keeps a list or grid in its place, so its scroll survives, and a grid keeps
 * its scroll when its entries change. The library's list does not expose its scroll, so only the grid's scroll is read here.
 */
public class SealScrollGameTests {

    /**
     * A widget kept under a key comes back as the same instance while it stays at its place, a widget at a new place replaces it, and a forgotten one
     * starts anew. Ticking the kept lists must work too.
     */
    public static void keptScrollingWidgetKeepsItsPlace(GameTestHelper helper) {
        SealScrollKeeper<String> keeper = new SealScrollKeeper<>();
        SealItemGrid first = keeper.get("picker", 10, 10, () -> grid(10, 10));
        SealItemGrid again = keeper.get("picker", 10, 10, () -> grid(10, 10));
        helper.assertTrue(again == first, "A widget kept at the same place should come back as the same instance");

        SealItemGrid moved = keeper.get("picker", 20, 10, () -> grid(20, 10));
        helper.assertTrue(moved != first, "A widget at a new place should replace the kept one");

        keeper.forget("picker");
        helper.assertTrue(keeper.get("picker", 20, 10, () -> grid(20, 10)) != moved, "A forgotten widget should be created anew");

        ScrollListWidget<String> list = keeper.get("rules", 0, 0, () -> new ScrollListWidget<String>(0, 0, 80, 40, 10,
                (graphics, entry, row, x, y, width, height, hovered, textColor) -> {
                }, entry -> {
                }));
        ScrollListWidget<String> keptList = keeper.get("rules", 0, 0, () -> null);
        helper.assertTrue(keptList == list, "A kept list should come back as the same instance");
        keeper.tick();
        helper.succeed();
    }

    /**
     * The grid keeps its scroll when its entries are replaced: the wheel moves it, a longer list keeps the scroll, and a list that fits the rows goes
     * back to the top.
     */
    public static void itemGridKeepsItsScrollWhenItsEntriesChange(GameTestHelper helper) {
        int columns = SealLayout.PICKER_COLUMNS;
        int rows = SealLayout.PICKER_ROWS;
        SealItemGrid grid = grid(10, 10);
        grid.setEntries(items((rows + 8) * columns));

        helper.assertTrue(grid.mouseScrolled(11, 11, 0, -1), "The wheel should scroll a grid with more entries than rows");
        helper.assertTrue(grid.mouseScrolled(11, 11, 0, -1), "The wheel should scroll a grid with more entries than rows");
        helper.assertTrue(grid.firstRow() == 2, "Two wheel notches should scroll two rows, the grid is at row " + grid.firstRow());

        grid.setEntries(items((rows + 5) * columns));
        helper.assertTrue(grid.firstRow() == 2, "Entries that still fill the scroll should keep it, the grid is at row " + grid.firstRow());

        grid.setEntries(items(rows * columns));
        helper.assertTrue(grid.firstRow() == 0, "Entries that fit the rows should scroll back to the top, the grid is at row " + grid.firstRow());
        helper.succeed();
    }

    private static SealItemGrid grid(int x, int y) {
        return new SealItemGrid(x, y, SealLayout.PICKER_COLUMNS, SealLayout.PICKER_ROWS, stack -> {
        });
    }

    private static List<ItemStack> items(int count) {
        List<ItemStack> items = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            items.add(new ItemStack(Items.STONE));
        }
        return items;
    }
}
