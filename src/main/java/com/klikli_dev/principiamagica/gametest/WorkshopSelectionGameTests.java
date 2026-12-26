// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.item.StylusClick;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopSelection;
import com.klikli_dev.principiamagica.content.golem.workshop.client.WorkshopHighlights;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopHighlights;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of the stylus's workshop selection: a click on a board selects its workshop, a second click clears it, a board without a workshop selects
 * nothing, and only a player who holds a stylus with the workshop selected is a holder of it.
 */
public class WorkshopSelectionGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos SECOND_BOARD_POS = new BlockPos(1, 2, 6);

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

        ServerPlayer other = MockPlayers.serverPlayer(helper);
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
        helper.assertTrue(WorkshopSelection.toggle(helper.getLevel(), MockPlayers.serverPlayer(helper), stylus, helper.absolutePos(BOARD_POS)).isEmpty(),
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

    /**
     * A golem selected on a held stylus shows the workshop of the golem, its board and parts, with no workshop selected on the stylus: the machines'
     * faces and links are drawn for the golem's selection too. A golem outside any workshop shows nothing, and the next tick sends nothing.
     */
    public static void golemSelectionShowsItsWorkshop(GameTestHelper helper) {
        ServerLevel level = setUpBoard(helper);
        GolemEntity golem = level.getEntitiesOfClass(GolemEntity.class,
                new AABB(Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(-2, 0, -2))),
                        Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(14, 14, 14))))).get(0);
        // Only the golem's owner sees the golem as selected, so the owner holds the stylus, within reach of the golem
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        player.setPos(golem.getX() + 1.0, golem.getY(), golem.getZ());
        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        stylus.set(DataComponentRegistry.STYLUS_SELECTION.get(), golem.getUUID());
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);

        MessageWorkshopHighlights shown = WorkshopSelection.refresh(level, player).orElseThrow();
        helper.assertTrue(boardOf(Optional.of(shown)).equals(Optional.of(helper.absolutePos(BOARD_POS))),
                "A golem selected in a workshop shows the workshop's board");
        helper.assertTrue(WorkshopSelection.refresh(level, player).isEmpty(), "The next tick sends nothing for the same golem");

        stylus.set(DataComponentRegistry.STYLUS_SELECTION.get(), UUID.randomUUID());
        helper.assertTrue(WorkshopSelection.refresh(level, player).orElseThrow().board().isEmpty(),
                "A golem that is not there shows no workshop, and the glow stops");
        helper.succeed();
    }

    /**
     * A selected stylus in the pack shows nothing, and once it comes into a hand the client is sent the workshop, once: the next tick sends nothing.
     */
    public static void selectionShownWhenStylusComesIntoHand(GameTestHelper helper) {
        ServerLevel level = setUpBoard(helper);
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        UUID workshop = WorkshopBoards.at(level, helper.absolutePos(BOARD_POS)).orElseThrow().id();
        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        WorkshopSelection.toggle(level, player, stylus, helper.absolutePos(BOARD_POS));
        // Slot 5 is not the selected hotbar slot, so the stylus is in the pack, not in a hand
        player.getInventory().setItem(5, stylus);

        helper.assertTrue(WorkshopSelection.refresh(level, player).orElseThrow().board().isEmpty(),
                "A selected stylus in the pack is cleared for the client, the glow stops");
        helper.assertTrue(WorkshopSelection.refresh(level, player).isEmpty(), "Nothing is sent again while the pack keeps the stylus");

        player.getInventory().setItem(5, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);
        MessageWorkshopHighlights shown = WorkshopSelection.refresh(level, player).orElseThrow();
        helper.assertTrue(shown.board().equals(Optional.of(GlobalPos.of(level.dimension(), helper.absolutePos(BOARD_POS)))),
                "A stylus that comes into a hand shows its workshop's board");
        helper.assertTrue(WorkshopSelection.holds(player, workshop), "The hand holds the selected workshop");
        helper.assertTrue(WorkshopSelection.refresh(level, player).isEmpty(), "The next tick sends nothing for the same selection");
        helper.succeed();
    }

    /**
     * Two styluses with different workshops in turn: each switch sends the workshop of the stylus now in the hand, never the one before.
     */
    public static void selectionFollowsTheStylusInHand(GameTestHelper helper) {
        ServerLevel level = setUpBoard(helper);
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        BlockPos secondBoard = helper.absolutePos(SECOND_BOARD_POS);
        WorkshopLinkGameTests.placeBoard(helper, SECOND_BOARD_POS);
        WorkshopBoards.open(level, secondBoard);

        ItemStack first = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        ItemStack second = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        WorkshopSelection.toggle(level, player, first, helper.absolutePos(BOARD_POS));
        WorkshopSelection.toggle(level, player, second, secondBoard);

        player.setItemInHand(InteractionHand.MAIN_HAND, first);
        helper.assertTrue(boardOf(WorkshopSelection.refresh(level, player)).equals(Optional.of(helper.absolutePos(BOARD_POS))),
                "The first stylus shows its own board");
        player.setItemInHand(InteractionHand.MAIN_HAND, second);
        helper.assertTrue(boardOf(WorkshopSelection.refresh(level, player)).equals(Optional.of(secondBoard)),
                "The second stylus shows its own board, not the first one's");
        player.setItemInHand(InteractionHand.MAIN_HAND, first);
        helper.assertTrue(boardOf(WorkshopSelection.refresh(level, player)).equals(Optional.of(helper.absolutePos(BOARD_POS))),
                "Switching back shows the first board again");
        helper.succeed();
    }

    /**
     * A player who logs out is told the selection again after the next login: forgetting the player makes the next tick resend it. Without the
     * forgetting nothing is sent.
     */
    public static void selectionIsSentAgainAfterRelog(GameTestHelper helper) {
        ServerLevel level = setUpBoard(helper);
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        WorkshopSelection.toggle(level, player, stylus, helper.absolutePos(BOARD_POS));
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);
        helper.assertTrue(WorkshopSelection.refresh(level, player).isEmpty(), "The toggle has told the client already, so nothing is sent");
        helper.assertTrue(WorkshopSelection.refresh(level, player).isEmpty(), "Without a logout nothing is sent again");

        WorkshopSelection.forget(player.getUUID());
        helper.assertTrue(boardOf(WorkshopSelection.refresh(level, player)).equals(Optional.of(helper.absolutePos(BOARD_POS))),
                "After the logout the next login is told the selection again");
        helper.succeed();
    }

    /**
     * A workshop that is gone is shown as a clear: the sync carries the clear, and the holder is not sent it again on every tick.
     */
    public static void selectionClearsWhenWorkshopIsGone(GameTestHelper helper) {
        ServerLevel level = setUpBoard(helper);
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        UUID workshop = WorkshopBoards.at(level, helper.absolutePos(BOARD_POS)).orElseThrow().id();
        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        WorkshopSelection.toggle(level, player, stylus, helper.absolutePos(BOARD_POS));
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);
        WorkshopSelection.refresh(level, player);

        WorkshopBoards.dissolve(level, workshop);
        helper.assertTrue(WorkshopSelection.current(level, workshop).board().isEmpty(), "A gone workshop is shown as a clear");
        helper.assertTrue(WorkshopSelection.refresh(level, player).isEmpty(), "The holder of the gone workshop is not sent the clear again on every tick");
        helper.succeed();
    }

    /**
     * The client shows the selection only in the board's dimension: another dimension sees no board and no parts.
     */
    public static void highlightShowsOnlyInTheBoardsDimension(GameTestHelper helper) {
        BlockPos board = new BlockPos(3, 60, 3);
        BlockPos part = new BlockPos(5, 60, 3);
        WorkshopHighlights.receive(Optional.of(GlobalPos.of(Level.NETHER, board)), List.of(part), List.of());
        helper.assertTrue(WorkshopHighlights.board(Level.OVERWORLD).isEmpty(), "A board in the nether does not glow in the overworld");
        helper.assertTrue(WorkshopHighlights.parts(Level.OVERWORLD).isEmpty(), "Its parts do not glow in the overworld either");
        helper.assertTrue(WorkshopHighlights.board(Level.NETHER).equals(Optional.of(board)), "The board glows in its own dimension");
        helper.assertTrue(WorkshopHighlights.parts(Level.NETHER).equals(List.of(part)), "The parts glow in the board's dimension");
        WorkshopHighlights.clear();
        helper.assertTrue(WorkshopHighlights.board(Level.NETHER).isEmpty(), "A cleared client shows no board");
        helper.succeed();
    }

    /**
     * The crosshair hint of a board or a part names the click that happens: a board with no golem selects or clears its workshop, a board with a
     * golem connects it, a part asks for a golem without one and links with one.
     */
    public static void boardHintsMatchTheClick(GameTestHelper helper) {
        helper.assertTrue(StylusClick.boardHint(false, true, false) == StylusClick.TargetHint.SELECT_WORKSHOP,
                "A board with a workshop is selected with no golem");
        helper.assertTrue(StylusClick.boardHint(false, true, true) == StylusClick.TargetHint.CLEAR_WORKSHOP,
                "The board of the selected workshop is cleared with no golem");
        helper.assertTrue(StylusClick.boardHint(false, false, false) == StylusClick.TargetHint.SELECT_GOLEM,
                "A board with no workshop asks for a golem, the click there fails without one");
        helper.assertTrue(StylusClick.boardHint(true, true, false) == StylusClick.TargetHint.CONNECT_BOARD,
                "With a golem selected the click connects it to the board");
        helper.assertTrue(StylusClick.boardHint(true, false, false) == StylusClick.TargetHint.CONNECT_BOARD,
                "With a golem selected the click connects it even to a board with no workshop yet");
        helper.assertTrue(StylusClick.partHint(false, false) == StylusClick.TargetHint.SELECT_GOLEM, "A part asks for a golem or a workshop without either");
        helper.assertTrue(StylusClick.partHint(false, true) == StylusClick.TargetHint.TOGGLE_PART_OF_WORKSHOP,
                "With a workshop selected the click links the part to it");
        helper.assertTrue(StylusClick.partHint(true, false) == StylusClick.TargetHint.TOGGLE_PART, "With a golem the click links the part");
        helper.assertTrue(StylusClick.partHint(true, true) == StylusClick.TargetHint.TOGGLE_PART, "With a golem and a workshop the golem's workshop wins");
        helper.succeed();
    }

    /**
     * A board with a workshop and a golem, on the test floor, with the golem's owner.
     */
    private static ServerLevel setUpBoard(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity golem = WorkshopLinkGameTests.golem(helper, GOLEM_POS);
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.assertTrue(WorkshopBoards.connect(owner, level, helper.absolutePos(BOARD_POS), golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        return level;
    }

    private static Optional<BlockPos> boardOf(Optional<MessageWorkshopHighlights> message) {
        return message.flatMap(highlight -> highlight.board().map(GlobalPos::pos));
    }
}
