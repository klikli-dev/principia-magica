// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.CraftableCounts;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.StockTarget;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of what a workshop's board shows: the craftables and how many the storage holds (in budgeted steps, only while a board is open), the
 * active orders with their reasons, the preview of an order, and the standing orders of the seals.
 */
public class WorkshopQueryGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos SORTED_POS = new BlockPos(4, 2, 0);
    private static final UUID VIEWER = new UUID(1L, 1L);

    /**
     * A golem linked to the sorted chest, connected to a board of its owner. Returns the workshop.
     */
    private static Workshop connected(GameTestHelper helper, GolemEntity golem, ServerPlayer player) {
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, helper.getLevel(), helper.absolutePos(BOARD_POS), golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        return WorkshopBoards.at(helper.getLevel(), helper.absolutePos(BOARD_POS)).orElseThrow();
    }

    private static List<ContainerLink> sortedLink(GameTestHelper helper) {
        return List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH));
    }

    /**
     * The craftables are counted in steps, and a step looks at no more than its budget. Only a finished scan has counts, and closing the board drops
     * the scan and the counts.
     */
    public static void craftableCountsStepWithinBudget(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.TORCH}, 0),
                new ItemStack(Items.TORCH, 10), new ItemStack(Items.COAL, 16));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, sortedLink(helper), CraftingGameTests.torchTablet(helper));
        Workshop workshop = connected(helper, golem, WorkshopLinkGameTests.owner(helper, golem));

        CraftableCounts.open(workshop.id(), VIEWER);
        CraftableCounts.advance(level.getServer(), 1);
        helper.assertTrue(!CraftableCounts.finished(workshop.id()), "One slot of budget does not finish a chest of 27 slots");
        helper.assertTrue(CraftableCounts.counts(workshop.id()).isEmpty(), "Nothing is published before the scan finishes");

        for (int step = 0; step < 200 && !CraftableCounts.finished(workshop.id()); step++) {
            CraftableCounts.advance(level.getServer(), 4);
        }
        helper.assertTrue(CraftableCounts.finished(workshop.id()), "The scan should finish in steps");
        helper.assertTrue(CraftableCounts.countOf(workshop.id(), new ItemStack(Items.TORCH)) == 10,
                "The storage holds ten torches, the scan counted " + CraftableCounts.countOf(workshop.id(), new ItemStack(Items.TORCH)));

        CraftableCounts.close(workshop.id(), VIEWER);
        helper.assertTrue(!CraftableCounts.isOpen(workshop.id()) && CraftableCounts.counts(workshop.id()).isEmpty(),
                "Closing the board drops the counts");
        CraftableCounts.advance(level.getServer(), 1000);
        helper.assertTrue(CraftableCounts.counts(workshop.id()).isEmpty(), "A closed board is not counted");
        helper.succeed();
    }

    /**
     * A board stays counted while any player has it open. A player who logs out stops viewing; the last one to leave drops the counts.
     */
    public static void countedWhileAnyViewerHasItOpen(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.TORCH}, 0), new ItemStack(Items.TORCH, 3));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, sortedLink(helper), CraftingGameTests.torchTablet(helper));
        Workshop workshop = connected(helper, golem, WorkshopLinkGameTests.owner(helper, golem));
        UUID second = UUID.randomUUID();

        CraftableCounts.open(workshop.id(), VIEWER);
        CraftableCounts.open(workshop.id(), second);
        CraftableCounts.open(workshop.id(), second);
        // The scan starts with the first advance: before it, nothing is scanning, so finished() already holds
        CraftableCounts.advance(level.getServer(), CraftableCounts.DEFAULT_BUDGET);
        for (int step = 0; step < 200 && !CraftableCounts.finished(workshop.id()); step++) {
            CraftableCounts.advance(level.getServer(), CraftableCounts.DEFAULT_BUDGET);
        }
        helper.assertTrue(CraftableCounts.countOf(workshop.id(), new ItemStack(Items.TORCH)) == 3, "The scan counts the three torches");

        CraftableCounts.close(workshop.id(), VIEWER);
        helper.assertTrue(CraftableCounts.isOpen(workshop.id()) && !CraftableCounts.counts(workshop.id()).isEmpty(),
                "The second viewer keeps the board counted");
        CraftableCounts.forget(second);
        helper.assertTrue(!CraftableCounts.isOpen(workshop.id()) && CraftableCounts.counts(workshop.id()).isEmpty(),
                "The last viewer logging out drops the counts");
        helper.succeed();
    }

    /**
     * An active order names its state, and the preview of an order rounds it to whole crafts. An item with no tablet has no preview.
     */
    public static void activeOrdersNameTheirStateAndPreview(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.TORCH}, 0),
                new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, sortedLink(helper), CraftingGameTests.torchTablet(helper));
        Workshop workshop = connected(helper, golem, WorkshopLinkGameTests.owner(helper, golem));
        WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.TORCH), 8, Optional.empty(), Optional.empty());

        List<WorkshopOrders.Active> active = WorkshopOrders.active(level, Workshops.of(level).get(workshop.id()).orElseThrow());
        helper.assertTrue(active.size() == 1 && active.get(0).state() == OrderAccounting.State.QUEUED,
                "A placed order with a golem and a chest is queued, it is " + active);

        WorkshopOrders.Preview preview = WorkshopOrders.preview(level, workshop, new ItemStack(Items.TORCH), 5).orElseThrow();
        helper.assertTrue(preview.amount() == 8 && preview.crafts() == 2 && preview.perCraft() == 4,
                "Five torches preview as two crafts of four, it is " + preview);
        helper.assertTrue(WorkshopOrders.preview(level, workshop, new ItemStack(Items.CAKE), 1).isEmpty(), "A cake has no preview");
        helper.succeed();
    }

    /**
     * The workshop's stock targets are saved on the workshop directly (no longer read from Clay Seals).
     */
    public static void standingOrdersListTheSealTargets(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.TORCH}, 64),
                new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, sortedLink(helper), CraftingGameTests.torchTablet(helper));
        Workshop workshop = connected(helper, golem, WorkshopLinkGameTests.owner(helper, golem));
        Workshops.of(level).update(workshop.id(), current -> current.withStockTarget(new ItemStack(Items.TORCH), 64));

        List<StockTarget> standing = Workshops.of(level).get(workshop.id()).orElseThrow().stockTargets();
        helper.assertTrue(standing.size() == 1 && standing.get(0).amount() == 64 && standing.get(0).item().is(Items.TORCH),
                "The workshop keeps 64 torches, the stock targets are " + standing);
        helper.succeed();
    }
}
