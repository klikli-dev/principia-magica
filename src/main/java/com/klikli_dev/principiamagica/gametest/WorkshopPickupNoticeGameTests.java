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
     * A record a courier was promised is not emptied into the pickup chest. The player is reachable when the order finishes, so a courier is promised;
     * then the player goes where no courier can come, the promise breaks, and the record stays in the record. The player is told once where it waits,
     * and the chest takes nothing of it.
     */
    public static void promisedRecordWaitsForThePlayer(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID workshop = scene.workshop().id();
        BlockPos chest = helper.absolutePos(WorkshopPortableGameTests.SORTED_POS);
        WorkshopPickupGameTests.setPickup(level, workshop, Optional.of(chest));
        WorkshopPickupGameTests.waitingRecord(level, workshop, scene.owner().getUUID(), new ItemStack(Items.TORCH, 4));
        UUID record = WorkshopRecordGameTests.recordsOf(level, workshop).get(0).id();
        helper.assertTrue(DeliveryRecords.promiseCourier(level, Workshops.of(level).get(workshop).orElseThrow(), scene.owner().getUUID()),
                "A finished order to a player who may get a courier is promised one");
        WorkshopToPlayerGameTests.noCourierFor(scene.owner());

        helper.runAfterDelay(260, () -> {
            helper.assertTrue(WorkshopToPlayerGameTests.recordedFor(level, workshop) == 4, "The promised items stay in the record");
            helper.assertTrue(WorkshopToPlayerGameTests.torchesIn(level, chest) == 0, "The pickup chest does not take a promised record");
            helper.assertTrue(OrderMessages.pickupNoticesOf(record) == 1, "The player is told once where the items wait");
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
