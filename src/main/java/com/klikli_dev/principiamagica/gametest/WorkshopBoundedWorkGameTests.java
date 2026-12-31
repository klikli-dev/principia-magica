// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.job.crafting.StorageIndex;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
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
import java.util.concurrent.atomic.AtomicLong;

/**
 * Gametests of the work a snapshot does: a game tick re-checks one order of an open board, not all of them, so its container scans do not grow with
 * the number of orders.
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
            orders.add(new Order(UUID.randomUUID(), new ItemStack(Items.TORCH), 16, 0, Optional.empty(), Optional.empty(), 0L, false));
        }
        return orders;
    }

    /**
     * The container scans of one re-check of a board's workshop: the build first makes every order's state known, then one tick re-checks one order.
     */
    private static long recheckScans(ServerLevel level, UUID workshop) {
        Workshop current = Workshops.of(level).get(workshop).orElseThrow();
        BoardSnapshots.rebuild(level, current);
        long before = StorageIndex.scans();
        BoardSnapshots.recheckOne(level, current);
        return StorageIndex.scans() - before;
    }

    /**
     * A connected golem with a sorted chest, its owner, and the workshop of the board.
     */
    private static UUID connectWorkshop(GameTestHelper helper, ServerPlayer owner) {
        ServerLevel level = helper.getLevel();
        StorageGameTests.buildFloor(helper);
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.STICK}, 0), new ItemStack(Items.COAL, 16));
        ContainerLink link = CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH);
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(link), CraftingGameTests.torchTablet(helper));
        golem.setOwnerUUID(owner.getUUID());
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(owner, level, helper.absolutePos(BOARD_POS), golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        return WorkshopBoards.at(level, helper.absolutePos(BOARD_POS)).orElseThrow().id();
    }

    /**
     * A re-check with 64 open orders scans the containers no more than one with 16 open orders: a tick re-checks one order, so the scans are the same.
     */
    public static void buildScansDoNotGrowWithOrders(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = MockPlayers.serverPlayer(helper);
        UUID workshop = connectWorkshop(helper, owner);

        // One re-check is one order per game tick, so the two measurements are on different ticks
        List<Order> sixtyFour = torchOrders(64);
        Workshops.of(level).update(workshop, current -> current.withOrders(sixtyFour));
        AtomicLong scans64 = new AtomicLong(-1);
        AtomicLong scans16 = new AtomicLong(-1);
        helper.runAfterDelay(1, () -> scans64.set(recheckScans(level, workshop)));
        helper.runAfterDelay(2, () -> Workshops.of(level).update(workshop, current -> current.withOrders(sixtyFour.subList(0, 16))));
        helper.runAfterDelay(3, () -> scans16.set(recheckScans(level, workshop)));
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(scans64.get() > 0, "A re-check scans the containers at all, the counter counts " + scans64.get());
            helper.assertTrue(scans64.get() == scans16.get(),
                    "A re-check with 64 orders scans as often as one with 16: " + scans64.get() + " against " + scans16.get());
            helper.succeed();
        });
    }
}
