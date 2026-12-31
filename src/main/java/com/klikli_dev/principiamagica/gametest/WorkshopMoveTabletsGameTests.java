// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftRun;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftStage;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.WorkshopRecipe;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.StockTarget;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopRecipes;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopTablets;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardAccess;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardBinding;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions.Outcome;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlockEntity;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests for PRINCIPIA-84: moving written recipe tablets from a board's crafting golems into its linked tablet shelves.
 */
public final class WorkshopMoveTabletsGameTests {

    private static final BlockPos BOARD = new BlockPos(4, 2, 4);
    private static final BlockPos SHELF_1 = new BlockPos(5, 2, 4);
    private static final BlockPos SHELF_2 = new BlockPos(6, 2, 4);
    private static final BlockPos CHEST = new BlockPos(2, 2, 0);
    private static final BlockPos GOLEM_A = new BlockPos(0, 2, 0);
    private static final BlockPos GOLEM_B = new BlockPos(0, 2, 2);
    private static final BlockPos GOLEM_C = new BlockPos(0, 2, 4);

    private WorkshopMoveTabletsGameTests() {
    }

    private static ItemStack stickTablet(GameTestHelper helper) {
        return CraftingGameTests.tablet(helper,
                Items.OAK_PLANKS, Items.AIR, Items.AIR,
                Items.OAK_PLANKS, Items.AIR, Items.AIR,
                Items.AIR, Items.AIR, Items.AIR);
    }

    private static ItemStack smeltTablet(GameTestHelper helper, Item input, Item output) {
        MachineRecipe recipe = new MachineRecipe(
                BuiltInRegistries.BLOCK.getKey(Blocks.FURNACE),
                List.of(new MachineRecipe.Input(new ItemStack(input), 1)),
                new ItemStack(output, 1),
                Optional.empty(),
                Optional.empty());
        ItemStack stack = new ItemStack(ItemRegistry.RECIPE_TABLET.get());
        helper.assertTrue(RecipeTabletItem.writeMachine(stack, recipe), "Machine recipe should be valid and written");
        return stack;
    }

    private static Workshop setupBoard(GameTestHelper helper, ServerPlayer owner, GolemEntity... golems) {
        WorkshopLinkGameTests.placeBoard(helper, BOARD);
        BlockPos board = helper.absolutePos(BOARD);
        for (GolemEntity golem : golems) {
            golem.setOwnerUUID(owner.getUUID());
            helper.assertTrue(WorkshopLinkGameTests.connectForTest(owner, helper.getLevel(), board, golem) == WorkshopBoards.ConnectResult.CONNECTED,
                    "Golem should connect to board");
        }
        return WorkshopBoards.at(helper.getLevel(), board).orElseThrow();
    }

    private static TabletShelfBlockEntity placeAndLinkShelf(GameTestHelper helper, ServerPlayer owner, GolemEntity helperGolem, BlockPos rel) {
        helper.setBlock(rel, BlockRegistry.TABLET_SHELF.get());
        BlockPos abs = helper.absolutePos(rel);
        helper.assertTrue(WorkshopBoards.togglePart(owner, helper.getLevel(), helper.absolutePos(BOARD), abs, helperGolem) == WorkshopBoards.PartResult.LINKED,
                "Shelf at " + rel + " should link");
        return (TabletShelfBlockEntity) helper.getLevel().getBlockEntity(abs);
    }

    private static int totalTablets(List<GolemEntity> golems, List<TabletShelfBlockEntity> shelves) {
        int count = 0;
        for (GolemEntity golem : golems) {
            if (!golem.getTablet().isEmpty()) {
                count++;
            }
        }
        for (TabletShelfBlockEntity shelf : shelves) {
            count += shelf.tabletCount();
        }
        return count;
    }

    private static List<WorkshopRecipe> poolRecipes(ServerLevel level, UUID workshopId) {
        Workshop workshop = Workshops.of(level).get(workshopId).orElseThrow();
        return WorkshopRecipes.pool(level, workshop).stream().map(WorkshopRecipes.Source::recipe).toList();
    }

    /**
     * All tablets fit on one shelf: moved in join order, golems emptied, shelf filled, pool unchanged, tablet count conserved.
     */
    public static void allFit(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity a = CraftingGameTests.craftingGolem(helper, GOLEM_A, List.of(), CraftingGameTests.torchTablet(helper));
        GolemEntity b = CraftingGameTests.craftingGolem(helper, GOLEM_B, List.of(), stickTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, a);
        Workshop workshop = setupBoard(helper, owner, a, b);
        TabletShelfBlockEntity shelf = placeAndLinkShelf(helper, owner, a, SHELF_1);

        List<WorkshopRecipe> poolBefore = poolRecipes(level, workshop.id());
        int totalBefore = totalTablets(List.of(a, b), List.of(shelf));

        WorkshopTablets.MoveResult result = WorkshopTablets.moveToShelves(level, Workshops.of(level).get(workshop.id()).orElseThrow());
        helper.assertTrue(result.equals(new WorkshopTablets.MoveResult(2, 2, 0, 0, 0, false, false)),
                "Expected MoveResult(2,2,0,0,0,false,false), got " + result);
        helper.assertTrue(a.getTablet().isEmpty() && b.getTablet().isEmpty(), "Both golems should have empty tablet slots");
        helper.assertTrue(shelf.tabletCount() == 2, "Shelf should hold 2 tablets");
        helper.assertTrue(totalTablets(List.of(a, b), List.of(shelf)) == totalBefore, "Total tablet count conserved");
        helper.assertTrue(poolRecipes(level, workshop.id()).equals(poolBefore), "Pool content unchanged after move");
        helper.assertTrue(WorkshopTablets.formatResult(result).getString().equals("Moved 2 of 2 recipes."),
                "Unexpected message: " + WorkshopTablets.formatResult(result).getString());
        helper.succeed();
    }

    /**
     * Only one free slot on the shelf: first golem's tablet moves, second stays, full flag is true, message says shelves are full.
     */
    public static void partlyFit(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity a = CraftingGameTests.craftingGolem(helper, GOLEM_A, List.of(), CraftingGameTests.torchTablet(helper));
        GolemEntity b = CraftingGameTests.craftingGolem(helper, GOLEM_B, List.of(), stickTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, a);
        Workshop workshop = setupBoard(helper, owner, a, b);
        TabletShelfBlockEntity shelf = placeAndLinkShelf(helper, owner, a, SHELF_1);
        for (int i = 0; i < TabletShelfBlockEntity.SLOTS - 1; i++) {
            shelf.addTablet(smeltTablet(helper, Items.COBBLESTONE, Items.STONE));
        }

        List<WorkshopRecipe> poolBefore = poolRecipes(level, workshop.id());
        int totalBefore = totalTablets(List.of(a, b), List.of(shelf));

        WorkshopTablets.MoveResult result = WorkshopTablets.moveToShelves(level, Workshops.of(level).get(workshop.id()).orElseThrow());
        helper.assertTrue(result.equals(new WorkshopTablets.MoveResult(1, 2, 0, 0, 0, true, false)),
                "Expected MoveResult(1,2,0,0,0,true,false), got " + result);
        helper.assertTrue(a.getTablet().isEmpty() && !b.getTablet().isEmpty(), "First golem moved, second kept tablet");
        helper.assertTrue(shelf.tabletCount() == TabletShelfBlockEntity.SLOTS, "Shelf should be full");
        helper.assertTrue(totalTablets(List.of(a, b), List.of(shelf)) == totalBefore, "Total tablet count conserved");
        helper.assertTrue(poolRecipes(level, workshop.id()).equals(poolBefore), "Pool content unchanged after partial move");
        helper.assertTrue(WorkshopTablets.formatResult(result).getString().equals("Moved 1 of 2 recipes. The shelves are full."),
                "Unexpected message: " + WorkshopTablets.formatResult(result).getString());
        helper.succeed();
    }

    /**
     * Spills across two linked shelves in part and slot order.
     */
    public static void severalShelves(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity a = CraftingGameTests.craftingGolem(helper, GOLEM_A, List.of(), CraftingGameTests.torchTablet(helper));
        GolemEntity b = CraftingGameTests.craftingGolem(helper, GOLEM_B, List.of(), stickTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, a);
        Workshop workshop = setupBoard(helper, owner, a, b);
        TabletShelfBlockEntity shelf1 = placeAndLinkShelf(helper, owner, a, SHELF_1);
        TabletShelfBlockEntity shelf2 = placeAndLinkShelf(helper, owner, a, SHELF_2);
        for (int i = 0; i < TabletShelfBlockEntity.SLOTS - 1; i++) {
            shelf1.addTablet(smeltTablet(helper, Items.COBBLESTONE, Items.STONE));
        }

        int totalBefore = totalTablets(List.of(a, b), List.of(shelf1, shelf2));
        WorkshopTablets.MoveResult result = WorkshopTablets.moveToShelves(level, Workshops.of(level).get(workshop.id()).orElseThrow());
        helper.assertTrue(result.moved() == 2 && result.total() == 2 && !result.full(), "Both tablets should fit across two shelves");
        helper.assertTrue(shelf1.tabletCount() == TabletShelfBlockEntity.SLOTS, "First shelf should be filled first");
        helper.assertTrue(shelf2.tabletCount() == 1, "Second shelf should receive the overflow tablet");
        helper.assertTrue(totalTablets(List.of(a, b), List.of(shelf1, shelf2)) == totalBefore, "Total tablet count conserved");
        helper.succeed();
    }

    /**
     * Duplicates already on a shelf AND duplicates among golems stay in their golems and count as skipped.
     */
    public static void duplicatesSkipped(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity a = CraftingGameTests.craftingGolem(helper, GOLEM_A, List.of(), CraftingGameTests.torchTablet(helper));
        GolemEntity b = CraftingGameTests.craftingGolem(helper, GOLEM_B, List.of(), stickTablet(helper));
        GolemEntity c = CraftingGameTests.craftingGolem(helper, GOLEM_C, List.of(), stickTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, a);
        Workshop workshop = setupBoard(helper, owner, a, b, c);
        TabletShelfBlockEntity shelf = placeAndLinkShelf(helper, owner, a, SHELF_1);
        shelf.addTablet(CraftingGameTests.torchTablet(helper));

        List<WorkshopRecipe> poolBefore = poolRecipes(level, workshop.id());
        int totalBefore = totalTablets(List.of(a, b, c), List.of(shelf));

        WorkshopTablets.MoveResult result = WorkshopTablets.moveToShelves(level, Workshops.of(level).get(workshop.id()).orElseThrow());
        helper.assertTrue(result.equals(new WorkshopTablets.MoveResult(1, 3, 2, 0, 0, false, false)),
                "Expected MoveResult(1,3,2,0,0,false,false), got " + result);
        helper.assertTrue(!a.getTablet().isEmpty(), "Golem A's duplicate of shelf tablet should stay");
        helper.assertTrue(b.getTablet().isEmpty(), "Golem B's stick tablet should move");
        helper.assertTrue(!c.getTablet().isEmpty(), "Golem C's duplicate of B's moved tablet should stay");
        helper.assertTrue(shelf.tabletCount() == 2, "Shelf should hold torch + stick");
        helper.assertTrue(totalTablets(List.of(a, b, c), List.of(shelf)) == totalBefore, "Total tablet count conserved");
        helper.assertTrue(poolRecipes(level, workshop.id()).equals(poolBefore), "Pool content unchanged");
        helper.assertTrue(WorkshopTablets.formatResult(result).getString()
                        .equals("Moved 1 of 3 recipes. 2 skipped because already on a shelf."),
                "Unexpected message: " + WorkshopTablets.formatResult(result).getString());
        helper.succeed();
    }

    /**
     * No shelf linked: nothing moves, result flags noShelf, message explains.
     */
    public static void noShelf(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity a = CraftingGameTests.craftingGolem(helper, GOLEM_A, List.of(), CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, a);
        Workshop workshop = setupBoard(helper, owner, a);

        WorkshopTablets.MoveResult result = WorkshopTablets.moveToShelves(level, workshop);
        helper.assertTrue(result.noShelf() && result.moved() == 0, "Should report noShelf");
        helper.assertTrue(!a.getTablet().isEmpty(), "Tablet stays on golem");
        helper.assertTrue(WorkshopTablets.formatResult(result).getString().equals("No tablet shelf is linked to this workshop."),
                "Unexpected message: " + WorkshopTablets.formatResult(result).getString());
        helper.succeed();
    }

    /**
     * Shelf linked, no golem holds a written tablet: result reports total 0, message explains.
     */
    public static void noTablets(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity a = CraftingGameTests.craftingGolem(helper, GOLEM_A, List.of(), ItemStack.EMPTY);
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, a);
        Workshop workshop = setupBoard(helper, owner, a);
        TabletShelfBlockEntity shelf = placeAndLinkShelf(helper, owner, a, SHELF_1);

        WorkshopTablets.MoveResult result = WorkshopTablets.moveToShelves(level, Workshops.of(level).get(workshop.id()).orElseThrow());
        helper.assertTrue(!result.noShelf() && result.total() == 0 && result.moved() == 0, "Should report no tablets");
        helper.assertTrue(shelf.tabletCount() == 0, "Shelf stays empty");
        helper.assertTrue(WorkshopTablets.formatResult(result).getString().equals("No golem has a tablet."),
                "Unexpected message: " + WorkshopTablets.formatResult(result).getString());
        helper.succeed();
    }

    /**
     * Unloaded member golem and unloaded shelf are skipped and never loaded; loaded golem's tablet moves to loaded shelf.
     */
    public static void unloadedSkipped(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity a = CraftingGameTests.craftingGolem(helper, GOLEM_A, List.of(), CraftingGameTests.torchTablet(helper));
        GolemEntity b = CraftingGameTests.craftingGolem(helper, GOLEM_B, List.of(), stickTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, a);
        Workshop workshop = setupBoard(helper, owner, a, b);
        TabletShelfBlockEntity shelf = placeAndLinkShelf(helper, owner, a, SHELF_1);

        // Add an unloaded shelf far away in an unloaded chunk.
        BlockPos farShelf = new BlockPos(100000, 64, 100000);
        // Simulate B unloaded at a far chunk with lastSeen recorded.
        BlockPos farGolem = new BlockPos(100016, 64, 100016);
        Workshops.of(level).seen(workshop.id(), b.getUUID(), farGolem);
        b.markPickedUp();
        b.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        Workshops.of(level).update(workshop.id(), current -> {
            List<WorkshopPart> parts = new ArrayList<>(current.parts());
            parts.add(0, new WorkshopPart(farShelf, PartKind.SHELF, Optional.empty()));
            return current.withParts(parts);
        });

        helper.assertTrue(!level.isLoaded(farShelf), "Far shelf chunk must start unloaded");
        helper.assertTrue(!level.isLoaded(farGolem), "Far golem chunk must start unloaded");

        WorkshopTablets.MoveResult result = WorkshopTablets.moveToShelves(level, Workshops.of(level).get(workshop.id()).orElseThrow());
        helper.assertTrue(result.moved() == 1 && result.total() == 1 && result.unloadedGolems() == 1 && result.unloadedShelves() == 1 && !result.full(),
                "Expected 1 moved, 1 total, 1 unloaded golem, 1 unloaded shelf, not full, got " + result);
        helper.assertTrue(a.getTablet().isEmpty(), "Loaded golem's tablet moved");
        helper.assertTrue(shelf.tabletCount() == 1, "Loaded shelf received the tablet");
        helper.assertTrue(!level.isLoaded(farShelf), "Unloaded shelf chunk must not be loaded");
        helper.assertTrue(!level.isLoaded(farGolem), "Unloaded golem chunk must not be loaded");
        helper.assertTrue(WorkshopTablets.formatResult(result).getString()
                        .equals("Moved 1 of 1 recipes. 1 golem not loaded. 1 shelf not loaded."),
                "Unexpected message: " + WorkshopTablets.formatResult(result).getString());
        helper.succeed();
    }

    /**
     * When all linked shelves are in unloaded chunks, nothing is reported as full; plural/singular shelf counts are formatted.
     * When a loaded shelf is full and another shelf is unloaded, both clauses appear.
     */
    public static void allShelvesUnloadedNotFull(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity a = CraftingGameTests.craftingGolem(helper, GOLEM_A, List.of(), CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, a);
        Workshop workshop = setupBoard(helper, owner, a);

        BlockPos farShelf1 = new BlockPos(100000, 64, 100000);
        BlockPos farShelf2 = new BlockPos(100032, 64, 100032);
        Workshops.of(level).update(workshop.id(), current -> current.withParts(List.of(
                new WorkshopPart(farShelf1, PartKind.SHELF, Optional.empty()))));

        helper.assertTrue(!level.isLoaded(farShelf1), "Far shelf 1 must start unloaded");
        WorkshopTablets.MoveResult oneUnloaded = WorkshopTablets.moveToShelves(level, Workshops.of(level).get(workshop.id()).orElseThrow());
        helper.assertTrue(oneUnloaded.equals(new WorkshopTablets.MoveResult(0, 1, 0, 0, 1, false, false)),
                "Expected MoveResult(0,1,0,0,1,false,false), got " + oneUnloaded);
        helper.assertTrue(WorkshopTablets.formatResult(oneUnloaded).getString()
                        .equals("Moved 0 of 1 recipes. 1 shelf not loaded."),
                "Unexpected singular message: " + WorkshopTablets.formatResult(oneUnloaded).getString());

        Workshops.of(level).update(workshop.id(), current -> current.withParts(List.of(
                new WorkshopPart(farShelf1, PartKind.SHELF, Optional.empty()),
                new WorkshopPart(farShelf2, PartKind.SHELF, Optional.empty()))));
        helper.assertTrue(!level.isLoaded(farShelf2), "Far shelf 2 must start unloaded");
        WorkshopTablets.MoveResult twoUnloaded = WorkshopTablets.moveToShelves(level, Workshops.of(level).get(workshop.id()).orElseThrow());
        helper.assertTrue(twoUnloaded.equals(new WorkshopTablets.MoveResult(0, 1, 0, 0, 2, false, false)),
                "Expected MoveResult(0,1,0,0,2,false,false), got " + twoUnloaded);
        helper.assertTrue(WorkshopTablets.formatResult(twoUnloaded).getString()
                        .equals("Moved 0 of 1 recipes. 2 shelves not loaded."),
                "Unexpected plural message: " + WorkshopTablets.formatResult(twoUnloaded).getString());

        // Now add a loaded shelf that is completely full alongside the unloaded shelf: both full and unloaded should report.
        TabletShelfBlockEntity loadedShelf = placeAndLinkShelf(helper, owner, a, SHELF_1);
        for (int i = 0; i < TabletShelfBlockEntity.SLOTS; i++) {
            loadedShelf.addTablet(smeltTablet(helper, Items.COBBLESTONE, Items.STONE));
        }
        WorkshopTablets.MoveResult loadedFullAndUnloaded = WorkshopTablets.moveToShelves(level, Workshops.of(level).get(workshop.id()).orElseThrow());
        helper.assertTrue(loadedFullAndUnloaded.equals(new WorkshopTablets.MoveResult(0, 1, 0, 0, 2, true, false)),
                "Expected MoveResult(0,1,0,0,2,true,false), got " + loadedFullAndUnloaded);
        helper.assertTrue(WorkshopTablets.formatResult(loadedFullAndUnloaded).getString()
                        .equals("Moved 0 of 1 recipes. The shelves are full. 2 shelves not loaded."),
                "Unexpected mixed message: " + WorkshopTablets.formatResult(loadedFullAndUnloaded).getString());
        helper.assertTrue(!a.getTablet().isEmpty(), "Tablet stays on golem");
        helper.assertTrue(!level.isLoaded(farShelf1) && !level.isLoaded(farShelf2), "Unloaded shelves must not be loaded");
        helper.succeed();
    }

    /**
     * A non-owner is refused with NOT_OWNER and nothing moves.
     */
    public static void nonOwnerRefused(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity a = CraftingGameTests.craftingGolem(helper, GOLEM_A, List.of(), CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, a);
        ServerPlayer stranger = MockPlayers.serverPlayer(helper);
        BlockPos board = helper.absolutePos(BOARD);
        stranger.setPos(Vec3.atCenterOf(board).add(1, 0, 0));
        Workshop workshop = setupBoard(helper, owner, a);
        TabletShelfBlockEntity shelf = placeAndLinkShelf(helper, owner, a, SHELF_1);

        Outcome outcome = WorkshopBoardActions.apply(stranger, board, WorkshopAction.moveTabletsToShelf());
        helper.assertTrue(outcome == Outcome.NOT_OWNER, "Non-owner must be refused with NOT_OWNER, got " + outcome);
        helper.assertTrue(!a.getTablet().isEmpty() && shelf.tabletCount() == 0, "Nothing moved for non-owner");
        helper.succeed();
    }

    /**
     * Works through a carried portable order board when the board is loaded, and refuses with ASLEEP when the board chunk is unloaded.
     */
    public static void portableBoard(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity a = CraftingGameTests.craftingGolem(helper, GOLEM_A, List.of(), CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, a);
        Workshop workshop = setupBoard(helper, owner, a);
        TabletShelfBlockEntity shelf = placeAndLinkShelf(helper, owner, a, SHELF_1);

        BlockPos board = helper.absolutePos(BOARD);
        BoardBinding binding = new BoardBinding(workshop.id(), GlobalPos.of(level.dimension(), board));
        ItemStack portable = new ItemStack(ItemRegistry.PORTABLE_ORDER_BOARD.get());
        portable.set(DataComponentRegistry.ORDER_BOARD_BINDING.get(), binding);
        owner.getInventory().add(portable);

        WorkshopBoardActions.MoveOutcome moved = WorkshopBoardActions.moveTabletsToShelf(owner, BoardAccess.carried(binding));
        helper.assertTrue(moved.outcome() == Outcome.DONE && moved.result().isPresent() && moved.result().get().moved() == 1,
                "Portable board should move tablet when loaded, got " + moved);
        helper.assertTrue(a.getTablet().isEmpty() && shelf.tabletCount() == 1, "Tablet moved via portable board");

        // Unloaded board chunk via portable board -> ASLEEP.
        BlockPos farBoard = new BlockPos(100032, 64, 100032);
        BoardBinding farBinding = new BoardBinding(workshop.id(), GlobalPos.of(level.dimension(), farBoard));
        ItemStack farPortable = new ItemStack(ItemRegistry.PORTABLE_ORDER_BOARD.get());
        farPortable.set(DataComponentRegistry.ORDER_BOARD_BINDING.get(), farBinding);
        owner.getInventory().add(farPortable);
        Workshops.of(level).update(workshop.id(), current -> current.withBoard(Optional.of(farBinding.board())));
        WorkshopBoardActions.MoveOutcome asleep = WorkshopBoardActions.moveTabletsToShelf(owner, BoardAccess.carried(farBinding));
        helper.assertTrue(asleep.outcome() == Outcome.ASLEEP, "Unloaded board via portable board must return ASLEEP, got " + asleep);
        helper.succeed();
    }

    /**
     * Custom item name and machine recipe data components survive the move intact.
     */
    public static void itemDataKept(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        ItemStack machineTablet = smeltTablet(helper, Items.COBBLESTONE, Items.STONE);
        Component customName = Component.literal("Master Smelter");
        machineTablet.set(DataComponents.CUSTOM_NAME, customName);

        GolemEntity a = CraftingGameTests.craftingGolem(helper, GOLEM_A, List.of(), machineTablet);
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, a);
        Workshop workshop = setupBoard(helper, owner, a);
        TabletShelfBlockEntity shelf = placeAndLinkShelf(helper, owner, a, SHELF_1);

        WorkshopTablets.MoveResult result = WorkshopTablets.moveToShelves(level, Workshops.of(level).get(workshop.id()).orElseThrow());
        helper.assertTrue(result.moved() == 1, "Machine tablet should move");
        ItemStack onShelf = shelf.getItem(0);
        helper.assertTrue(ItemStack.isSameItemSameComponents(onShelf, machineTablet), "All item data components must be preserved");
        helper.assertTrue(onShelf.getHoverName().getString().equals("Master Smelter"), "Custom name preserved");
        helper.assertTrue(RecipeTabletItem.machineOf(onShelf).isPresent(), "Machine recipe preserved");
        helper.succeed();
    }

    /**
     * Moving a golem's tablet mid-craft keeps its active CraftRun intact and loses no items.
     */
    public static void midCraftMove(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity a = CraftingGameTests.craftingGolem(helper, GOLEM_A, List.of(), CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, a);
        Workshop workshop = setupBoard(helper, owner, a);
        TabletShelfBlockEntity shelf = placeAndLinkShelf(helper, owner, a, SHELF_1);

        WorkshopRecipe torch = WorkshopRecipes.sourceFor(level, a).orElseThrow().recipe();
        a.getPouch().insert(new ItemStack(Items.COAL, 1));
        a.getPouch().insert(new ItemStack(Items.STICK, 1));
        CraftRun run = new CraftRun(CraftStage.CRAFT, new CraftPurpose.Stock(helper.absolutePos(BOARD)), torch, 1);
        a.setCraftRun(run);

        WorkshopTablets.MoveResult result = WorkshopTablets.moveToShelves(level, Workshops.of(level).get(workshop.id()).orElseThrow());
        helper.assertTrue(result.moved() == 1, "Tablet should move mid-craft");
        helper.assertTrue(a.getTablet().isEmpty() && shelf.tabletCount() == 1, "Tablet moved to shelf");
        helper.assertTrue(run.equals(a.getCraftRun()), "Running CraftRun must continue untouched after move");
        helper.assertTrue(a.getPouch().count(stack -> stack.is(Items.COAL)) == 1
                && a.getPouch().count(stack -> stack.is(Items.STICK)) == 1, "Pouch items conserved");
        helper.succeed();
    }

    /**
     * Waiting order and stock target stay present and keep their recipe after moving tablets to a shelf.
     */
    public static void waitingOrderAndStockContinue(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        StorageGameTests.chest(helper, CHEST);
        GolemEntity a = CraftingGameTests.craftingGolem(helper, GOLEM_A, List.of(), CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, a);
        Workshop workshop = setupBoard(helper, owner, a);
        TabletShelfBlockEntity shelf = placeAndLinkShelf(helper, owner, a, SHELF_1);
        BlockPos chestPos = helper.absolutePos(CHEST);
        WorkshopBoards.toggleContainer(owner, level, Workshops.of(level).get(workshop.id()).orElseThrow(), chestPos, null, false);

        Order order = new Order(UUID.randomUUID(), new ItemStack(Items.TORCH), 4, 0, Optional.empty(), Optional.empty(), 0L, false);
        StockTarget stock = new StockTarget(new ItemStack(Items.TORCH), 8);
        Workshops.of(level).update(workshop.id(), current -> current.withOrders(List.of(order)).withStockTargets(List.of(stock)));

        List<WorkshopRecipe> poolBefore = poolRecipes(level, workshop.id());
        WorkshopTablets.MoveResult result = WorkshopTablets.moveToShelves(level, Workshops.of(level).get(workshop.id()).orElseThrow());
        helper.assertTrue(result.moved() == 1, "Torch tablet moved to shelf");
        Workshop after = Workshops.of(level).get(workshop.id()).orElseThrow();
        helper.assertTrue(after.orders().size() == 1 && after.orders().getFirst().id().equals(order.id()), "Waiting order preserved");
        helper.assertTrue(after.stockTargets().size() == 1 && after.stockTargets().getFirst().amount() == 8, "Stock target preserved");
        helper.assertTrue(poolRecipes(level, workshop.id()).equals(poolBefore), "Pool unchanged after move");
        helper.assertTrue(shelf.tabletCount() == 1 && a.getTablet().isEmpty(), "Tablet is on shelf");
        helper.succeed();
    }
}
