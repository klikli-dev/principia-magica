// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.DeliveryRecord;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of an order to the player: the order names the player who placed it and no container, is saved with its flag, and no golem crafts it
 * into a container. Its results go to the player's delivery record.
 */
public class WorkshopToPlayerGameTests {

    /**
     * An order to the player is placed for the player who asked, at the end of the priority list, with no container.
     */
    public static void toPlayerOrderNamesThePlayerAndNoContainer(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerPlayer owner = scene.owner();

        WorkshopOrders.Placement missing = WorkshopOrders.placeToPlayer(scene.level(), UUID.randomUUID(), new ItemStack(Items.TORCH), 4, owner.getUUID());
        helper.assertTrue(missing.result() == WorkshopOrders.PlaceResult.NO_WORKSHOP, "An order to a player needs an existing workshop");

        WorkshopOrders.Placement placed = WorkshopOrders.placeToPlayer(scene.level(), scene.workshop().id(), new ItemStack(Items.TORCH), 4,
                owner.getUUID());
        helper.assertTrue(placed.result() == WorkshopOrders.PlaceResult.PLACED, "The order to the player is placed");
        Order order = placed.order().orElseThrow(() -> new AssertionError("The placed order is returned"));
        helper.assertTrue(order.toPlayer(), "The order goes to the player");
        helper.assertTrue(order.target().isEmpty(), "The order to the player names no container");
        helper.assertTrue(order.placedBy().equals(Optional.of(owner.getUUID())), "The order names the player who placed it");
        helper.assertTrue(Workshops.of(scene.level()).get(scene.workshop().id()).orElseThrow().order(order.id()).isPresent(),
                "The order is in the workshop's orders");
        helper.succeed();
    }

    /**
     * The flag is only kept together with a player and without a container: an order without a player is a container order, and a container is
     * dropped from an order to the player.
     */
    public static void toPlayerFlagNeedsAPlayerAndNoContainer(GameTestHelper helper) {
        BlockPos chest = new BlockPos(1, 2, 1);
        Order withoutPlayer = new Order(UUID.randomUUID(), new ItemStack(Items.TORCH), 4, 0, Optional.empty(), Optional.empty(), 0L, true);
        helper.assertTrue(!withoutPlayer.toPlayer(), "An order without a player is not an order to the player");

        Order withContainer = new Order(UUID.randomUUID(), new ItemStack(Items.TORCH), 4, 0, Optional.of(chest), Optional.of(UUID.randomUUID()), 0L,
                true);
        helper.assertTrue(withContainer.toPlayer() && withContainer.target().isEmpty(), "An order to the player names no container");
        helper.succeed();
    }

    /**
     * An order to the player is saved with its flag and loads with it, equal to the order it was. An order saved before the flag existed loads as a
     * container order.
     */
    public static void toPlayerOrderSavesAndLoads(GameTestHelper helper) {
        UUID player = UUID.randomUUID();
        Order toPlayer = new Order(UUID.randomUUID(), new ItemStack(Items.TORCH), 8, 4, Optional.empty(), Optional.of(player), 5L, true);
        Order back = roundTrip(helper, toPlayer);
        helper.assertTrue(back.equals(toPlayer) && back.toPlayer(), "The order to the player loads as it was saved");
        helper.assertTrue(back.delivered() == 4 && back.placedBy().equals(Optional.of(player)), "Its delivered count and player are kept");

        Order container = new Order(UUID.randomUUID(), new ItemStack(Items.TORCH), 8, 0, Optional.of(new BlockPos(3, 2, 3)), Optional.of(player), 5L);
        Order containerBack = roundTrip(helper, container);
        helper.assertTrue(!containerBack.toPlayer() && containerBack.equals(container), "A container order loads as a container order");
        helper.succeed();
    }

    private static Order roundTrip(GameTestHelper helper, Order order) {
        Codec<Order> codec = Order.CODEC;
        Tag saved = codec.encodeStart(NbtOps.INSTANCE, order).getOrThrow();
        return codec.parse(NbtOps.INSTANCE, saved).getOrThrow();
    }

    /**
     * An order to the player is crafted and its results go into the player's record, never into a container. Every tick the accounting holds and
     * the record never holds more than the amount; at the end the record holds exactly the amount and the order is finished.
     */
    public static void toPlayerOrderIsCraftedIntoTheRecord(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID workshop = scene.workshop().id();
        UUID player = scene.owner().getUUID();
        Order order = WorkshopOrders.placeToPlayer(level, workshop, new ItemStack(Items.TORCH), 4, player).order().orElseThrow();
        BlockPos chest = helper.absolutePos(WorkshopPortableGameTests.SORTED_POS);

        helper.onEachTick(() -> {
            Workshop current = Workshops.of(level).get(workshop).orElseThrow();
            helper.assertTrue(OrderAccounting.balanced(level, current), "The accounting holds on every tick");
            helper.assertTrue(recordedFor(level, workshop) <= order.amount(), "The record never holds more than the amount");
        });

        helper.runAfterDelay(400, () -> {
            Workshop current = Workshops.of(level).get(workshop).orElseThrow();
            Optional<Order> done = current.finishedOrder(order.id());
            helper.assertTrue(done.isPresent(), "The order to the player finishes");
            helper.assertTrue(done.map(Order::delivered).orElse(-1) == order.amount(), "Every item of the order is delivered");
            helper.assertTrue(recordedFor(level, workshop) == order.amount(), "The record holds exactly the amount");
            helper.assertTrue(torchesIn(level, chest) == 0, "No torch of the order goes into a container");
            helper.succeed();
        });
    }

    /** The items held by the records of the workshop. */
    static int recordedFor(ServerLevel level, UUID workshop) {
        return WorkshopRecordGameTests.recordsOf(level, workshop).stream().mapToInt(DeliveryRecord::count).sum();
    }

    /** The torches in the container at the position, 0 if there is none. */
    static int torchesIn(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof Container container)) {
            return 0;
        }
        int count = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (stack.is(Items.TORCH)) {
                count += stack.getCount();
            }
        }
        return count;
    }
}
