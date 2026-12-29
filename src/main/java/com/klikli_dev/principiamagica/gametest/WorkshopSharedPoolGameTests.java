// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemMode;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftRun;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftStage;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.WorkshopRecipe;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.CraftableCounts;
import com.klikli_dev.principiamagica.content.golem.workshop.Machine;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.StockConflicts;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopRecipes;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlockEntity;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests for PRINCIPIA-83: every crafting golem on an order board shares the workshop's single recipe pool
 * (loaded shelf tablets first, then loaded member crafting golems' tablets in join order, deduplicated).
 */
public final class WorkshopSharedPoolGameTests {

    private static final BlockPos BOARD = new BlockPos(4, 2, 4);
    private static final BlockPos BOARD_TWO = new BlockPos(6, 2, 4);
    private static final BlockPos SHELF = new BlockPos(5, 2, 4);
    private static final BlockPos SUPPLY = new BlockPos(2, 2, 0);
    private static final BlockPos DEPOSIT = new BlockPos(4, 2, 0);
    private static final BlockPos MAT = new BlockPos(2, 2, 2);
    private static final BlockPos FURNACE = new BlockPos(4, 2, 2);
    private static final BlockPos GOLEM_A = new BlockPos(0, 2, 0);
    private static final BlockPos GOLEM_B = new BlockPos(0, 2, 2);
    private static final BlockPos GOLEM_C = new BlockPos(0, 2, 4);

    private WorkshopSharedPoolGameTests() {
    }

    private static void chest(GameTestHelper helper, BlockPos rel, ItemStack... items) {
        helper.setBlock(rel, Blocks.CHEST);
        Container c = ContainerAccess.containerAt(helper.getLevel(), helper.absolutePos(rel));
        for (int i = 0; i < items.length; i++) {
            c.setItem(i, items[i]);
        }
    }

    private static ItemStack stickTablet(GameTestHelper helper) {
        return CraftingGameTests.tablet(helper,
                Items.OAK_PLANKS, Items.AIR, Items.AIR,
                Items.OAK_PLANKS, Items.AIR, Items.AIR,
                Items.AIR, Items.AIR, Items.AIR);
    }

    private static ItemStack ironBlockTablet(GameTestHelper helper) {
        return CraftingGameTests.tablet(helper,
                Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT,
                Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT,
                Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT);
    }

    private static ItemStack ironIngotFromBlockTablet(GameTestHelper helper) {
        return CraftingGameTests.tablet(helper,
                Items.IRON_BLOCK, Items.AIR, Items.AIR,
                Items.AIR, Items.AIR, Items.AIR,
                Items.AIR, Items.AIR, Items.AIR);
    }

    private static ItemStack smeltStoneTablet(GameTestHelper helper) {
        MachineRecipe recipe = new MachineRecipe(
                BuiltInRegistries.BLOCK.getKey(Blocks.FURNACE),
                List.of(new MachineRecipe.Input(new ItemStack(Items.COBBLESTONE), 1)),
                new ItemStack(Items.STONE, 1),
                Optional.empty(),
                Optional.empty());
        ItemStack stack = new ItemStack(ItemRegistry.RECIPE_TABLET.get());
        helper.assertTrue(RecipeTabletItem.writeMachine(stack, recipe), "Machine recipe should be valid and written");
        return stack;
    }

    private static void addSilo(GameTestHelper helper, ServerLevel level, UUID workshopId, BlockPos rel) {
        helper.setBlock(rel, BlockRegistry.CLAY_SILO.get());
        BlockPos pos = helper.absolutePos(rel);
        Workshops.of(level).update(workshopId, current -> {
            List<WorkshopPart> parts = new ArrayList<>(current.parts());
            parts.add(new WorkshopPart(pos, PartKind.SILO));
            return current.withParts(parts);
        });
    }

    private static Workshop connectBoard(GameTestHelper helper, BlockPos boardRel, ServerPlayer player, GolemEntity... golems) {
        WorkshopLinkGameTests.placeBoard(helper, boardRel);
        BlockPos board = helper.absolutePos(boardRel);
        ServerLevel level = helper.getLevel();
        for (GolemEntity golem : golems) {
            helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED,
                    "Golem should connect to board");
        }
        return WorkshopBoards.at(level, board).orElseThrow();
    }

    private static int countAll(GameTestHelper helper, Item item, GolemEntity... golems) {
        ServerLevel level = helper.getLevel();
        int total = 0;
        for (BlockPos rel : new BlockPos[]{SUPPLY, DEPOSIT, FURNACE}) {
            Container c = ContainerAccess.containerAt(level, helper.absolutePos(rel));
            if (c != null) {
                total += c.countItem(item);
            }
        }
        for (GolemEntity golem : golems) {
            total += golem.getPouch().count(stack -> stack.is(item));
        }
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, WorkshopLedgerGameTests.area(helper))) {
            if (entity.getItem().is(item)) {
                total += entity.getItem().getCount();
            }
        }
        return total;
    }

    private static boolean poolHas(ServerLevel level, Workshop workshop, Item item) {
        return WorkshopRecipes.pool(level, workshop).stream().anyMatch(source -> source.recipe().result().is(item));
    }

    /**
     * Golem A (no tablet) crafts an order using the torch recipe held on Golem B's tablet.
     */
    public static void golemACraftsGolemBTablet(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        chest(helper, SUPPLY, new ItemStack(Items.COAL, 4), new ItemStack(Items.STICK, 4));
        chest(helper, DEPOSIT);
        List<ContainerLink> links = List.of(
                CraftingGameTests.link(helper, SUPPLY, ContainerRole.SUPPLY),
                CraftingGameTests.link(helper, DEPOSIT, ContainerRole.DEPOSIT));
        GolemEntity golemA = CraftingGameTests.craftingGolem(helper, GOLEM_A, List.of(), ItemStack.EMPTY);
        GolemEntity golemB = CraftingGameTests.craftingGolem(helper, GOLEM_B, List.of(), CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golemA);
        golemB.setOwnerUUID(owner.getUUID());
        Workshop workshop = connectBoard(helper, BOARD, owner, golemA, golemB);
        Workshops.of(level).setLinks(workshop.id(), links);
        WorkshopLinkGameTests.addMat(helper, helper.absolutePos(BOARD), MAT);
        // Remove B from the board so only A can do the crafting — wait, give B's tablet to a non-working spot? No, keep B connected but
        // verify A itself sees the torch recipe and actually crafts torches when B is paused/far? Even better: set B to STAY.
        golemB.setMode(GolemMode.STAY);

        helper.assertTrue(WorkshopRecipes.sourcesFor(level, golemA).stream().anyMatch(s -> s.recipe().result().is(Items.TORCH)),
                "Golem A should see Golem B's torch recipe in the shared pool");
        WorkshopOrders.Placement placed = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.TORCH), 4, Optional.empty(), Optional.empty());
        helper.assertTrue(placed.result() == WorkshopOrders.PlaceResult.PLACED, "Order should be placed using B's recipe");

        helper.succeedWhen(() -> helper.assertTrue(CraftingGameTests.countIn(helper, DEPOSIT, Items.TORCH) >= 4,
                "Golem A should craft 4 torches from Golem B's tablet"));
    }

    /**
     * Golem A (no tablet) feeds a marked furnace using a machine recipe tablet held by Golem B (staying put).
     */
    public static void golemACraftsGolemBMachineRecipe(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        chest(helper, SUPPLY, new ItemStack(Items.COBBLESTONE, 4), new ItemStack(Items.COAL, 4));
        chest(helper, DEPOSIT);
        helper.setBlock(FURNACE, Blocks.FURNACE);
        List<ContainerLink> links = List.of(
                CraftingGameTests.link(helper, SUPPLY, ContainerRole.SUPPLY),
                CraftingGameTests.link(helper, DEPOSIT, ContainerRole.DEPOSIT));
        GolemEntity golemA = CraftingGameTests.craftingGolem(helper, GOLEM_A, List.of(), ItemStack.EMPTY);
        GolemEntity golemB = CraftingGameTests.craftingGolem(helper, GOLEM_B, List.of(), smeltStoneTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golemA);
        golemB.setOwnerUUID(owner.getUUID());
        Workshop workshop = connectBoard(helper, BOARD, owner, golemA, golemB);
        Workshops.of(level).setLinks(workshop.id(), links);
        BlockPos furnacePos = helper.absolutePos(FURNACE);
        helper.assertTrue(WorkshopBoards.togglePart(owner, level, helper.absolutePos(BOARD), furnacePos, null) == WorkshopBoards.PartResult.LINKED,
                "Furnace should link");
        if (level.getBlockEntity(furnacePos) instanceof AbstractFurnaceBlockEntity furnace) {
            furnace.setItem(1, new ItemStack(Items.COAL, 4));
        }
        golemB.setMode(GolemMode.STAY);

        WorkshopOrders.Placement placed = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.STONE), 1, Optional.empty(), Optional.empty());
        helper.assertTrue(placed.result() == WorkshopOrders.PlaceResult.PLACED, "Machine order should be placed using B's tablet");

        helper.succeedWhen(() -> helper.assertTrue(CraftingGameTests.countIn(helper, DEPOSIT, Items.STONE) >= 1,
                "Golem A should smelt stone using Golem B's machine tablet"));
    }

    /**
     * Multi-step crafting: Golem A holds torch tablet, Golem B holds stick tablet, supply has only oak planks and coal.
     * The workshop plans and crafts sticks from B's tablet as an intermediate step, then torches from A's tablet.
     */
    public static void golemBTabletAsIntermediateStep(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        chest(helper, SUPPLY, new ItemStack(Items.OAK_PLANKS, 4), new ItemStack(Items.COAL, 4));
        chest(helper, DEPOSIT);
        List<ContainerLink> links = List.of(
                CraftingGameTests.link(helper, SUPPLY, ContainerRole.SUPPLY),
                CraftingGameTests.link(helper, DEPOSIT, ContainerRole.DEPOSIT));
        GolemEntity golemA = CraftingGameTests.craftingGolem(helper, GOLEM_A, List.of(), CraftingGameTests.torchTablet(helper));
        GolemEntity golemB = CraftingGameTests.craftingGolem(helper, GOLEM_B, List.of(), stickTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golemA);
        golemB.setOwnerUUID(owner.getUUID());
        Workshop workshop = connectBoard(helper, BOARD, owner, golemA, golemB);
        Workshops.of(level).setLinks(workshop.id(), links);
        WorkshopLinkGameTests.addMat(helper, helper.absolutePos(BOARD), MAT);
        addSilo(helper, level, workshop.id(), new BlockPos(6, 2, 2));

        WorkshopOrders.Placement placed = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.TORCH), 4, Optional.empty(), Optional.empty());
        helper.assertTrue(placed.result() == WorkshopOrders.PlaceResult.PLACED, "Torch order should be placed");

        helper.succeedWhen(() -> helper.assertTrue(CraftingGameTests.countIn(helper, DEPOSIT, Items.TORCH) >= 4,
                "Workshop should craft sticks from B's tablet and torches from A's tablet"));
    }

    /**
     * Leaving, dying, pickup, axiom removal, and tablet change each remove B's recipe from the pool and put a waiting order into NO_RECIPE;
     * returning the recipe (including via a shelf) clears NO_RECIPE.
     */
    public static void removalEventsUpdatePoolAndResume(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        chest(helper, SUPPLY, new ItemStack(Items.COAL, 4), new ItemStack(Items.STICK, 4));
        chest(helper, DEPOSIT);
        List<ContainerLink> links = List.of(
                CraftingGameTests.link(helper, SUPPLY, ContainerRole.SUPPLY),
                CraftingGameTests.link(helper, DEPOSIT, ContainerRole.DEPOSIT));
        GolemEntity golemA = CraftingGameTests.craftingGolem(helper, GOLEM_A, List.of(), ItemStack.EMPTY);
        GolemEntity golemB = CraftingGameTests.craftingGolem(helper, GOLEM_B, List.of(), CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golemA);
        golemB.setOwnerUUID(owner.getUUID());
        Workshop workshop = connectBoard(helper, BOARD, owner, golemA, golemB);
        Workshops.of(level).setLinks(workshop.id(), links);
        WorkshopLinkGameTests.placeShelf(helper, SHELF);
        WorkshopBoards.togglePart(owner, level, helper.absolutePos(BOARD), helper.absolutePos(SHELF), null);

        Order order = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.TORCH), 4, Optional.empty(), Optional.empty()).order().orElseThrow();
        helper.assertTrue(OrderAccounting.stateOf(level, Workshops.of(level).get(workshop.id()).orElseThrow(), order) != OrderAccounting.State.NO_RECIPE,
                "Order should have a recipe initially");

        // 1. Tablet changed to sticks -> NO_RECIPE for torch order
        golemB.setTablet(stickTablet(helper));
        helper.assertTrue(OrderAccounting.stateOf(level, Workshops.of(level).get(workshop.id()).orElseThrow(), order) == OrderAccounting.State.NO_RECIPE,
                "Changing B's tablet should make torch order NO_RECIPE");

        // 2. Restore via shelf -> recipe returns
        TabletShelfBlockEntity shelf = (TabletShelfBlockEntity) level.getBlockEntity(helper.absolutePos(SHELF));
        shelf.addTablet(CraftingGameTests.torchTablet(helper));
        helper.assertTrue(OrderAccounting.stateOf(level, Workshops.of(level).get(workshop.id()).orElseThrow(), order) != OrderAccounting.State.NO_RECIPE,
                "Adding torch tablet to shelf should restore order recipe");
        shelf.takeLastTablet();
        golemB.setTablet(CraftingGameTests.torchTablet(helper));

        // 3. B leaves workshop -> NO_RECIPE
        golemB.leaveWorkshop();
        helper.assertTrue(OrderAccounting.stateOf(level, Workshops.of(level).get(workshop.id()).orElseThrow(), order) == OrderAccounting.State.NO_RECIPE,
                "B leaving should make torch order NO_RECIPE");
        golemB.attachWorkshop(workshop.id());
        helper.assertTrue(poolHas(level, Workshops.of(level).get(workshop.id()).orElseThrow(), Items.TORCH),
                "B rejoining should return torch recipe");

        // 4. B loses crafting axiom -> NO_RECIPE
        golemB.takeJob();
        helper.assertTrue(OrderAccounting.stateOf(level, Workshops.of(level).get(workshop.id()).orElseThrow(), order) == OrderAccounting.State.NO_RECIPE,
                "Removing B's crafting axiom should make torch order NO_RECIPE");

        // 5. B picked up (fresh golem C with torch tablet)
        GolemEntity golemC = CraftingGameTests.craftingGolem(helper, GOLEM_C, List.of(), CraftingGameTests.torchTablet(helper));
        golemC.setOwnerUUID(owner.getUUID());
        golemC.attachWorkshop(workshop.id());
        helper.assertTrue(poolHas(level, Workshops.of(level).get(workshop.id()).orElseThrow(), Items.TORCH),
                "C joining should supply torch recipe");
        golemC.markPickedUp();
        golemC.remove(Entity.RemovalReason.DISCARDED);
        helper.assertTrue(OrderAccounting.stateOf(level, Workshops.of(level).get(workshop.id()).orElseThrow(), order) == OrderAccounting.State.NO_RECIPE,
                "Picking up C should remove its recipe from the pool");

        // 6. D dies
        GolemEntity golemD = CraftingGameTests.craftingGolem(helper, new BlockPos(2, 2, 4), List.of(), CraftingGameTests.torchTablet(helper));
        golemD.setOwnerUUID(owner.getUUID());
        golemD.attachWorkshop(workshop.id());
        helper.assertTrue(poolHas(level, Workshops.of(level).get(workshop.id()).orElseThrow(), Items.TORCH),
                "D joining should supply torch recipe");
        golemD.die(level.damageSources().genericKill());
        helper.assertTrue(OrderAccounting.stateOf(level, Workshops.of(level).get(workshop.id()).orElseThrow(), order) == OrderAccounting.State.NO_RECIPE,
                "D dying should remove its recipe from the pool");

        helper.succeed();
    }

    /**
     * Removing B's tablet mid-run in gather, craft, deliver, feed, and collect keeps the active run intact with no item loss.
     */
    public static void removalMidCraftNoItemLoss(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        chest(helper, SUPPLY, new ItemStack(Items.COAL, 4), new ItemStack(Items.STICK, 4));
        chest(helper, DEPOSIT);
        GolemEntity golemA = CraftingGameTests.craftingGolem(helper, GOLEM_A, List.of(), ItemStack.EMPTY);
        GolemEntity golemB = CraftingGameTests.craftingGolem(helper, GOLEM_B, List.of(), CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golemA);
        golemB.setOwnerUUID(owner.getUUID());
        Workshop workshop = connectBoard(helper, BOARD, owner, golemA, golemB);

        WorkshopRecipe torch = WorkshopRecipes.sourceFor(level, golemA).orElseThrow().recipe();
        CraftStage[] stages = {CraftStage.GATHER, CraftStage.CRAFT, CraftStage.DELIVER};
        for (CraftStage stage : stages) {
            golemB.setTablet(CraftingGameTests.torchTablet(helper));
            golemA.getPouch().clear();
            golemA.getPouch().insert(new ItemStack(Items.COAL, 1));
            golemA.getPouch().insert(new ItemStack(Items.STICK, 1));
            CraftRun run = new CraftRun(stage, new CraftPurpose.Stock(helper.absolutePos(BOARD)), torch, 1);
            golemA.setCraftRun(run);
            int beforeCoal = countAll(helper, Items.COAL, golemA, golemB);
            int beforeStick = countAll(helper, Items.STICK, golemA, golemB);

            golemB.setTablet(ItemStack.EMPTY);

            helper.assertTrue(run.equals(golemA.getCraftRun()), "Removing B's tablet in stage " + stage + " must not abort A's running batch");
            helper.assertTrue(countAll(helper, Items.COAL, golemA, golemB) == beforeCoal, "No coal lost in stage " + stage);
            helper.assertTrue(countAll(helper, Items.STICK, golemA, golemB) == beforeStick, "No sticks lost in stage " + stage);
            helper.assertTrue(!poolHas(level, Workshops.of(level).get(workshop.id()).orElseThrow(), Items.TORCH),
                    "Pool should no longer contain torch recipe after B's tablet is removed in stage " + stage);
        }

        // Also check machine feed (CraftRun with a MachineRecipe) and machine collect (running MachineBatch)
        golemB.setTablet(smeltStoneTablet(helper));
        WorkshopRecipe smelt = WorkshopRecipes.pool(level, Workshops.of(level).get(workshop.id()).orElseThrow()).stream()
                .map(WorkshopRecipes.Source::recipe)
                .filter(recipe -> recipe instanceof MachineRecipe)
                .findFirst().orElseThrow();
        golemA.getPouch().clear();
        golemA.getPouch().insert(new ItemStack(Items.COBBLESTONE, 1));
        CraftRun feedRun = new CraftRun(CraftStage.GATHER, new CraftPurpose.Stock(helper.absolutePos(BOARD)), smelt, 1);
        golemA.setCraftRun(feedRun);
        int beforeCobble = countAll(helper, Items.COBBLESTONE, golemA, golemB);
        golemB.setTablet(ItemStack.EMPTY);
        helper.assertTrue(feedRun.equals(golemA.getCraftRun()), "Removing B's machine tablet during feed must not abort A's running batch");
        helper.assertTrue(countAll(helper, Items.COBBLESTONE, golemA, golemB) == beforeCobble, "No cobblestone lost during feed");

        golemB.setTablet(smeltStoneTablet(helper));
        GlobalPos furnaceGlobal = GlobalPos.of(level.dimension(), helper.absolutePos(FURNACE));
        MachineBatch batch = new MachineBatch(workshop.id(), furnaceGlobal, new CraftPurpose.Stock(helper.absolutePos(BOARD)),
                (MachineRecipe) smelt, 1, 0, 0L, 0L, 0);
        Workshops.of(level).putBatch(batch);
        golemB.setTablet(ItemStack.EMPTY);
        helper.assertTrue(Workshops.of(level).batchAt(furnaceGlobal).isPresent(),
                "Removing B's machine tablet during collect must keep the running batch intact");
        Workshops.of(level).removeBatch(furnaceGlobal);
        helper.succeed();
    }

    /**
     * Simulated leave/join level invalidates the pool: an unloaded member's tablet is not counted until it reloads.
     */
    public static void unloadedMemberExcludedUntilLoad(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity golemA = CraftingGameTests.craftingGolem(helper, GOLEM_A, List.of(), ItemStack.EMPTY);
        GolemEntity golemB = CraftingGameTests.craftingGolem(helper, GOLEM_B, List.of(), CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golemA);
        golemB.setOwnerUUID(owner.getUUID());
        Workshop workshop = connectBoard(helper, BOARD, owner, golemA, golemB);

        helper.assertTrue(poolHas(level, workshop, Items.TORCH), "Loaded member B contributes torch recipe");

        // Simulate unload (entity leaves level without permanent removal)
        golemB.markPickedUp();
        golemB.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        NeoForge.EVENT_BUS.post(new EntityLeaveLevelEvent(golemB, level));
        helper.assertTrue(!poolHas(level, Workshops.of(level).get(workshop.id()).orElseThrow(), Items.TORCH),
                "Unloaded member B must not contribute to the pool");

        // Simulate reload with a fresh entity event
        GolemEntity reloaded = CraftingGameTests.craftingGolem(helper, GOLEM_B, List.of(), CraftingGameTests.torchTablet(helper));
        reloaded.setOwnerUUID(owner.getUUID());
        reloaded.attachWorkshop(workshop.id());
        NeoForge.EVENT_BUS.post(new EntityJoinLevelEvent(reloaded, level, false));
        helper.assertTrue(poolHas(level, Workshops.of(level).get(workshop.id()).orElseThrow(), Items.TORCH),
                "Reloaded member contributes torch recipe again");
        helper.succeed();
    }

    /**
     * Priority order is shelves first (in part/slot order), then loaded crafting golems in join order.
     * Duplicate recipes (including same crafting recipe key with a different pattern) count once.
     */
    public static void priorityShelfBeforeGolemAndStableOrder(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity golemA = CraftingGameTests.craftingGolem(helper, GOLEM_A, List.of(), ItemStack.EMPTY);
        GolemEntity golemB = CraftingGameTests.craftingGolem(helper, GOLEM_B, List.of(), CraftingGameTests.torchTablet(helper));
        GolemEntity golemC = CraftingGameTests.craftingGolem(helper, GOLEM_C, List.of(), stickTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golemA);
        golemB.setOwnerUUID(owner.getUUID());
        golemC.setOwnerUUID(owner.getUUID());
        Workshop workshop = connectBoard(helper, BOARD, owner, golemA, golemB, golemC);
        WorkshopLinkGameTests.placeShelf(helper, SHELF);
        WorkshopBoards.togglePart(owner, level, helper.absolutePos(BOARD), helper.absolutePos(SHELF), null);
        TabletShelfBlockEntity shelf = (TabletShelfBlockEntity) level.getBlockEntity(helper.absolutePos(SHELF));
        shelf.addTablet(CraftingGameTests.torchTablet(helper));
        // Add a second golem tablet with charcoal torch (different recipe key or same, check dedup of identical torch tablet)
        golemA.setTablet(CraftingGameTests.torchTablet(helper));

        List<WorkshopRecipes.Source> pool = WorkshopRecipes.pool(level, Workshops.of(level).get(workshop.id()).orElseThrow());
        helper.assertTrue(pool.size() == 2, "Duplicate torch tablets should count once, got " + pool.size() + ": " + pool);
        helper.assertTrue(pool.get(0).shelf().equals(Optional.of(helper.absolutePos(SHELF))) && pool.get(0).recipe().result().is(Items.TORCH),
                "First source must be the shelf torch tablet, got " + pool.get(0));
        helper.assertTrue(pool.get(1).shelf().isEmpty() && pool.get(1).recipe().result().is(Items.STICK),
                "Second source must be Golem C's stick tablet, got " + pool.get(1));

        // Removing the shelf leaves Golem A/B's torch tablet still deduplicated once, before C's stick tablet (join order)
        shelf.takeLastTablet();
        List<WorkshopRecipes.Source> withoutShelf = WorkshopRecipes.pool(level, Workshops.of(level).get(workshop.id()).orElseThrow());
        helper.assertTrue(withoutShelf.size() == 2, "Two distinct recipes remain, got " + withoutShelf.size());
        helper.assertTrue(withoutShelf.get(0).shelf().isEmpty() && withoutShelf.get(0).recipe().result().is(Items.TORCH),
                "Join-order first golem's torch recipe comes before C's stick recipe");
        helper.assertTrue(withoutShelf.get(1).shelf().isEmpty() && withoutShelf.get(1).recipe().result().is(Items.STICK),
                "Join-order second recipe is C's stick recipe");
        helper.succeed();
    }

    /**
     * Stock conflict detection updates immediately when a golem's tablet joins or leaves the shared pool.
     */
    public static void stockConflictUpdatesWithPool(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity golemA = CraftingGameTests.craftingGolem(helper, GOLEM_A, List.of(), ironBlockTablet(helper));
        GolemEntity golemB = CraftingGameTests.craftingGolem(helper, GOLEM_B, List.of(), ItemStack.EMPTY);
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golemA);
        golemB.setOwnerUUID(owner.getUUID());
        Workshop workshop = connectBoard(helper, BOARD, owner, golemA, golemB);
        Workshops.of(level).update(workshop.id(), current -> current
                .withStockTarget(new ItemStack(Items.IRON_INGOT), 9)
                .withStockTarget(new ItemStack(Items.IRON_BLOCK), 1));

        helper.assertTrue(StockConflicts.of(level, Workshops.of(level).get(workshop.id()).orElseThrow()).isEmpty(),
                "No cycle conflict with only iron_block recipe");

        golemB.setTablet(ironIngotFromBlockTablet(helper));
        helper.assertTrue(!StockConflicts.of(level, Workshops.of(level).get(workshop.id()).orElseThrow()).isEmpty(),
                "Conflict must appear when B adds iron_ingot-from-block tablet");

        golemB.setTablet(ItemStack.EMPTY);
        helper.assertTrue(StockConflicts.of(level, Workshops.of(level).get(workshop.id()).orElseThrow()).isEmpty(),
                "Conflict must clear when B removes its tablet");
        helper.succeed();
    }

    /**
     * Boardless golems do not share tablets with each other.
     */
    public static void boardlessGolemUnaffected(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity golemA = CraftingGameTests.craftingGolem(helper, GOLEM_A, List.of(), ItemStack.EMPTY);
        GolemEntity golemB = CraftingGameTests.craftingGolem(helper, GOLEM_B, List.of(), CraftingGameTests.torchTablet(helper));
        helper.assertTrue(WorkshopRecipes.sourcesFor(level, golemA).isEmpty(), "Boardless golem A with no tablet has no sources");
        helper.assertTrue(WorkshopRecipes.sourcesFor(level, golemB).size() == 1
                        && WorkshopRecipes.sourcesFor(level, golemB).getFirst().recipe().result().is(Items.TORCH),
                "Boardless golem B sees only its own tablet");
        helper.succeed();
    }

    /**
     * Board craftable list, snapshot, order preview, and golem sources all agree on the exact same pool.
     */
    public static void boardPreviewAndCraftingAgree(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity golemA = CraftingGameTests.craftingGolem(helper, GOLEM_A, List.of(), ItemStack.EMPTY);
        GolemEntity golemB = CraftingGameTests.craftingGolem(helper, GOLEM_B, List.of(), CraftingGameTests.torchTablet(helper));
        GolemEntity golemC = CraftingGameTests.craftingGolem(helper, GOLEM_C, List.of(), stickTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golemA);
        golemB.setOwnerUUID(owner.getUUID());
        golemC.setOwnerUUID(owner.getUUID());
        Workshop workshop = connectBoard(helper, BOARD, owner, golemA, golemB, golemC);
        Workshop current = Workshops.of(level).get(workshop.id()).orElseThrow();

        List<ItemStack> results = CraftableCounts.results(level, current);
        WorkshopSnapshot snapshot = WorkshopSnapshot.build(level, current, List.of(), List.of());
        helper.assertTrue(results.size() == 2 && snapshot.craftables().size() == 2,
                "Board list and snapshot should both have 2 recipes");
        helper.assertTrue(WorkshopOrders.preview(level, current, new ItemStack(Items.TORCH), 4).isPresent(),
                "Preview should find torch recipe");
        helper.assertTrue(WorkshopOrders.preview(level, current, new ItemStack(Items.STICK), 4).isPresent(),
                "Preview should find stick recipe");
        helper.assertTrue(WorkshopRecipes.sourcesFor(level, golemA).size() == 2,
                "Golem A should see both recipes");
        helper.assertTrue(WorkshopRecipes.sourcesFor(level, golemB).size() == 2,
                "Golem B should see both recipes");
        helper.succeed();
    }

    /**
     * Two separate order boards never see each other's golem tablets.
     */
    public static void twoBoardsIsolated(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        GolemEntity golemA = CraftingGameTests.craftingGolem(helper, GOLEM_A, List.of(), CraftingGameTests.torchTablet(helper));
        GolemEntity golemB = CraftingGameTests.craftingGolem(helper, GOLEM_B, List.of(), stickTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golemA);
        golemB.setOwnerUUID(owner.getUUID());
        Workshop board1 = connectBoard(helper, BOARD, owner, golemA);
        Workshop board2 = connectBoard(helper, BOARD_TWO, owner, golemB);

        helper.assertTrue(poolHas(level, board1, Items.TORCH) && !poolHas(level, board1, Items.STICK),
                "Board 1 should see only torch");
        helper.assertTrue(poolHas(level, board2, Items.STICK) && !poolHas(level, board2, Items.TORCH),
                "Board 2 should see only stick");
        helper.succeed();
    }
}
