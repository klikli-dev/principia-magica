// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions.WallSpace;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions.Start;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Amount;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlan;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Work;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveSlateBlockEntity;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Direct fetching, pouch chaining, slot limits and multi-order scenes of the production: raws stay in storage until a golem fetches them straight into
 * its pouch for mat and machine steps, intermediates come from the order's archives, and nothing is lost or duplicated.
 */
public final class ProductionDirectGameTests {

    private static final int CRAFT_END = 3000;

    private ProductionDirectGameTests() {
    }

    private static ItemStack machineTablet(GameTestHelper helper, String machine, Item item, Item result) {
        ItemStack tablet = new ItemStack(ItemRegistry.RECIPE_TABLET.get());
        helper.assertTrue(RecipeTabletItem.writeMachine(tablet, new MachineRecipe(Identifier.fromNamespaceAndPath("minecraft", machine),
                List.of(new MachineRecipe.Input(new ItemStack(item), 1)), new ItemStack(result), Optional.empty(), Optional.empty())),
                "The machine recipe is written");
        return tablet;
    }

    private static int countIn(GameTestHelper helper, BlockPos rel, Item item) {
        return helper.getLevel().getBlockEntity(helper.absolutePos(rel)) instanceof Container container ? container.countItem(item) : 0;
    }

    /**
     * A mat step fetches raws straight from the supply chest into the golem's pouch: the raw log never enters the order's archive, and the chest is
     * crafted and delivered with the ledger holding on every tick.
     */
    public static void directFetchForMatStepKeepsRawsOutOfArchive(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ServerLevel level = scene.level();
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(level).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));
        List<GolemEntity> golems = List.of(scene.golem());
        Map<Item, Integer> start = ProductionLedger.start(helper, golems, List.of(scene.player()), scene.id(), List.of(Items.OAK_LOG));
        helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "The chest starts");
        Productions.enableCraftingFor(scene.id());
        ProductionLedger.everyTick(helper, CRAFT_END - 2, scene.id(), order.id(), golems, List.of(scene.player()), start);
        boolean[] sawRawInPouch = {false};
        boolean[] sawFetch = {false};
        for (int tick = 1; tick < CRAFT_END - 1; tick++) {
            helper.runAfterDelay(tick, () -> {
                if (ProductionStartGameTests.archiveSlate(helper).count(new ItemStack(Items.OAK_LOG)) != 0) {
                    helper.fail("A raw log entered the order's archive");
                }
                Production production = Productions.of(level, order.id()).orElse(null);
                if (production == null) {
                    return;
                }
                if (production.fetchedOf(new ItemStack(Items.OAK_LOG)) > 0) {
                    sawFetch[0] = true;
                }
                if (production.workOf(scene.golem().getUUID()).isPresent()
                        && scene.golem().getPouch().count(stack -> stack.is(Items.OAK_LOG)) > 0) {
                    sawRawInPouch[0] = true;
                }
            });
        }
        helper.runAfterDelay(CRAFT_END - 1, () -> {
            helper.assertTrue(sawFetch[0], "The production recorded fetched raws");
            helper.assertTrue(sawRawInPouch[0], "The golem carried a raw log fetched straight from storage");
            helper.assertTrue(countIn(helper, ProductionStartGameTests.chestPos(), Items.CHEST) == 1, "The order's chest holds the crafted chest");
            helper.assertTrue(Productions.of(level, order.id()).isEmpty(), "The production is done and gone");
            ProductionCollectGameTests.cleanUp(level, scene.id(), order.id());
            helper.succeed();
        });
    }

    /**
     * When a hand-crafted step finishes and the pouch holds everything needed for the ready next hand-crafted step, the golem chains straight into
     * it: one log is crafted into planks, and the golem crafts the sticks directly from those planks at the mat without a vessel round trip.
     */
    public static void chainingCraftsNextHandStepWithoutVesselRoundTrip(GameTestHelper helper) {
        ItemStack stickTablet = CraftingGameTests.tablet(helper, Items.OAK_PLANKS, null, null,
                Items.OAK_PLANKS, null, null, null, null, null);
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.scene(helper, true, stickTablet, new ItemStack(Items.OAK_LOG, 1));
        ServerLevel level = scene.level();
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = new Order(UUID.randomUUID(), new ItemStack(Items.STICK), 4, 0,
                Optional.of(helper.absolutePos(ProductionStartGameTests.chestPos())), Optional.empty(), 0L, false);
        Workshops.of(level).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));
        List<GolemEntity> golems = List.of(scene.golem());
        Map<Item, Integer> start = ProductionLedger.start(helper, golems, List.of(scene.player()), scene.id(), List.of(Items.OAK_LOG));
        helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "The stick order starts");
        Productions.enableCraftingFor(scene.id());
        ProductionLedger.everyTick(helper, CRAFT_END - 2, scene.id(), order.id(), golems, List.of(scene.player()), start);
        boolean[] sawChainedWork = {false};
        for (int tick = 1; tick < CRAFT_END - 1; tick++) {
            helper.runAfterDelay(tick, () -> {
                if (ProductionStartGameTests.archiveSlate(helper).count(new ItemStack(Items.OAK_LOG)) != 0) {
                    helper.fail("A raw log entered the archive");
                }
                Productions.of(level, order.id()).ifPresent(production -> {
                    for (Work work : production.working()) {
                        String recipe = production.plan().steps().get(work.step()).recipe();
                        if (recipe.startsWith("minecraft:stick#") && production.finishedTotal() > 0
                                && ProductionStartGameTests.archiveSlate(helper).count(new ItemStack(Items.OAK_PLANKS)) == 0) {
                            sawChainedWork[0] = true;
                        }
                    }
                });
            });
        }
        helper.runAfterDelay(CRAFT_END - 1, () -> {
            helper.assertTrue(sawChainedWork[0], "The golem chained straight into the stick step after finishing the planks step");
            helper.assertTrue(countIn(helper, ProductionStartGameTests.chestPos(), Items.STICK) == 4, "The order's chest holds four sticks");
            helper.assertTrue(Productions.of(level, order.id()).isEmpty(), "The production is done and gone");
            ProductionCollectGameTests.cleanUp(level, scene.id(), order.id());
            helper.succeed();
        });
    }

    /**
     * A machine step fetches its raw cobblestone straight from the supply chest into the golem's pouch and feeds the furnace: no raw cobblestone ever
     * enters the order's archive, while the produced stone intermediate may.
     */
    public static void directFetchForMachineStepKeepsRawsOutOfArchive(GameTestHelper helper) {
        BlockPos furnace = new BlockPos(4, 2, 4);
        List<ItemStack> tablets = List.of(machineTablet(helper, "furnace", Items.COBBLESTONE, Items.STONE),
                machineTablet(helper, "furnace", Items.STONE, Items.SMOOTH_STONE));
        ProductionMachineGameTests.Scene scene = ProductionMachineGameTests.build(helper, 2, tablets, Blocks.FURNACE, List.of(furnace), true,
                new ItemStack(Items.COBBLESTONE, 2));
        Order order = scene.order(Items.SMOOTH_STONE, 2);
        scene.start(order, List.of(Items.COBBLESTONE), () -> true);
        boolean[] sawRawInPouch = {false};
        for (int tick = 1; tick < ProductionMachineGameTests.END - 1; tick++) {
            helper.runAfterDelay(tick, () -> {
                if (scene.level().getBlockEntity(scene.scene().archive()) instanceof ArchiveSlateBlockEntity archive) {
                    helper.assertTrue(archive.count(new ItemStack(Items.COBBLESTONE)) == 0, "A raw cobblestone entered the archive");
                }
                Productions.of(scene.level(), order.id()).ifPresent(production -> {
                    for (GolemEntity golem : scene.scene().golems()) {
                        if (production.workOf(golem.getUUID()).isPresent()
                                && golem.getPouch().count(stack -> stack.is(Items.COBBLESTONE)) > 0) {
                            sawRawInPouch[0] = true;
                        }
                    }
                });
            });
        }
        scene.finish(order, () -> {
            helper.assertTrue(sawRawInPouch[0], "The golem carried raw cobblestone fetched straight from storage");
            scene.delivered(order, Items.SMOOTH_STONE, 2);
        });
    }

    /**
     * A player takes the reserved logs right after the production starts, before any golem can fetch them. The order waits and reports the missing
     * ingredients, and once the player puts them back, the golem crafts and delivers the order with the ledger holding every tick.
     */
    public static void playerTakesRawMidwayThenReturnsIt(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ServerLevel level = scene.level();
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(level).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));
        List<GolemEntity> golems = List.of(scene.golem());
        Map<Item, Integer> start = ProductionLedger.start(helper, golems, List.of(scene.player()), scene.id(), List.of(Items.OAK_LOG));
        helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "The chest starts");
        Container chest = (Container) level.getBlockEntity(helper.absolutePos(ProductionStartGameTests.chestPos()));
        int taken = 0;
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            if (chest.getItem(slot).is(Items.OAK_LOG)) {
                taken += chest.removeItem(slot, chest.getItem(slot).getCount()).getCount();
            }
        }
        helper.assertTrue(taken == 2 && scene.player().getInventory().add(new ItemStack(Items.OAK_LOG, taken)), "The player takes the reserved logs");
        helper.assertTrue(!Productions.missingOf(level, Productions.of(level, order.id()).orElseThrow()).isEmpty(),
                "The production reports the logs missing while the player has them");
        OrderAccounting.State waiting = OrderAccounting.stateOf(level, scene.workshop(), order);
        helper.assertTrue(waiting == OrderAccounting.State.WAITING_INGREDIENTS, "The order waits for ingredients, got " + waiting);
        Productions.enableCraftingFor(scene.id());
        ProductionLedger.everyTick(helper, CRAFT_END - 2, scene.id(), order.id(), golems, List.of(scene.player()), start);
        helper.runAfterDelay(100, () -> {
            var inventory = scene.player().getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (stack.is(Items.OAK_LOG)) {
                    inventory.removeItem(slot, stack.getCount());
                }
            }
            chest.setItem(0, new ItemStack(Items.OAK_LOG, 2));
        });
        helper.runAfterDelay(CRAFT_END - 1, () -> {
            helper.assertTrue(Productions.of(level, order.id()).map(production -> Productions.missingOf(level, production).isEmpty()).orElse(true),
                    "The returned logs are back in storage");
            helper.assertTrue(countIn(helper, ProductionStartGameTests.chestPos(), Items.CHEST) == 1, "The order's chest holds the crafted chest");
            helper.assertTrue(Productions.of(level, order.id()).isEmpty(), "The production is done and gone");
            ProductionCollectGameTests.cleanUp(level, scene.id(), order.id());
            helper.succeed();
        });
    }

    /**
     * A kind that is both a raw and an intermediate: three planks are stock raw, eight more planks are crafted from two logs, and the chest consumes
     * both sources, with exactly three planks left over in storage.
     */
    public static void mixedRawAndIntermediateKindUsesBothSources(GameTestHelper helper) {
        BlockPos chest = new BlockPos(2, 2, 0);
        BlockPos second = new BlockPos(2, 2, 4);
        BlockPos target = new BlockPos(2, 2, 2);
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 2,
                List.of(new ProductionHandoverGameTests.Chest(chest, null, new ItemStack(Items.OAK_LOG, 2)),
                        new ProductionHandoverGameTests.Chest(second, null, new ItemStack(Items.OAK_PLANKS, 3)),
                        new ProductionHandoverGameTests.Chest(target, null)));
        Order order = scene.order(1);
        Workshops.of(scene.level()).update(scene.workshop(), workshop -> workshop.withOrders(List.of(order)));
        Map<Item, Integer> start = ProductionLedger.start(helper, scene.golems(), scene.players(), scene.workshop(),
                List.of(Items.OAK_LOG, Items.OAK_PLANKS, Items.CHEST));
        helper.assertTrue(Productions.tryStart(scene.level(), Workshops.of(scene.level()).get(scene.workshop()).orElseThrow(), order).start()
                == Start.STARTED, "The chest starts");
        Production production = Productions.of(scene.level(), order.id()).orElseThrow();
        helper.assertTrue(production.plan().raw().stream().anyMatch(raw -> raw.item().is(Items.OAK_PLANKS)),
                "The plan takes planks from storage as raw");
        helper.assertTrue(production.plan().steps().stream().anyMatch(step -> step.produces().stream()
                .anyMatch(made -> made.item().is(Items.OAK_PLANKS))), "The plan also produces planks as an intermediate");
        Productions.enableCraftingFor(scene.workshop());
        ProductionLedger.everyTick(helper, CRAFT_END - 2, scene.workshop(), order.id(), scene.golems(), scene.players(), start);
        helper.runAfterDelay(CRAFT_END - 1, () -> {
            helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "The production is done and gone");
            helper.assertTrue(countIn(helper, target, Items.CHEST) == 1, "The target chest holds the crafted chest");
            helper.assertTrue(countIn(helper, chest, Items.OAK_LOG) + countIn(helper, second, Items.OAK_LOG) == 0, "Both logs were crafted");
            helper.assertTrue(countIn(helper, chest, Items.OAK_PLANKS) + countIn(helper, second, Items.OAK_PLANKS)
                    + countIn(helper, target, Items.OAK_PLANKS) == 3, "The three surplus planks are back in storage");
            ProductionCollectGameTests.cleanUp(scene.level(), scene.workshop(), order.id());
            helper.succeed();
        });
    }

    /**
     * Saved and loaded while a golem has fetched a raw into its pouch and has not finished the step: the fetched ledger and the work come back, and
     * the production finishes from there with the ledger holding on every tick.
     */
    public static void saveAndLoadInMidFetch(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ServerLevel level = scene.level();
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(level).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));
        Map<Item, Integer> start = ProductionLedger.start(helper, List.of(scene.golem()), List.of(scene.player()), scene.id(), List.of(Items.OAK_LOG));
        helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "The chest starts");
        Productions.enableCraftingFor(scene.id());
        ProductionLedger.everyTick(helper, CRAFT_END - 2, scene.id(), order.id(), List.of(scene.golem()), List.of(scene.player()), start);
        boolean[] reloaded = {false};
        for (int tick = 1; tick < CRAFT_END - 1; tick++) {
            helper.runAfterDelay(tick, () -> {
                if (reloaded[0]) {
                    return;
                }
                Productions.of(level, order.id()).ifPresent(production -> {
                    boolean midFetch = production.finished().isEmpty()
                            && production.fetchedOf(new ItemStack(Items.OAK_LOG)) > 0
                            && production.working().stream().anyMatch(work -> work.made() == 0 && work.crafts() > 0);
                    if (!midFetch) {
                        return;
                    }
                    Tag saved = Workshops.CODEC.encodeStart(NbtOps.INSTANCE, Workshops.of(level)).getOrThrow();
                    Workshops back = Workshops.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
                    Production decoded = back.production(order.id()).orElseThrow();
                    helper.assertTrue(decoded.fetchedOf(new ItemStack(Items.OAK_LOG)) == production.fetchedOf(new ItemStack(Items.OAK_LOG)),
                            "The fetched ledger survives the load: " + decoded.fetched() + " against " + production.fetched());
                    helper.assertTrue(decoded.working().equals(production.working()), "The work survives the load: " + decoded.working()
                            + " against " + production.working());
                    Workshops.of(level).putProduction(decoded);
                    reloaded[0] = true;
                });
            });
        }
        helper.runAfterDelay(CRAFT_END - 1, () -> {
            helper.assertTrue(reloaded[0], "The production was saved and loaded while a golem had fetched raws mid-step");
            helper.assertTrue(countIn(helper, ProductionStartGameTests.chestPos(), Items.CHEST) == 1, "The order's chest holds the crafted chest");
            helper.assertTrue(Productions.of(level, order.id()).isEmpty(), "The production is done and gone");
            ProductionCollectGameTests.cleanUp(level, scene.id(), order.id());
            helper.succeed();
        });
    }

    /**
     * Multi-wall claims allow one extra fragmentation slot per produced kind per additional wall: a single wall is preferred with the least waste
     * when it holds the plan, otherwise the fewest blocks across walls are chosen only when their total covers the plan plus fragmentation.
     */
    public static void multiVesselFragmentationBound(GameTestHelper helper) {
        BlockPos a = new BlockPos(0, 0, 0);
        BlockPos b = new BlockPos(1, 0, 0);
        List<BlockPos> aSlates = List.of(new BlockPos(10, 0, 0));
        List<BlockPos> bSlates = List.of(new BlockPos(20, 0, 0));
        // A WallSpace of one slate holds nine slots
        List<WallSpace> two = List.of(new WallSpace(a, aSlates), new WallSpace(b, bSlates));
        List<BlockPos> both = List.of(aSlates.getFirst(), bSlates.getFirst());
        helper.assertTrue(Productions.chooseSlates(two, 10, 2).orElseThrow().equals(both),
                "Ten slots with two kinds fit two walls of nine: 10 plus 2 fragmentation slots is 12");
        helper.assertTrue(Productions.chooseSlates(two, 19, 2).isEmpty(),
                "Nineteen slots with two kinds need 19 plus 2 fragmentation slots, more than the two walls' eighteen");
        helper.assertTrue(Productions.chooseSlates(List.of(new WallSpace(a, aSlates), new WallSpace(b, List.of(bSlates.getFirst(), new BlockPos(21, 0, 0)))), 9, 2)
                        .orElseThrow().equals(aSlates),
                "A single wall with the least waste that holds the plan is chosen");
        ProductionPlan plan = ProductionRecordGameTests.planksPlan();
        helper.assertTrue(plan.slots() == 1 && plan.producedKinds() == 1, "The planks plan needs one slot and one produced kind");
        helper.assertTrue(plan.slotsFor(2) == 2, "Two walls allow one fragmentation slot for its one produced kind");
        helper.succeed();
    }

    /**
     * One golem finishes two parallel orders of the same workshop, each with its own place and archive: both craft and deliver, and all four logs end
     * up in the two chests.
     */
    public static void singleGolemFinishesTwoParallelOrders(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 4));
        ServerLevel level = scene.level();
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        ProductionStartGameTests.linkDesk(helper, scene, ProductionStartGameTests.deskPos(0));
        ProductionStartGameTests.placeClock(helper, ProductionStartGameTests.deskPos(1));
        BlockPos secondArchive = new BlockPos(4, 2, 4);
        WorkshopBuiltPartsGameTests.placeArchiveWall(helper, secondArchive);
        helper.assertTrue(WorkshopBoards.togglePart(scene.player(), level, scene.board(), helper.absolutePos(secondArchive), scene.golem())
                == WorkshopBoards.PartResult.LINKED, "The second archive links");
        BlockPos chest = helper.absolutePos(ProductionStartGameTests.chestPos());
        Order first = new Order(UUID.randomUUID(), new ItemStack(Items.CHEST), 1, 0, Optional.of(chest), Optional.empty(), 0L, false);
        Order second = new Order(UUID.randomUUID(), new ItemStack(Items.CHEST), 1, 0, Optional.of(chest), Optional.empty(), 0L, false);
        Workshops.of(level).update(scene.id(), workshop -> workshop.withOrders(List.of(first, second)));
        helper.assertTrue(scene.tryStart(first).start() == Start.STARTED, "The first order starts");
        helper.assertTrue(scene.tryStart(second).start() == Start.STARTED, "The second order starts beside the first");
        Productions.enableCraftingFor(scene.id());
        helper.runAfterDelay(CRAFT_END, () -> {
            Workshop workshop = scene.workshop();
            helper.assertTrue(workshop.finishedOrder(first.id()).isPresent() && workshop.finishedOrder(second.id()).isPresent(),
                    "Both orders finished, finished " + workshop.finished());
            helper.assertTrue(countIn(helper, ProductionStartGameTests.chestPos(), Items.CHEST) == 2, "The chest holds both crafted chests");
            helper.assertTrue(countIn(helper, ProductionStartGameTests.chestPos(), Items.OAK_LOG) == 0, "Both orders consumed all four logs");
            helper.assertTrue(Productions.of(level, first.id()).isEmpty() && Productions.of(level, second.id()).isEmpty(),
                    "Both productions are gone");
            ProductionCollectGameTests.cleanUp(level, scene.id(), first.id());
            ProductionCollectGameTests.cleanUp(level, scene.id(), second.id());
            helper.succeed();
        });
    }
}
