// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.CraftableCounts;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Gametests of the open order board's menu: it follows the workshop of its board when that is connected, removed or replaced while it is open, and
 * the workshop stops being counted for the player however the menu ends: closed, replaced by another menu, the player logging out, dying, or
 * changing dimension.
 */
public class WorkshopMenuFollowGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos OTHER_BOARD_POS = new BlockPos(1, 2, 6);
    private static final BlockPos SORTED_POS = new BlockPos(4, 2, 0);

    /**
     * A board's menu opened by the player, and the workshop it counts, with the golem's owner.
     */
    private record Connected(ServerLevel level, ServerPlayer owner, UUID workshop) {
    }

    /**
     * Runs the production tick of the open menus for the player.
     */
    private static void tick(ServerPlayer player) {
        OrderBoardMenu.tickMenus(List.of(player), true);
    }

    /**
     * A golem linked to a sorted chest, owned by the player, which is also the player whose menu is opened on the board: the golem is not connected
     * yet. Returns the golem, and places the sorted chest and the board.
     */
    private static GolemEntity golemAndBoard(GameTestHelper helper, ServerPlayer owner) {
        StorageGameTests.buildFloor(helper);
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.TORCH}, 0), new ItemStack(Items.COAL, 16));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH)),
                CraftingGameTests.torchTablet(helper));
        golem.setOwnerUUID(owner.getUUID());
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        // The owner stands next to the board: an open menu ends when its player is out of reach
        Vec3 near = helper.absoluteVec(new Vec3(BOARD_POS.getX() + 0.5, 2, BOARD_POS.getZ() + 1.5));
        owner.teleportTo(helper.getLevel(), near.x, near.y, near.z, Set.of(), 0F, 0F, false);
        return golem;
    }

    /**
     * A board connected to the golem, its owner's menu open on it: the count is on.
     */
    private static Connected connectOpen(GameTestHelper helper) {
        ServerPlayer owner = MockPlayers.serverPlayer(helper);
        GolemEntity golem = golemAndBoard(helper, owner);
        ServerLevel level = helper.getLevel();
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(owner, level, helper.absolutePos(BOARD_POS), golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        UUID workshop = WorkshopBoards.at(level, helper.absolutePos(BOARD_POS)).orElseThrow().id();
        OrderBoardMenu.open(owner, helper.absolutePos(BOARD_POS));
        helper.assertTrue(CraftableCounts.isOpen(workshop), "The open board counts its workshop");
        return new Connected(level, owner, workshop);
    }

    /**
     * A board open with no workshop counts nothing; connecting a golem gives it a workshop, and the open menu follows it on the next tick.
     */
    public static void menuFollowsConnectWhileOpen(GameTestHelper helper) {
        ServerPlayer owner = MockPlayers.serverPlayer(helper);
        GolemEntity golem = golemAndBoard(helper, owner);
        ServerLevel level = helper.getLevel();
        OrderBoardMenu.open(owner, helper.absolutePos(BOARD_POS));
        helper.assertTrue(WorkshopBoards.at(level, helper.absolutePos(BOARD_POS)).isEmpty(), "The board has no workshop yet");

        helper.assertTrue(WorkshopLinkGameTests.connectForTest(owner, level, helper.absolutePos(BOARD_POS), golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        UUID workshop = WorkshopBoards.at(level, helper.absolutePos(BOARD_POS)).orElseThrow().id();
        tick(owner);
        helper.assertTrue(CraftableCounts.isOpen(workshop), "The open menu counts the workshop connected while it is open");
        helper.succeed();
    }

    /**
     * A workshop removed while its board is open stops being counted at the next tick.
     */
    public static void menuStopsCountingRemovedWorkshop(GameTestHelper helper) {
        Connected connected = connectOpen(helper);
        WorkshopBoards.dissolve(connected.level(), connected.workshop());
        tick(connected.owner());
        helper.assertTrue(!CraftableCounts.isOpen(connected.workshop()), "A removed workshop is no longer counted by the open menu");
        helper.succeed();
    }

    /**
     * A board whose workshop is replaced while open moves the count to the new workshop: the old one is no longer counted.
     */
    public static void menuMovesCountToReplacedWorkshop(GameTestHelper helper) {
        Connected connected = connectOpen(helper);
        WorkshopBoards.dissolve(connected.level(), connected.workshop());
        UUID replacement = WorkshopBoards.open(connected.level(), helper.absolutePos(BOARD_POS)).id();
        tick(connected.owner());
        helper.assertTrue(!CraftableCounts.isOpen(connected.workshop()), "The replaced workshop is no longer counted");
        helper.assertTrue(CraftableCounts.isOpen(replacement), "The replacement workshop is counted by the open menu");
        helper.succeed();
    }

    /**
     * Closing the menu ends the count: no viewer is left for the workshop.
     */
    public static void viewerCountEndsOnClose(GameTestHelper helper) {
        Connected connected = connectOpen(helper);
        connected.owner().closeContainer();
        helper.assertTrue(!CraftableCounts.isOpen(connected.workshop()), "Closing the menu leaves no viewer");
        helper.succeed();
    }

    /**
     * Opening another board's menu replaces this one: the first workshop has no viewer left, the second has the one.
     */
    public static void viewerCountEndsOnReplaceByAnotherMenu(GameTestHelper helper) {
        Connected connected = connectOpen(helper);
        WorkshopLinkGameTests.placeBoard(helper, OTHER_BOARD_POS);
        UUID second = WorkshopBoards.open(connected.level(), helper.absolutePos(OTHER_BOARD_POS)).id();
        OrderBoardMenu.open(connected.owner(), helper.absolutePos(OTHER_BOARD_POS));
        helper.assertTrue(!CraftableCounts.isOpen(connected.workshop()), "The menu replaced by another no longer counts the first workshop");
        helper.assertTrue(CraftableCounts.isOpen(second), "The other menu counts the second workshop");
        helper.succeed();
    }

    /**
     * The player logs out while the menu is open: the logout event ends the count, and the next tick does not count it again.
     */
    public static void viewerCountEndsOnLogout(GameTestHelper helper) {
        Connected connected = connectOpen(helper);
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(connected.owner()));
        tick(connected.owner());
        helper.assertTrue(!CraftableCounts.isOpen(connected.workshop()), "A logged out player leaves no viewer");
        helper.succeed();
    }

    /**
     * The player dies while the menu is open: the menu ends, and the count with it.
     */
    public static void viewerCountEndsOnDeath(GameTestHelper helper) {
        Connected connected = connectOpen(helper);
        // A death takes the health to zero first, then the player dies
        connected.owner().setHealth(0);
        connected.owner().die(helper.getLevel().damageSources().generic());
        tick(connected.owner());
        helper.assertTrue(!CraftableCounts.isOpen(connected.workshop()), "A dead player leaves no viewer");
        helper.succeed();
    }

    /**
     * The player changes dimension while the menu is open: the board is not in the new dimension, so the count ends.
     */
    public static void viewerCountEndsOnDimensionChange(GameTestHelper helper) {
        Connected connected = connectOpen(helper);
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        helper.assertTrue(nether != null, "The nether is loaded in the test server");
        Vec3 spot = new Vec3(0.5, 64, 0.5);
        connected.owner().teleportTo(nether, spot.x, spot.y, spot.z, Set.of(), 0F, 0F, false);
        tick(connected.owner());
        helper.assertTrue(!CraftableCounts.isOpen(connected.workshop()), "A player in another dimension leaves no viewer");
        helper.succeed();
    }
}
