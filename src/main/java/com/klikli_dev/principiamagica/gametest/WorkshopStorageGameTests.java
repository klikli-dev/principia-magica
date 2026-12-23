// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftRun;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftStage;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopRecipes;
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
 * Gametests of the tie between a workshop and the shared storage of its golems. Connecting and disconnecting a golem, and breaking the board, cut the
 * tie between the workshop and the storage, and end the order runs. They never dissolve the golems' own sharing: golems that shared before keep
 * sharing.
 */
public class WorkshopStorageGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos SECOND_POS = new BlockPos(0, 2, 2);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos SORTED_POS = new BlockPos(4, 2, 0);
    private static final int EVERY_TICK_CHECKS = 600;

    /**
     * The workshop's order accounting holds after every tick of the run: see {@link WorkshopOrderGameTests}, which has the same check.
     */
    private static void assertBalanced(GameTestHelper helper, UUID workshop) {
        Workshop found = Workshops.of(helper.getLevel()).get(workshop).orElseThrow();
        helper.assertTrue(OrderAccounting.balanced(helper.getLevel(), found), "The orders should stay balanced, they are " + found.orders());
    }

    /**
     * Two golems that share a storage of their own, with a chest as their link.
     */
    private static UUID sharedPair(GameTestHelper helper, GolemEntity first, GolemEntity second, List<ContainerLink> links) {
        UUID storage = UUID.randomUUID();
        SharedStorages.of(helper.getLevel()).create(storage, helper.getLevel().dimension(), links, first.getUUID());
        first.attachSharedStorage(storage, links);
        second.attachSharedStorage(storage, links);
        return storage;
    }

    /**
     * Disconnecting a golem from the board keeps the sharing of both golems, ends the golem's order run and cuts only the workshop's storage tie.
     */
    public static void disconnectKeepsTheSharingGroup(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.SORTED));
        GolemEntity first = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        GolemEntity second = CraftingGameTests.craftingGolem(helper, SECOND_POS, links, CraftingGameTests.torchTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, first, second);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        UUID storage = sharedPair(helper, first, second, links);
        BlockPos board = helper.absolutePos(BOARD_POS);

        helper.assertTrue(WorkshopBoards.connect(player, level, board, first) == WorkshopBoards.ConnectResult.CONNECTED, "The golem connects to the board");
        Workshop workshop = WorkshopBoards.at(level, board).orElseThrow();
        UUID orderId = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.TORCH), 4, Optional.empty(), Optional.empty())
                .order().orElseThrow().id();
        first.setCraftRun(new CraftRun(CraftStage.GATHER, new CraftPurpose.Order(orderId, helper.absolutePos(SORTED_POS)),
                WorkshopRecipes.sourceFor(level, first).orElseThrow().tablet(), 1));

        helper.assertTrue(WorkshopBoards.connect(player, level, board, first) == WorkshopBoards.ConnectResult.DISCONNECTED, "The same click disconnects");
        helper.assertTrue(SharedStorages.of(level).contains(storage), "Disconnecting must not dissolve the golems' storage");
        helper.assertTrue(SharedStorages.of(level).members(storage).containsAll(List.of(first.getUUID(), second.getUUID())),
                "Both golems should still share, the members are " + SharedStorages.of(level).members(storage));
        helper.assertTrue(first.sharedStorage().equals(Optional.of(storage)), "The golem keeps its storage");
        helper.assertTrue(first.getCraftRun() == null, "The disconnected golem's order run ends");
        helper.assertTrue(Workshops.of(level).get(workshop.id()).orElseThrow().storage().isEmpty(), "The workshop loses its storage tie");
        helper.succeed();
    }

    /**
     * A golem picked up mid-run keeps its run, but gives up its claim. The other golem delivers part of the order meanwhile. Placed again, the golem's
     * run is trimmed to what is still free: the amount never goes beyond delivered plus claimed, and the run ends with the order.
     * <p>
     * The other golem's delivery is recorded directly, rather than by a second golem's run, to keep the timing of the test fixed.
     */
    public static void pickedUpOrderRunIsTrimmedWhenPlacedAgain(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.SORTED));
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.TORCH}, 0),
                new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        GolemEntity first = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        GolemEntity second = CraftingGameTests.craftingGolem(helper, SECOND_POS, links, CraftingGameTests.torchTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, first, second);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        UUID storage = sharedPair(helper, first, second, links);
        BlockPos board = helper.absolutePos(BOARD_POS);
        helper.assertTrue(WorkshopBoards.connect(player, level, board, first) == WorkshopBoards.ConnectResult.CONNECTED, "The golem connects to the board");
        UUID workshop = WorkshopBoards.at(level, board).orElseThrow().id();
        UUID orderId = WorkshopOrders.place(level, workshop, new ItemStack(Items.TORCH), 8, Optional.empty(), Optional.empty()).order().orElseThrow().id();
        first.setCraftRun(new CraftRun(CraftStage.GATHER, new CraftPurpose.Order(orderId, helper.absolutePos(SORTED_POS)),
                WorkshopRecipes.sourceFor(level, first).orElseThrow().tablet(), 2));

        first.leaveSharedStorage();
        OrderAccounting.recordDelivery(level, workshop, orderId, 4);
        first.attachSharedStorage(storage, links);

        // succeedWhen passes on the first tick its condition holds, so the invariant is checked on every tick by its own delayed check
        for (int tick = 1; tick <= EVERY_TICK_CHECKS; tick++) {
            helper.runAfterDelay(tick, () -> {
                assertBalanced(helper, workshop);
                CraftRun run = first.getCraftRun();
                helper.assertTrue(run == null || run.crafts() <= 1, "The restored run should be trimmed to the four free torches, it has "
                        + (run == null ? 0 : run.crafts()) + " crafts");
            });
        }
        helper.succeedWhen(() -> helper.assertTrue(Workshops.of(level).get(workshop).orElseThrow().finishedOrder(orderId).isPresent(),
                "The order should be delivered in full"));
    }

    /**
     * A golem picked up mid-run comes back when the stock target is met: its run ends, and the chest keeps its four torches.
     */
    public static void pickedUpStockRunEndsWhenTheTargetIsMet(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.SORTED));
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.TORCH}, 4),
                new ItemStack(Items.TORCH, 4), new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        GolemEntity first = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        GolemEntity second = CraftingGameTests.craftingGolem(helper, SECOND_POS, links, CraftingGameTests.torchTablet(helper));
        WorkshopLinkGameTests.owner(helper, first, second);
        UUID storage = sharedPair(helper, first, second, links);
        first.setCraftRun(new CraftRun(CraftStage.GATHER, new CraftPurpose.Stock(helper.absolutePos(SORTED_POS)),
                WorkshopRecipes.sourceFor(helper.getLevel(), first).orElseThrow().tablet(), 2));

        first.leaveSharedStorage();
        first.attachSharedStorage(storage, links);

        helper.succeedWhen(() -> {
            helper.assertTrue(first.getCraftRun() == null, "The run of a met stock target should end");
            helper.assertTrue(CraftingGameTests.countIn(helper, SORTED_POS, Items.TORCH) == 4, "The chest should keep its four torches, it holds "
                    + CraftingGameTests.countIn(helper, SORTED_POS, Items.TORCH));
        });
    }

    /**
     * Breaking the board ends the workshop, but the golems keep the storage they shared before.
     */
    public static void boardBreakKeepsTheSharingGroup(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.SORTED));
        GolemEntity first = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        GolemEntity second = CraftingGameTests.craftingGolem(helper, SECOND_POS, links, CraftingGameTests.torchTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, first, second);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        UUID storage = sharedPair(helper, first, second, links);
        BlockPos board = helper.absolutePos(BOARD_POS);
        helper.assertTrue(WorkshopBoards.connect(player, level, board, first) == WorkshopBoards.ConnectResult.CONNECTED, "The golem connects to the board");
        UUID workshop = WorkshopBoards.at(level, board).orElseThrow().id();

        WorkshopBoards.dissolve(level, workshop);
        helper.assertTrue(WorkshopBoards.at(level, board).isEmpty(), "The workshop is gone with its board");
        helper.assertTrue(SharedStorages.of(level).contains(storage), "Breaking the board must not dissolve the golems' storage");
        helper.assertTrue(first.sharedStorage().equals(Optional.of(storage)) && second.sharedStorage().equals(Optional.of(storage)),
                "Both golems keep sharing after the board is broken");
        helper.succeed();
    }
}
