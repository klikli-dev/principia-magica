// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards.PartResult;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopParts;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;

/**
 * Gametests of which blocks are marked, and when a stylus click on a block is the stylus's own (see {@link StylusItem#suppressesBlockUse}). The
 * allowed machines are marked by a golem or by the board; any other block with an item capability only by the board; denied blocks never.
 */
public class WorkshopMarkingGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 0);
    private static final BlockPos FURNACE_POS = new BlockPos(6, 2, 0);
    private static final BlockPos STAND_POS = new BlockPos(6, 2, 2);
    private static final BlockPos CHEST_POS = new BlockPos(6, 2, 4);
    private static final BlockPos SHELF_POS = new BlockPos(6, 2, 6);

    /**
     * With nothing selected, an unmarked furnace keeps its own use: the stylus does not take the click. A furnace the workshop marks, or a shelf, is
     * the stylus's click.
     */
    public static void nothingSelectedLeavesAnUnmarkedFurnaceUsable(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        WorkshopMachineGameTests.placeFurnace(helper, FURNACE_POS);
        WorkshopLinkGameTests.placeShelf(helper, SHELF_POS);
        ServerLevel level = helper.getLevel();

        helper.assertTrue(!StylusItem.suppressesBlockUse(level, helper.absolutePos(FURNACE_POS), false, false, false),
                "An unmarked furnace with nothing selected keeps its own use");
        helper.assertTrue(StylusItem.suppressesBlockUse(level, helper.absolutePos(SHELF_POS), false, false, false),
                "A tablet shelf is always the stylus's click");
        helper.succeed();
    }

    /**
     * A linked machine is the stylus's click with nothing selected, so its own use does not open it. The server decides it: the link is in the
     * workshop.
     */
    public static void linkedMachineIsTheStylusClick(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        WorkshopMachineGameTests.placeFurnace(helper, FURNACE_POS);
        GolemEntity golem = WorkshopLinkGameTests.golem(helper, GOLEM_POS);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos furnace = helper.absolutePos(FURNACE_POS);
        WorkshopLinkGameTests.connectForTest(player, level, board, golem);
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, furnace, golem) == PartResult.LINKED, "The furnace is marked");

        helper.assertTrue(StylusItem.suppressesBlockUse(level, furnace, false, false, false), "A linked furnace is the stylus's click");
        helper.succeed();
    }

    /**
     * With a workshop selected and no golem, a block the machine tags do not name is marked by the board when it has an item capability: a brewing
     * stand is. With a golem selected it is not a part at all, so it stays an ordinary container for the golem's link.
     */
    public static void boardMarksAnUnnamedBlockButGolemDoesNot(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.setBlock(STAND_POS, Blocks.BREWING_STAND.defaultBlockState());
        GolemEntity golem = WorkshopLinkGameTests.golem(helper, GOLEM_POS);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos stand = helper.absolutePos(STAND_POS);
        WorkshopLinkGameTests.connectForTest(player, level, board, golem);

        helper.assertTrue(!WorkshopParts.canMark(level, stand, false), "An unnamed block is not marked with a golem selected");
        helper.assertTrue(WorkshopParts.canMark(level, stand, true), "An unnamed block with an item capability is marked with the board");
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, stand, golem) == PartResult.NOT_A_PART,
                "A golem does not mark an unnamed block");
        helper.assertTrue(!StylusItem.suppressesBlockUse(level, stand, false, false, false), "An unnamed block with nothing selected keeps its use");
        helper.assertTrue(StylusItem.suppressesBlockUse(level, stand, false, false, true), "With a workshop selected, the stylus takes the click");
        helper.succeed();
    }

    /**
     * Denied blocks are never marked, by a golem or by the board: a chest, a barrel, a hopper, and a shulker box are denied, and a click with a
     * workshop selected on a chest keeps the chest's own use.
     */
    public static void deniedBlocksAreNeverMarked(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        helper.setBlock(CHEST_POS, Blocks.CHEST.defaultBlockState());
        ServerLevel level = helper.getLevel();
        BlockPos chest = helper.absolutePos(CHEST_POS);

        helper.assertTrue(!WorkshopParts.canMark(level, chest, false), "A chest is never marked with a golem selected");
        helper.assertTrue(!WorkshopParts.canMark(level, chest, true), "A chest is never marked with the board");
        helper.assertTrue(WorkshopParts.isDenied(Blocks.BARREL.defaultBlockState()), "A barrel is denied");
        helper.assertTrue(WorkshopParts.isDenied(Blocks.HOPPER.defaultBlockState()), "A hopper is denied");
        helper.assertTrue(WorkshopParts.isDenied(Blocks.SHULKER_BOX.defaultBlockState()), "A shulker box is denied");
        helper.assertTrue(StylusItem.suppressesBlockUse(level, chest, false, false, true), "A chest is intercepted with a workshop selected so its link can be edited");
        helper.assertTrue(!StylusItem.suppressesBlockUse(level, chest, false, false, false), "A chest keeps its own use with nothing selected");
        helper.succeed();
    }

    /**
     * The Imbuing Trough is an allowed machine next to the furnace family and the drying slab, so a golem marks it.
     */
    public static void imbuingTroughIsAnAllowedMachine(GameTestHelper helper) {
        helper.assertTrue(WorkshopParts.isAllowed(BlockRegistry.IMBUING_TROUGH.get().defaultBlockState()), "The Imbuing Trough is an allowed machine");
        helper.assertTrue(WorkshopParts.markable(BlockRegistry.IMBUING_TROUGH.get().defaultBlockState(), false),
                "The Imbuing Trough is marked with a golem");
        helper.succeed();
    }

    /**
     * The golem path keeps the furnace family as before: a furnace is marked with a golem and with the board, and nothing else of the golem's
     * stylus changes.
     */
    public static void allowedMachineIsMarkedWithGolemOrBoard(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        WorkshopMachineGameTests.placeFurnace(helper, FURNACE_POS);
        ServerLevel level = helper.getLevel();
        BlockPos furnace = helper.absolutePos(FURNACE_POS);
        helper.assertTrue(WorkshopParts.canMark(level, furnace, false), "A furnace is marked with a golem");
        helper.assertTrue(WorkshopParts.canMark(level, furnace, true), "A furnace is marked with the board");
        helper.succeed();
    }
}
