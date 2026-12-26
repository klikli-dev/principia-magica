// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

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
import com.klikli_dev.principiamagica.content.golem.workshop.silo.SiloBlockEntity;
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
        helper.assertTrue(Productions.tryStart(scene.level(), Workshops.of(scene.level()).get(scene.workshop()).orElseThrow(), order).start()
                == Productions.Start.STARTED, "The production starts");
        Productions.enableCraftingFor(scene.workshop());
        ProductionLedger.everyTick(helper, END - 2, scene.workshop(), order.id(), scene.golems(), scene.players(), start);
        return start;
    }

    /**
     * The chest of the scene holds the crafted chest, which the order takes straight to its container, and the production then returns: the silo is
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
            helper.assertTrue(scene.logsInSilo() == 0, "The silo is empty once the production returns, got " + scene.logsInSilo());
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
                Optional.empty(), 0L);
        startCrafting(helper, scene, order);
        helper.runAfterDelay(END - 1, () -> {
            int delivered = chestCount(helper, SEALED_TARGET, Items.CHEST);
            helper.assertTrue(delivered == 1, "The sealed target holds the crafted chest, got " + delivered);
            helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "The production is done and gone, got " + Productions.of(scene.level(), order.id()));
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
        ProductionPlan changed = new ProductionPlan(plan.outcome(), plan.target(), plan.amount(), plan.depth(), plan.crafts(), plan.silo(), plan.raw(),
                steps, plan.missing(), plan.surplus());
        Workshops.of(level).putProduction(new Production(production.order(), production.workshop(), production.storage(), changed, production.stage(),
                production.silos(), production.collected(), production.carried(), production.finished(), production.working()));
    }

    /** The position of the second work mat of the scenes with two mats, beside the first, see {@link ProductionHandoverGameTests}. */
    private static final BlockPos MAT_TWO = new BlockPos(8, 2, 4);

    /** The board of the handover scenes, relative to the test. */
    private static final BlockPos BOARD = new BlockPos(4, 2, 0);

    /** The first work mat of the handover scenes, relative to the test. */
    private static final BlockPos MAT = new BlockPos(8, 2, 2);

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

    /** The ticks the target waits in its silo before the place comes back, see {@link #targetWaitsInSiloForAPlace}. */
    private static final int WAIT_TICKS = 100;

    /**
     * The target has no place when a golem holds it: the place is taken away at that moment. The target goes back into a silo, the golem and its mat are
     * free, and the production waits in DELIVERING. The order shows the blocker a single-step order shows, and nothing starts anew. Saved and loaded while
     * it waits. When the place is back, a golem delivers the target from the silo, and the production is done.
     */
    public static void targetWaitsInSiloForAPlace(GameTestHelper helper) {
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
            helper.assertTrue(waitingSince[0] >= 0, "The target waited in its silo for a place");
            helper.assertTrue(chestCount(helper, TARGET, Items.CHEST) == 1, "The order got the chest once the place is back, got "
                    + chestCount(helper, TARGET, Items.CHEST));
            helper.assertTrue(siloCount(scene, Items.CHEST) == 0, "The silo is empty once the target is delivered, got " + siloCount(scene, Items.CHEST));
            helper.assertTrue(Productions.of(level, id).isEmpty(), "The production is done and gone, got " + Productions.of(level, id));
            helper.succeed();
        });
    }

    /**
     * The target is made while its place is full and its silo is full: nothing takes it, neither a place nor a silo with room. The planner leaves room for
     * every result, so this is a fault, and the production must not pin its golem and mat: it ends, no golem holds work, and the mat is free again. The
     * filler is dirt, which nothing returns, so the production's silo keeps it: the scene checks the golem and the mat, not the return.
     */
    public static void fullPlaceAndSiloEndTheProduction(GameTestHelper helper) {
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
                    filled[0] = scene.level().getBlockEntity(scene.silo()) instanceof SiloBlockEntity silo
                            && silo.insert(new ItemStack(Items.DIRT), silo.freeSpace()) > 0;
                }
            });
        }
        helper.runAfterDelay(END - 1, () -> {
            helper.assertTrue(filled[0], "A golem held the target while the place and the silo were full");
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
     * What the target waiting for a place shows: DELIVERING, the target in its silo, no golem holding work, a free mat, the order's blocker, and no
     * other production started for the workshop.
     */
    private static void assertWaiting(GameTestHelper helper, ProductionHandoverGameTests.Scene scene, UUID order) {
        ServerLevel level = scene.level();
        Production production = Productions.of(level, order).orElse(null);
        helper.assertTrue(production != null && production.stage() == Production.Stage.DELIVERING, "The production waits in DELIVERING, got " + production);
        helper.assertTrue(siloCount(scene, Items.CHEST) == 1, "The target waits in its silo, got " + siloCount(scene, Items.CHEST));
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
     * Counts the items of the kind in the silo of the scene.
     */
    private static int siloCount(ProductionHandoverGameTests.Scene scene, Item item) {
        return scene.level().getBlockEntity(scene.silo()) instanceof SiloBlockEntity silo ? silo.count(new ItemStack(item)) : 0;
    }

    /**
     * Counts the items of the kind in the chest of the scene.
     */
    static int chestCount(GameTestHelper helper, BlockPos pos, Item item) {
        BlockEntity entity = helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        return entity instanceof Container container ? container.countItem(item) : 0;
    }
}
