// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardSnapshots;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of the work a snapshot build does: a build re-checks a window of orders, not all of them, so its container scans do not grow with the
 * number of orders beyond that window.
 */
public class WorkshopBoundedWorkGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos SORTED_POS = new BlockPos(4, 2, 0);

    /**
     * Every order is for torches, the one item the golem's tablet makes, so each order reaches the delivery look-up that scans the containers.
     */
    private static List<Order> torchOrders(int count) {
        List<Order> orders = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            orders.add(new Order(UUID.randomUUID(), new ItemStack(Items.TORCH), 16, 0, Optional.empty(), Optional.empty(), 0L));
        }
        return orders;
    }

    /**
     * The container scans of one snapshot build in steady state: the build is run once more after its warm-up, so every order's state is known and
     * the build re-checks only its window.
     */
    private static long steadyBuildScans(ServerLevel level, UUID workshop) {
        Workshop current = Workshops.of(level).get(workshop).orElseThrow();
        BoardSnapshots.rebuild(level, current);
        long before = StorageItems.containerScans();
        BoardSnapshots.rebuild(level, current);
        return StorageItems.containerScans() - before;
    }

    /**
     * A connected golem with a sorted chest, its owner, and the workshop of the board.
     */
    private static UUID connectWorkshop(GameTestHelper helper, ServerPlayer owner) {
        ServerLevel level = helper.getLevel();
        StorageGameTests.buildFloor(helper);
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.STICK}, 0), new ItemStack(Items.COAL, 16));
        ContainerLink link = CraftingGameTests.link(helper, SORTED_POS, ContainerRole.SORTED);
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(link), CraftingGameTests.torchTablet(helper));
        golem.setOwnerUUID(owner.getUUID());
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.assertTrue(WorkshopBoards.connect(owner, level, helper.absolutePos(BOARD_POS), golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        return WorkshopBoards.at(level, helper.absolutePos(BOARD_POS)).orElseThrow().id();
    }

    /**
     * A build with 64 open orders scans the containers no more than a build with 16 open orders: the window of re-checked orders is the same, so
     * the scans are the same.
     */
    public static void buildScansDoNotGrowWithOrders(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = MockPlayers.spawn(helper);
        UUID workshop = connectWorkshop(helper, owner);

        List<Order> sixtyFour = torchOrders(64);
        Workshops.of(level).update(workshop, current -> current.withOrders(sixtyFour));
        long scans64 = steadyBuildScans(level, workshop);

        Workshops.of(level).update(workshop, current -> current.withOrders(sixtyFour.subList(0, 16)));
        long scans16 = steadyBuildScans(level, workshop);

        helper.assertTrue(scans64 > 0, "The builds scan the containers at all, the counter counts " + scans64);
        helper.assertTrue(scans64 == scans16, "A build with 64 orders scans as often as one with 16: " + scans64 + " against " + scans16);
        helper.succeed();
    }
}
