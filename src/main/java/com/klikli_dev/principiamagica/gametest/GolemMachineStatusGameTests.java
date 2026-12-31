// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlockEntity;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of the golem status that comes from the machines of its recipe: NO_MACHINE, NO_FREE_MACHINE. A golem shows one only while it is idle
 * for that reason, and each status is reached in a real run and left again.
 */
public class GolemMachineStatusGameTests {

    /**
     * The ticks a status has to show in; the test fails if it never does.
     */
    private static final int SHOWN_WITHIN = 400;

    /**
     * Runs until the golem shows the status, which it does only while idle: then the leave action is done, and the test succeeds once the golem
     * shows another status.
     */
    private static void showsAndLeaves(GameTestHelper helper, GolemEntity golem, GolemStatus status, Runnable leave) {
        boolean[] entered = {false};
        boolean[] done = {false};
        helper.onEachTick(() -> {
            if (done[0]) {
                return;
            }
            if (helper.getTick() >= SHOWN_WITHIN) {
                helper.assertTrue(false, entered[0]
                        ? "The golem still shows " + status + " after the leave action, it shows " + golem.getStatus()
                        : "The golem never showed " + status + ", it shows " + golem.getStatus());
            }
            GolemStatus now = golem.getStatus();
            if (!entered[0]) {
                if (now == status) {
                    helper.assertTrue(golem.getCraftRun() == null, "A golem shows " + status + " only while it is idle, it has a run");
                    entered[0] = true;
                    leave.run();
                }
            } else if (now != status) {
                done[0] = true;
                helper.succeed();
            }
        });
    }

    /**
     * A chest with sand, and a golem that makes glass from it in a machine: the order is placed a few ticks in, once the golem is a member of the
     * workshop.
     */
    private static GolemEntity glassGolem(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0),
                new ItemStack(Items.SAND, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        return WorkshopNoFuelGameTests.golemWith(helper, WorkshopNoFuelGameTests.GOLEM_POS, links, WorkshopMachineFlowGameTests.vanillaGlass());
    }

    /**
     * No machine of the kind is marked, so the golem shows NO_MACHINE. Marking a furnace that makes glass ends it.
     */
    public static void golemShowsNoMachineUntilOneIsMarked(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GolemEntity golem = glassGolem(helper);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(golem));
        BlockPos board = helper.absolutePos(WorkshopMachineRunGameTests.BOARD_POS);
        BlockPos furnace = helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS);
        helper.runAfterDelay(5, () -> WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 1, Optional.empty(),
                Optional.of(player.getUUID())));
        showsAndLeaves(helper, golem, GolemStatus.NO_MACHINE, () -> helper.assertTrue(
                WorkshopBoards.togglePart(player, level, board, furnace, golem) == WorkshopBoards.PartResult.LINKED, "The furnace is marked"));
    }

    /**
     * The only marked furnace is busy with another order's batch, which makes nothing, so the golem shows NO_FREE_MACHINE. Taking the batch out
     * frees the furnace, and the golem leaves the status.
     */
    public static void golemShowsNoFreeMachineWhileItsMachineIsBusy(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GolemEntity golem = glassGolem(helper);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        GlobalPos key = GlobalPos.of(level.dimension(), helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS));
        WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));
        helper.runAfterDelay(5, () -> WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 1, Optional.empty(),
                Optional.of(player.getUUID())));
        Workshops.of(level).putBatch(MachineBatch.started(workshop.id(), key,
                new CraftPurpose.Order(UUID.randomUUID(), helper.absolutePos(WorkshopMachineRunGameTests.CHEST_POS)),
                WorkshopMachineFlowGameTests.vanillaGlass(), 1));
        showsAndLeaves(helper, golem, GolemStatus.NO_FREE_MACHINE, () -> {
            Workshops.of(level).removeBatch(key);
            MachineBatches.unreserve(key);
        });
    }

    /**
     * In a single-step workshop (no archive) with cobblestone->stone (furnace) and stone->stone bricks (bench), ordering stone bricks first reports
     * MISSING_INGREDIENT. Ordering stone then starts smelting it in the furnace. While waiting for the furnace batch to finish, the golem must NOT
     * show an error status for stone bricks; it shows WAITING_MACHINE while idle and eventually delivers all 4 stone bricks.
     */
    public static void golemWaitsForMachineWithoutError(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();

        MachineRecipe smeltStoneRecipe = new MachineRecipe(
                Identifier.fromNamespaceAndPath("minecraft", "furnace"),
                List.of(new MachineRecipe.Input(new ItemStack(Items.COBBLESTONE), 1)),
                new ItemStack(Items.STONE),
                Optional.empty(),
                Optional.empty());
        ItemStack smeltStone = new ItemStack(ItemRegistry.RECIPE_TABLET.get());
        helper.assertTrue(RecipeTabletItem.writeMachine(smeltStone, smeltStoneRecipe), "The cobblestone->stone tablet is written");
        ItemStack stoneBricks = CraftingGameTests.tablet(helper, Items.STONE, Items.STONE, null, Items.STONE, Items.STONE, null, null, null, null);

        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS,
                CraftingGameTests.stock(new Item[]{Items.STONE_BRICKS}, 0),
                new ItemStack(Items.COBBLESTONE, 4));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = WorkshopNoFuelGameTests.golemWith(helper, WorkshopNoFuelGameTests.GOLEM_POS, links, smeltStoneRecipe);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        BlockPos boardAbs = helper.absolutePos(WorkshopMachineRunGameTests.BOARD_POS);

        BlockPos shelfRel = new BlockPos(5, 2, 0);
        helper.setBlock(shelfRel, BlockRegistry.TABLET_SHELF.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        TabletShelfBlockEntity shelf = (TabletShelfBlockEntity) level.getBlockEntity(helper.absolutePos(shelfRel));
        helper.assertTrue(shelf != null && shelf.addTablet(smeltStone) && shelf.addTablet(stoneBricks), "Both tablets go on the shelf");
        helper.assertTrue(WorkshopBoards.togglePart(player, level, boardAbs, helper.absolutePos(shelfRel), golem)
                == WorkshopBoards.PartResult.LINKED, "The shelf is linked");

        BlockPos matRel = new BlockPos(6, 2, 2);
        WorkshopLinkGameTests.addMat(helper, boardAbs, matRel);
        WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));

        // 1. Order Stone Bricks (no stone in storage -> MISSING_INGREDIENT)
        helper.runAfterDelay(5, () -> WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.STONE_BRICKS), 4,
                Optional.empty(), Optional.of(player.getUUID())));

        boolean[] orderedStone = {false};
        boolean[] sawWaitingMachine = {false};
        boolean[] batchStarted = {false};
        helper.onEachTick(() -> {
            if (!orderedStone[0]) {
                if (golem.getStatus() == GolemStatus.MISSING_INGREDIENT) {
                    orderedStone[0] = true;
                    WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.STONE), 4,
                            Optional.empty(), Optional.of(player.getUUID()));
                }
                return;
            }
            boolean hasBatch = Workshops.of(level).batchesOf(workshop.id()).stream().anyMatch(batch -> batch.claim() > 0);
            if (hasBatch) {
                batchStarted[0] = true;
                GolemStatus status = golem.getStatus();
                helper.assertTrue(!status.isProblem(),
                        "While waiting for the furnace batch, golem must not show error status, got " + status);
                if (status == GolemStatus.WAITING_MACHINE && golem.getCraftRun() == null) {
                    sawWaitingMachine[0] = true;
                }
            }
        });

        helper.succeedWhen(() -> {
            helper.assertTrue(batchStarted[0], "The furnace batch started");
            helper.assertTrue(sawWaitingMachine[0], "The golem showed WAITING_MACHINE while waiting on the furnace");
            helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.STONE_BRICKS) == 4,
                    "All 4 stone bricks are delivered, got "
                            + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.STONE_BRICKS));
        });
    }

}
