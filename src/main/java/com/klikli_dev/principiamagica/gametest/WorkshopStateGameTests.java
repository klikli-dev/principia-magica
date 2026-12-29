// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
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
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Gametests of the order's delivery state and of the shelf cache's decision. A full delivery place waits for room, even when another linked
 * container has room, and the cache answers only while the loaded shelves are the ones it was resolved with.
 */
public class WorkshopStateGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos SORTED_POS = new BlockPos(4, 2, 0);
    private static final BlockPos ROOMY_POS = new BlockPos(6, 2, 0);

    /**
     * The explicit target is full of torches, another linked chest is empty: the order names the full chest, so it waits for room there.
     * Once a stack leaves the target, the torches go into the target, and not into the chest with room.
     */
    public static void fullExplicitTargetWaitsEvenWithRoomElsewhere(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        ItemStack[] torches = new ItemStack[27];
        Arrays.fill(torches, new ItemStack(Items.TORCH, 64));
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.TORCH}, 0), torches);
        CraftingGameTests.sortedChest(helper, ROOMY_POS, CraftingGameTests.stock(new Item[]{Items.COAL, Items.STICK}, 0, 0),
                new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH),
                CraftingGameTests.link(helper, ROOMY_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(owner, level, helper.absolutePos(BOARD_POS), golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        WorkshopLinkGameTests.addMat(helper, helper.absolutePos(BOARD_POS), new BlockPos(2, 2, 2));
        Workshop workshop = WorkshopBoards.at(level, helper.absolutePos(BOARD_POS)).orElseThrow();
        WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.TORCH), 4, Optional.of(helper.absolutePos(SORTED_POS)), Optional.empty());

        helper.runAfterDelay(100, () -> {
            helper.assertTrue(CraftingGameTests.countIn(helper, SORTED_POS, Items.TORCH) == 27 * 64,
                    "The full target takes no torches, it holds " + CraftingGameTests.countIn(helper, SORTED_POS, Items.TORCH));
            helper.assertTrue(CraftingGameTests.countIn(helper, ROOMY_POS, Items.TORCH) == 0,
                    "The chest with room takes no torches for an order aimed at the full target");
            Workshop found = Workshops.of(level).get(workshop.id()).orElseThrow();
            OrderAccounting.State state = OrderAccounting.stateOf(level, found, found.orders().get(0));
            helper.assertTrue(state == OrderAccounting.State.NO_ROOM, "The order waits for room in its target, it is " + state);
            ((Container) level.getBlockEntity(helper.absolutePos(SORTED_POS))).setItem(0, ItemStack.EMPTY);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(CraftingGameTests.countIn(helper, SORTED_POS, Items.TORCH) == 26 * 64 + 4,
                    "The four torches go into the target's room, it holds " + CraftingGameTests.countIn(helper, SORTED_POS, Items.TORCH));
            helper.assertTrue(CraftingGameTests.countIn(helper, ROOMY_POS, Items.TORCH) == 0, "No torch goes to the other chest");
        });
    }

    /**
     * The cache's decision: nothing cached never answers, the same loaded shelves answer, and a shelf that loaded or unloaded does not.
     */
    public static void shelfCacheAnswersOnlyForTheShelvesItWasResolvedWith(GameTestHelper helper) {
        BlockPos first = new BlockPos(1, 2, 1);
        BlockPos second = new BlockPos(2, 2, 2);
        Set<BlockPos> one = new HashSet<>(Set.of(first));
        Set<BlockPos> both = new HashSet<>(Set.of(first, second));

        helper.assertTrue(!WorkshopRecipes.cacheStillAnswers(null, one), "Nothing cached never answers");
        helper.assertTrue(WorkshopRecipes.cacheStillAnswers(one, new HashSet<>(Set.of(first))), "The same shelves answer");
        helper.assertTrue(WorkshopRecipes.cacheStillAnswers(new HashSet<>(), new HashSet<>()), "No shelves, resolved with none, still answers");
        helper.assertTrue(!WorkshopRecipes.cacheStillAnswers(one, both), "A shelf that loaded makes the cache stale");
        helper.assertTrue(!WorkshopRecipes.cacheStillAnswers(both, one), "A shelf that unloaded makes the cache stale");
        helper.assertTrue(!WorkshopRecipes.cacheStillAnswers(one, new HashSet<>()), "All shelves unloaded makes the cache stale");
        helper.succeed();
    }
}
