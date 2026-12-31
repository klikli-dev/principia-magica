// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemMode;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftContainer;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.WorkReservations;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionFlow;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionStall;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopProductions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Amount;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionLimits;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlan;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlanner;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Span;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveAccess;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveWall;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveWalls;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Work;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveSlateBlockEntity;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.MemoryModuleTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Regression scenes from the review of the direct-fetch production: raw provenance, partial raw returns, deposit-only containers, waiting for
 * ingredients, partial stacks in vessels, reservation caches and unreachable vessels.
 */
public final class ProductionReviewGameTests {

    private static final int STALLED = (int) ProductionStall.STALL_TICKS + 60;
    private static final BlockPos SECOND_CHEST = new BlockPos(2, 2, 4);
    private static final BlockPos DEPOSIT_CHEST = new BlockPos(2, 2, 6);

    private ProductionReviewGameTests() {
    }

    private static Container container(GameTestHelper helper, BlockPos pos) {
        return (Container) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
    }

    private static int count(GameTestHelper helper, BlockPos pos, Item item) {
        return container(helper, pos).countItem(item);
    }

    private static void empty(Container container) {
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            container.setItem(slot, ItemStack.EMPTY);
        }
    }

    private static void fillWith(Container container, Item item) {
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            container.setItem(slot, new ItemStack(item, 64));
        }
    }

    private static int logsIn(GolemEntity golem) {
        return golem.getPouch().count(stack -> stack.is(Items.OAK_LOG));
    }

    private static int planksIn(GolemEntity golem) {
        return golem.getPouch().count(stack -> stack.is(Items.OAK_PLANKS));
    }

    private static void takeLogsToPlayer(GameTestHelper helper, ProductionStartGameTests.Scene scene, Container chest) {
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            ItemStack stack = chest.getItem(slot);
            if (stack.is(Items.OAK_LOG)) {
                ItemStack taken = chest.removeItem(slot, stack.getCount());
                scene.player().getInventory().add(taken);
            }
        }
    }

    private static void putLogsBack(GameTestHelper helper, ProductionStartGameTests.Scene scene, Container chest) {
        var inventory = scene.player().getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(Items.OAK_LOG)) {
                ItemStack taken = stack.copy();
                inventory.setItem(slot, ItemStack.EMPTY);
                for (int target = 0; target < chest.getContainerSize() && !taken.isEmpty(); target++) {
                    if (chest.getItem(target).isEmpty()) {
                        chest.setItem(target, taken);
                        taken = ItemStack.EMPTY;
                    }
                }
            }
        }
    }

    private static int fieldSize(Class<?> type, String name) {
        try {
            Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return ((Map<?, ?>) field.get(null)).size();
        } catch (ReflectiveOperationException error) {
            throw new AssertionError("Cannot read cache " + name, error);
        }
    }

    private static Map<?, ?> fieldMap(Class<?> type, String name) {
        try {
            Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return (Map<?, ?>) field.get(null);
        } catch (ReflectiveOperationException error) {
            throw new AssertionError("Cannot read cache " + name, error);
        }
    }

    /**
     * Item 1: a kind that is both raw and intermediate keeps its provenance. A stalled golem holding vessel-fetched planks and raw planks returns only
     * the raw ones to storage, deposits the vessel ones back into the archive, and the production completes with the record balancing.
     */
    public static void craftedAndVesselItemsKeepTheirProvenance(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper,
                new ItemStack(Items.OAK_LOG, 1), new ItemStack(Items.OAK_PLANKS, 4));
        ServerLevel level = scene.level();
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(level).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));
        List<GolemEntity> golems = List.of(scene.golem());
        var start = ProductionLedger.start(helper, golems, List.of(scene.player()), scene.id(), List.of(Items.OAK_LOG));
        helper.assertTrue(scene.tryStart(order).start() == Productions.Start.STARTED, "The chest starts");
        Production production = Productions.of(level, order.id()).orElseThrow();
        helper.assertTrue(production.plan().raw().stream().anyMatch(raw -> raw.item().is(Items.OAK_PLANKS)),
                "The plan takes raw planks");
        helper.assertTrue(production.plan().steps().stream().anyMatch(step -> step.produces().stream()
                .anyMatch(made -> made.item().is(Items.OAK_PLANKS))), "The plan also produces planks");
        int finalStep = production.plan().steps().size() - 1;
        Productions.enableCraftingFor(scene.id());
        ProductionLedger.everyTick(helper, 5200, scene.id(), order.id(), golems, List.of(scene.player()), start);
        GolemEntity golem = scene.golem();
        boolean[] stalled = {false};
        for (int tick = 1; tick < 5200; tick++) {
            helper.runAfterDelay(tick, () -> {
                if (stalled[0]) {
                    return;
                }
                Productions.of(level, order.id()).ifPresent(current -> {
                    if (current.finishedTotal() > 0 && current.working().stream().anyMatch(work -> work.step() == finalStep
                            && work.made() == 0 && planksIn(golem) == 8)) {
                        stalled[0] = true;
                        golem.setMode(GolemMode.STAY);
                        helper.runAfterDelay(STALLED + 100, () -> golem.setMode(GolemMode.WORK));
                    }
                });
            });
        }
        helper.runAfterDelay(5300, () -> {
            helper.assertTrue(stalled[0], "The golem held both vessel-fetched and raw planks before it stalled");
            helper.assertTrue(count(helper, ProductionStartGameTests.chestPos(), Items.CHEST) == 1, "The chest is crafted, the chest holds "
                    + count(helper, ProductionStartGameTests.chestPos(), Items.CHEST));
            helper.assertTrue(Productions.of(level, order.id()).isEmpty(), "The production is done and gone, got "
                    + Productions.of(level, order.id()));
            ProductionCollectGameTests.cleanUp(level, scene.id(), order.id());
            helper.succeed();
        });
    }

    /**
     * Item 2: raw logs that cannot be returned because the storage is full stay tracked in the pouch. Once storage has room they go back through the
     * production, the fetched ledger drops, and the order completes.
     */
    public static void rawsStayTrackedUntilStorageHasRoom(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ServerLevel level = scene.level();
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(level).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));
        List<GolemEntity> golems = List.of(scene.golem());
        var start = ProductionLedger.start(helper, golems, List.of(scene.player()), scene.id(), List.of(Items.OAK_LOG));
        helper.assertTrue(scene.tryStart(order).start() == Productions.Start.STARTED, "The chest starts");
        Productions.enableCraftingFor(scene.id());
        ProductionLedger.everyTick(helper, 3600, scene.id(), order.id(), golems, List.of(scene.player()), start);
        GolemEntity golem = scene.golem();
        boolean[] tripped = {false};
        for (int tick = 1; tick < 2600; tick++) {
            helper.runAfterDelay(tick, () -> {
                if (tripped[0]) {
                    return;
                }
                if (logsIn(golem) > 0) {
                    tripped[0] = true;
                    golem.setMode(GolemMode.STAY);
                    Container chest = container(helper, ProductionStartGameTests.chestPos());
                    takeLogsToPlayer(helper, scene, chest);
                    fillWith(chest, Items.COBBLESTONE);
                    helper.runAfterDelay((int) ProductionStall.STALL_TICKS + 80, () -> {
                        helper.assertTrue(logsIn(golem) > 0, "The raws stay in the pouch while storage is full, got " + golem.getPouch().stacks());
                        chest.setItem(0, ItemStack.EMPTY);
                        putLogsBack(helper, scene, chest);
                        helper.assertTrue(chest.countItem(Items.OAK_LOG) == 1, "One log is back in the chest, got " + chest.countItem(Items.OAK_LOG));
                        int inPlayer = 0;
                        for (int slot = 0; slot < scene.player().getInventory().getContainerSize(); slot++) {
                            if (scene.player().getInventory().getItem(slot).is(Items.OAK_LOG)) {
                                inPlayer += scene.player().getInventory().getItem(slot).getCount();
                            }
                        }
                        helper.assertTrue(inPlayer == 0, "The player holds no log, got " + inPlayer);
                        golem.setMode(GolemMode.WORK);
                    });
                }
            });
        }
        helper.runAfterDelay(3700, () -> {
            helper.assertTrue(tripped[0], "The golem fetched a log before storage was filled");
            helper.assertTrue(count(helper, ProductionStartGameTests.chestPos(), Items.CHEST) == 1, "The chest is crafted, the chest holds "
                    + count(helper, ProductionStartGameTests.chestPos(), Items.CHEST));
            helper.assertTrue(Productions.of(level, order.id()).isEmpty(), "The production is done and gone, got "
                    + Productions.of(level, order.id()));
            ProductionCollectGameTests.cleanUp(level, scene.id(), order.id());
            helper.succeed();
        });
    }

    /**
     * Item 3: returning raws only credits supply containers. A deposit-only chest with room does not take them and the fetched ledger does not drop
     * while supply storage is full.
     */
    public static void rawsOnlyReturnToSupplyContainers(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ServerLevel level = scene.level();
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        StorageGameTests.chest(helper, DEPOSIT_CHEST);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(level).update(scene.id(), workshop -> {
            List<ContainerLink> links = new ArrayList<>(workshop.links());
            links.add(new ContainerLink(helper.absolutePos(DEPOSIT_CHEST), Direction.UP, ContainerRole.DEPOSIT));
            return workshop.withOrders(List.of(order)).withLinks(links);
        });
        helper.assertTrue(scene.tryStart(order).start() == Productions.Start.STARTED, "The chest starts");
        Productions.enableCraftingFor(scene.id());
        GolemEntity golem = scene.golem();
        boolean[] tripped = {false};
        for (int tick = 1; tick < 2600; tick++) {
            helper.runAfterDelay(tick, () -> {
                if (tripped[0]) {
                    return;
                }
                if (logsIn(golem) > 0) {
                    tripped[0] = true;
                    golem.setMode(GolemMode.STAY);
                    Container chest = container(helper, ProductionStartGameTests.chestPos());
                    takeLogsToPlayer(helper, scene, chest);
                    fillWith(chest, Items.COBBLESTONE);
                    helper.runAfterDelay((int) ProductionStall.STALL_TICKS + 80, () -> {
                        helper.assertTrue(count(helper, DEPOSIT_CHEST, Items.OAK_LOG) == 0,
                                "A deposit-only chest never takes returned raws, got " + count(helper, DEPOSIT_CHEST, Items.OAK_LOG));
                        Productions.of(level, order.id()).ifPresent(production -> helper.assertTrue(production.fetchedOf(new ItemStack(Items.OAK_LOG)) == 1,
                                "The fetched ledger keeps raws that did not reach supply storage, got " + production.fetched()));
                    });
                }
            });
        }
        helper.runAfterDelay(2800, () -> {
            helper.assertTrue(tripped[0], "The golem fetched the logs before the deposit-only chest was checked");
            ProductionCollectGameTests.cleanUp(level, scene.id(), order.id());
            helper.succeed();
        });
    }

    /**
     * Item 5: missing ingredients with nothing to fetch wait as ingredients, do not blacklist the mat, and resume promptly when the logs return.
     */
    public static void waitingForIngredientsDoesNotBlacklistMat(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ServerLevel level = scene.level();
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(level).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));
        List<GolemEntity> golems = List.of(scene.golem());
        var start = ProductionLedger.start(helper, golems, List.of(scene.player()), scene.id(), List.of(Items.OAK_LOG));
        helper.assertTrue(scene.tryStart(order).start() == Productions.Start.STARTED, "The chest starts");
        Container chest = container(helper, ProductionStartGameTests.chestPos());
        ItemStack taken = chest.removeItem(0, 2);
        helper.assertTrue(taken.getCount() == 2 && scene.player().getInventory().add(taken), "The player takes the two logs");
        Productions.enableCraftingFor(scene.id());
        ProductionLedger.everyTick(helper, 1198, scene.id(), order.id(), golems, List.of(scene.player()), start);
        helper.runAfterDelay(STALLED + 100, () -> {
            OrderAccounting.State state = OrderAccounting.stateOf(level, scene.workshop(), order);
            helper.assertTrue(state == OrderAccounting.State.WAITING_INGREDIENTS,
                    "Missing ingredients are reported as waiting ingredients, got " + state);
            var inventory = scene.player().getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (stack.is(Items.OAK_LOG)) {
                    inventory.removeItem(slot, stack.getCount());
                }
            }
            chest.setItem(0, new ItemStack(Items.OAK_LOG, 2));
        });
        helper.runAfterDelay(1200, () -> {
            helper.assertTrue(count(helper, ProductionStartGameTests.chestPos(), Items.CHEST) == 1,
                    "The order resumes promptly once the logs return, the chest holds "
                            + count(helper, ProductionStartGameTests.chestPos(), Items.CHEST) + " and state is "
                            + OrderAccounting.stateOf(level, scene.workshop(), order));
            helper.assertTrue(Productions.of(level, order.id()).isEmpty(), "The production is done and gone");
            ProductionCollectGameTests.cleanUp(level, scene.id(), order.id());
            helper.succeed();
        });
    }

    /**
     * Item 6: a vessel with no free slots but room in a partial stack accepts the work's output instead of stranding the production.
     */
    public static void partialStackInArchiveAcceptsOutput(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper,
                new ItemStack(Items.OAK_LOG, 1), new ItemStack(Items.OAK_PLANKS, 4));
        ServerLevel level = scene.level();
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(level).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));
        helper.assertTrue(scene.tryStart(order).start() == Productions.Start.STARTED, "The chest starts");
        ArchiveSlateBlockEntity archive = ProductionStartGameTests.archiveSlate(helper);
        helper.assertTrue(archive.insert(new ItemStack(Items.DIRT), 8 * 64) == 8 * 64, "Dirt fills eight slots");
        helper.assertTrue(archive.insert(new ItemStack(Items.OAK_PLANKS), 32) == 32, "Planks fill the last slot partway");
        helper.assertTrue(archive.freeSlots() == 0, "The vessel has no free slot, got " + archive.freeSlots());
        Productions.enableCraftingFor(scene.id());
        boolean[] endedEarly = {false};
        for (int tick = 1; tick < 1900; tick++) {
            helper.runAfterDelay(tick, () -> {
                Productions.of(level, order.id()).ifPresent(production -> {
                    boolean needed = scene.workshop().order(order.id()).map(open -> open.remaining() > 0).orElse(false);
                    if (needed && production.stage() == Production.Stage.RETURNING) {
                        endedEarly[0] = true;
                    }
                });
            });
        }
        helper.runAfterDelay(2000, () -> {
            helper.assertTrue(!endedEarly[0], "The production did not end early with its vessel full");
            helper.assertTrue(count(helper, ProductionStartGameTests.chestPos(), Items.CHEST) == 1,
                    "The order completes into the partial stack, the chest holds "
                            + count(helper, ProductionStartGameTests.chestPos(), Items.CHEST));
            ProductionCollectGameTests.cleanUp(level, scene.id(), order.id());
            helper.succeed();
        });
    }

    /**
     * Item 7a: reservation charges follow a container's contents when it changes within the same tick.
     */
    public static void chargesCacheFollowsContainerChangesWithinTick(GameTestHelper helper) {
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 2, List.of(
                new ProductionHandoverGameTests.Chest(new BlockPos(2, 2, 0), null, new ItemStack(Items.OAK_LOG, 2)),
                new ProductionHandoverGameTests.Chest(new BlockPos(2, 2, 4), null)));
        ServerLevel level = scene.level();
        Order order = scene.order(1);
        Workshops.of(level).update(scene.workshop(), workshop -> workshop.withOrders(List.of(order)));
        helper.assertTrue(Productions.tryStart(level, Workshops.of(level).get(scene.workshop()).orElseThrow(), order).start()
                == Productions.Start.STARTED, "The chest starts");
        List<CraftContainer> containers = Productions.suppliesOf(level, Productions.of(level, order.id()).orElseThrow());
        helper.assertTrue(containers.size() == 2, "Both chests supply, got " + containers.size());
        var first = containers.get(0);
        var second = containers.get(1);
        ItemStack log = new ItemStack(Items.OAK_LOG);
        helper.assertTrue(Productions.reservedAt(level, first, log) == 2, "The logs are charged to the first chest");
        Container firstChest = (Container) level.getBlockEntity(first.pos());
        Container secondChest = (Container) level.getBlockEntity(second.pos());
        ItemStack moved = firstChest.removeItem(0, 2);
        secondChest.setItem(0, moved);
        helper.assertTrue(Productions.reservedAt(level, second, log) == 2,
                "After the logs moved within the tick the reservation is charged to the second chest, got "
                        + Productions.reservedAt(level, second, log));
        ProductionCollectGameTests.cleanUp(level, scene.workshop(), order.id());
        helper.succeed();
    }

    /**
     * Item 7b: the resolved container cache is kept per dimension.
     */
    public static void resolvedCacheIsPerDimension(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 1));
        ServerLevel overworld = scene.level();
        ServerLevel nether = overworld.getServer().getLevel(Level.NETHER);
        Production production = new Production(UUID.randomUUID(), scene.id(), scene.id(), ProductionRecordGameTests.planksPlan(),
                Production.Stage.CRAFTING, List.of(), List.of(), List.of(), List.of(), List.of());
        List<CraftContainer> inOverworld = Productions.suppliesOf(overworld, production);
        helper.assertTrue(inOverworld.size() == 1 && CraftPlanning.countKind(inOverworld.getFirst().handler(), new ItemStack(Items.OAK_LOG)) == 1,
                "The overworld chest holds the log");
        List<CraftContainer> inNether = Productions.suppliesOf(nether, production);
        helper.assertTrue(inNether.isEmpty(), "The nether resolves its own containers, not the overworld ones, got " + inNether);
        helper.succeed();
    }

    /**
     * Item 7c: the reservation, resolved and asked caches stay bounded.
     */
    public static void reservationCachesAreBounded(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        ServerLevel level = scene.level();
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(order).start() == Productions.Start.STARTED, "The chest starts");
        Production production = Productions.of(level, order.id()).orElseThrow();
        var container = Productions.suppliesOf(level, production).getFirst();
        List<Item> kinds = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (item != Items.AIR && kinds.size() < 300) {
                kinds.add(item);
            }
        }
        for (Item kind : kinds) {
            Productions.reservedAt(level, container, new ItemStack(kind));
        }
        helper.assertTrue(fieldSize(Productions.class, "CHARGES") <= 256,
                "The charges cache is bounded, has " + fieldSize(Productions.class, "CHARGES"));

        long base = 100_000L;
        for (int index = 0; index < 300; index++) {
            UUID id = new UUID(92, base + index);
            Workshop dummy = Workshop.empty(id).withBoard(Optional.of(GlobalPos.of(level.dimension(), helper.absolutePos(new BlockPos(4, 2, 0)))));
            Workshops.of(level).put(dummy);
            Workshops.of(level).putProduction(new Production(id, id, id, ProductionRecordGameTests.planksPlan(),
                    Production.Stage.CRAFTING, List.of(), List.of(), List.of(), List.of(), List.of()));
        }
        try {
            Productions.reservedAt(level, container, new ItemStack(Items.OAK_LOG));
            helper.assertTrue(fieldSize(Productions.class, "RESOLVED") <= 256,
                    "The resolved cache is bounded, has " + fieldSize(Productions.class, "RESOLVED"));
        } finally {
            for (int index = 0; index < 300; index++) {
                UUID id = new UUID(92, base + index);
                Workshops.of(level).removeProduction(id);
                Workshops.of(level).remove(id);
            }
        }

        Map<?, ?> asked = fieldMap(Productions.class, "ASKED");
        @SuppressWarnings({"unchecked", "rawtypes"})
        Map<Object, Object> raw = (Map<Object, Object>) asked;
        for (int index = 0; index < 300; index++) {
            raw.put(new UUID(93, index), null);
        }
        helper.assertTrue(asked.size() <= 256, "The asked cache is bounded, has " + asked.size());
        ProductionCollectGameTests.cleanUp(level, scene.id(), order.id());
        helper.succeed();
    }

    /**
     * Item 8: an unreachable vessel holding a mixed-kind intermediate does not hide a reachable supply container with the raw of that kind.
     */
    public static void unreachableVesselDoesNotBlockRawFallback(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper,
                new ItemStack(Items.OAK_LOG, 1), new ItemStack(Items.OAK_PLANKS, 4));
        ServerLevel level = scene.level();
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(level).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));
        helper.assertTrue(scene.tryStart(order).start() == Productions.Start.STARTED, "The chest starts");
        Production production = Productions.of(level, order.id()).orElseThrow();
        helper.assertTrue(production.plan().steps().size() == 2, "The plan has a planks step and a chest step");
        int finalStep = 1;
        ArchiveSlateBlockEntity archive = ProductionStartGameTests.archiveSlate(helper);
        helper.assertTrue(archive.insert(new ItemStack(Items.OAK_PLANKS), 4) == 4, "Four intermediate planks wait in the vessel");
        GolemEntity golem = scene.golem();
        golem.setMode(GolemMode.STAY);
        Production prepared = production
                .withFinished(List.of(new Span(0, 0, production.craftsOf(0))))
                .withWorking(List.of(new Work(golem.getUUID(), helper.absolutePos(ProductionStartGameTests.matPos()), finalStep, 0, 0,
                        production.craftsOf(finalStep), List.of(), List.of())));
        helper.assertTrue(prepared.problem().isEmpty(), "The prepared production holds: " + prepared.problem());
        Workshops.of(level).putProduction(prepared);
        BlockPos archiveAbs = archive.getBlockPos();
        BlockPos chestAbs = helper.absolutePos(ProductionStartGameTests.chestPos());
        ArchiveWall wall = ArchiveWalls.formedWall(level, archiveAbs).orElseThrow();
        for (BlockPos spot : ArchiveAccess.standableSpots(level, golem, wall)) {
            MoveToAndInteract.markUnreachable(golem, spot);
        }
        Optional<BlockPos> destination = ProductionFlow.destinationOf(level, golem, prepared);
        helper.assertTrue(destination.equals(Optional.of(chestAbs)),
                "The golem targets the reachable raw supply container, not the unreachable vessel, got " + destination);
        ProductionFlow.fetchInputs(level, golem, prepared, chestAbs);
        helper.assertTrue(planksIn(golem) == 4, "The raws are fetched despite the unreachable vessel, pouch has " + golem.getPouch().stacks());
        helper.assertTrue(Productions.of(level, order.id()).orElseThrow().fetchedOf(new ItemStack(Items.OAK_PLANKS)) == 4,
                "The fetched ledger records the raw planks");
        golem.getBrain().eraseMemory(MemoryModuleTypeRegistry.UNREACHABLE_TARGETS.value());
        Production current = Productions.of(level, order.id()).orElseThrow();
        Optional<BlockPos> reachable = ProductionFlow.destinationOf(level, golem, current);
        helper.assertTrue(reachable.isPresent() && ArchiveAccess.isAccessSpot(level, reachable.get()),
                "Once the vessel is reachable the golem fetches the intermediate at a floor spot of the wall, got " + reachable);
        ProductionCollectGameTests.cleanUp(level, scene.id(), order.id());
        helper.succeed();
    }

    /**
     * A kind that is both raw and intermediate: while every standable spot of the archive wall is reserved by another golem, the golem waits
     * instead of walking to the raw chest where it would take nothing. Once the spots are free it fetches the intermediate from the wall.
     */
    public static void reservedVesselSpotWaitsInsteadOfRawFetch(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper,
                new ItemStack(Items.OAK_LOG, 1), new ItemStack(Items.OAK_PLANKS, 4));
        ServerLevel level = scene.level();
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(level).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));
        helper.assertTrue(scene.tryStart(order).start() == Productions.Start.STARTED, "The chest starts");
        Production production = Productions.of(level, order.id()).orElseThrow();
        helper.assertTrue(production.plan().steps().size() == 2, "The plan has a planks step and a chest step");
        int finalStep = 1;
        ArchiveSlateBlockEntity archive = ProductionStartGameTests.archiveSlate(helper);
        helper.assertTrue(archive.insert(new ItemStack(Items.OAK_PLANKS), 4) == 4, "Four intermediate planks wait in the vessel");
        GolemEntity golem = scene.golem();
        golem.setMode(GolemMode.STAY);
        Production prepared = production
                .withFinished(List.of(new Span(0, 0, production.craftsOf(0))))
                .withWorking(List.of(new Work(golem.getUUID(), helper.absolutePos(ProductionStartGameTests.matPos()), finalStep, 0, 0,
                        production.craftsOf(finalStep), List.of(), List.of())));
        helper.assertTrue(prepared.problem().isEmpty(), "The prepared production holds: " + prepared.problem());
        Workshops.of(level).putProduction(prepared);
        BlockPos archiveAbs = archive.getBlockPos();
        BlockPos chestAbs = helper.absolutePos(ProductionStartGameTests.chestPos());
        ArchiveWall wall = ArchiveWalls.formedWall(level, archiveAbs).orElseThrow();
        List<BlockPos> spots = ArchiveAccess.standableSpots(level, golem, wall);
        helper.assertTrue(!spots.isEmpty(), "The wall has standable spots");
        UUID other = UUID.randomUUID();
        for (BlockPos spot : spots) {
            helper.assertTrue(WorkReservations.tryReserve(level, spot, other, 1000), "Another golem reserves the spot " + spot);
        }
        Optional<BlockPos> waiting = ProductionFlow.destinationOf(level, golem, prepared);
        helper.assertTrue(waiting.isEmpty(), "With every vessel spot reserved the golem waits rather than walking to the raw chest, got " + waiting);
        ProductionFlow.fetchInputs(level, golem, prepared, chestAbs);
        helper.assertTrue(planksIn(golem) == 0, "The raw fetch takes nothing while the vessel is reachable and holds the kind, pouch "
                + golem.getPouch().stacks());
        for (BlockPos spot : spots) {
            WorkReservations.release(level, spot, other);
        }
        Optional<BlockPos> target = ProductionFlow.destinationOf(level, golem, prepared);
        helper.assertTrue(target.isPresent() && ArchiveAccess.isAccessSpot(level, target.get()),
                "Once the spots are free the golem fetches the intermediate from the wall, got " + target);
        ProductionFlow.fetchInputs(level, golem, prepared, target.orElseThrow());
        helper.assertTrue(planksIn(golem) == 4 && archive.count(new ItemStack(Items.OAK_PLANKS)) == 0,
                "The golem takes the four intermediate planks from the vessel, pouch " + golem.getPouch().stacks());
        ProductionCollectGameTests.cleanUp(level, scene.id(), order.id());
        helper.succeed();
    }

    /**
     * A supply chest standing directly against the archive wall still supplies raw items: the golem fetches from the chest instead of treating
     * the chest's cell as the wall's access spot and taking nothing.
     */
    public static void chestAgainstWallStillSupplies(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ServerLevel level = scene.level();
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        ArchiveSlateBlockEntity slate = ProductionStartGameTests.archiveSlate(helper);
        BlockPos front = slate.getBlockPos().below().relative(Direction.SOUTH);
        level.setBlock(front, Blocks.CHEST.defaultBlockState(), 3);
        Container chest = (Container) level.getBlockEntity(front);
        helper.assertTrue(chest != null, "The chest stands against the wall");
        chest.setItem(0, new ItemStack(Items.OAK_LOG, 2));
        container(helper, ProductionStartGameTests.chestPos()).clearContent();
        Workshops.of(level).update(scene.id(), workshop -> {
            List<ContainerLink> links = new ArrayList<>(workshop.links());
            links.add(new ContainerLink(front, Direction.UP, ContainerRole.SUPPLY));
            return workshop.withLinks(links);
        });
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(level).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));
        helper.assertTrue(scene.tryStart(order).start() == Productions.Start.STARTED, "The chest starts");
        GolemEntity golem = scene.golem();
        golem.setMode(GolemMode.STAY);
        Production prepared = Productions.of(level, order.id()).orElseThrow();
        Production withWork = prepared.withWorking(List.of(new Work(golem.getUUID(), helper.absolutePos(ProductionStartGameTests.matPos()), 0, 0, 0,
                prepared.craftsOf(0), List.of(), List.of())));
        helper.assertTrue(withWork.problem().isEmpty(), "The prepared production holds: " + withWork.problem());
        Workshops.of(level).putProduction(withWork);
        ProductionFlow.fetchInputs(level, golem, withWork, front);
        int fetched = golem.getPouch().count(stack -> stack.is(Items.OAK_LOG));
        helper.assertTrue(fetched > 0, "The golem fetches logs from the chest against the wall, pouch " + golem.getPouch().stacks());
        helper.assertTrue(chest.countItem(Items.OAK_LOG) == 2 - fetched, "The chest against the wall gave the logs the golem holds");
        ProductionCollectGameTests.cleanUp(level, scene.id(), order.id());
        helper.succeed();
    }

    /**
     * A golem holding outputs while all wall spots are reserved or unreachable waits instead of being stranded; the wall reports unreachable
     * when the golem failed its spots, and only a truly full slate strands the production.
     */
    public static void strandedOnlyWhenSlatesLackRoom(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ServerLevel level = scene.level();
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(level).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));
        helper.assertTrue(scene.tryStart(order).start() == Productions.Start.STARTED, "The chest starts");
        Production production = Productions.of(level, order.id()).orElseThrow();
        ArchiveSlateBlockEntity archive = ProductionStartGameTests.archiveSlate(helper);
        GolemEntity golem = scene.golem();
        golem.setMode(GolemMode.STAY);
        Production prepared = production.withWorking(List.of(new Work(golem.getUUID(), helper.absolutePos(ProductionStartGameTests.matPos()),
                0, 0, 0, 0, List.of(new Amount(new ItemStack(Items.OAK_PLANKS), 4)), List.of())));
        helper.assertTrue(prepared.problem().isEmpty(), "The prepared production holds: " + prepared.problem());
        Workshops.of(level).putProduction(prepared);
        ArchiveWall wall = ArchiveWalls.formedWall(level, archive.getBlockPos()).orElseThrow();
        List<BlockPos> spots = ArchiveAccess.standableSpots(level, golem, wall);
        helper.assertTrue(!spots.isEmpty(), "The wall has standable spots");
        UUID other = UUID.randomUUID();
        for (BlockPos spot : spots) {
            helper.assertTrue(WorkReservations.tryReserve(level, spot, other, 1000), "Another golem reserves " + spot);
        }
        helper.assertTrue(ProductionFlow.destinationOf(level, golem, prepared).isEmpty(), "Reserved spots make the golem wait");
        helper.assertTrue(!ProductionFlow.stranded(level, golem, prepared), "Reserved spots do not strand a golem with outputs");
        for (BlockPos spot : spots) {
            WorkReservations.release(level, spot, other);
        }
        helper.assertTrue(ProductionFlow.destinationOf(level, golem, prepared).isPresent(), "Free spots give the golem a destination");
        for (BlockPos spot : spots) {
            MoveToAndInteract.markUnreachable(golem, spot);
            ProductionStall.failed(golem, spot);
        }
        helper.assertTrue(ProductionFlow.destinationOf(level, golem, prepared).isEmpty(), "Unreachable spots make the golem wait");
        helper.assertTrue(!ProductionFlow.stranded(level, golem, prepared), "Unreachable spots do not strand a golem with outputs");
        golem.setMode(GolemMode.WORK);
        Workshop workshop = scene.workshop();
        OrderAccounting.State state = OrderAccounting.stateOf(level, workshop, order);
        helper.assertTrue(state == OrderAccounting.State.UNREACHABLE_ARCHIVE,
                "Unreachable archive spots are reported after they last, got " + state);
        golem.getBrain().eraseMemory(MemoryModuleTypeRegistry.UNREACHABLE_TARGETS.value());
        for (BlockPos spot : spots) {
            ProductionStall.reached(golem, spot);
        }
        helper.assertTrue(archive.insert(new ItemStack(Items.DIRT), archive.freeSlots() * 64) > 0, "The owned slate is filled");
        helper.assertTrue(ProductionFlow.stranded(level, golem, prepared), "A truly full slate strands the golem with outputs");
        archive.clear();
        ProductionCollectGameTests.cleanUp(level, scene.id(), order.id());
        helper.succeed();
    }

    /**
     * Item 9a: two golems each hold part of the scarce inputs (one a coal, one a stick) while the rest is missing. Neither can finish; they wait as
     * missing ingredients, do not blacklist their mats, and both finish once the rest returns. The ledger holds on every tick.
     */
    public static void twoGolemsHoldingPartialInputsWaitAndFinish(GameTestHelper helper) {
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 2, List.of(
                new ProductionHandoverGameTests.Chest(new BlockPos(2, 2, 0), null, new ItemStack(Items.COAL, 2), new ItemStack(Items.STICK, 2)),
                new ProductionHandoverGameTests.Chest(ProductionHandoverGameTests.CATCH_ALL_REL, null)),
                List.of(CraftingGameTests.torchTablet(helper)));
        ServerLevel level = scene.level();
        Workshop workshop = Workshops.of(level).get(scene.workshop()).orElseThrow();
        Order order = new Order(UUID.randomUUID(), new ItemStack(Items.TORCH), 8, 0, Optional.empty(), Optional.empty(), 0L, false);
        Workshops.of(level).update(scene.workshop(), current -> current.withOrders(List.of(order)));
        List<GolemEntity> golems = scene.golems();
        var start = ProductionLedger.start(helper, golems, scene.players(), scene.workshop(), List.of(Items.COAL, Items.STICK));
        List<ItemStack> stock = List.of(new ItemStack(Items.COAL, 2), new ItemStack(Items.STICK, 2));
        ProductionPlan plan = ProductionPlanner.plan(stock, WorkshopProductions.methodsOf(level, golems.getFirst()),
                new ItemStack(Items.TORCH), 8, 1, ProductionLimits.DEFAULT_WORK).plan();
        helper.assertTrue(plan.outcome() == ProductionPlan.Outcome.COMPLETE && plan.steps().size() == 1 && plan.crafts() == 2,
                "The torch plan has one step of two crafts, got " + plan);
        ArchiveSlateBlockEntity archive = (ArchiveSlateBlockEntity) level.getBlockEntity(scene.archive());
        archive.setOwner(Optional.of(order.id()));
        Workshops.of(level).putProduction(new Production(order.id(), scene.workshop(), scene.workshop(), plan,
                Production.Stage.CRAFTING, List.of(scene.archive()), List.of(), List.of(), List.of(), List.of()));
        BlockPos board = workshop.board().orElseThrow().pos();
        BlockPos secondMat = helper.absolutePos(new BlockPos(8, 2, 4));
        helper.setBlock(new BlockPos(8, 2, 4), BlockRegistry.WORK_MAT.get());
        helper.assertTrue(WorkshopBoards.togglePart(scene.players().getFirst(), level, board, secondMat, golems.getFirst())
                == WorkshopBoards.PartResult.LINKED, "The second work mat links");
        GolemEntity first = golems.get(0);
        GolemEntity second = golems.get(1);
        Work workFirst = new Work(first.getUUID(), scene.archive().offset(0, 0, 2), 0, 0, 0, 1, List.of(), List.of());
        Work workSecond = new Work(second.getUUID(), secondMat, 0, 1, 0, 1, List.of(), List.of());
        helper.assertTrue(Productions.of(level, order.id()).orElseThrow().withWorking(List.of(workFirst, workSecond)).problem().isEmpty(),
                "The two partial works hold");
        Workshops.of(level).putProduction(Productions.of(level, order.id()).orElseThrow().withWorking(List.of(workFirst, workSecond)));
        Container raw = container(helper, new BlockPos(2, 2, 0));
        var inventory = scene.players().getFirst().getInventory();
        for (int slot = 0; slot < raw.getContainerSize(); slot++) {
            ItemStack stack = raw.getItem(slot);
            if (stack.is(Items.COAL) || stack.is(Items.STICK)) {
                ItemStack taken = raw.removeItem(slot, stack.getCount());
                inventory.add(taken);
            }
        }
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(Items.COAL) && first.getPouch().isEmpty()) {
                first.getPouch().insert(inventory.removeItem(slot, 1));
            } else if (stack.is(Items.STICK) && second.getPouch().isEmpty()) {
                second.getPouch().insert(inventory.removeItem(slot, 1));
            }
        }
        helper.assertTrue(first.getPouch().count(stack -> stack.is(Items.COAL)) == 1 && second.getPouch().count(stack -> stack.is(Items.STICK)) == 1,
                "Each golem holds one of the scarce inputs");
        helper.assertTrue(Productions.recordFetched(level, order.id(), first.getUUID(), new ItemStack(Items.COAL), 1),
                "The first golem's coal is in the fetched ledger");
        helper.assertTrue(Productions.recordFetched(level, order.id(), second.getUUID(), new ItemStack(Items.STICK), 1),
                "The second golem's stick is in the fetched ledger");
        Productions.enableCraftingFor(scene.workshop());
        ProductionLedger.everyTick(helper, 1798, scene.workshop(), order.id(), golems, scene.players(), start);
        helper.runAfterDelay(STALLED + 100, () -> {
            Workshop workshopNow = Workshops.of(level).get(scene.workshop()).orElseThrow();
            OrderAccounting.State state = OrderAccounting.stateOf(level, workshopNow, workshopNow.order(order.id()).orElse(order));
            helper.assertTrue(state == OrderAccounting.State.WAITING_INGREDIENTS,
                    "Two golems holding part of the scarce inputs wait as ingredients, got " + state);
            helper.assertTrue(Productions.of(level, order.id()).map(found -> found.working().size() == 2).orElse(false),
                    "Both golems keep their partial works while waiting");
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (stack.is(Items.COAL) || stack.is(Items.STICK)) {
                    ItemStack taken = stack.copy();
                    inventory.setItem(slot, ItemStack.EMPTY);
                    for (int target = 0; target < raw.getContainerSize() && !taken.isEmpty(); target++) {
                        if (raw.getItem(target).isEmpty()) {
                            raw.setItem(target, taken);
                            taken = ItemStack.EMPTY;
                        }
                    }
                }
            }
        });
        helper.runAfterDelay(1800, () -> {
            helper.assertTrue(count(helper, ProductionHandoverGameTests.CATCH_ALL_REL, Items.TORCH) == 8,
                    "Both golems finish and deliver eight torches, the target holds "
                            + count(helper, ProductionHandoverGameTests.CATCH_ALL_REL, Items.TORCH));
            helper.assertTrue(Productions.of(level, order.id()).isEmpty(), "The production is done and gone");
            ProductionCollectGameTests.cleanUp(level, scene.workshop(), order.id());
            helper.succeed();
        });
    }

    /**
     * Item 9b: an order whose supply container is unloaded shows the workshop asleep, does not blacklist its mat, and resumes promptly when the
     * container is loaded again. The ledger holds on every tick.
     */
    public static void unloadedSupplyContainerSleepsThenResumes(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ServerLevel level = scene.level();
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(level).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));
        List<GolemEntity> golems = List.of(scene.golem());
        var start = ProductionLedger.start(helper, golems, List.of(scene.player()), scene.id(), List.of(Items.OAK_LOG));
        helper.assertTrue(scene.tryStart(order).start() == Productions.Start.STARTED, "The chest starts");
        List<ContainerLink> loaded = List.copyOf(scene.workshop().links());
        BlockPos far = helper.absolutePos(new BlockPos(4000, 2, 4000));
        Workshops.of(level).update(scene.id(), workshop -> workshop.withLinks(List.of(
                new ContainerLink(far, Direction.UP, ContainerRole.BOTH))));
        Productions.enableCraftingFor(scene.id());
        ProductionLedger.everyTick(helper, 1298, scene.id(), order.id(), golems, List.of(scene.player()), start);
        helper.runAfterDelay(STALLED + 100, () -> {
            OrderAccounting.State state = OrderAccounting.stateOf(level, scene.workshop(), order);
            helper.assertTrue(state == OrderAccounting.State.ASLEEP, "The unloaded supply container puts the order asleep, got " + state);
            Workshops.of(level).update(scene.id(), workshop -> workshop.withLinks(loaded));
        });
        helper.runAfterDelay(1300, () -> {
            helper.assertTrue(count(helper, ProductionStartGameTests.chestPos(), Items.CHEST) == 1,
                    "The order resumes promptly once the supply container is loaded, the chest holds "
                            + count(helper, ProductionStartGameTests.chestPos(), Items.CHEST) + " and state is "
                            + OrderAccounting.stateOf(level, scene.workshop(), order));
            helper.assertTrue(Productions.of(level, order.id()).isEmpty(), "The production is done and gone");
            ProductionCollectGameTests.cleanUp(level, scene.id(), order.id());
            helper.succeed();
        });
    }
}
