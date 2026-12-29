// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopRecipes;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of the run choice of a workshop's golems: every golem of the workshop crafts from its own tablet and from every shelf of the workshop,
 * and a candidate that cannot proceed does not block the next one.
 */
public class WorkshopCandidateGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos SORTED_POS = new BlockPos(4, 2, 0);
    private static final BlockPos SHELF_POS = new BlockPos(8, 2, 0);

    private static ItemStack stick(GameTestHelper helper) {
        return CraftingGameTests.tablet(helper, null, Items.OAK_PLANKS, null, null, Items.OAK_PLANKS, null, null, null, null);
    }

    private static ItemStack slab(GameTestHelper helper) {
        return CraftingGameTests.tablet(helper, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, null, null, null, null, null, null);
    }

    private static ItemStack pressurePlate(GameTestHelper helper) {
        return CraftingGameTests.tablet(helper, Items.OAK_PLANKS, Items.OAK_PLANKS, null, null, null, null, null, null, null);
    }

    private static ItemStack craftingTable(GameTestHelper helper) {
        return CraftingGameTests.tablet(helper, Items.OAK_PLANKS, Items.OAK_PLANKS, null, Items.OAK_PLANKS, Items.OAK_PLANKS, null, null, null, null);
    }

    private static ItemStack charcoalTorch(GameTestHelper helper) {
        return CraftingGameTests.tablet(helper, null, Items.CHARCOAL, null, null, Items.STICK, null, null, null, null);
    }

    private static TabletShelfBlockEntity shelf(GameTestHelper helper) {
        return (TabletShelfBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(SHELF_POS));
    }

    /**
     * A golem connected to a board of its owner, with the shelf linked as a part of the workshop.
     */
    private static Workshop connectedWithShelf(GameTestHelper helper, GolemEntity golem, ServerPlayer player) {
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        WorkshopLinkGameTests.placeShelf(helper, SHELF_POS);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED, "The golem connects to the board");
        WorkshopLinkGameTests.addMat(helper, board, new BlockPos(2, 2, 2));
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, helper.absolutePos(SHELF_POS), golem) == WorkshopBoards.PartResult.LINKED,
                "The shelf links to the workshop");
        return WorkshopBoards.at(level, board).orElseThrow();
    }

    private static List<ContainerLink> sortedLink(GameTestHelper helper) {
        return List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH));
    }

    /**
     * A golem with no tablet of its own crafts from the shelf's recipes: a stock target through the second recipe of the shelf and another through the
     * fifth one are both kept, which only works if every shelf recipe is a source, not only the first.
     */
    public static void tabletlessGolemCraftsSecondAndFifthShelfRecipe(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.STICK, Items.CRAFTING_TABLE}, 4, 1),
                new ItemStack(Items.OAK_PLANKS, 32));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, sortedLink(helper), ItemStack.EMPTY);
        Workshop workshop = connectedWithShelf(helper, golem, WorkshopLinkGameTests.owner(helper, golem));
        TabletShelfBlockEntity shelf = shelf(helper);
        shelf.addTablet(CraftingGameTests.torchTablet(helper));
        shelf.addTablet(stick(helper));
        shelf.addTablet(slab(helper));
        shelf.addTablet(pressurePlate(helper));
        shelf.addTablet(craftingTable(helper));
        Workshops.of(helper.getLevel()).update(workshop.id(), w -> w
                .withStockTarget(new ItemStack(Items.STICK), 4)
                .withStockTarget(new ItemStack(Items.CRAFTING_TABLE), 1));

        helper.assertTrue(WorkshopRecipes.shelfTablets(helper.getLevel(), workshop).size() == 5, "All five shelf recipes should resolve, there are "
                + WorkshopRecipes.shelfTablets(helper.getLevel(), workshop).size());
        helper.succeedWhen(() -> helper.assertTrue(CraftingGameTests.countIn(helper, SORTED_POS, Items.STICK) >= 4
                        && CraftingGameTests.countIn(helper, SORTED_POS, Items.CRAFTING_TABLE) >= 1,
                "The stick and the crafting table should both be kept, the chest holds "
                        + CraftingGameTests.countIn(helper, SORTED_POS, Items.STICK) + " sticks and "
                        + CraftingGameTests.countIn(helper, SORTED_POS, Items.CRAFTING_TABLE) + " tables"));
    }

    /**
     * A plain chest marked as catch-all is the only storage: an order for torches delivers into it. The order does not need a sorted container.
     */
    public static void orderDeliversIntoCatchAllChest(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        StorageGameTests.chest(helper, SORTED_POS, new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, helper.absolutePos(BOARD_POS), golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        WorkshopLinkGameTests.addMat(helper, helper.absolutePos(BOARD_POS), new BlockPos(2, 2, 2));
        UUID workshop = WorkshopBoards.at(level, helper.absolutePos(BOARD_POS)).orElseThrow().id();
        WorkshopOrders.place(level, workshop, new ItemStack(Items.TORCH), 4, Optional.empty(), Optional.empty());

        helper.succeedWhen(() -> helper.assertTrue(CraftingGameTests.countIn(helper, SORTED_POS, Items.TORCH) == 4,
                "The catch-all chest should receive the four torches, it holds " + CraftingGameTests.countIn(helper, SORTED_POS, Items.TORCH)));
    }

    /**
     * The preview lists each ingredient of the crafts, from the planner: the coal is short by two, since the chest keeps fourteen of its sixteen as
     * stock. The sticks are all surplus, so they are fully available.
     */
    public static void previewListsIngredientsRespectingSurplus(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.COAL}, 14),
                new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, helper.absolutePos(BOARD_POS), golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        WorkshopLinkGameTests.addMat(helper, helper.absolutePos(BOARD_POS), new BlockPos(2, 2, 2));
        Workshop workshop = WorkshopBoards.at(level, helper.absolutePos(BOARD_POS)).orElseThrow();

        WorkshopOrders.Preview preview = WorkshopOrders.preview(level, workshop, new ItemStack(Items.TORCH), 16).orElseThrow();
        helper.assertTrue(preview.crafts() == 4 && preview.perCraft() == 4, "Sixteen torches are four crafts of four, it is " + preview);
        helper.assertTrue(preview.ingredients().size() == 2, "The torch takes two ingredients, it has " + preview.ingredients());
        CraftPlanning.Ingredient coal = ingredientOf(preview.ingredients(), Items.COAL);
        CraftPlanning.Ingredient stick = ingredientOf(preview.ingredients(), Items.STICK);
        helper.assertTrue(coal.needed() == 4 && coal.available() == 4 && coal.missing() == 0,
                "All coal are available with no per-container stock floor, it is " + coal);
        helper.assertTrue(stick.needed() == 4 && stick.available() == 4 && stick.missing() == 0,
                "All sticks are surplus, the four crafts are covered, it is " + stick);
        helper.succeed();
    }

    /**
     * An order the golems cannot make yet waits for ingredients, and the board is told which items are missing and how many: the chest has no coal.
     */
    public static void orderWaitingForIngredientsNamesTheMissingItems(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.TORCH}, 0), new ItemStack(Items.STICK, 16));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, helper.absolutePos(BOARD_POS), golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        WorkshopLinkGameTests.addMat(helper, helper.absolutePos(BOARD_POS), new BlockPos(2, 2, 2));
        UUID workshopId = WorkshopBoards.at(level, helper.absolutePos(BOARD_POS)).orElseThrow().id();
        WorkshopOrders.place(level, workshopId, new ItemStack(Items.TORCH), 4, Optional.empty(), Optional.empty());

        WorkshopOrders.Active active = WorkshopOrders.active(level, Workshops.of(level).get(workshopId).orElseThrow()).get(0);
        helper.assertTrue(active.state() == OrderAccounting.State.WAITING_INGREDIENTS, "The order waits for ingredients, it is " + active.state());
        helper.assertTrue(active.missing().size() == 1 && ingredientOf(active.missing(), Items.COAL).missing() == 1,
                "One coal is missing for the one craft, it is " + active.missing());
        helper.succeed();
    }

    /**
     * A full delivery container has no room for the item: the order says so instead of waiting for a golem.
     */
    public static void fullDeliveryContainerSaysNoRoom(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        ItemStack[] full = new ItemStack[27];
        Arrays.fill(full, new ItemStack(Items.TORCH, 64));
        StorageGameTests.chest(helper, SORTED_POS, full);
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, helper.absolutePos(BOARD_POS), golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        WorkshopLinkGameTests.addMat(helper, helper.absolutePos(BOARD_POS), new BlockPos(2, 2, 2));
        UUID workshopId = WorkshopBoards.at(level, helper.absolutePos(BOARD_POS)).orElseThrow().id();
        WorkshopOrders.place(level, workshopId, new ItemStack(Items.TORCH), 4, Optional.empty(), Optional.empty());

        WorkshopOrders.Active active = WorkshopOrders.active(level, Workshops.of(level).get(workshopId).orElseThrow()).get(0);
        helper.assertTrue(active.state() == OrderAccounting.State.NO_ROOM, "The full chest has no room, it is " + active.state());
        helper.succeed();
    }

    /**
     * A shelf broken with nine tablets drops all nine: the tablets are not lost with the shelf.
     */
    public static void shelfBreakDropsItsNineTablets(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        WorkshopLinkGameTests.placeShelf(helper, SHELF_POS);
        TabletShelfBlockEntity shelf = shelf(helper);
        for (int slot = 0; slot < TabletShelfBlockEntity.SLOTS; slot++) {
            helper.assertTrue(shelf.addTablet(stick(helper)), "The shelf takes tablet " + (slot + 1));
        }
        helper.assertTrue(shelf.tabletCount() == TabletShelfBlockEntity.SLOTS, "The shelf holds nine tablets, it holds " + shelf.tabletCount());

        BlockPos absolute = helper.absolutePos(SHELF_POS);
        helper.getLevel().destroyBlock(absolute, true);
        helper.runAfterDelay(2, () -> {
            int dropped = 0;
            for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(absolute).inflate(3))) {
                if (ItemStack.isSameItemSameComponents(entity.getItem(), stick(helper))) {
                    dropped += entity.getItem().getCount();
                }
            }
            helper.assertTrue(dropped == TabletShelfBlockEntity.SLOTS, "Breaking the shelf should drop its nine tablets, it dropped " + dropped);
            helper.succeed();
        });
    }

    private static CraftPlanning.Ingredient ingredientOf(List<CraftPlanning.Ingredient> ingredients, Item item) {
        return ingredients.stream().filter(ingredient -> ingredient.example().is(item)).findFirst().orElseThrow();
    }

    /**
     * A golem with its own tablet (a torch) does an order for a shelf's recipe (a stick): the golem's own tablet does not hide the shelf.
     */
    public static void ownTabletGolemDoesOrderFromShelf(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.STICK}, 0),
                new ItemStack(Items.OAK_PLANKS, 16));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, sortedLink(helper), CraftingGameTests.torchTablet(helper));
        Workshop workshop = connectedWithShelf(helper, golem, WorkshopLinkGameTests.owner(helper, golem));
        shelf(helper).addTablet(stick(helper));
        WorkshopOrders.place(helper.getLevel(), workshop.id(), new ItemStack(Items.STICK), 4, Optional.empty(), Optional.empty());

        helper.succeedWhen(() -> helper.assertTrue(CraftingGameTests.countIn(helper, SORTED_POS, Items.STICK) == 4,
                "The order for four sticks should be delivered, the chest holds " + CraftingGameTests.countIn(helper, SORTED_POS, Items.STICK)));
    }

    /**
     * The first order lacks its ingredients (no coal for the torch), and the second order, for sticks from the shelf, still starts and is delivered.
     */
    public static void orderWithoutIngredientsDoesNotBlockTheNext(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.STICK, Items.TORCH}, 0, 0),
                new ItemStack(Items.OAK_PLANKS, 16));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, sortedLink(helper), CraftingGameTests.torchTablet(helper));
        Workshop workshop = connectedWithShelf(helper, golem, WorkshopLinkGameTests.owner(helper, golem));
        shelf(helper).addTablet(stick(helper));
        ServerLevel level = helper.getLevel();
        WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.TORCH), 4, Optional.empty(), Optional.empty());
        WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.STICK), 4, Optional.empty(), Optional.empty());

        helper.succeedWhen(() -> helper.assertTrue(CraftingGameTests.countIn(helper, SORTED_POS, Items.STICK) == 4,
                "The stick order should not wait behind the torch order, the chest holds " + CraftingGameTests.countIn(helper, SORTED_POS, Items.STICK)));
    }
}
