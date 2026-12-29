// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopPreview;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of the order states that come from the machines: an order that only a machine makes says that no machine of the kind is marked, or that
 * a marked one is busy. Each state is reached in a run and left again.
 */
public class WorkshopOrderStateGameTests {

    /**
     * The state of the open order, or finished if the order is no longer open, which is how a delivered order leaves the open list.
     */
    private static OrderAccounting.State stateOf(ServerLevel level, UUID workshopId, UUID orderId) {
        Workshop found = Workshops.of(level).get(workshopId).orElseThrow();
        Optional<Order> open = found.order(orderId);
        return open.isEmpty() ? OrderAccounting.State.FINISHED : OrderAccounting.stateOf(level, found, open.get());
    }

    /**
     * An order for glass, which only a furnace makes, says that no machine of the kind is marked. Once the furnace is marked, the state moves on from
     * NO_MACHINE and the order is made.
     */
    public static void orderSaysNoMachineUntilOneIsMarked(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0),
                new ItemStack(Items.SAND, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = WorkshopNoFuelGameTests.golemWith(helper, WorkshopNoFuelGameTests.GOLEM_POS, links, WorkshopMachineFlowGameTests.vanillaGlass());
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        // The furnace stands but is not marked: the board knows no machine of the kind
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(golem));
        UUID order = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 1, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();

        boolean[] said = {false};
        boolean[] marked = {false};
        helper.onEachTick(() -> {
            if (!marked[0] && stateOf(level, workshop.id(), order) == OrderAccounting.State.NO_MACHINE) {
                said[0] = true;
            }
        });
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(said[0], "With no furnace marked, the order says NO_MACHINE, it is " + stateOf(level, workshop.id(), order));
            helper.assertTrue(WorkshopBoards.togglePart(player, level, helper.absolutePos(WorkshopMachineRunGameTests.BOARD_POS),
                    helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS), golem) == WorkshopBoards.PartResult.LINKED,
                    "The furnace is marked now");
            marked[0] = true;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(marked[0], "The furnace is marked after the first check");
            OrderAccounting.State state = stateOf(level, workshop.id(), order);
            helper.assertTrue(state != OrderAccounting.State.NO_MACHINE && state != OrderAccounting.State.WAITING_MACHINE,
                    "Once a furnace is marked the order leaves NO_MACHINE, it is " + state);
        });
    }

    /**
     * A marked furnace runs another order's batch, so no golem can feed it: the order says WAITING_MACHINE. When the batch is gone the furnace is free,
     * and the order leaves that state.
     */
    public static void orderWaitsForAFreeMarkedMachine(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0),
                new ItemStack(Items.SAND, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = WorkshopNoFuelGameTests.golemWith(helper, WorkshopNoFuelGameTests.GOLEM_POS, links, WorkshopMachineFlowGameTests.vanillaGlass());
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        GlobalPos key = GlobalPos.of(level.dimension(), helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS));
        UUID order = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 1, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();
        // Another order's batch takes the furnace; the batch makes nothing, since the furnace has no fuel and no input
        Workshops.of(level).putBatch(MachineBatch.started(workshop.id(), key,
                new CraftPurpose.Order(UUID.randomUUID(), helper.absolutePos(WorkshopMachineRunGameTests.CHEST_POS)),
                WorkshopMachineFlowGameTests.vanillaGlass(), 1));

        boolean[] busy = {false};
        helper.onEachTick(() -> {
            if (stateOf(level, workshop.id(), order) == OrderAccounting.State.WAITING_MACHINE) {
                busy[0] = true;
            }
        });
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(busy[0], "While the furnace holds another batch, the order says WAITING_MACHINE, it is "
                    + stateOf(level, workshop.id(), order));
            Workshops.of(level).removeBatch(key);
            MachineBatches.unreserve(key);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(busy[0], "The order was seen waiting for a free machine");
            OrderAccounting.State state = stateOf(level, workshop.id(), order);
            helper.assertTrue(state != OrderAccounting.State.WAITING_MACHINE, "Once the furnace is free the order leaves WAITING_MACHINE, it is " + state);
        });
    }

    /**
     * The batch of a glass order gets no fuel and no output. It waits far beyond the former time limit with the order still open and processing;
     * adding coal lights the furnace, the batch gives its glass, and the order is finished.
     */
    public static void orderWaitsWithoutFuelThenFinishes(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0),
                new ItemStack(Items.SAND, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = WorkshopNoFuelGameTests.golemWith(helper, WorkshopNoFuelGameTests.GOLEM_POS, links,
                WorkshopMachineRunGameTests.glassRecipe(Optional.empty()));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        UUID order = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 1, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();
        GlobalPos key = GlobalPos.of(level.dimension(), helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS));

        // 1500 ticks are 75 seconds, far beyond the former default time limit of 60
        helper.runAfterDelay(1500, () -> {
            helper.assertTrue(Workshops.of(level).batchAt(key).isPresent(), "The batch still waits in the furnace");
            helper.assertTrue(stateOf(level, workshop.id(), order) == OrderAccounting.State.PROCESSING,
                    "The waiting batch shows as processing, it is " + stateOf(level, workshop.id(), order));
            helper.assertTrue(!stateOf(level, workshop.id(), order).needsAction(), "Waiting for a machine is not a problem");
            WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(stateOf(level, workshop.id(), order) == OrderAccounting.State.FINISHED,
                    "The order is finished once the glass is delivered, it is " + stateOf(level, workshop.id(), order));
        });
    }

    /**
     * A batch whose results are all made: the glass waits in the furnace's result slot with no input and no fuel, the golems collect it and the
     * order finishes.
     */
    public static void orderWithResultsMadeFinishes(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0),
                new ItemStack(Items.SAND, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = WorkshopNoFuelGameTests.golemWith(helper, WorkshopNoFuelGameTests.GOLEM_POS, links,
                WorkshopMachineRunGameTests.glassRecipe(Optional.empty()));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        UUID order = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 1, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();

        boolean[] made = {false};
        GlobalPos key = GlobalPos.of(level.dimension(), helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS));
        helper.onEachTick(() -> {
            if (!made[0] && Workshops.of(level).batchAt(key).isPresent()) {
                // The chest gives no more sand, so the furnace's input stays empty once the results are set
                helper.getBlockEntity(WorkshopMachineRunGameTests.CHEST_POS, ChestBlockEntity.class).clearContent();
                var furnace = WorkshopMachineRunGameTests.furnace(helper);
                furnace.setItem(0, ItemStack.EMPTY);
                furnace.setItem(1, ItemStack.EMPTY);
                furnace.setItem(2, new ItemStack(Items.GLASS));
                made[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(made[0], "The batch of the order exists, so the furnace can be given its results");
            helper.assertTrue(stateOf(level, workshop.id(), order) == OrderAccounting.State.FINISHED,
                    "The order is finished once the results are collected, it is " + stateOf(level, workshop.id(), order));
        });
    }

    /**
     * The preview of a glass order names the machine it needs, a furnace, and whether one is marked. Before the furnace is marked the preview says it is
     * not, and once it is marked the preview says it is. The order itself is not refused in either case.
     */
    public static void previewNamesTheMachineAndWhetherItIsMarked(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0),
                new ItemStack(Items.SAND, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = WorkshopNoFuelGameTests.golemWith(helper, WorkshopNoFuelGameTests.GOLEM_POS, links, WorkshopMachineFlowGameTests.vanillaGlass());
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(golem));

        helper.runAfterDelay(2, () -> {
            WorkshopOrders.Preview before = WorkshopOrders.preview(level, Workshops.of(level).get(workshop.id()).orElseThrow(),
                    new ItemStack(Items.GLASS), 1).orElseThrow();
            helper.assertTrue(before.machine().is(Items.FURNACE), "The preview names the furnace the glass needs, it names " + before.machine());
            helper.assertTrue(!before.marked(), "No furnace is marked yet, the preview says so");
            helper.assertTrue(WorkshopBoards.togglePart(player, level, helper.absolutePos(WorkshopMachineRunGameTests.BOARD_POS),
                    helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS), golem) == WorkshopBoards.PartResult.LINKED,
                    "The furnace is marked");
        });
        helper.runAfterDelay(4, () -> {
            WorkshopOrders.Preview after = WorkshopOrders.preview(level, Workshops.of(level).get(workshop.id()).orElseThrow(),
                    new ItemStack(Items.GLASS), 1).orElseThrow();
            helper.assertTrue(after.marked(), "Once the furnace is marked the preview says it is");
            helper.assertTrue(after.machine().is(Items.FURNACE), "The machine stays the furnace, it is " + after.machine());
            helper.succeed();
        });
    }

    /**
     * The order states and the preview statuses come off the wire by their ordinal. Each one round trips, and an unknown ordinal is rejected: it is not
     * shown as another state, nor wrapped around to one.
     */
    public static void unknownStatesAreRejectedOnTheWire(GameTestHelper helper) {
        for (OrderAccounting.State state : OrderAccounting.State.values()) {
            ByteBuf buf = Unpooled.buffer();
            OrderAccounting.State.STREAM_CODEC.encode(buf, state);
            helper.assertTrue(OrderAccounting.State.STREAM_CODEC.decode(buf) == state, "The state round trips: " + state);
            buf.release();
        }
        for (WorkshopPreview.Status status : WorkshopPreview.Status.values()) {
            ByteBuf buf = Unpooled.buffer();
            WorkshopPreview.Status.STREAM_CODEC.encode(buf, status);
            helper.assertTrue(WorkshopPreview.Status.STREAM_CODEC.decode(buf) == status, "The status round trips: " + status);
            buf.release();
        }

        ByteBuf unknownState = Unpooled.buffer();
        ByteBufCodecs.VAR_INT.encode(unknownState, OrderAccounting.State.values().length + 3);
        helper.assertTrue(rejects(() -> OrderAccounting.State.STREAM_CODEC.decode(unknownState)), "An order state beyond the last one is rejected");
        unknownState.release();

        ByteBuf unknownStatus = Unpooled.buffer();
        ByteBufCodecs.VAR_INT.encode(unknownStatus, -1);
        helper.assertTrue(rejects(() -> WorkshopPreview.Status.STREAM_CODEC.decode(unknownStatus)), "A negative preview status is rejected");
        unknownStatus.release();
        helper.succeed();
    }

    private static boolean rejects(Runnable decode) {
        try {
            decode.run();
            return false;
        } catch (DecoderException expected) {
            return true;
        }
    }

    /**
     * A furnace with fuel from the start smelts the batch: while the batch runs the order says PROCESSING, which is not an error, and the order then
     * finishes.
     */
    public static void orderShowsProcessingWhileTheFurnaceSmelts(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0),
                new ItemStack(Items.SAND, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = WorkshopNoFuelGameTests.golemWith(helper, WorkshopNoFuelGameTests.GOLEM_POS, links, WorkshopMachineFlowGameTests.vanillaGlass());
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));
        UUID order = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 2, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();

        boolean[] processing = {false};
        helper.onEachTick(() -> {
            if (stateOf(level, workshop.id(), order) == OrderAccounting.State.PROCESSING) {
                processing[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(processing[0], "While the furnace smelts the batch, the order says PROCESSING");
            helper.assertTrue(stateOf(level, workshop.id(), order) == OrderAccounting.State.FINISHED,
                    "The order is finished once the glass is delivered, it is " + stateOf(level, workshop.id(), order));
        });
    }
}
