// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStorage;
import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftRun;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftStage;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipe;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.DeliveryRecord;
import com.klikli_dev.principiamagica.content.golem.workshop.DeliveryRecords;
import com.klikli_dev.principiamagica.content.golem.workshop.Machine;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Parameterised item conservation tests for PRINCIPIA-80: checks that no items are lost or duplicated across
 * {@link Action}s (join, leave, board break, golem death, pickup) in every crafting {@link Stage} (gather, craft, deliver, feed, collect),
 * as well as during a running multi-step production and a courier delivery.
 */
public final class BoardConservationGameTests {

    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos CHEST_A = new BlockPos(2, 2, 0);
    private static final BlockPos CHEST_B = new BlockPos(2, 2, 2);
    private static final BlockPos MAT_POS = new BlockPos(3, 2, 2);
    private static final BlockPos FURNACE_POS = new BlockPos(5, 2, 2);

    private BoardConservationGameTests() {
    }

    public enum Action {
        JOIN,
        LEAVE,
        BOARD_BREAK,
        GOLEM_DEATH,
        PICKUP
    }

    public enum Stage {
        GATHER,
        CRAFT,
        DELIVER,
        FEED,
        COLLECT
    }

    /**
     * Runs one (action, stage) conservation scenario from the matrix.
     */
    public static void runMatrix(GameTestHelper helper, Action action, Stage stage) {
        if (stage == Stage.FEED || stage == Stage.COLLECT) {
            runMachineStage(helper, action, stage);
        } else {
            runBenchStage(helper, action, stage);
        }
    }

    private static void runBenchStage(GameTestHelper helper, Action action, Stage stage) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CHEST_A, new ItemStack(Items.COAL, 8), new ItemStack(Items.STICK, 8));
        StorageGameTests.chest(helper, CHEST_B);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.setBlock(MAT_POS, BlockRegistry.WORK_MAT.get().defaultBlockState());

        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos chestA = helper.absolutePos(CHEST_A);
        BlockPos chestB = helper.absolutePos(CHEST_B);
        BlockPos mat = helper.absolutePos(MAT_POS);
        ItemStack tablet = CraftingGameTests.torchTablet(helper);

        List<ContainerLink> ownLinks = List.of(new ContainerLink(chestA, Direction.UP, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS,
                action == Action.JOIN ? ownLinks : List.of(), tablet);
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        MockPlayers.onTestEnd(helper, () -> WorkshopBoards.dissolve(level, WorkshopBoards.at(level, board).map(Workshop::id).orElse(UUID.randomUUID())));

        Workshop workshop = WorkshopBoards.open(level, board)
                .withOwner(Optional.of(owner.getUUID()))
                .withLinks(action == Action.JOIN
                        ? List.of(new ContainerLink(chestB, Direction.UP, ContainerRole.BOTH))
                        : List.of(new ContainerLink(chestA, Direction.UP, ContainerRole.BOTH)))
                .withParts(List.of(new WorkshopPart(mat, PartKind.MAT)));
        Workshops.of(level).put(workshop);

        if (action == Action.JOIN) {
            golem.setWorkstation(mat);
            golem.setCraftTarget(4, false);
        } else {
            helper.assertTrue(WorkshopBoards.connect(owner, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED,
                    "Golem connects to board");
        }

        // Seed the golem pouch & run directly into the requested stage, keeping total = 8 coal, 8 sticks, 0 torches (or crafted equivalent)
        CraftPurpose purpose = action == Action.JOIN
                ? new CraftPurpose.Self(chestA)
                : new CraftPurpose.Order(UUID.randomUUID(), chestA);
        TabletRecipe torchRecipe = tablet.get(DataComponentRegistry.RECIPE_TABLET.get());
        helper.assertTrue(torchRecipe != null, "Torch tablet has a TabletRecipe");
        Container containerA = (Container) level.getBlockEntity(chestA);
        switch (stage) {
            case GATHER -> {
                containerA.setItem(0, new ItemStack(Items.COAL, 7));
                containerA.setItem(1, new ItemStack(Items.STICK, 7));
                golem.getPouch().insert(new ItemStack(Items.COAL, 1));
                golem.getPouch().insert(new ItemStack(Items.STICK, 1));
                golem.setCraftRun(new CraftRun(CraftStage.GATHER, purpose, torchRecipe, 2));
            }
            case CRAFT -> {
                containerA.setItem(0, new ItemStack(Items.COAL, 6));
                containerA.setItem(1, new ItemStack(Items.STICK, 6));
                golem.getPouch().insert(new ItemStack(Items.COAL, 2));
                golem.getPouch().insert(new ItemStack(Items.STICK, 2));
                golem.setCraftRun(new CraftRun(CraftStage.CRAFT, purpose, torchRecipe, 2));
            }
            case DELIVER -> {
                containerA.setItem(0, new ItemStack(Items.COAL, 6));
                containerA.setItem(1, new ItemStack(Items.STICK, 6));
                golem.getPouch().insert(new ItemStack(Items.TORCH, 8));
                golem.setCraftRun(new CraftRun(CraftStage.DELIVER, purpose, torchRecipe, 0));
            }
            default -> throw new IllegalArgumentException("Not a bench stage: " + stage);
        }

        // Expected invariant: 4 * coal + torches == 32, 4 * sticks + torches == 32
        int expected = 32;
        assertBenchTotal(helper, level, owner, golem, board, expected, "before " + action + "/" + stage);

        GolemEntity[] tracked = {golem};
        ItemStack[] pickedItem = {ItemStack.EMPTY};
        applyAction(helper, level, owner, board, action, tracked, pickedItem);

        // Immediately after action (even while golem is inside item form for PICKUP)
        assertBenchTotal(helper, level, owner, tracked[0], board, expected, "immediately after " + action + "/" + stage);

        if (action == Action.PICKUP) {
            // Re-place the picked-up golem
            rePlace(helper, level, owner, pickedItem[0], tracked);
            assertBenchTotal(helper, level, owner, tracked[0], board, expected, "after re-place " + action + "/" + stage);
        }

        helper.runAfterDelay(40, () -> {
            assertBenchTotal(helper, level, owner, tracked[0], board, expected, "40 ticks after " + action + "/" + stage);
            helper.succeed();
        });
    }

    private static void runMachineStage(GameTestHelper helper, Action action, Stage stage) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CHEST_A, new ItemStack(Items.RAW_IRON, 4), new ItemStack(Items.COAL, 4));
        StorageGameTests.chest(helper, CHEST_B);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.setBlock(FURNACE_POS, Blocks.FURNACE.defaultBlockState());

        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos chestA = helper.absolutePos(CHEST_A);
        BlockPos chestB = helper.absolutePos(CHEST_B);
        BlockPos furnace = helper.absolutePos(FURNACE_POS);
        MachineRecipe smeltIron = new MachineRecipe(BuiltInRegistries.BLOCK.getKey(Blocks.FURNACE),
                List.of(new MachineRecipe.Input(new ItemStack(Items.RAW_IRON), 1)),
                new ItemStack(Items.IRON_INGOT, 1), Optional.empty(), Optional.empty());
        Machine machine = new Machine(BuiltInRegistries.BLOCK.getKey(Blocks.FURNACE), Map.of());

        List<ContainerLink> ownLinks = List.of(new ContainerLink(chestA, Direction.UP, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS,
                action == Action.JOIN ? ownLinks : List.of(), ItemStack.EMPTY);
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        MockPlayers.onTestEnd(helper, () -> WorkshopBoards.dissolve(level, WorkshopBoards.at(level, board).map(Workshop::id).orElse(UUID.randomUUID())));

        Workshop workshop = WorkshopBoards.open(level, board)
                .withOwner(Optional.of(owner.getUUID()))
                .withLinks(action == Action.JOIN
                        ? List.of(new ContainerLink(chestB, Direction.UP, ContainerRole.BOTH))
                        : List.of(new ContainerLink(chestA, Direction.UP, ContainerRole.BOTH)))
                .withParts(List.of(new WorkshopPart(furnace, PartKind.MACHINE, Optional.of(machine))));
        Workshops.of(level).put(workshop);

        if (action == Action.JOIN) {
            golem.setWorkstation(furnace);
        } else {
            helper.assertTrue(WorkshopBoards.connect(owner, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED,
                    "Golem connects to board");
        }

        Container containerA = (Container) level.getBlockEntity(chestA);
        AbstractFurnaceBlockEntity furnaceBe = (AbstractFurnaceBlockEntity) level.getBlockEntity(furnace);
        if (stage == Stage.FEED) {
            containerA.setItem(0, new ItemStack(Items.RAW_IRON, 2));
            golem.getPouch().insert(new ItemStack(Items.RAW_IRON, 2));
            CraftPurpose purpose = action == Action.JOIN
                    ? new CraftPurpose.Self(chestA)
                    : new CraftPurpose.Order(UUID.randomUUID(), chestA);
            golem.setCraftRun(new CraftRun(CraftStage.CRAFT, purpose, smeltIron, 2));
        } else {
            // COLLECT: 2 raw iron in chest, 2 smelted ingots sitting in furnace output, active batch tracked
            containerA.setItem(0, new ItemStack(Items.RAW_IRON, 2));
            furnaceBe.setItem(2, new ItemStack(Items.IRON_INGOT, 2));
            if (action == Action.JOIN) {
                golem.setOwnBatch(new MachineBatch(golem.getUUID(), GlobalPos.of(level.dimension(), furnace),
                        new CraftPurpose.Self(chestA), smeltIron, 2, 0, 0L, 0L, 2));
            } else {
                Workshops.of(level).putBatch(new MachineBatch(workshop.id(), GlobalPos.of(level.dimension(), furnace),
                        new CraftPurpose.Order(UUID.randomUUID(), chestA), smeltIron, 2, 0, 0L, 0L, 2));
            }
        }

        int expectedIron = 4;
        assertIronTotal(helper, level, owner, golem, board, expectedIron, "before " + action + "/" + stage);

        GolemEntity[] tracked = {golem};
        ItemStack[] pickedItem = {ItemStack.EMPTY};
        applyAction(helper, level, owner, board, action, tracked, pickedItem);

        assertIronTotal(helper, level, owner, tracked[0], board, expectedIron, "immediately after " + action + "/" + stage);
        if (action == Action.PICKUP) {
            rePlace(helper, level, owner, pickedItem[0], tracked);
            assertIronTotal(helper, level, owner, tracked[0], board, expectedIron, "after re-place " + action + "/" + stage);
        }

        helper.runAfterDelay(40, () -> {
            assertIronTotal(helper, level, owner, tracked[0], board, expectedIron, "40 ticks after " + action + "/" + stage);
            helper.succeed();
        });
    }

    /**
     * Multi-step production conservation across leave, board break, golem death, and pickup.
     */
    public static void multiStepProduction(GameTestHelper helper, Action action) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkSilo(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        ServerLevel level = scene.level();
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(level).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));
        helper.assertTrue(scene.tryStart(order).start() == Productions.Start.STARTED, "Chest production starts");

        // Move 1 log from chest into silo to simulate a running production
        Container chest = (Container) level.getBlockEntity(helper.absolutePos(ProductionStartGameTests.chestPos()));
        chest.setItem(0, new ItemStack(Items.OAK_LOG, 1));
        helper.assertTrue(ProductionStartGameTests.silo(helper).insert(new ItemStack(Items.OAK_LOG), 1) == 1, "Log enters silo");
        Productions.collect(level, order.id(), new ItemStack(Items.OAK_LOG), 1);

        GolemEntity[] tracked = {scene.golem()};
        ItemStack[] pickedItem = {ItemStack.EMPTY};
        applyAction(helper, level, scene.player(), scene.board(), action, tracked, pickedItem);

        int totalAfter = countLogEquivalents(helper, level, scene.player(), tracked[0], scene.board());
        helper.assertTrue(totalAfter == 2, "Logs conserved after " + action + " during production, got " + totalAfter);
        if (action == Action.PICKUP) {
            rePlace(helper, level, scene.player(), pickedItem[0], tracked);
        }
        helper.runAfterDelay(20, () -> {
            int later = countLogEquivalents(helper, level, scene.player(), tracked[0], scene.board());
            helper.assertTrue(later == 2, "Logs conserved 20 ticks after " + action + " during production, got " + later);
            helper.succeed();
        });
    }

    /**
     * Courier delivery conservation across leave, board break, golem death, and pickup.
     */
    public static void courierDelivery(GameTestHelper helper, Action action) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CHEST_A);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);

        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos chestA = helper.absolutePos(CHEST_A);
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(), CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        MockPlayers.onTestEnd(helper, () -> WorkshopBoards.dissolve(level, WorkshopBoards.at(level, board).map(Workshop::id).orElse(UUID.randomUUID())));

        Workshop workshop = WorkshopBoards.open(level, board)
                .withOwner(Optional.of(owner.getUUID()))
                .withLinks(List.of(new ContainerLink(chestA, Direction.UP, ContainerRole.BOTH)));
        Workshops.of(level).put(workshop);
        WorkshopBoards.connect(owner, level, board, golem);

        UUID recordId = UUID.randomUUID();
        DeliveryRecord record = new DeliveryRecord(recordId, workshop.id(), owner.getUUID(),
                List.of(new ItemStack(Items.TORCH, 4)), DeliveryRecord.Stage.WAITING_PICKUP, Optional.empty(), 0L, Optional.empty());
        Workshops.of(level).putRecord(record);

        GolemEntity[] tracked = {golem};
        ItemStack[] pickedItem = {ItemStack.EMPTY};
        applyAction(helper, level, owner, board, action, tracked, pickedItem);

        int totalAfter = countDeliveryTorches(helper, level, owner, tracked[0], board, recordId);
        helper.assertTrue(totalAfter == 4, "Courier torches conserved after " + action + ", got " + totalAfter);
        if (action == Action.PICKUP) {
            rePlace(helper, level, owner, pickedItem[0], tracked);
        }
        helper.runAfterDelay(20, () -> {
            int later = countDeliveryTorches(helper, level, owner, tracked[0], board, recordId);
            helper.assertTrue(later == 4, "Courier torches conserved 20 ticks after " + action + ", got " + later);
            DeliveryRecords.handOver(level, owner, recordId);
            helper.succeed();
        });
    }

    private static void applyAction(GameTestHelper helper, ServerLevel level, ServerPlayer owner, BlockPos board, Action action,
                                    GolemEntity[] tracked, ItemStack[] pickedItem) {
        GolemEntity golem = tracked[0];
        switch (action) {
            case JOIN -> helper.assertTrue(
                    WorkshopBoards.connect(owner, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED_DISCARDED,
                    "Join returns CONNECTED_DISCARDED");
            case LEAVE -> helper.assertTrue(
                    WorkshopBoards.connect(owner, level, board, golem) == WorkshopBoards.ConnectResult.DISCONNECTED,
                    "Leave returns DISCONNECTED");
            case BOARD_BREAK -> level.destroyBlock(board, true);
            case GOLEM_DEATH -> golem.hurtServer(level, level.damageSources().generic(), 1000.0F);
            case PICKUP -> {
                helper.assertTrue(StylusItem.pickUp(owner, golem), "Pickup succeeds");
                for (int i = 0; i < owner.getInventory().getContainerSize(); i++) {
                    ItemStack stack = owner.getInventory().getItem(i);
                    if (stack.is(ItemRegistry.GOLEM.get())) {
                        pickedItem[0] = stack;
                        break;
                    }
                }
                helper.assertTrue(!pickedItem[0].isEmpty(), "Picked-up golem item is in owner inventory");
            }
        }
    }

    private static void rePlace(GameTestHelper helper, ServerLevel level, ServerPlayer owner, ItemStack item, GolemEntity[] tracked) {
        owner.setItemInHand(InteractionHand.MAIN_HAND, item);
        BlockPos floor = helper.absolutePos(new BlockPos(1, 1, 0));
        AABB area = new AABB(floor.above()).inflate(1);
        List<UUID> before = level.getEntitiesOfClass(GolemEntity.class, area).stream().map(GolemEntity::getUUID).toList();
        item.useOn(new UseOnContext(owner, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(floor), Direction.UP, floor, false)));
        // MockPlayers defaults to creative, which leaves the placed stack in hand; clear it as survival placement consumes it.
        if (owner.gameMode() == GameType.CREATIVE) {
            owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }
        List<GolemEntity> placed = level.getEntitiesOfClass(GolemEntity.class, area, g -> !before.contains(g.getUUID()));
        helper.assertTrue(placed.size() == 1, "Re-placed exactly one golem, found " + placed.size());
        tracked[0] = placed.getFirst();
    }

    private static void assertBenchTotal(GameTestHelper helper, ServerLevel level, ServerPlayer owner, GolemEntity golem,
                                         BlockPos board, int expected, String when) {
        int coal = countItem(helper, level, owner, golem, board, Items.COAL, false);
        int sticks = countItem(helper, level, owner, golem, board, Items.STICK, false);
        int torches = countItem(helper, level, owner, golem, board, Items.TORCH, false);
        helper.assertTrue(4 * coal + torches == expected,
                "Coal/torch conservation failed " + when + ": coal=" + coal + ", torches=" + torches + ", expected=" + expected);
        helper.assertTrue(4 * sticks + torches == expected,
                "Stick/torch conservation failed " + when + ": sticks=" + sticks + ", torches=" + torches + ", expected=" + expected);
    }

    private static void assertIronTotal(GameTestHelper helper, ServerLevel level, ServerPlayer owner, GolemEntity golem,
                                        BlockPos board, int expected, String when) {
        int raw = countItem(helper, level, owner, golem, board, Items.RAW_IRON, true);
        int ingots = countItem(helper, level, owner, golem, board, Items.IRON_INGOT, true);
        helper.assertTrue(raw + ingots == expected,
                "Iron conservation failed " + when + ": raw=" + raw + ", ingots=" + ingots + ", expected=" + expected);
    }

    private static int countLogEquivalents(GameTestHelper helper, ServerLevel level, ServerPlayer owner, GolemEntity golem, BlockPos board) {
        int logs = countItem(helper, level, owner, golem, board, Items.OAK_LOG, false);
        logs += ProductionStartGameTests.silo(helper).count(new ItemStack(Items.OAK_LOG));
        return logs;
    }

    private static int countDeliveryTorches(GameTestHelper helper, ServerLevel level, ServerPlayer owner, GolemEntity golem,
                                            BlockPos board, UUID recordId) {
        int total = countItem(helper, level, owner, golem, board, Items.TORCH, false);
        total += Workshops.of(level).record(recordId).map(DeliveryRecord::count).orElse(0);
        return total;
    }

    private static int countItem(GameTestHelper helper, ServerLevel level, ServerPlayer owner, @Nullable GolemEntity golem,
                                 BlockPos board, Item item, boolean includeFurnace) {
        int total = 0;
        for (BlockPos rel : List.of(CHEST_A, CHEST_B)) {
            if (level.getBlockEntity(helper.absolutePos(rel)) instanceof Container container) {
                for (int i = 0; i < container.getContainerSize(); i++) {
                    ItemStack s = container.getItem(i);
                    if (s.is(item)) total += s.getCount();
                }
            }
        }
        if (includeFurnace && level.getBlockEntity(helper.absolutePos(FURNACE_POS)) instanceof Container furnace) {
            for (int i = 0; i < furnace.getContainerSize(); i++) {
                ItemStack s = furnace.getItem(i);
                if (s.is(item)) total += s.getCount();
            }
        }
        if (golem != null && golem.isAlive()) {
            total += golem.getPouch().count(s -> s.is(item));
            if (golem.getMainHandItem().is(item)) total += golem.getMainHandItem().getCount();
            if (golem.getOffhandItem().is(item)) total += golem.getOffhandItem().getCount();
            if (golem.getBackItem().is(item)) total += golem.getBackItem().getCount();
            for (ItemStack extra : golem.getExtraCarry()) {
                if (extra.is(item)) total += extra.getCount();
            }
        }
        for (int i = 0; i < owner.getInventory().getContainerSize(); i++) {
            ItemStack s = owner.getInventory().getItem(i);
            if (s.is(item)) total += s.getCount();
            if (s.is(ItemRegistry.GOLEM.get())) {
                GolemStorage storage = s.get(DataComponentRegistry.GOLEM_STORAGE.get());
                if (storage != null) {
                    total += storage.pouch().count(p -> p.is(item));
                    if (storage.hand().is(item)) total += storage.hand().getCount();
                    if (storage.back().is(item)) total += storage.back().getCount();
                    for (ItemStack extra : storage.extra()) {
                        if (extra.is(item)) total += extra.getCount();
                    }
                }
            }
        }
        AABB search = new AABB(board).inflate(12, 6, 12);
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, search)) {
            if (entity.getItem().is(item)) total += entity.getItem().getCount();
        }
        return total;
    }
}
