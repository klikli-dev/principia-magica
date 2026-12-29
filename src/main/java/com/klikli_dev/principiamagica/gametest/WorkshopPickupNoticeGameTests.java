// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.DeliveryRecord;
import com.klikli_dev.principiamagica.content.golem.workshop.DeliveryRecords;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderMessages;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of the states and the messages of the delivery records: an order to the player is collecting while golems work on it, a complete record
 * waits for pickup and is not asleep, and the player is told once when the items wait for them, and not when the pickup chest took everything.
 */
public class WorkshopPickupNoticeGameTests {

    /**
     * An order to the player that golems are working on is collecting, which is not an error: its items go into its record.
     */
    public static void orderToPlayerIsCollecting(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID workshop = scene.workshop().id();
        Order order = WorkshopOrders.placeToPlayer(level, workshop, new ItemStack(Items.TORCH), 4, scene.owner().getUUID()).order().orElseThrow();

        helper.assertTrue(OrderAccounting.stateOf(level, Workshops.of(level).get(workshop).orElseThrow(), order) == OrderAccounting.State.COLLECTING,
                "An order to the player that golems work on is collecting");
        helper.succeed();
    }

    /**
     * A record that waits for pickup is its own state, and is not asleep: nothing it waits for is a golem.
     */
    public static void waitingForPickupIsItsOwnState(GameTestHelper helper) {
        helper.assertTrue(OrderAccounting.stateOf(DeliveryRecord.Stage.WAITING_PICKUP) == OrderAccounting.State.WAITING_PICKUP,
                "A waiting record is shown as waiting for pickup");
        helper.assertTrue(OrderAccounting.stateOf(DeliveryRecord.Stage.COLLECTING) == OrderAccounting.State.COLLECTING,
                "A collecting record is shown as collecting");
        helper.assertTrue(!OrderAccounting.waitsWhenAsleep(OrderAccounting.State.WAITING_PICKUP),
                "A record that waits for pickup is not shown as asleep");
        helper.succeed();
    }

    /**
     * The pickup chest is full: the player is told once that the items wait for them. Later passes do not tell again.
     */
    public static void pickupNoticeIsSentOnce(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        WorkshopToPlayerGameTests.noCourierFor(scene.owner());
        UUID workshop = scene.workshop().id();
        BlockPos chest = helper.absolutePos(WorkshopPortableGameTests.SORTED_POS);
        WorkshopPickupGameTests.fillWithStoneChest(level, chest);
        WorkshopPickupGameTests.setPickup(level, workshop, Optional.of(chest));
        WorkshopPickupGameTests.waitingRecord(level, workshop, scene.owner().getUUID(), new ItemStack(Items.TORCH, 4));
        UUID record = WorkshopRecordGameTests.recordsOf(level, workshop).get(0).id();

        helper.runAfterDelay(30, () -> {
            helper.assertTrue(OrderMessages.pickupNoticesOf(record) == 1, "The player is told once that the items wait for them");
            helper.runAfterDelay(60, () -> {
                helper.assertTrue(OrderMessages.pickupNoticesOf(record) == 1, "The player is not told again");
                helper.assertTrue(WorkshopToPlayerGameTests.recordedFor(level, workshop) == 4, "The items still wait in the record");
                helper.succeed();
            });
        });
    }

    /**
     * A finished order was promised a courier, and the courier gives up: the player goes where no courier can come. The record of four torches is
     * promised, and the promise breaks.
     *
     * @return the id of the record, which the scene's test checks
     */
    private static UUID promisedThenGivenUp(GameTestHelper helper, WorkshopPortableGameTests.Scene scene, ServerLevel level, UUID workshop) {
        WorkshopPickupGameTests.waitingRecord(level, workshop, scene.owner().getUUID(), new ItemStack(Items.TORCH, 4));
        UUID record = WorkshopRecordGameTests.recordsOf(level, workshop).get(0).id();
        helper.assertTrue(DeliveryRecords.promiseCourier(level, Workshops.of(level).get(workshop).orElseThrow(), scene.owner().getUUID()),
                "A finished order to a player who may get a courier is promised one");
        WorkshopToPlayerGameTests.noCourierFor(scene.owner());
        return record;
    }

    /**
     * The courier gives up and the pickup chest has room: the items go into the chest, the record leaves, and the player is told once where they are,
     * and not that they wait at a board.
     */
    public static void promisedRecordGoesToChestWhenCourierGivesUp(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID workshop = scene.workshop().id();
        BlockPos chest = helper.absolutePos(WorkshopPortableGameTests.SORTED_POS);
        WorkshopPickupGameTests.setPickup(level, workshop, Optional.of(chest));
        int before = WorkshopToPlayerGameTests.torchesIn(level, chest);
        UUID record = promisedThenGivenUp(helper, scene, level, workshop);

        helper.runAfterDelay(260, () -> {
            helper.assertTrue(WorkshopToPlayerGameTests.torchesIn(level, chest) == before + 4, "The pickup chest takes the promised record once the courier gives up");
            helper.assertTrue(WorkshopToPlayerGameTests.recordedFor(level, workshop) == 0, "No item is left in the record");
            helper.assertTrue(OrderMessages.giveUpNoticesOf(record) == 1, "The player is told once where the items are");
            helper.assertTrue(OrderMessages.pickupNoticesOf(record) == 0, "No board notice when the chest took everything");
            helper.succeed();
        });
    }

    /**
     * The courier gives up and the pickup chest has room for two of the four torches: the chest takes those two, the other two stay in the record, and
     * the player is told once, naming both the chest and the board.
     */
    public static void promisedRecordPartlyFitsChest(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID workshop = scene.workshop().id();
        BlockPos chest = helper.absolutePos(WorkshopPortableGameTests.SORTED_POS);
        WorkshopPickupGameTests.setPickup(level, workshop, Optional.of(chest));
        // Every slot is full of stone, except one that holds 62 torches: room for two more
        WorkshopPickupGameTests.fillWithStoneChest(level, chest);
        ((Container) level.getBlockEntity(chest)).setItem(0, new ItemStack(Items.TORCH, 62));
        UUID record = promisedThenGivenUp(helper, scene, level, workshop);

        helper.runAfterDelay(260, () -> {
            helper.assertTrue(WorkshopToPlayerGameTests.torchesIn(level, chest) == 64, "The chest takes the two torches that fit");
            helper.assertTrue(WorkshopToPlayerGameTests.recordedFor(level, workshop) == 2, "The two torches that did not fit wait in the record");
            helper.assertTrue(OrderMessages.giveUpNoticesOf(record) == 1, "The player is told once, naming the chest and the board");
            helper.assertTrue(OrderMessages.pickupNoticesOf(record) == 0, "The board notice is not sent on its own");
            helper.succeed();
        });
    }

    /**
     * The courier gives up and the workshop has no pickup chest: the record keeps the four torches, and the player is told once that they wait at an
     * order board.
     */
    public static void promisedRecordWaitsWithoutChest(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID workshop = scene.workshop().id();
        Workshops.of(level).update(workshop, current -> current.withSettings(current.settings().withPickup(Optional.empty()).withDelivery(Optional.empty())));
        UUID record = promisedThenGivenUp(helper, scene, level, workshop);

        helper.runAfterDelay(260, () -> {
            helper.assertTrue(WorkshopToPlayerGameTests.recordedFor(level, workshop) == 4, "Without a pickup chest the items wait in the record");
            helper.assertTrue(OrderMessages.giveUpNoticesOf(record) == 1, "The player is told once that the items wait at a board");
            helper.assertTrue(OrderMessages.pickupNoticesOf(record) == 0, "The board notice is sent by the give-up message only");
            helper.succeed();
        });
    }

    /**
     * The pickup chest takes everything: the record leaves, and the player is not told that anything waits for them.
     */
    public static void pickupNoticeNotSentWhenChestTakesAll(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        WorkshopToPlayerGameTests.noCourierFor(scene.owner());
        UUID workshop = scene.workshop().id();
        BlockPos chest = helper.absolutePos(WorkshopPortableGameTests.SORTED_POS);
        WorkshopPickupGameTests.setPickup(level, workshop, Optional.of(chest));
        WorkshopPickupGameTests.waitingRecord(level, workshop, scene.owner().getUUID(), new ItemStack(Items.TORCH, 4));
        UUID record = WorkshopRecordGameTests.recordsOf(level, workshop).get(0).id();

        helper.runAfterDelay(60, () -> {
            helper.assertTrue(WorkshopToPlayerGameTests.torchesIn(level, chest) == 4, "The chest takes everything");
            helper.assertTrue(OrderMessages.pickupNoticesOf(record) == 0, "No notice is sent when the chest took everything");
            helper.succeed();
        });
    }
}
