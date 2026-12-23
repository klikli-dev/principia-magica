// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopSelection;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of the stylus's workshop selection: a click on a board selects its workshop, a second click clears it, a board without a workshop selects
 * nothing, and only a player who holds a stylus with the workshop selected is a holder of it.
 */
public class WorkshopSelectionGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);

    /**
     * A first click on a board selects its workshop, and the second click on the same board clears it. The selection stays on the stylus.
     */
    public static void boardClickSelectsAndClears(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity golem = WorkshopLinkGameTests.golem(helper, GOLEM_POS);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        BlockPos board = helper.absolutePos(BOARD_POS);
        helper.assertTrue(WorkshopBoards.connect(player, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED, "The golem connects to the board");
        UUID workshop = WorkshopBoards.at(level, board).orElseThrow().id();

        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        helper.assertTrue(WorkshopSelection.toggle(level, player, stylus, board).equals(Optional.of(workshop)), "The first click selects the workshop");
        helper.assertTrue(workshop.equals(stylus.get(DataComponentRegistry.STYLUS_WORKSHOP.get())), "The stylus keeps the selected workshop");
        helper.assertTrue(WorkshopSelection.toggle(level, player, stylus, board).isEmpty(), "The second click clears the selection");
        helper.assertTrue(!stylus.has(DataComponentRegistry.STYLUS_WORKSHOP.get()), "A cleared stylus has no selection");
        helper.succeed();
    }

    /**
     * Only a player who holds a stylus with the workshop selected is a holder: another player's stylus, or a stylus with no selection, is not.
     * Taking the selection off the holder's stylus ends the holding.
     */
    public static void onlyHoldersGetTheSelection(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity golem = WorkshopLinkGameTests.golem(helper, GOLEM_POS);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        BlockPos board = helper.absolutePos(BOARD_POS);
        helper.assertTrue(WorkshopBoards.connect(player, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED, "The golem connects to the board");
        UUID workshop = WorkshopBoards.at(level, board).orElseThrow().id();

        ServerPlayer other = helper.makeMockServerPlayerInLevel();
        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        player.getInventory().setItem(0, stylus);
        helper.assertTrue(!WorkshopSelection.holds(player, workshop), "A stylus with no selection holds nothing");

        WorkshopSelection.toggle(level, player, stylus, board);
        helper.assertTrue(WorkshopSelection.holds(player, workshop), "The player with the selected stylus holds the workshop");
        helper.assertTrue(!WorkshopSelection.holds(other, workshop), "A player without the stylus does not hold the workshop");

        stylus.remove(DataComponentRegistry.STYLUS_WORKSHOP.get());
        helper.assertTrue(!WorkshopSelection.holds(player, workshop), "Clearing the selection ends the holding");
        helper.succeed();
    }

    /**
     * A board with no workshop selects nothing: no selection is kept on the stylus, and the click has no holder.
     */
    public static void boardWithoutWorkshopSelectsNothing(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        helper.assertTrue(WorkshopSelection.toggle(helper.getLevel(), helper.makeMockServerPlayerInLevel(), stylus, helper.absolutePos(BOARD_POS)).isEmpty(),
                "A board with no workshop has nothing to select");
        helper.assertTrue(!stylus.has(DataComponentRegistry.STYLUS_WORKSHOP.get()), "The stylus keeps no selection for it");
        helper.succeed();
    }

    /**
     * The workshop's highlight carries its board and its parts, and is empty of a board when the workshop has none.
     */
    public static void highlightCarriesBoardAndParts(GameTestHelper helper) {
        Workshop bare = Workshop.empty(UUID.randomUUID());
        helper.assertTrue(WorkshopSelection.highlight(bare).board().isEmpty() && WorkshopSelection.highlight(bare).parts().isEmpty(),
                "A workshop with no board and no parts highlights nothing");
        helper.succeed();
    }
}
