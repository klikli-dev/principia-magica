// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.registry.MemoryModuleTypeRegistry;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.DeliveryRecord;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;
import java.util.Set;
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
        WorkshopToPlayerGameTests.noCourierFor(scene.owner());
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

    /**
     * An order to the player is collected into its record, and once every item is in, the record is complete: it waits for the player to pick it up,
     * it is not collecting any more.
     */
    public static void collectedRecordWaitsForPickup(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        WorkshopToPlayerGameTests.noCourierFor(scene.owner());
        UUID workshop = scene.workshop().id();
        Order order = WorkshopOrders.placeToPlayer(level, workshop, new ItemStack(Items.TORCH), 4, scene.owner().getUUID()).order().orElseThrow();

        helper.runAfterDelay(400, () -> {
            helper.assertTrue(Workshops.of(level).get(workshop).orElseThrow().finishedOrder(order.id()).isPresent(), "The order to the player finishes");
            helper.assertTrue(recordedFor(level, workshop) == order.amount(), "The record holds exactly the amount");
            List<DeliveryRecord> records = WorkshopRecordGameTests.recordsOf(level, workshop);
            helper.assertTrue(records.stream().allMatch(record -> record.stage() == DeliveryRecord.Stage.WAITING_PICKUP),
                    "The complete record waits for pickup: " + records.stream().map(record -> record.stage().getSerializedName()).toList());
            helper.succeed();
        });
    }

    /**
     * Two orders of one player that are both collected share one record, which waits for pickup with both orders' items: the record is joined, not
     * one record per order.
     */
    public static void completeOrdersOfOnePlayerJoinOneRecord(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        WorkshopToPlayerGameTests.noCourierFor(scene.owner());
        UUID workshop = scene.workshop().id();
        UUID player = scene.owner().getUUID();
        Order first = WorkshopOrders.placeToPlayer(level, workshop, new ItemStack(Items.TORCH), 4, player).order().orElseThrow();
        Order second = WorkshopOrders.placeToPlayer(level, workshop, new ItemStack(Items.TORCH), 4, player).order().orElseThrow();

        helper.runAfterDelay(1000, () -> {
            Workshop current = Workshops.of(level).get(workshop).orElseThrow();
            helper.assertTrue(current.finishedOrder(first.id()).isPresent() && current.finishedOrder(second.id()).isPresent(),
                    "Both orders to the player finish");
            List<DeliveryRecord> records = WorkshopRecordGameTests.recordsOf(level, workshop);
            helper.assertTrue(records.size() == 1, "Complete orders of one player share one record, there are " + records.size());
            helper.assertTrue(recordedFor(level, workshop) == first.amount() + second.amount(), "The joined record holds both orders' items");
            helper.assertTrue(records.stream().allMatch(record -> record.stage() == DeliveryRecord.Stage.WAITING_PICKUP),
                    "The joined record waits for pickup");
            helper.succeed();
        });
    }

    /**
     * A board, a golem that crafts torches, and a sorted chest with the given contents, its torch stock target at {@code target}. The owner stands
     * next to the board.
     */
    static WorkshopPortableGameTests.Scene stockScene(GameTestHelper helper, int target, ItemStack... contents) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopPortableGameTests.SORTED_POS, CraftingGameTests.stock(new Item[]{Items.TORCH}, target), contents);
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopPortableGameTests.SORTED_POS, ContainerRole.SORTED));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, WorkshopPortableGameTests.GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, WorkshopPortableGameTests.BOARD_POS);
        WorkshopBoards.connect(owner, level, helper.absolutePos(WorkshopPortableGameTests.BOARD_POS), golem);
        Workshop workshop = WorkshopBoards.at(level, helper.absolutePos(WorkshopPortableGameTests.BOARD_POS)).orElseThrow();
        WorkshopPortableGameTests.moveTo(helper, owner, 0.5, 1.5);
        return new WorkshopPortableGameTests.Scene(level, owner, workshop, helper.absolutePos(WorkshopPortableGameTests.BOARD_POS));
    }

    /**
     * An order to the player is fetched from stock when stock holds the item above its target: with no coal and no sticks in storage, the golem can
     * only fetch, and the order finishes. Every tick the chest and the record hold all ten torches together, and the target is kept.
     */
    public static void stockIsFetchedNotCrafted(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = stockScene(helper, 4, new ItemStack(Items.TORCH, 10));
        ServerLevel level = scene.level();
        WorkshopToPlayerGameTests.noCourierFor(scene.owner());
        UUID workshop = scene.workshop().id();
        Order order = WorkshopOrders.placeToPlayer(level, workshop, new ItemStack(Items.TORCH), 4, scene.owner().getUUID()).order().orElseThrow();
        BlockPos chest = helper.absolutePos(WorkshopPortableGameTests.SORTED_POS);

        helper.onEachTick(() -> {
            helper.assertTrue(recordedFor(level, workshop) + torchesIn(level, chest) == 10, "No torch is lost or made on any tick");
            helper.assertTrue(torchesIn(level, chest) >= 4, "The chest keeps its stock target");
            helper.assertTrue(OrderAccounting.balanced(level, Workshops.of(level).get(workshop).orElseThrow()), "The accounting holds on every tick");
        });

        helper.runAfterDelay(300, () -> {
            Optional<Order> done = Workshops.of(level).get(workshop).orElseThrow().finishedOrder(order.id());
            helper.assertTrue(done.isPresent(), "The order is fetched from stock and finishes");
            helper.assertTrue(recordedFor(level, workshop) == order.amount(), "The record holds exactly the amount, from stock");
            helper.succeed();
        });
    }

    /**
     * A stock target is protected: five torches with a target of four give one torch to the order, and the other three can only be crafted, which
     * this storage cannot do. The chest keeps its four, and the order stays open.
     */
    public static void stockTargetIsProtected(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = stockScene(helper, 4, new ItemStack(Items.TORCH, 5));
        ServerLevel level = scene.level();
        UUID workshop = scene.workshop().id();
        Order order = WorkshopOrders.placeToPlayer(level, workshop, new ItemStack(Items.TORCH), 4, scene.owner().getUUID()).order().orElseThrow();
        BlockPos chest = helper.absolutePos(WorkshopPortableGameTests.SORTED_POS);

        helper.onEachTick(() -> helper.assertTrue(torchesIn(level, chest) >= 4, "The chest never goes below its stock target"));

        helper.runAfterDelay(300, () -> {
            helper.assertTrue(torchesIn(level, chest) == 4, "The chest keeps exactly its target");
            helper.assertTrue(recordedFor(level, workshop) == 1, "Only the surplus leaves the chest");
            helper.assertTrue(Workshops.of(level).get(workshop).orElseThrow().order(order.id()).isPresent(), "The order stays open");
            helper.succeed();
        });
    }

    /**
     * Stock covers part of an order, and the golem crafts the rest: the record ends with the whole amount, the chest keeps its target, and the stock
     * is not crafted again.
     */
    public static void mixedStockAndCraftFinishes(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = stockScene(helper, 4, new ItemStack(Items.TORCH, 6), new ItemStack(Items.COAL, 16),
                new ItemStack(Items.STICK, 16));
        ServerLevel level = scene.level();
        WorkshopToPlayerGameTests.noCourierFor(scene.owner());
        UUID workshop = scene.workshop().id();
        Order order = WorkshopOrders.placeToPlayer(level, workshop, new ItemStack(Items.TORCH), 8, scene.owner().getUUID()).order().orElseThrow();
        BlockPos chest = helper.absolutePos(WorkshopPortableGameTests.SORTED_POS);

        helper.onEachTick(() -> {
            helper.assertTrue(recordedFor(level, workshop) <= order.amount(), "The record never holds more than the amount");
            helper.assertTrue(torchesIn(level, chest) >= 4, "The chest keeps its stock target");
        });

        helper.runAfterDelay(600, () -> {
            Workshop now = Workshops.of(level).get(workshop).orElseThrow();
            Optional<Order> done = now.finishedOrder(order.id());
            String state = "record " + recordedFor(level, workshop) + ", chest " + torchesIn(level, chest) + ", open "
                    + now.order(order.id()).map(open -> "delivered " + open.delivered() + " of " + open.amount()).orElse("none")
                    + ", golems " + level.getEntitiesOfClass(GolemEntity.class, new net.minecraft.world.phys.AABB(helper.absolutePos(WorkshopPortableGameTests.GOLEM_POS)).inflate(3)).stream()
                    .map(golem -> "status " + golem.getStatus() + " task " + golem.getTask() + " run " + golem.getCraftRun() + " activity " + golem.getBrain().getActiveNonCoreActivity()
                            + " gather " + golem.getBrain().getMemory(MemoryModuleTypeRegistry.CRAFT_GATHER_COOLDOWN.value())
                            + " craft " + golem.getBrain().getMemory(MemoryModuleTypeRegistry.CRAFT_CRAFT_COOLDOWN.value())
                            + " deliver " + golem.getBrain().getMemory(MemoryModuleTypeRegistry.CRAFT_DELIVER_COOLDOWN.value())
                            + " pouch " + golem.getPouch().stacks() + " settling " + golem.membershipSettling())
                    .toList();
            helper.assertTrue(done.isPresent(), "The mixed order finishes: " + state);
            helper.assertTrue(recordedFor(level, workshop) == order.amount(), "The record holds exactly the amount");
            helper.succeed();
        });
    }

    /** The items held by the records of the workshop. */
    static int recordedFor(ServerLevel level, UUID workshop) {
        return WorkshopRecordGameTests.recordsOf(level, workshop).stream().mapToInt(DeliveryRecord::count).sum();
    }

    /**
     * Moves the player to the nether: a courier only serves a player in its own level, so no courier comes, and the complete records wait for pickup or
     * the chest, as these scenes test. Where the overworld has ground beyond the walk, a far double would otherwise stand by the player.
     */
    static void noCourierFor(ServerPlayer player) {
        ServerLevel nether = ((ServerLevel) player.level()).getServer().getLevel(Level.NETHER);
        player.teleportTo(nether, 0.5, 80, 0.5, Set.of(), 0F, 0F, false);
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
