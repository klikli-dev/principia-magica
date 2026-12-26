// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftContainer;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.StandingOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Gametests of what a double chest counts as, of the standing stock, and of the two reasons an order has no delivery: no accepting container at
 * all (NO_ACCEPTOR), or a chosen place that is not usable (NO_TARGET).
 */
public class WorkshopCountGameTests {
    private static final BlockPos LEFT = new BlockPos(2, 2, 4);
    private static final BlockPos RIGHT = new BlockPos(3, 2, 4);
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos SORTED_POS = new BlockPos(4, 2, 0);
    private static final BlockPos OTHER_CHEST_POS = new BlockPos(6, 2, 0);

    /**
     * A golem connected to a board: its owner, and the workshop of the board.
     */
    private record Connected(ServerLevel level, ServerPlayer owner, GolemEntity golem, Workshop workshop, BlockPos board) {
    }

    private static Connected connect(GameTestHelper helper, List<ContainerLink> links) {
        ServerLevel level = helper.getLevel();
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.assertTrue(WorkshopBoards.connect(owner, level, helper.absolutePos(BOARD_POS), golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        return new Connected(level, owner, golem, WorkshopBoards.at(level, helper.absolutePos(BOARD_POS)).orElseThrow(), helper.absolutePos(BOARD_POS));
    }

    private static void put(GameTestHelper helper, BlockPos rel, ItemStack stack) {
        ContainerAccess.containerAt(helper.getLevel(), helper.absolutePos(rel)).setItem(0, stack);
    }

    /**
     * The standing stock of a double chest counts both halves: the chest is linked by one half, and the torches in both halves are the stock.
     */
    public static void standingStockCountsBothHalves(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.doubleChest(helper);
        put(helper, LEFT, new ItemStack(Items.TORCH, 3));
        put(helper, RIGHT, new ItemStack(Items.TORCH, 1));
        Connected connected = connect(helper, List.of(StorageGameTests.link(helper, LEFT, ContainerRole.BOTH)));

        List<CraftContainer> containers = StandingOrders.depositContainers(connected.level(), connected.workshop());
        BlockPos key = StorageItems.canonical(connected.level(), helper.absolutePos(LEFT));
        int stock = StandingOrders.stockIn(containers, key, new ItemStack(Items.TORCH));
        helper.assertTrue(containers.size() == 1, "The double chest is one sorted container, has " + containers.size());
        helper.assertTrue(stock == 4, "The stock of a double chest is the torches of both halves, 3 + 1, is " + stock);
        helper.succeed();
    }

    /**
     * A double chest with both halves linked to the same role is one container: the standing stock counts its torches once.
     */
    public static void doubleChestBothHalvesLinkedCountOnce(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.doubleChest(helper);
        put(helper, LEFT, new ItemStack(Items.TORCH, 3));
        put(helper, RIGHT, new ItemStack(Items.TORCH, 1));
        Connected connected = connect(helper, List.of(StorageGameTests.link(helper, LEFT, ContainerRole.BOTH),
                StorageGameTests.link(helper, RIGHT, ContainerRole.BOTH)));

        List<CraftContainer> containers = StandingOrders.depositContainers(connected.level(), connected.workshop());
        BlockPos key = StorageItems.canonical(connected.level(), helper.absolutePos(LEFT));
        int stock = StandingOrders.stockIn(containers, key, new ItemStack(Items.TORCH));
        helper.assertTrue(containers.size() == 1, "Both halves linked are one container, has " + containers.size());
        helper.assertTrue(stock == 4, "The stock counts the torches once, is " + stock);
        helper.succeed();
    }

    /**
     * The halves of one double chest linked to two different ranks (the left as intake, the right as sorted) are still one container: the planner's
     * list of the workplace's containers, which the craft counts read, lists it once, and its torches count once.
     */
    public static void doubleChestHalvesInTwoRanksCountOnce(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.doubleChest(helper);
        put(helper, LEFT, new ItemStack(Items.TORCH, 3));
        put(helper, RIGHT, new ItemStack(Items.TORCH, 1));
        Workplace workplace = Workplace.EMPTY.withLinks(List.of(StorageGameTests.link(helper, LEFT, ContainerRole.SUPPLY),
                StorageGameTests.link(helper, RIGHT, ContainerRole.BOTH)));

        List<CraftContainer> linked = CraftPlanning.linked(helper.getLevel(), workplace);
        int torches = linked.stream().mapToInt(container -> CraftPlanning.countKind(container.handler(), new ItemStack(Items.TORCH))).sum();
        helper.assertTrue(linked.size() == 1, "The double chest is one container in the planner, but is listed " + linked.size() + " times");
        helper.assertTrue(torches == 4, "The torches count once, 3 + 1, are " + torches);
        helper.succeed();
    }

    /**
     * An order with no chosen place, and no container that accepts the item, has NO_ACCEPTOR: no delivery exists at all.
     */
    public static void orderWithNoAcceptorIsNoAcceptor(GameTestHelper helper) {
        Connected connected = setupSortedChest(helper);
        helper.assertTrue(WorkshopBoardActions.apply(connected.owner(), connected.board(),
                        WorkshopAction.placeOrder(new ItemStack(Items.TORCH), 4, Optional.empty())) == WorkshopBoardActions.Outcome.DONE,
                "The order is placed");
        Order order = lastOrder(connected);
        OrderAccounting.State state = OrderAccounting.stateOf(connected.level(), connected.workshop(), order);
        helper.assertTrue(state == OrderAccounting.State.NO_ACCEPTOR, "With no chosen place and nothing accepting torches the order is NO_ACCEPTOR, is " + state);
        helper.succeed();
    }

    /**
     * An order whose chosen place is a linked container that is then unlinked has NO_TARGET: a chosen place that is not usable is a different state
     * from having no acceptor at all.
     */
    public static void orderWithUnusableChosenPlaceIsNoTarget(GameTestHelper helper) {
        Connected connected = setupSortedChest(helper);
        helper.setBlock(OTHER_CHEST_POS, Blocks.CHEST);
        // Delivery places are the links of the workshop's shared storage, see WorkshopDelivery
        UUID storage = connected.workshop().storage().orElseThrow();
        ContainerLink sorted = CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH);
        ContainerLink other = CraftingGameTests.link(helper, OTHER_CHEST_POS, ContainerRole.BOTH);
        SharedStorages.of(connected.level()).setLinks(storage, List.of(sorted, other));

        helper.assertTrue(WorkshopBoardActions.apply(connected.owner(), connected.board(),
                        WorkshopAction.placeOrder(new ItemStack(Items.TORCH), 4, Optional.of(helper.absolutePos(OTHER_CHEST_POS))))
                == WorkshopBoardActions.Outcome.DONE, "The order to the linked chest is placed");
        SharedStorages.of(connected.level()).setLinks(storage, List.of(sorted));

        Order order = lastOrder(connected);
        OrderAccounting.State state = OrderAccounting.stateOf(connected.level(), connected.workshop(), order);
        helper.assertTrue(state == OrderAccounting.State.NO_TARGET, "A chosen place that is no longer linked is NO_TARGET, is " + state);
        helper.succeed();
    }

    private static Connected setupSortedChest(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        // The seal admits sticks only: a torch is then accepted by no container, so an order for it with no place has no acceptor
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.STICK}, 0),
                new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        Connected connected = connect(helper, List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH)));
        // The owner stands next to the board, so the board is in reach of its actions
        Vec3 near = helper.absoluteVec(new Vec3(BOARD_POS.getX() + 0.5, 2, BOARD_POS.getZ() + 1.5));
        connected.owner().teleportTo(helper.getLevel(), near.x, near.y, near.z, Set.of(), 0F, 0F, false);
        return connected;
    }

    private static Order lastOrder(Connected connected) {
        List<Order> orders = Workshops.of(connected.level()).get(connected.workshop().id()).orElseThrow().orders();
        return orders.get(orders.size() - 1);
    }
}
