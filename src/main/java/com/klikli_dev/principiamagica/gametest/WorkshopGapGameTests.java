// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageJob;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.CraftableCounts;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlockEntity;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests for the gaps of the workshop: the shelf used by a creative, a stack or a full inventory, a delivery that waits for room, an order with
 * only a storage golem, a second recipe that is the only one with ingredients, and the counts that pause and that see unreachable containers.
 */
public class WorkshopGapGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos SORTED_POS = new BlockPos(4, 2, 0);
    private static final BlockPos INGREDIENTS_POS = new BlockPos(6, 2, 0);
    private static final BlockPos SHELF_POS = new BlockPos(8, 2, 0);

    private static TabletShelfBlockEntity shelf(GameTestHelper helper) {
        return (TabletShelfBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(SHELF_POS));
    }

    private static BlockHitResult hitOnShelf(GameTestHelper helper) {
        BlockPos abs = helper.absolutePos(SHELF_POS);
        return new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
    }

    /**
     * Places the board, connects the golem to it, and returns the workshop's id.
     */
    private static UUID connect(GameTestHelper helper, GolemEntity golem, ServerPlayer player) {
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, helper.getLevel(), helper.absolutePos(BOARD_POS), golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        WorkshopLinkGameTests.addMat(helper, helper.absolutePos(BOARD_POS), new BlockPos(2, 2, 2));
        return WorkshopBoards.at(helper.getLevel(), helper.absolutePos(BOARD_POS)).orElseThrow().id();
    }

    /**
     * In creative, a written tablet goes on the shelf and the hand keeps it: the use does not spend a creative player's stack.
     */
    public static void shelfCreativeKeepsTheHandsTablet(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        WorkshopLinkGameTests.placeShelf(helper, SHELF_POS);
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        player.setGameMode(GameType.CREATIVE);
        ServerLevel level = helper.getLevel();
        player.setItemInHand(InteractionHand.MAIN_HAND, CraftingGameTests.torchTablet(helper));
        ItemStack hand = player.getItemInHand(InteractionHand.MAIN_HAND);

        helper.assertTrue(level.getBlockState(helper.absolutePos(SHELF_POS)).useItemOn(hand, level, player, InteractionHand.MAIN_HAND, hitOnShelf(helper))
                == InteractionResult.SUCCESS, "The written tablet goes on the shelf");
        helper.assertTrue(shelf(helper).tabletCount() == 1, "The shelf holds the tablet, it holds " + shelf(helper).tabletCount());
        helper.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).getCount() == 1, "In creative the tablet stays in the hand");
        helper.succeed();
    }

    /**
     * A stack of coal in the hand is not a tablet: the shelf passes the use on to the empty hand, and the stack stays whole.
     */
    public static void shelfPassesOnAStackInHand(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        WorkshopLinkGameTests.placeShelf(helper, SHELF_POS);
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        ServerLevel level = helper.getLevel();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COAL, 4));
        ItemStack hand = player.getItemInHand(InteractionHand.MAIN_HAND);

        InteractionResult result = level.getBlockState(helper.absolutePos(SHELF_POS)).useItemOn(hand, level, player, InteractionHand.MAIN_HAND, hitOnShelf(helper));
        helper.assertTrue(result == InteractionResult.TRY_WITH_EMPTY_HAND, "A stack of coal passes on to the empty hand, it gets " + result);
        helper.assertTrue(shelf(helper).tabletCount() == 0, "The shelf takes no coal, it holds " + shelf(helper).tabletCount());
        helper.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).getCount() == 4, "The stack of coal stays whole in the hand");
        helper.succeed();
    }

    /**
     * An empty hand takes the last tablet off a shelf of a player whose inventory is full: the tablet is dropped at the player, not lost.
     */
    public static void shelfDropsTheLastTabletWithAFullInventory(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        WorkshopLinkGameTests.placeShelf(helper, SHELF_POS);
        // Survival: a creative player's full inventory swallows a pickup, so only survival shows the drop
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2, 2, 2))));
        ServerLevel level = helper.getLevel();
        shelf(helper).addTablet(CraftingGameTests.torchTablet(helper));
        helper.assertTrue(shelf(helper).tabletCount() == 1, "The shelf holds the tablet before the take, it holds " + shelf(helper).tabletCount());
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
        }

        InteractionResult taken = level.getBlockState(helper.absolutePos(SHELF_POS)).useWithoutItem(level, player, hitOnShelf(helper));
        helper.assertTrue(taken == InteractionResult.SUCCESS, "An empty hand takes the tablet off, the result is " + taken);
        helper.assertTrue(shelf(helper).tabletCount() == 0, "The shelf is empty again");
        helper.assertTrue(player.getInventory().countItem(ItemRegistry.RECIPE_TABLET.get()) == 0, "A full inventory takes no tablet");
        helper.runAfterDelay(2, () -> {
            int dropped = 0;
            List<String> around = new ArrayList<>();
            for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(8))) {
                around.add(entity.getItem() + "@" + entity.position());
                if (entity.getItem().is(ItemRegistry.RECIPE_TABLET.get())) {
                    dropped += entity.getItem().getCount();
                }
            }
            List<String> anywhere = new ArrayList<>();
            for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(40))) {
                anywhere.add(entity.getItem() + "@" + entity.position() + " removed=" + entity.isRemoved());
            }
            List<String> slots = new ArrayList<>();
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                ItemStack stack = player.getInventory().getItem(slot);
                if (!stack.isEmpty() && !stack.is(Items.DIRT)) {
                    slots.add(slot + ":" + stack);
                }
            }
            helper.assertTrue(dropped == 1, "The tablet should drop at the player, found " + dropped + ", items within 8 of the player: " + around
                    + ", items within 40 of the player: " + anywhere + ", other inventory slots: " + slots + ", the player is at " + player.position()
                    + ", the shelf holds " + shelf(helper).tabletCount());
            helper.succeed();
        });
    }

    /**
     * The delivery chest is full of torches: the golem crafts the order, but nothing goes into the chest and the order waits for room. Then a stack
     * leaves the chest, and the four torches go in.
     */
    public static void deliveryWaitsForRoomThenFinishes(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        ItemStack[] torches = new ItemStack[27];
        Arrays.fill(torches, new ItemStack(Items.TORCH, 64));
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.TORCH}, 0), torches);
        CraftingGameTests.sortedChest(helper, INGREDIENTS_POS, CraftingGameTests.stock(new Item[]{Items.COAL, Items.STICK}, 0, 0),
                new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH),
                CraftingGameTests.link(helper, INGREDIENTS_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        UUID workshop = connect(helper, golem, WorkshopLinkGameTests.owner(helper, golem));
        WorkshopOrders.place(level, workshop, new ItemStack(Items.TORCH), 4, Optional.empty(), Optional.empty());

        helper.runAfterDelay(100, () -> {
            helper.assertTrue(CraftingGameTests.countIn(helper, SORTED_POS, Items.TORCH) == 27 * 64,
                    "The full chest takes no torches, it holds " + CraftingGameTests.countIn(helper, SORTED_POS, Items.TORCH));
            Workshop found = Workshops.of(level).get(workshop).orElseThrow();
            OrderAccounting.State state = OrderAccounting.stateOf(level, found, found.orders().get(0));
            helper.assertTrue(state == OrderAccounting.State.NO_ROOM, "The order waits for room, it is " + state);
            ((Container) helper.getLevel().getBlockEntity(helper.absolutePos(SORTED_POS))).setItem(0, ItemStack.EMPTY);
        });
        helper.succeedWhen(() -> helper.assertTrue(CraftingGameTests.countIn(helper, SORTED_POS, Items.TORCH) == 26 * 64 + 4,
                "The four torches should go into the room made, the chest holds " + CraftingGameTests.countIn(helper, SORTED_POS, Items.TORCH)));
    }

    /**
     * A workshop whose only golem is a storage golem has no golem to craft: the order reports NO_GOLEM, and nothing is crafted.
     */
    public static void orderWaitsWithOnlyAStorageGolem(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.COAL, Items.STICK}, 0, 0),
                new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        UUID workshop = connect(helper, golem, WorkshopLinkGameTests.owner(helper, golem));
        // An order needs a recipe from a crafting golem, so it is placed first; then the only golem leaves its crafting job for storage
        WorkshopOrders.place(level, workshop, new ItemStack(Items.TORCH), 4, Optional.empty(), Optional.empty());
        helper.runAfterDelay(5, () -> golem.installJob(PrincipiaMagicaRegistries.GOLEM_JOB.get(StorageJob.KEY).orElseThrow(), null, null));

        helper.runAfterDelay(60, () -> {
            Workshop found = Workshops.of(level).get(workshop).orElseThrow();
            OrderAccounting.State state = OrderAccounting.stateOf(level, found, found.orders().get(0));
            helper.assertTrue(state == OrderAccounting.State.NO_GOLEM, "Only a storage golem cannot craft, the order is " + state);
            helper.assertTrue(CraftingGameTests.countIn(helper, SORTED_POS, Items.COAL) == 16, "Nothing is crafted, the coal is "
                    + CraftingGameTests.countIn(helper, SORTED_POS, Items.COAL));
            helper.succeed();
        });
    }

    /**
     * Two recipes for sticks: the golem's own tablet takes bamboo, which the chest does not hold, and the shelf's tablet takes planks, which it does.
     * The first recipe has no ingredients, so it must not block the second, and the sticks are delivered.
     */
    public static void secondRecipeWithIngredientsCraftsWhenTheFirstHasNone(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        StorageGameTests.chest(helper, SORTED_POS, new ItemStack(Items.OAK_PLANKS, 32));
        List<ContainerLink> links = List.of(StorageGameTests.link(helper, SORTED_POS, ContainerRole.BOTH));
        ItemStack bambooSticks = CraftingGameTests.tablet(helper, Items.BAMBOO, null, null, Items.BAMBOO, null, null, null, null, null);
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, bambooSticks);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        UUID workshop = connect(helper, golem, player);
        WorkshopLinkGameTests.placeShelf(helper, SHELF_POS);
        helper.assertTrue(WorkshopBoards.togglePart(player, level, helper.absolutePos(BOARD_POS), helper.absolutePos(SHELF_POS), golem)
                == WorkshopBoards.PartResult.LINKED, "The shelf links to the workshop");
        shelf(helper).addTablet(CraftingGameTests.tablet(helper, null, Items.OAK_PLANKS, null, null, Items.OAK_PLANKS, null, null, null, null));
        WorkshopOrders.place(level, workshop, new ItemStack(Items.STICK), 4, Optional.empty(), Optional.empty());

        helper.succeedWhen(() -> helper.assertTrue(CraftingGameTests.countIn(helper, SORTED_POS, Items.STICK) >= 4,
                "The planks recipe on the shelf should make the sticks, the chest holds " + CraftingGameTests.countIn(helper, SORTED_POS, Items.STICK)
                        + " sticks"));
    }

    /**
     * A scan of the open workshop's craftables finishes at once, then waits its pause before the next: a change of the chest shows only after the pause.
     */
    public static void countsPauseAfterAScanThenRescan(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        // The count is the number of the result's own items in the containers: ten torches in the chest
        StorageGameTests.chest(helper, SORTED_POS, new ItemStack(Items.TORCH, 10));
        List<ContainerLink> links = List.of(StorageGameTests.link(helper, SORTED_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        UUID workshop = connect(helper, golem, WorkshopLinkGameTests.owner(helper, golem));
        UUID viewer = UUID.randomUUID();
        ItemStack torch = new ItemStack(Items.TORCH);
        CraftableCounts.open(workshop, viewer);
        int[] first = {-1};

        helper.runAfterDelay(2, () -> {
            helper.assertTrue(CraftableCounts.finished(workshop), "The first scan finishes at once");
            first[0] = CraftableCounts.countOf(workshop, torch);
            helper.assertTrue(first[0] == 10, "The chest holds ten torches, the count is " + first[0]);
            ((Container) helper.getLevel().getBlockEntity(helper.absolutePos(SORTED_POS))).setItem(0, ItemStack.EMPTY);
        });
        helper.runAfterDelay(30, () -> helper.assertTrue(CraftableCounts.countOf(workshop, torch) == first[0],
                "The counts pause after a scan, they still show " + CraftableCounts.countOf(workshop, torch) + " instead of " + first[0]));
        helper.runAfterDelay(70, () -> {
            helper.assertTrue(CraftableCounts.countOf(workshop, torch) == 0, "After the pause the rescan sees no coal, the count is "
                    + CraftableCounts.countOf(workshop, torch));
            CraftableCounts.close(workshop, viewer);
            helper.succeed();
        });
    }

    /**
     * A linked container in a chunk that is not loaded is counted as unreachable by the scan, and the reachable chest still counts.
     */
    public static void unloadedContainerIsCountedUnreachable(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, SORTED_POS, new ItemStack(Items.TORCH, 10));
        ContainerLink far = new ContainerLink(helper.absolutePos(new BlockPos(3000, 2, 0)), Direction.UP, ContainerRole.BOTH);
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH), far);
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        UUID workshop = connect(helper, golem, WorkshopLinkGameTests.owner(helper, golem));
        UUID viewer = UUID.randomUUID();
        ItemStack torch = new ItemStack(Items.TORCH);
        CraftableCounts.open(workshop, viewer);

        helper.runAfterDelay(2, () -> {
            helper.assertTrue(CraftableCounts.finished(workshop), "The scan finishes at once");
            helper.assertTrue(CraftableCounts.unreachable(workshop) == 1, "The link in an unloaded chunk is unreachable, the count is "
                    + CraftableCounts.unreachable(workshop));
            helper.assertTrue(CraftableCounts.countOf(workshop, torch) == 10, "The reachable chest still counts its ten torches, the count is "
                    + CraftableCounts.countOf(workshop, torch));
            CraftableCounts.close(workshop, viewer);
            helper.succeed();
        });
    }
}
