// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions.Outcome;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

/**
 * Gametests of what the order board's Machines list shows and what it may do: a marked machine's row carries its fuel target, the fuel it holds and
 * its sides, and clearing the batch of a machine that runs none changes nothing, for the owner and for anyone else in reach, since clearing is for
 * whoever may cancel an order.
 */
public class BoardMachinesGameTests {

    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos FURNACE_POS = new BlockPos(6, 2, 0);

    /**
     * The owner sets the fuel target of the marked furnace; the board's snapshot then lists the furnace with that target, its block, and its sides, and
     * the machine is loaded.
     */
    public static void machineRowCarriesFuelAndSides(GameTestHelper helper) {
        Scene scene = setUp(helper);
        helper.assertTrue(WorkshopBoardActions.apply(scene.owner(), scene.board(), WorkshopAction.machineFuel(scene.furnace(),
                new ItemStack(Items.COAL), 16)) == Outcome.DONE, "The owner sets the fuel target");

        WorkshopSnapshot.MachineRow row = machines(scene).stream().filter(found -> found.pos().equals(scene.furnace())).findFirst().orElseThrow(
                () -> new AssertionError("The machine is listed in the workshop's snapshot"));
        helper.assertTrue(row.loaded(), "A loaded machine is listed as loaded");
        helper.assertTrue(row.fuelTarget() == 16, "The row carries the fuel target");
        helper.assertTrue(row.fuel().is(Items.COAL), "The row carries the target's fuel");
        helper.assertTrue(row.batch().isEmpty(), "A machine that runs no batch has no batch row");
        helper.assertTrue(row.sides().size() == Direction.values().length, "The row carries a side for each face of the machine");
        helper.succeed();
    }

    /**
     * Clearing the batch of a machine that runs none changes nothing, and the answer is the same for the owner and for a player in reach who is not
     * the owner: clearing is not the owner's alone, so the answer is not "not owner".
     */
    public static void clearWithoutBatchChangesNothing(GameTestHelper helper) {
        Scene scene = setUp(helper);
        ServerPlayer stranger = MockPlayers.serverPlayer(helper);
        standNear(helper, stranger);

        helper.assertTrue(WorkshopBoardActions.apply(scene.owner(), scene.board(), WorkshopAction.clearMachine(scene.furnace())) == Outcome.NOT_FOUND,
                "The owner clears a machine with no batch: nothing is found to clear");
        helper.assertTrue(WorkshopBoardActions.apply(stranger, scene.board(), WorkshopAction.clearMachine(scene.furnace())) == Outcome.NOT_FOUND,
                "A player in reach who is not the owner gets the same answer: clearing is for whoever may cancel an order");
        helper.assertTrue(machines(scene).stream().allMatch(row -> row.batch().isEmpty()), "No batch was created or changed");
        helper.succeed();
    }

    private record Scene(ServerLevel level, ServerPlayer owner, BlockPos board, BlockPos furnace, Workshop workshop) {
    }

    /**
     * A floor with a board whose workshop has a furnace marked through the golem, and the owner next to the board.
     */
    private static Scene setUp(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        WorkshopMachineGameTests.placeFurnace(helper, FURNACE_POS);
        GolemEntity golem = WorkshopLinkGameTests.golem(helper, GOLEM_POS);
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos furnace = helper.absolutePos(FURNACE_POS);
        helper.assertTrue(WorkshopBoards.connect(owner, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED, "The golem connects to the board");
        helper.assertTrue(WorkshopBoards.togglePart(owner, level, board, furnace, golem) == WorkshopBoards.PartResult.LINKED, "The furnace is marked");
        standNear(helper, owner);
        Workshop workshop = WorkshopBoards.at(level, board).orElseThrow();
        return new Scene(level, owner, board, furnace, workshop);
    }

    private static List<WorkshopSnapshot.MachineRow> machines(Scene scene) {
        Workshop current = Workshops.of(scene.level()).get(scene.workshop().id()).orElseThrow();
        return WorkshopSnapshot.build(scene.level(), current, List.of(), List.of()).info().machines();
    }

    /**
     * Moves the player next to the board, within reach.
     */
    private static void standNear(GameTestHelper helper, ServerPlayer player) {
        Vec3 near = helper.absoluteVec(new Vec3(BOARD_POS.getX() + 0.5, 2, BOARD_POS.getZ() + 1.5));
        player.teleportTo(helper.getLevel(), near.x, near.y, near.z, Set.of(), 0F, 0F, false);
    }
}
