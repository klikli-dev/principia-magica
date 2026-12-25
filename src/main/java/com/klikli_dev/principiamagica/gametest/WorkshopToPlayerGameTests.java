// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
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
     * An order to the player is not crafted into a container: a container order placed beside it is crafted, the order to the player is not.
     */
    public static void toPlayerOrderIsNotCraftedIntoAContainer(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID workshop = scene.workshop().id();
        WorkshopOrders.Placement toPlayer = WorkshopOrders.placeToPlayer(level, workshop, new ItemStack(Items.TORCH), 4, scene.owner().getUUID());
        WorkshopOrders.Placement container = WorkshopOrders.place(level, workshop, new ItemStack(Items.TORCH), 4, Optional.empty(),
                Optional.of(scene.owner().getUUID()));
        UUID toPlayerId = toPlayer.order().orElseThrow().id();
        UUID containerId = container.order().orElseThrow().id();

        helper.runAfterDelay(300, () -> {
            Workshop current = Workshops.of(level).get(workshop).orElseThrow();
            List<GolemEntity> golems = OrderAccounting.craftingGolems(level, current);
            // A finished order leaves the open orders for the history, so the control is looked up in both
            Order playerOrder = current.order(toPlayerId).orElseThrow(() -> new AssertionError("The order to the player is still open"));
            Order containerOrder = current.order(containerId).or(() -> current.finishedOrder(containerId))
                    .orElseThrow(() -> new AssertionError("The container order is known"));
            helper.assertTrue(containerOrder.delivered() > 0 || OrderAccounting.claimed(level, current, containerId) > 0,
                    "The container order is crafted (control)");
            helper.assertTrue(playerOrder.delivered() == 0, "The order to the player delivers nothing into a container");
            helper.assertTrue(OrderAccounting.claimed(level, current, toPlayerId) == 0, "The order to the player is not claimed by a golem");
            helper.assertTrue(golems.stream().noneMatch(golem -> golem.getCraftRun() != null
                            && golem.getCraftRun().purpose() instanceof CraftPurpose.Order run && run.order().equals(toPlayerId)),
                    "No golem runs the order to the player");
            helper.succeed();
        });
    }
}
