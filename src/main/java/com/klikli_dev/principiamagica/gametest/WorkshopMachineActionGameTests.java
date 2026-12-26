// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.Machine;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineSide;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions.Outcome;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Gametests of the actions that set a machine's fuel target and the roles of its sides: the owner of the workshop may, anyone else in reach may not,
 * and an action with a value out of its range, an item that is no fuel, or a position that is no marked machine is refused, and nothing changes.
 */
public class WorkshopMachineActionGameTests {

    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos CHEST_POS = new BlockPos(4, 2, 0);
    private static final BlockPos FURNACE_POS = new BlockPos(6, 2, 0);

    /**
     * The owner sets the fuel target of the marked furnace, the stranger in reach is refused, and so are the values out of range, a non-fuel item, and
     * an unmarked position. The sides are the owner's too, and removing the target works.
     */
    public static void machineFuelAndSidesAreTheOwnersAndValidated(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0), new ItemStack(Items.COAL, 4));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.SORTED));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links,
                WorkshopMachineFlowGameTests.tablet(helper, WorkshopMachineFlowGameTests.vanillaGlass()));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        WorkshopMachineGameTests.placeFurnace(helper, FURNACE_POS);
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos furnace = helper.absolutePos(FURNACE_POS);
        helper.assertTrue(WorkshopBoards.connect(owner, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        helper.assertTrue(WorkshopBoards.togglePart(owner, level, board, furnace, golem) == WorkshopBoards.PartResult.LINKED,
                "The furnace is marked as a machine of the workshop");
        standNear(helper, owner);
        ServerPlayer stranger = MockPlayers.serverPlayer(helper);
        standNear(helper, stranger);

        ItemStack coal = new ItemStack(Items.COAL);
        helper.assertTrue(WorkshopBoardActions.apply(owner, board, WorkshopAction.machineFuel(furnace, coal, 64)) == Outcome.DONE,
                "The owner sets the fuel target to the most a machine keeps");
        helper.assertTrue(fuelOf(level, board, furnace).map(Machine.Fuel::amount).orElse(0) == 64, "The target is 64 coal");

        helper.assertTrue(WorkshopBoardActions.apply(stranger, board, WorkshopAction.machineFuel(furnace, coal, 2)) == Outcome.NOT_OWNER,
                "A stranger in reach may not set the fuel target");
        helper.assertTrue(WorkshopBoardActions.apply(stranger, board, WorkshopAction.machineFuel(furnace, coal, 0)) == Outcome.NOT_OWNER,
                "A stranger in reach may not remove the fuel target");
        helper.assertTrue(WorkshopBoardActions.apply(stranger, board, WorkshopAction.machineSide(furnace, Direction.UP, MachineSide.ANY))
                == Outcome.NOT_OWNER, "A stranger in reach may not change a side");
        helper.assertTrue(fuelOf(level, board, furnace).map(Machine.Fuel::amount).orElse(0) == 64, "The stranger's actions changed nothing");
        helper.assertTrue(sideOf(level, board, furnace, Direction.UP) == MachineSide.INPUT, "The stranger did not change the input side");

        helper.assertTrue(WorkshopBoardActions.apply(owner, board, WorkshopAction.machineFuel(furnace, coal, 65)) == Outcome.REFUSED,
                "A target above the most a machine keeps is refused");
        helper.assertTrue(WorkshopBoardActions.apply(owner, board, WorkshopAction.machineFuel(furnace, coal, -1)) == Outcome.REFUSED,
                "A negative target is refused");
        helper.assertTrue(WorkshopBoardActions.apply(owner, board, WorkshopAction.machineFuel(furnace, new ItemStack(Items.STONE), 4)) == Outcome.REFUSED,
                "A stone is no fuel, and is refused");
        helper.assertTrue(WorkshopBoardActions.apply(owner, board, WorkshopAction.machineFuel(helper.absolutePos(CHEST_POS), coal, 4)) == Outcome.NOT_FOUND,
                "A chest is no marked machine");
        helper.assertTrue(WorkshopBoardActions.apply(owner, board, WorkshopAction.machineSide(furnace, Direction.UP, MachineSide.ANY)) == Outcome.DONE,
                "The owner changes the side");
        helper.assertTrue(sideOf(level, board, furnace, Direction.UP) == MachineSide.ANY, "The owner's side is the one kept");
        helper.assertTrue(WorkshopBoardActions.apply(owner, board, new WorkshopAction(WorkshopAction.Kind.SET_MACHINE_SIDE, Optional.empty(),
                Optional.of(furnace), ItemStack.EMPTY, 0, 99, 0, false)) == Outcome.REFUSED, "A side that does not exist is refused");
        helper.assertTrue(WorkshopBoardActions.apply(owner, board, new WorkshopAction(WorkshopAction.Kind.SET_MACHINE_SIDE, Optional.empty(),
                Optional.of(furnace), ItemStack.EMPTY, 99, 0, 0, false)) == Outcome.REFUSED, "A role that does not exist is refused");
        helper.assertTrue(fuelOf(level, board, furnace).map(Machine.Fuel::amount).orElse(0) == 64, "The refused actions changed nothing");

        helper.assertTrue(WorkshopBoardActions.apply(owner, board, WorkshopAction.machineFuel(furnace, coal, 0)) == Outcome.DONE,
                "The owner removes the fuel target");
        helper.assertTrue(fuelOf(level, board, furnace).isEmpty(), "The machine has no fuel target any more");
        helper.succeed();
    }

    /**
     * The fuel target of the machine at the position, if the workshop of the board marks one there.
     */
    private static Optional<Machine.Fuel> fuelOf(ServerLevel level, BlockPos board, BlockPos machine) {
        return machineAt(level, board, machine).flatMap(Machine::fuel);
    }

    private static MachineSide sideOf(ServerLevel level, BlockPos board, BlockPos machine, Direction side) {
        return machineAt(level, board, machine).map(found -> found.sideOf(side)).orElse(MachineSide.ANY);
    }

    private static Optional<Machine> machineAt(ServerLevel level, BlockPos board, BlockPos machine) {
        Optional<Workshop> workshop = WorkshopBoards.at(level, board);
        return workshop.flatMap(found -> found.partAt(machine)).flatMap(WorkshopPart::machine);
    }

    /**
     * Moves the player next to the board, within reach.
     */
    private static void standNear(GameTestHelper helper, ServerPlayer player) {
        Vec3 near = helper.absoluteVec(new Vec3(BOARD_POS.getX() + 0.5, 2, BOARD_POS.getZ() + 1.5));
        player.teleportTo(helper.getLevel(), near.x, near.y, near.z, Set.of(), 0F, 0F, false);
    }
}
