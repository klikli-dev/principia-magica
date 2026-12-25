// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.DeliveryRecord;
import com.klikli_dev.principiamagica.content.golem.workshop.DeliveryRecords;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Gametests of the pickup chest and of taking a waiting record: a complete record empties into the workshop's pickup chest when there is room, waits
 * where it is when there is none, and is taken at the board by its player. A cancelled order gives its collected items back to storage, and what has
 * no room waits as a record.
 */
public class WorkshopPickupGameTests {

    /** Sets the pickup chest of the workshop, the way the board's settings do. */
    static void setPickup(ServerLevel level, UUID workshop, Optional<BlockPos> pickup) {
        Workshops.of(level).update(workshop, current -> current.withSettings(current.settings().withPickup(pickup)));
    }

    /** A complete record of four torches for the player: the record of one order, collected and complete. */
    static void waitingRecord(ServerLevel level, UUID workshop, UUID player, ItemStack stack) {
        UUID order = UUID.randomUUID();
        DeliveryRecords.deposit(level, workshop, player, order, stack);
        DeliveryRecords.collected(level, order);
    }

    /** The first record of the workshop, which the scenes make alone. */
    static DeliveryRecord onlyRecord(ServerLevel level, UUID workshop) {
        return WorkshopRecordGameTests.recordsOf(level, workshop).get(0);
    }

    /** Fills every slot of the container with stone, so nothing else fits. */
    static void fillWithStoneChest(ServerLevel level, BlockPos pos) {
        Container container = (Container) level.getBlockEntity(pos);
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            container.setItem(slot, new ItemStack(Items.STONE, 64));
        }
    }

    /**
     * A complete record goes into the pickup chest, and leaves: four torches are in the chest, none in the record.
     */
    public static void pickupChestTakesWaitingRecord(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        WorkshopToPlayerGameTests.beyondCourierReach(scene.owner());
        UUID workshop = scene.workshop().id();
        BlockPos chest = helper.absolutePos(WorkshopPortableGameTests.SORTED_POS);
        setPickup(level, workshop, Optional.of(chest));
        waitingRecord(level, workshop, scene.owner().getUUID(), new ItemStack(Items.TORCH, 4));

        helper.runAfterDelay(60, () -> {
            helper.assertTrue(WorkshopToPlayerGameTests.torchesIn(level, chest) == 4, "The pickup chest takes the complete record");
            helper.assertTrue(WorkshopToPlayerGameTests.recordedFor(level, workshop) == 0, "The record is empty, and leaves");
            helper.succeed();
        });
    }

    /**
     * A full pickup chest takes nothing: the items stay in the record. When the chest has room again, they go in.
     */
    public static void pickupChestFullKeepsItemsThenRoom(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        WorkshopToPlayerGameTests.beyondCourierReach(scene.owner());
        UUID workshop = scene.workshop().id();
        BlockPos chest = helper.absolutePos(WorkshopPortableGameTests.SORTED_POS);
        fillWithStoneChest(level, chest);
        setPickup(level, workshop, Optional.of(chest));
        waitingRecord(level, workshop, scene.owner().getUUID(), new ItemStack(Items.TORCH, 4));

        helper.runAfterDelay(60, () -> {
            helper.assertTrue(WorkshopToPlayerGameTests.torchesIn(level, chest) == 0, "A full chest takes nothing");
            helper.assertTrue(WorkshopToPlayerGameTests.recordedFor(level, workshop) == 4, "The items stay in the record");
            ((Container) level.getBlockEntity(chest)).setItem(0, ItemStack.EMPTY);
            helper.runAfterDelay(60, () -> {
                helper.assertTrue(WorkshopToPlayerGameTests.torchesIn(level, chest) == 4, "The chest takes the record once it has room");
                helper.assertTrue(WorkshopToPlayerGameTests.recordedFor(level, workshop) == 0, "The record is empty, and leaves");
                helper.succeed();
            });
        });
    }

    /**
     * With no pickup chest, the player takes the record at the board: the items go into the inventory, the record leaves, and the chest is not
     * touched.
     */
    public static void noChestTakeGivesItems(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID workshop = scene.workshop().id();
        ServerPlayer owner = scene.owner();
        waitingRecord(level, workshop, owner.getUUID(), new ItemStack(Items.TORCH, 4));
        UUID record = onlyRecord(level, workshop).id();
        int before = WorkshopRecordGameTests.held(owner, Items.TORCH);

        helper.assertTrue(WorkshopBoardActions.apply(owner, scene.board(), WorkshopAction.takeRecord(record)) == WorkshopBoardActions.Outcome.DONE,
                "The player takes the record at the board");
        helper.assertTrue(WorkshopRecordGameTests.held(owner, Items.TORCH) - before == 4, "The player has the four torches");
        helper.assertTrue(Workshops.of(level).record(record).isEmpty(), "The record leaves");
        helper.assertTrue(WorkshopToPlayerGameTests.torchesIn(level, helper.absolutePos(WorkshopPortableGameTests.SORTED_POS)) == 0,
                "No chest is touched");
        helper.succeed();
    }

    /**
     * A full inventory takes nothing at the board: the record keeps its items, and the action says so.
     */
    public static void takeWithFullInventoryKeepsRecord(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID workshop = scene.workshop().id();
        ServerPlayer owner = scene.owner();
        WorkshopRecordGameTests.fillWithStone(owner);
        waitingRecord(level, workshop, owner.getUUID(), new ItemStack(Items.TORCH, 4));
        UUID record = onlyRecord(level, workshop).id();

        helper.assertTrue(WorkshopBoardActions.apply(owner, scene.board(), WorkshopAction.takeRecord(record)) == WorkshopBoardActions.Outcome.NO_ROOM,
                "A full inventory takes nothing");
        helper.assertTrue(WorkshopRecordGameTests.recordCount(level, record) == 4, "The items stay in the record");
        helper.succeed();
    }

    /**
     * Only the workshop's owner sets the pickup chest, and only a linked container is one: a stranger and a container that is not linked are refused,
     * and the owner's choice, or none, is kept.
     */
    public static void pickupChestIsOwnerOnlyAndLinked(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID workshop = scene.workshop().id();
        ServerPlayer stranger = helper.makeMockServerPlayerInLevel();
        stranger.teleportTo(level, scene.board().getX() + 0.5, scene.board().getY(), scene.board().getZ() + 1.5, Set.of(), 0F, 0F, false);
        BlockPos chest = helper.absolutePos(WorkshopPortableGameTests.SORTED_POS);
        BlockPos unlinked = helper.absolutePos(new BlockPos(7, 2, 0));

        helper.assertTrue(WorkshopBoardActions.apply(stranger, scene.board(), WorkshopAction.pickupChest(Optional.of(chest)))
                == WorkshopBoardActions.Outcome.NOT_OWNER, "A stranger may not set the pickup chest");
        helper.assertTrue(WorkshopBoardActions.apply(scene.owner(), scene.board(), WorkshopAction.pickupChest(Optional.of(unlinked)))
                == WorkshopBoardActions.Outcome.BAD_TARGET, "A container that is not linked is refused");
        helper.assertTrue(Workshops.of(level).get(workshop).orElseThrow().settings().pickup().isEmpty(), "Neither refusal changes the setting");
        helper.assertTrue(WorkshopBoardActions.apply(scene.owner(), scene.board(), WorkshopAction.pickupChest(Optional.of(chest)))
                == WorkshopBoardActions.Outcome.DONE, "The owner sets a linked pickup chest");
        helper.assertTrue(Workshops.of(level).get(workshop).orElseThrow().settings().pickup().equals(Optional.of(chest)),
                "The setting is kept");
        helper.succeed();
    }

    /**
     * Cancelling an order with collected items gives them back to storage: the sorted chest takes the three torches, and the record leaves.
     */
    public static void cancelReturnsCollectedToStorage(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID workshop = scene.workshop().id();
        UUID player = scene.owner().getUUID();
        Order order = WorkshopOrders.placeToPlayer(level, workshop, new ItemStack(Items.TORCH), 8, player).order().orElseThrow();
        helper.assertTrue(DeliveryRecords.deposit(level, workshop, player, order.id(), new ItemStack(Items.TORCH, 3)) == 0,
                "Three torches are collected");
        BlockPos chest = helper.absolutePos(WorkshopPortableGameTests.SORTED_POS);

        WorkshopOrders.cancel(level, workshop, order.id());
        helper.assertTrue(WorkshopToPlayerGameTests.torchesIn(level, chest) == 3, "The collected torches go back to storage");
        helper.assertTrue(WorkshopToPlayerGameTests.recordedFor(level, workshop) == 0, "No record is left");
        helper.succeed();
    }

    /**
     * Cancelling with collected items that storage has no room for: they stay as a record that waits for pickup.
     */
    public static void cancelKeepsWhatHasNoRoomAsWaiting(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID workshop = scene.workshop().id();
        UUID player = scene.owner().getUUID();
        BlockPos chest = helper.absolutePos(WorkshopPortableGameTests.SORTED_POS);
        fillWithStoneChest(level, chest);
        Order order = WorkshopOrders.placeToPlayer(level, workshop, new ItemStack(Items.TORCH), 8, player).order().orElseThrow();
        DeliveryRecords.deposit(level, workshop, player, order.id(), new ItemStack(Items.TORCH, 3));

        WorkshopOrders.cancel(level, workshop, order.id());
        helper.assertTrue(WorkshopToPlayerGameTests.torchesIn(level, chest) == 0, "The full storage takes no torch");
        helper.assertTrue(WorkshopRecordGameTests.recordsOf(level, workshop).size() == 1, "The torches stay as one record");
        helper.assertTrue(onlyRecord(level, workshop).stage() == DeliveryRecord.Stage.WAITING_PICKUP, "The record waits for pickup");
        helper.assertTrue(WorkshopToPlayerGameTests.recordedFor(level, workshop) == 3, "All three torches stay in the record");
        helper.succeed();
    }

    /**
     * A record outlives its board: breaking the board deletes nothing, and the record keeps its items for the player.
     */
    public static void boardBrokenKeepsRecord(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID workshop = scene.workshop().id();
        waitingRecord(level, workshop, scene.owner().getUUID(), new ItemStack(Items.TORCH, 4));
        UUID record = onlyRecord(level, workshop).id();

        helper.destroyBlock(WorkshopPortableGameTests.BOARD_POS);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(Workshops.of(level).record(record).map(DeliveryRecord::count).orElse(0) == 4,
                    "The record keeps its four torches after the board is broken");
            helper.succeed();
        });
    }
}
