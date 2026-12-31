// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionCrafts;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.MemoryModuleTypeRegistry;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlan;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Step;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Work;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveSlateBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Scenes of the crafting flow with the golems' own crafts: the target goes to the order's container, the production returns once it is done, a golem
 * killed with work loses it, a cancel mid-way, and a save and load mid-way. Each scene runs the ledger on every tick, see {@link ProductionLedger}.
 * <p>
 * Crafting takes longer than the collecting scenes, so these run to {@link #END}, and their checks are a tick before it.
 */
public final class ProductionCraftFlowGameTests {

    /** The last tick of a crafting scene. */
    static final int END = 3000;

    /** The first tick the board is sampled in the target scene: the logs are collected by then, the golem crafts after it. */
    private static final int SAMPLE_FROM_TICK = 200;

    /** The chest of the scene, the sorted container the order delivers to, see {@link ProductionHandoverGameTests#build}. */
    private static final BlockPos CHEST = new BlockPos(2, 2, 0);

    /** The empty catch-all chest the order delivers to in its scene. */
    private static final BlockPos TARGET = ProductionHandoverGameTests.CATCH_ALL_REL;

    /** The sorted chest with a seal that the order names as its target in its scene. */
    private static final BlockPos SEALED_TARGET = new BlockPos(2, 2, 4);

    private ProductionCraftFlowGameTests() {
    }

    /**
     * Starts the order and checks the ledger on every tick until the end of the scene. Like {@link ProductionHandoverGameTests#start}, with the crafting
     * end.
     */
    static Map<Item, Integer> startCrafting(GameTestHelper helper, ProductionHandoverGameTests.Scene scene, Order order) {
        Workshops.of(scene.level()).update(scene.workshop(), workshop -> workshop.withOrders(List.of(order)));
        Map<Item, Integer> start = ProductionLedger.start(helper, scene.golems(), scene.players(), scene.workshop(), List.of(Items.OAK_LOG));
        var started = Productions.tryStart(scene.level(), Workshops.of(scene.level()).get(scene.workshop()).orElseThrow(), order);
        helper.assertTrue(started.start() == Productions.Start.STARTED, "The production starts, got " + started);
        Productions.enableCraftingFor(scene.workshop());
        ProductionLedger.everyTick(helper, END - 2, scene.workshop(), order.id(), scene.golems(), scene.players(), start);
        return start;
    }

    /**
     * The chest of the scene holds the crafted chest, which the order takes straight to its container, and the production then returns: the archive is
     * empty and the production is gone.
     */
    public static void craftedTargetGoesToTheOrdersChest(GameTestHelper helper) {
        // The logs chest is sorted to logs and refuses a chest; the empty chest beside it takes the target
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 1,
                List.of(new ProductionHandoverGameTests.Chest(CHEST, null, new ItemStack(Items.OAK_LOG, 2)),
                        new ProductionHandoverGameTests.Chest(TARGET, null)));
        Order order = scene.order(1);
        startCrafting(helper, scene, order);
        // While the golem holds work, the board says the order is crafting: sampled on every tick the work is held
        int[] crafting = {0};
        for (int tick = SAMPLE_FROM_TICK; tick < END - 1; tick++) {
            helper.runAfterDelay(tick, () -> Productions.of(scene.level(), order.id()).ifPresent(production -> {
                if (!production.working().isEmpty()) {
                    OrderAccounting.State state = OrderAccounting.stateOf(scene.level(),
                            Workshops.of(scene.level()).get(scene.workshop()).orElseThrow(), order);
                    helper.assertTrue(state == OrderAccounting.State.CRAFTING, "The order shows as crafting while the golem works, got " + state);
                    crafting[0]++;
                }
            }));
        }
        helper.runAfterDelay(END - 2, () -> helper.assertTrue(crafting[0] > 0, "The golem held work while the board was sampled"));
        helper.runAfterDelay(END - 1, () -> {
            helper.assertTrue(chestCount(helper, TARGET, Items.CHEST) == 1, "The order's chest holds the crafted chest, got " + chestCount(helper, TARGET, Items.CHEST));
            helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "The production is done and gone, got " + Productions.of(scene.level(), order.id()));
            helper.assertTrue(scene.logsInArchive() == 0, "The archive is empty once the production returns, got " + scene.logsInArchive());
            helper.succeed();
        });
    }

    /**
     * The order names a container as its target whose seal does not admit a chest. The player chose the place, so the seal does not decide, as for a
     * single-step run: the chest goes there and the production returns.
     */
    public static void craftedTargetGoesToASealedTarget(GameTestHelper helper) {
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 1,
                List.of(new ProductionHandoverGameTests.Chest(CHEST, null, new ItemStack(Items.OAK_LOG, 2)),
                        new ProductionHandoverGameTests.Chest(SEALED_TARGET, SealGameTests.itemsConfig(Items.COBBLESTONE))));
        Order order = new Order(UUID.randomUUID(), new ItemStack(Items.CHEST), 1, 0, Optional.of(helper.absolutePos(SEALED_TARGET)),
                Optional.empty(), 0L, false);
        startCrafting(helper, scene, order);
        helper.runAfterDelay(END - 1, () -> {
            int delivered = chestCount(helper, SEALED_TARGET, Items.CHEST);
            helper.assertTrue(delivered == 1, "The sealed target holds the crafted chest, got " + delivered);
            helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "The production is done and gone, got " + Productions.of(scene.level(), order.id()));
            helper.succeed();
        });
    }

    /**
     * A two-step production (chest order of 4, so the chest step is 4 crafts in one work) at one mat: the golem is never seated and never crafts
     * while not on the mat block (fetching from chest or archive, storing in archive, delivering, or walking onto the mat), stays seated on the mat centre
     * without a break from its first seated tick of that 4-craft work through its last craft (making one trip to store instead of one per craft), and
     * stands within 5 ticks of the order finishing and stays standing for 40 ticks.
     */
    public static void seatedOnlyWhileCraftingAtMat(GameTestHelper helper) {
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 1,
                List.of(new ProductionHandoverGameTests.Chest(CHEST, null, new ItemStack(Items.OAK_LOG, 8)),
                        new ProductionHandoverGameTests.Chest(TARGET, null)));
        Order order = scene.order(4);
        startCrafting(helper, scene, order);
        GolemEntity golem = scene.golems().getFirst();
        BlockPos mat = helper.absolutePos(MAT);
        boolean[] sawOffMat = {false};
        boolean[] trackingBatch = {false};
        boolean[] batchFinished = {false};
        int[] batchStep = {-1};
        int[] maxBatchCrafts = {0};
        int[] storeTripsForBatch = {0};
        boolean[] wasStoring = {false};
        int[] doneTick = {-1};
        int[] stoodTick = {-1};
        boolean[] stayedStanding = {true};
        int[] standingTicks = {0};
        int[] lastMade = {-1};
        int[] lastStep = {-1};
        helper.onEachTick(() -> {
            boolean onMat = MoveToAndInteract.isOnBlock(golem, mat);
            boolean seated = golem.isSeated();
            if (!onMat) {
                sawOffMat[0] = true;
                helper.assertTrue(!seated, "Golem was seated at tick " + helper.getTick() + " while not on the mat at " + golem.position() + " mat=" + mat);
            }

            Optional<Production> production = Productions.of(scene.level(), order.id());
            Optional<Work> work = production.flatMap(found -> found.workOf(golem.getUUID()));
            if (work.isPresent()) {
                int step = work.get().step();
                int made = work.get().made();
                if (step == lastStep[0] && lastMade[0] >= 0 && made > lastMade[0]) {
                    helper.assertTrue(onMat,
                            "Golem crafted at tick " + helper.getTick() + " while not on the mat at " + golem.position() + " mat=" + mat);
                }
                lastStep[0] = step;
                lastMade[0] = made;
            } else {
                lastStep[0] = -1;
                lastMade[0] = -1;
            }
            if (!trackingBatch[0] && work.isPresent() && work.get().crafts() >= 3 && seated && onMat) {
                trackingBatch[0] = true;
                batchStep[0] = work.get().step();
                maxBatchCrafts[0] = work.get().crafts();
            }
            if (trackingBatch[0] && !batchFinished[0]) {
                if (work.isPresent() && work.get().step() == batchStep[0] && work.get().crafts() > 0) {
                    maxBatchCrafts[0] = Math.max(maxBatchCrafts[0], work.get().crafts());
                    helper.assertTrue(seated,
                            "Golem stood up at tick " + helper.getTick() + " during batch with " + work.get().crafts() + " crafts remaining");
                    helper.assertTrue(onMat,
                            "Golem drifted off the mat at tick " + helper.getTick() + " during batch at " + golem.position());
                } else {
                    batchFinished[0] = true;
                }
            }
            if (batchFinished[0] && work.isPresent() && work.get().step() == batchStep[0] && !work.get().outputs().isEmpty()) {
                if (!onMat && !wasStoring[0]) {
                    wasStoring[0] = true;
                    storeTripsForBatch[0]++;
                }
            } else if (wasStoring[0] && (work.isEmpty() || work.get().outputs().isEmpty() || work.get().step() != batchStep[0])) {
                wasStoring[0] = false;
            }

            if (doneTick[0] < 0 && production.isEmpty()) {
                doneTick[0] = (int) helper.getTick();
            }
            if (doneTick[0] >= 0) {
                if (stoodTick[0] < 0 && !seated) {
                    stoodTick[0] = (int) helper.getTick();
                }
                if (stoodTick[0] >= 0 && standingTicks[0] < 40) {
                    if (seated) {
                        stayedStanding[0] = false;
                    }
                    standingTicks[0]++;
                }
            }
        });
        helper.runAfterDelay(END - 1, () -> {
            helper.assertTrue(chestCount(helper, TARGET, Items.CHEST) == 4, "The target chest holds all 4 crafted chests, got " + chestCount(helper, TARGET, Items.CHEST));
            helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "The production is done and gone");
            helper.assertTrue(sawOffMat[0], "Expected to observe ticks off the mat");
            helper.assertTrue(trackingBatch[0] && batchFinished[0] && maxBatchCrafts[0] >= 3,
                    "Expected a seated batch of >= 3 crafts on the mat, tracking=" + trackingBatch[0] + " finished=" + batchFinished[0] + " max=" + maxBatchCrafts[0]);
            helper.assertTrue(storeTripsForBatch[0] == 1, "Expected 1 trip to store the batch results, got " + storeTripsForBatch[0]);
            helper.assertTrue(doneTick[0] >= 0, "Expected the order to finish");
            helper.assertTrue(stoodTick[0] >= 0 && stoodTick[0] - doneTick[0] <= 5,
                    "Expected golem to stand within 5 ticks after finish, delta=" + (stoodTick[0] - doneTick[0]));
            helper.assertTrue(standingTicks[0] >= 40 && stayedStanding[0],
                    "Expected golem to stay standing for 40 ticks after finish, ticks=" + standingTicks[0]);
            helper.succeed();
        });
    }

    /**
     * A production whose only mat is walled off never lets the golem sit beside the mat or craft off it, and marks the mat unreachable instead of
     * hanging silently.
     */
    public static void unreachableMatMarksUnreachable(GameTestHelper helper) {
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 1,
                List.of(new ProductionHandoverGameTests.Chest(CHEST, null, new ItemStack(Items.OAK_LOG, 2)),
                        new ProductionHandoverGameTests.Chest(TARGET, null)));
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                helper.setBlock(MAT.offset(dx, 0, dz), Blocks.STONE);
                helper.setBlock(MAT.offset(dx, 1, dz), Blocks.STONE);
                helper.setBlock(MAT.offset(dx, 2, dz), Blocks.STONE);
            }
        }
        helper.setBlock(MAT.above(2), Blocks.STONE);
        Order order = scene.order(1);
        startCrafting(helper, scene, order);
        GolemEntity golem = scene.golems().getFirst();
        BlockPos mat = helper.absolutePos(MAT);
        boolean[] sawUnreachable = {false};
        helper.onEachTick(() -> {
            helper.assertTrue(!golem.isSeated(),
                    "Golem must never sit for an unreachable mat, pos=" + golem.position() + " mat=" + mat);
            sawUnreachable[0] |= MoveToAndInteract.isUnreachable(golem, mat);
        });
        helper.runAfterDelay(END - 1, () -> {
            helper.assertTrue(sawUnreachable[0], "Expected the walled-off mat to be marked unreachable");
            helper.assertTrue(chestCount(helper, TARGET, Items.CHEST) == 0, "No chest should be crafted without reaching the mat");
            helper.succeed();
        });
    }

    /**
     * A floating work mat with no solid block underneath cannot be stood on, so the golem crafts beside it instead of stalling the order.
     */
    public static void floatingMatCraftsBesideIt(GameTestHelper helper) {
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 1,
                List.of(new ProductionHandoverGameTests.Chest(CHEST, null, new ItemStack(Items.OAK_LOG, 2)),
                        new ProductionHandoverGameTests.Chest(TARGET, null)));
        helper.setBlock(MAT.below(), Blocks.AIR);
        Order order = scene.order(1);
        startCrafting(helper, scene, order);
        GolemEntity golem = scene.golems().getFirst();
        BlockPos mat = helper.absolutePos(MAT);
        boolean[] satBesideMat = {false};
        helper.onEachTick(() -> {
            if (golem.isSeated() && !MoveToAndInteract.isOnBlock(golem, mat) && MoveToAndInteract.isInReach(golem, mat)) {
                satBesideMat[0] = true;
            }
        });
        helper.runAfterDelay(END - 1, () -> {
            helper.assertTrue(satBesideMat[0], "Expected the golem to sit beside the floating mat");
            helper.assertTrue(chestCount(helper, TARGET, Items.CHEST) == 1,
                    "Expected the order's chest to be crafted beside the floating mat, got " + chestCount(helper, TARGET, Items.CHEST));
            helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "The production is done and gone");
            helper.succeed();
        });
    }

    /**
     * A two-step production of 9 wooden pickaxes (sticks from planks, then pickaxes from planks and sticks; inputs take 2 slots, 9 unstackable outputs
     * exceed the 7 remaining slots): the golem stores part-way when the pouch fills after craft 7, returns to finish the remaining 2 crafts, and the
     * ledger accounts for every item on every tick.
     */
    public static void pouchFullStoresMidBatch(GameTestHelper helper) {
        ItemStack pickaxeTablet = CraftingGameTests.tablet(helper,
                Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS,
                null, Items.STICK, null,
                null, Items.STICK, null);
        ItemStack stickTablet = CraftingGameTests.tablet(helper,
                Items.OAK_PLANKS, null, null,
                Items.OAK_PLANKS, null, null,
                null, null, null);
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 1,
                List.of(new ProductionHandoverGameTests.Chest(CHEST, null, new ItemStack(Items.OAK_PLANKS, 37)),
                        new ProductionHandoverGameTests.Chest(TARGET, null)),
                List.of(pickaxeTablet));
        // 9 unstackable pickaxes need 9 slots plus one for sticks: a clay archive alone has only 9, so link a second one
        BlockPos secondArchive = new BlockPos(8, 2, 4);
        WorkshopBuiltPartsGameTests.placeArchiveWall(helper, secondArchive);
        BlockPos boardPos = Workshops.of(scene.level()).get(scene.workshop()).orElseThrow().board().orElseThrow().pos();
        helper.assertTrue(WorkshopBoards.togglePart(scene.players().getFirst(), scene.level(), boardPos, helper.absolutePos(secondArchive),
                scene.golems().getFirst()) == WorkshopBoards.PartResult.LINKED, "A second archive links for the pickaxe slots");
        WorkshopRecipeGameTests.shelf(helper).addTablet(stickTablet);
        Order order = new Order(UUID.randomUUID(), new ItemStack(Items.WOODEN_PICKAXE), 9, 0, Optional.empty(), Optional.empty(), 0L, false);
        Workshops.of(scene.level()).update(scene.workshop(), workshop -> workshop.withOrders(List.of(order)));
        Map<Item, Integer> start = ProductionLedger.start(helper, scene.golems(), scene.players(), scene.workshop(),
                List.of(Items.OAK_PLANKS, Items.STICK, Items.WOODEN_PICKAXE));
        var started = Productions.tryStart(scene.level(), Workshops.of(scene.level()).get(scene.workshop()).orElseThrow(), order);
        helper.assertTrue(started.start() == Productions.Start.STARTED, "The production starts, got " + started);
        Productions.enableCraftingFor(scene.workshop());
        ProductionLedger.everyTick(helper, END - 2, scene.workshop(), order.id(), scene.golems(), scene.players(), start);
        GolemEntity golem = scene.golems().getFirst();
        BlockPos mat = helper.absolutePos(MAT);
        boolean[] storedMidBatch = {false};
        helper.onEachTick(() -> Productions.of(scene.level(), order.id()).flatMap(p -> p.workOf(golem.getUUID())).ifPresent(work -> {
            if (work.crafts() > 0 && !work.outputs().isEmpty() && !MoveToAndInteract.isInReach(golem, mat)) {
                storedMidBatch[0] = true;
            }
        }));
        helper.runAfterDelay(END - 1, () -> {
            int pickaxes = chestCount(helper, TARGET, Items.WOODEN_PICKAXE);
            helper.assertTrue(storedMidBatch[0], "Expected the golem to leave the mat mid-batch to store results when the pouch filled");
            helper.assertTrue(pickaxes == 9, "The target chest holds all 9 crafted pickaxes, got " + pickaxes);
            helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "The production is done and gone");
            helper.succeed();
        });
    }

    /**
     * Cancelling an order while a golem holds multiple crafts' results in its pouch mid-batch: the golem stands up and every item is accounted for.
     */
    public static void cancelMidBatchConservesItems(GameTestHelper helper) {
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 1,
                List.of(new ProductionHandoverGameTests.Chest(CHEST, null, new ItemStack(Items.OAK_LOG, 8)),
                        new ProductionHandoverGameTests.Chest(TARGET, null)));
        Order order = scene.order(4);
        startCrafting(helper, scene, order);
        GolemEntity golem = scene.golems().getFirst();
        boolean[] cancelled = {false};
        int[] cancelTick = {-1};
        boolean[] stoodAfterCancel = {false};
        helper.onEachTick(() -> {
            if (!cancelled[0]) {
                Productions.of(scene.level(), order.id()).flatMap(p -> p.workOf(golem.getUUID())).ifPresent(work -> {
                    if (work.made() >= 2 && work.crafts() > 0 && !work.outputs().isEmpty()) {
                        Productions.end(scene.level(), order.id());
                        cancelled[0] = true;
                        cancelTick[0] = (int) helper.getTick();
                    }
                });
            } else if (!golem.isSeated() && helper.getTick() - cancelTick[0] <= 5) {
                stoodAfterCancel[0] = true;
            }
        });
        helper.runAfterDelay(END - 1, () -> {
            helper.assertTrue(cancelled[0], "Expected to cancel mid-batch with >= 2 crafts made and crafts left");
            helper.assertTrue(stoodAfterCancel[0], "Golem should stand up within 5 ticks of cancel");
            helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "The cancelled production is gone");
            helper.succeed();
        });
    }

    /**
     * Breaking the mat while a golem holds multiple crafts' results in its pouch mid-batch: the golem stands up and every item is accounted for.
     */
    public static void brokenMatMidBatchConservesItems(GameTestHelper helper) {
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 1,
                List.of(new ProductionHandoverGameTests.Chest(CHEST, null, new ItemStack(Items.OAK_LOG, 8)),
                        new ProductionHandoverGameTests.Chest(TARGET, null)));
        Order order = scene.order(4);
        startCrafting(helper, scene, order);
        GolemEntity golem = scene.golems().getFirst();
        boolean[] broken = {false};
        int[] brokenTick = {-1};
        boolean[] stoodAfterBreak = {false};
        helper.onEachTick(() -> {
            if (!broken[0]) {
                Productions.of(scene.level(), order.id()).flatMap(p -> p.workOf(golem.getUUID())).ifPresent(work -> {
                    if (work.made() >= 2 && work.crafts() > 0 && !work.outputs().isEmpty()) {
                        helper.setBlock(MAT, Blocks.AIR);
                        broken[0] = true;
                        brokenTick[0] = (int) helper.getTick();
                    }
                });
            } else if (!golem.isSeated() && helper.getTick() - brokenTick[0] <= 5) {
                stoodAfterBreak[0] = true;
            }
        });
        helper.runAfterDelay(END - 1, () -> {
            helper.assertTrue(broken[0], "Expected to break the mat mid-batch with >= 2 crafts made and crafts left");
            helper.assertTrue(stoodAfterBreak[0], "Golem should stand up within 5 ticks of breaking the mat");
            helper.succeed();
        });
    }

    /**
     * Two golems on a two-step order where the first holds all results of step 0 in its pouch until its batch finishes: the second waits without giving
     * up, and the order completes with every item conserved.
     */
    public static void twoGolemsWaitForBatchResults(GameTestHelper helper) {
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 2,
                List.of(new ProductionHandoverGameTests.Chest(CHEST, null, new ItemStack(Items.OAK_LOG, 4)),
                        new ProductionHandoverGameTests.Chest(TARGET, null)));
        Order order = scene.order(2);
        startCrafting(helper, scene, order);
        helper.runAfterDelay(END - 1, () -> {
            helper.assertTrue(chestCount(helper, TARGET, Items.CHEST) == 2, "Both chests are delivered, got " + chestCount(helper, TARGET, Items.CHEST));
            helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "The production is done and gone");
            helper.succeed();
        });
    }

    /**
     * A golem killed while it holds logs and a claim: its work ends, the golem no longer holds the work, and the production ends with its items on the
     * ground or in the storage. The ledger holds on every tick.
     */
    public static void golemKilledWithInputsLosesItsWork(GameTestHelper helper) {
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 2,
                List.of(new ProductionHandoverGameTests.Chest(CHEST, null, new ItemStack(Items.OAK_LOG, 4))));
        Order order = scene.order(1);
        startCrafting(helper, scene, order);
        // Whichever golem first holds inputs of its work is killed with them; the other golems go on
        for (GolemEntity golem : scene.golems()) {
            ProductionHandoverGameTests.killWhen(helper, golem, 1, () -> ProductionCrafts.working(golem) && !golem.getPouch().isEmpty());
        }
        helper.runAfterDelay(END - 1, () -> {
            for (GolemEntity golem : scene.golems()) {
                helper.assertTrue(golem.isRemoved() || !ProductionCrafts.working(golem), "A killed golem holds no work");
            }
            helper.assertTrue(Productions.of(scene.level(), order.id()).map(Production::stage).orElse(Production.Stage.RETURNING) != Production.Stage.CRAFTING,
                    "The production with the lost work is not crafting any more, got " + Productions.of(scene.level(), order.id()));
            helper.succeed();
        });
    }

    /**
     * The order is cancelled while the golems craft: they finish nothing more, and the ledger keeps the crafts already made.
     */
    public static void cancelWhileCrafting(GameTestHelper helper) {
        // The target has a place, so the golems keep crafting until the cancel
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 2,
                List.of(new ProductionHandoverGameTests.Chest(CHEST, null, new ItemStack(Items.OAK_LOG, 4)),
                        new ProductionHandoverGameTests.Chest(TARGET, null)));
        Order order = scene.order(1);
        startCrafting(helper, scene, order);
        ServerLevel level = scene.level();
        // The order is cancelled on the first tick a golem holds work: the golems are mid-way when it stops
        boolean[] cancelled = {false};
        for (int tick = SAMPLE_FROM_TICK; tick < END - 1; tick++) {
            helper.runAfterDelay(tick, () -> {
                if (!cancelled[0] && Productions.of(level, order.id()).map(production -> !production.working().isEmpty()).orElse(false)) {
                    helper.assertTrue(Productions.of(level, order.id()).map(Production::stage).orElse(null) == Production.Stage.CRAFTING,
                            "The production crafts when the order is cancelled, got " + Productions.of(level, order.id()));
                    Productions.end(level, order.id());
                    cancelled[0] = true;
                }
            });
        }
        helper.runAfterDelay(END - 1, () -> {
            helper.assertTrue(cancelled[0], "A golem held work to cancel");
            helper.assertTrue(Productions.of(level, order.id()).map(production -> production.working().isEmpty()).orElse(true),
                    "No golem works on a cancelled production");
            helper.succeed();
        });
    }

    /** The tick of the cancel, while the golems craft. */
    private static final int CANCEL = 900;

    /**
     * The workshop is saved and loaded while the golems craft: the work is in the saved record, and the loaded production keeps it.
     */
    public static void saveAndLoadWhileCrafting(GameTestHelper helper) {
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 2,
                List.of(new ProductionHandoverGameTests.Chest(CHEST, null, new ItemStack(Items.OAK_LOG, 4))));
        Order order = scene.order(1);
        startCrafting(helper, scene, order);
        helper.runAfterDelay(CANCEL, () -> ProductionHandoverGameTests.saveAndLoad(helper, scene.level(), scene.workshop()));
        // Each work the loaded productions hold belongs to a golem of the scene: nothing is left hanging over the load
        helper.runAfterDelay(END - 1, () -> {
            // Saved data is shared by every scene of the run: only the productions of this scene's workshop are its own
            for (Production production : Workshops.of(scene.level()).productions()) {
                if (!production.workshop().equals(scene.workshop())) {
                    continue;
                }
                for (Work work : production.working()) {
                    helper.assertTrue(scene.golems().stream().anyMatch(golem -> golem.getUUID().equals(work.golem())),
                            "A work after the load belongs to a golem of the scene, got " + work);
                }
            }
            helper.succeed();
        });
    }

    /**
     * The step's recipe is gone while a golem holds its work, as after a tablet is removed: the production ends, no golem holds work any more, and the
     * production is not crafting. The ledger holds on every tick, so the golem's items go back as leftovers.
     */
    public static void recipeGoneEndsTheWork(GameTestHelper helper) {
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 2,
                List.of(new ProductionHandoverGameTests.Chest(CHEST, null, new ItemStack(Items.OAK_LOG, 4)),
                        new ProductionHandoverGameTests.Chest(TARGET, null)));
        Order order = scene.order(1);
        startCrafting(helper, scene, order);
        ServerLevel level = scene.level();
        int[] forgotten = {0};
        for (int tick = SAMPLE_FROM_TICK; tick < END - 1; tick++) {
            helper.runAfterDelay(tick, () -> {
                if (forgotten[0] == 0) {
                    Productions.of(level, order.id()).filter(production -> !production.working().isEmpty()).ifPresent(production -> {
                        forgetRecipe(level, order.id(), production.working().get(0).step());
                        forgotten[0]++;
                    });
                }
            });
        }
        // The production ends at once, and the order's production starts again from the recipes that are left: the chest is made and delivered
        helper.runAfterDelay(END - 1, () -> {
            helper.assertTrue(forgotten[0] > 0, "A golem held work whose recipe was forgotten");
            for (GolemEntity golem : scene.golems()) {
                helper.assertTrue(!ProductionCrafts.working(golem), "No golem holds work at the end: " + golem.getUUID());
            }
            helper.assertTrue(chestCount(helper, TARGET, Items.CHEST) == 1, "The order got its chest, got " + chestCount(helper, TARGET, Items.CHEST));
            helper.assertTrue(Productions.of(level, order.id()).isEmpty(), "The production is done and gone, got " + Productions.of(level, order.id()));
            helper.succeed();
        });
    }

    /**
     * The production's plan with the recipe of the step replaced by one that no recipe makes: the step can no longer be resolved.
     */
    private static void forgetRecipe(ServerLevel level, UUID order, int index) {
        Production production = Productions.of(level, order).orElseThrow();
        ProductionPlan plan = production.plan();
        List<Step> steps = new ArrayList<>(plan.steps());
        Step planned = steps.get(index);
        steps.set(index, new Step("gone#0", planned.machine(), planned.crafts(), planned.level(), planned.consumes(), planned.produces(), planned.after()));
        ProductionPlan changed = new ProductionPlan(plan.outcome(), plan.target(), plan.amount(), plan.depth(), plan.crafts(), plan.slots(), plan.raw(),
                steps, plan.missing(), plan.surplus());
        Workshops.of(level).putProduction(new Production(production.order(), production.workshop(), production.storage(), changed, production.stage(),
                production.slates(), production.fetched(), production.finished(), production.working(), production.running()));
    }

    /** The position of the second work mat of the scenes with two mats, beside the first, see {@link ProductionHandoverGameTests}. */
    private static final BlockPos MAT_TWO = new BlockPos(8, 2, 4);

    /** The board of the handover scenes, relative to the test. */
    private static final BlockPos BOARD = new BlockPos(4, 2, 0);

    /** The first work mat of the handover scenes, relative to the test. */
    private static final BlockPos MAT = new BlockPos(8, 2, 6);

    /**
     * Places a work mat at the position and links it to the workshop, or unlinks it when it is linked already: the player's board toggle.
     *
     * @return the result of the toggle
     */
    private static WorkshopBoards.PartResult toggleMat(GameTestHelper helper, ProductionHandoverGameTests.Scene scene, BlockPos rel, boolean place) {
        if (place) {
            helper.setBlock(rel, BlockRegistry.WORK_MAT.get());
        }
        return WorkshopBoards.togglePart(scene.players().get(0), scene.level(), helper.absolutePos(BOARD), helper.absolutePos(rel), scene.golems().get(0));
    }

    /**
     * Three golems and two work mats: two steps that are ready at once craft at both mats together, and the ledger holds on every tick. The chest is
     * delivered to its place.
     */
    public static void threeGolemsTwoMatsCraftTogether(GameTestHelper helper) {
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 3,
                List.of(new ProductionHandoverGameTests.Chest(CHEST, null, new ItemStack(Items.OAK_LOG, 4)),
                        new ProductionHandoverGameTests.Chest(TARGET, null)));
        helper.assertTrue(toggleMat(helper, scene, MAT_TWO, true) == WorkshopBoards.PartResult.LINKED, "The second mat links");
        Order order = scene.order(1);
        startCrafting(helper, scene, order);
        ServerLevel level = scene.level();
        int[] together = {0};
        boolean[] woken = {false};
        for (int tick = 1; tick < END - 1; tick++) {
            helper.runAfterDelay(tick, () -> Productions.of(level, order.id()).ifPresent(production -> {
                // The golems scan for crafts again once their rescan cooldown runs out, at a phase the collecting left them in: the scene wakes them
                // when the crafts start, so that both golems claim a step within a few ticks, whatever the phase was. Without it, the first golem may
                // finish its step before the second one scans, and the two never work together.
                if (!woken[0] && production.stage() == Production.Stage.CRAFTING) {
                    for (GolemEntity golem : scene.golems()) {
                        golem.getBrain().eraseMemory(MemoryModuleTypeRegistry.CRAFT_PRODUCTION_WORK_COOLDOWN.value());
                    }
                    woken[0] = true;
                }
                if (production.working().size() >= 2) {
                    together[0]++;
                }
            }));
        }
        helper.runAfterDelay(END - 1, () -> {
            helper.assertTrue(together[0] > 0, "Two golems craft at two mats at once, got " + Productions.of(level, order.id()).map(Production::working)
                    .orElse(List.of()) + " on the last tick");
            helper.assertTrue(chestCount(helper, TARGET, Items.CHEST) == 1, "The order got its chest, got " + chestCount(helper, TARGET, Items.CHEST)
                    + ", the production " + Productions.of(level, order.id()));
            helper.succeed();
        });
    }

    /**
     * The only mat of the workshop is taken away while the golems craft: no golem claims a new craft, and the production goes on once the mat is linked
     * again. The ledger holds on every tick, and the order gets its chest.
     */
    public static void matTakenAwayThenPlacedAgain(GameTestHelper helper) {
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 2,
                List.of(new ProductionHandoverGameTests.Chest(CHEST, null, new ItemStack(Items.OAK_LOG, 4)),
                        new ProductionHandoverGameTests.Chest(TARGET, null)));
        Order order = scene.order(1);
        startCrafting(helper, scene, order);
        ServerLevel level = scene.level();
        helper.runAfterDelay(CANCEL, () -> helper.assertTrue(toggleMat(helper, scene, MAT, false) == WorkshopBoards.PartResult.UNLINKED,
                "The mat is taken away"));
        helper.runAfterDelay(CANCEL + 400, () -> helper.assertTrue(toggleMat(helper, scene, MAT, false) == WorkshopBoards.PartResult.LINKED,
                "The mat is placed again"));
        helper.runAfterDelay(END - 1, () -> {
            helper.assertTrue(chestCount(helper, TARGET, Items.CHEST) == 1, "The order got its chest, got " + chestCount(helper, TARGET, Items.CHEST));
            helper.assertTrue(Productions.of(level, order.id()).isEmpty(), "The production is done and gone, got " + Productions.of(level, order.id()));
            helper.succeed();
        });
    }

    /** The ticks the target waits in its archive before the place comes back, see {@link #targetWaitsInArchiveForAPlace}. */
    private static final int WAIT_TICKS = 100;

    /**
     * The target has no place when a golem holds it: the place is taken away at that moment. The target goes back into an archive, the golem and its mat are
     * free, and the production waits in DELIVERING. The order shows the blocker a single-step order shows, and nothing starts anew. Saved and loaded while
     * it waits. When the place is back, a golem delivers the target from the archive, and the production is done.
     */
    public static void targetWaitsInArchiveForAPlace(GameTestHelper helper) {
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 2,
                List.of(new ProductionHandoverGameTests.Chest(CHEST, null, new ItemStack(Items.OAK_LOG, 4)),
                        new ProductionHandoverGameTests.Chest(TARGET, null)));
        Order order = scene.order(1);
        startCrafting(helper, scene, order);
        ServerLevel level = scene.level();
        UUID id = order.id();
        long[] removedAt = {-1};
        long[] waitingSince = {-1};
        boolean[] restored = {false};
        for (int tick = SAMPLE_FROM_TICK; tick < END - 1; tick++) {
            helper.runAfterDelay(tick, () -> {
                long now = helper.getTick();
                if (removedAt[0] < 0 && Productions.of(level, id).map(ProductionCraftFlowGameTests::holdsTarget).orElse(false)) {
                    helper.setBlock(TARGET, Blocks.AIR);
                    removedAt[0] = now;
                }
                if (removedAt[0] >= 0 && waitingSince[0] < 0 && Productions.of(level, id).map(production -> production.stage() == Production.Stage.DELIVERING)
                        .orElse(false)) {
                    waitingSince[0] = now;
                }
                if (waitingSince[0] >= 0 && now == waitingSince[0] + WAIT_TICKS / 2) {
                    ProductionHandoverGameTests.saveAndLoad(helper, level, scene.workshop());
                }
                if (waitingSince[0] >= 0 && now == waitingSince[0] + WAIT_TICKS - 1) {
                    assertWaiting(helper, scene, id);
                }
                if (waitingSince[0] >= 0 && !restored[0] && now == waitingSince[0] + WAIT_TICKS) {
                    StorageGameTests.chest(helper, TARGET);
                    restored[0] = true;
                }
            });
        }
        helper.runAfterDelay(END - 1, () -> {
            helper.assertTrue(waitingSince[0] >= 0, "The target waited in its archive for a place");
            helper.assertTrue(chestCount(helper, TARGET, Items.CHEST) == 1, "The order got the chest once the place is back, got "
                    + chestCount(helper, TARGET, Items.CHEST));
            helper.assertTrue(archiveCount(scene, Items.CHEST) == 0, "The archive is empty once the target is delivered, got " + archiveCount(scene, Items.CHEST));
            helper.assertTrue(Productions.of(level, id).isEmpty(), "The production is done and gone, got " + Productions.of(level, id));
            helper.succeed();
        });
    }

    /**
     * The target is made while its place is full and its archive is full: nothing takes it, neither a place nor an archive with room. The planner leaves room for
     * every result, so this is a fault, and the production must not pin its golem and mat: it ends, no golem holds work, and the mat is free again. The
     * filler is dirt, which nothing returns, so the production's archive keeps it: the scene checks the golem and the mat, not the return.
     */
    public static void fullPlaceAndArchiveEndTheProduction(GameTestHelper helper) {
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 2,
                List.of(new ProductionHandoverGameTests.Chest(CHEST, null, new ItemStack(Items.OAK_LOG, 4)),
                        new ProductionHandoverGameTests.Chest(TARGET, null)));
        Order order = scene.order(1);
        startCrafting(helper, scene, order);
        ServerLevel level = scene.level();
        UUID id = order.id();
        boolean[] filled = {false};
        for (int tick = 1; tick < END - 1; tick++) {
            helper.runAfterDelay(tick, () -> {
                if (!filled[0] && Productions.of(level, id).map(ProductionCraftFlowGameTests::holdsTarget).orElse(false)) {
                    fillWith(helper, TARGET);
                    filled[0] = scene.level().getBlockEntity(scene.archive()) instanceof ArchiveSlateBlockEntity archive
                            && archive.insert(new ItemStack(Items.DIRT), archive.freeSlots() * 64) > 0;
                }
            });
        }
        helper.runAfterDelay(END - 1, () -> {
            helper.assertTrue(filled[0], "A golem held the target while the place and the archive were full");
            helper.assertTrue(scene.golems().stream().noneMatch(ProductionCrafts::working), "No golem holds the target with its mat: it is stranded no more");
            helper.assertTrue(Productions.of(level, id).map(production -> production.stage() != Production.Stage.CRAFTING).orElse(true),
                    "The production that could not deliver is not crafting any more, got " + Productions.of(level, id));
            helper.assertTrue(ProductionCrafts.anyFreeMat(level, Workshops.of(level).get(scene.workshop()).orElseThrow()),
                    "The mat is free once the production ends");
            helper.succeed();
        });
    }

    /**
     * Fills every slot of the container at the position with dirt: a full place takes nothing.
     */
    private static void fillWith(GameTestHelper helper, BlockPos rel) {
        if (helper.getLevel().getBlockEntity(helper.absolutePos(rel)) instanceof Container container) {
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                container.setItem(slot, new ItemStack(Items.DIRT, 64));
            }
        }
    }

    /**
     * What the target waiting for a place shows: DELIVERING, the target in its archive, no golem holding work, a free mat, the order's blocker, and no
     * other production started for the workshop.
     */
    private static void assertWaiting(GameTestHelper helper, ProductionHandoverGameTests.Scene scene, UUID order) {
        ServerLevel level = scene.level();
        Production production = Productions.of(level, order).orElse(null);
        helper.assertTrue(production != null && production.stage() == Production.Stage.DELIVERING, "The production waits in DELIVERING, got " + production);
        helper.assertTrue(archiveCount(scene, Items.CHEST) == 1, "The target waits in its archive, got " + archiveCount(scene, Items.CHEST));
        helper.assertTrue(scene.golems().stream().noneMatch(ProductionCrafts::working), "No golem holds the target while it waits");
        var workshop = Workshops.of(level).get(scene.workshop()).orElseThrow();
        helper.assertTrue(ProductionCrafts.anyFreeMat(level, workshop), "The mat is free while the target waits");
        OrderAccounting.State state = OrderAccounting.stateOf(level, workshop, workshop.order(order).orElseThrow());
        helper.assertTrue(state == OrderAccounting.State.NO_ACCEPTOR, "The order shows the blocker of a missing place, got " + state);
        long productions = Workshops.of(level).productions().stream().filter(found -> found.workshop().equals(scene.workshop())).count();
        helper.assertTrue(productions == 1, "Nothing starts anew while the target waits, got " + productions);
    }

    /**
     * Whether a work of the production holds the target among its outputs.
     */
    private static boolean holdsTarget(Production production) {
        return production.working().stream().anyMatch(work -> work.outputs().stream().anyMatch(output -> output.item().is(Items.CHEST)));
    }

    /**
     * Counts the items of the kind in the archive of the scene.
     */
    private static int archiveCount(ProductionHandoverGameTests.Scene scene, Item item) {
        return scene.level().getBlockEntity(scene.archive()) instanceof ArchiveSlateBlockEntity archive ? archive.count(new ItemStack(item)) : 0;
    }

    /**
     * Counts the items of the kind in the chest of the scene.
     */
    static int chestCount(GameTestHelper helper, BlockPos pos, Item item) {
        BlockEntity entity = helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        return entity instanceof Container container ? container.countItem(item) : 0;
    }
}
