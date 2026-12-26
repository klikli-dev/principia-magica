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
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlan;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Step;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Work;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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

    private ProductionCraftFlowGameTests() {
    }

    /**
     * Starts the order and checks the ledger on every tick until the end of the scene. Like {@link ProductionHandoverGameTests#start}, with the crafting
     * end.
     */
    private static Map<Item, Integer> startCrafting(GameTestHelper helper, ProductionHandoverGameTests.Scene scene, Order order) {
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
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 2,
                List.of(new ProductionHandoverGameTests.Chest(CHEST, null, new ItemStack(Items.OAK_LOG, 4))));
        Order order = scene.order(1);
        startCrafting(helper, scene, order);
        ServerLevel level = scene.level();
        helper.runAfterDelay(CANCEL, () -> {
            helper.assertTrue(Productions.of(level, order.id()).map(Production::stage).orElse(null) == Production.Stage.CRAFTING,
                    "The production crafts when the order is cancelled, got " + Productions.of(level, order.id()));
            Productions.end(level, order.id());
        });
        helper.runAfterDelay(END - 1, () -> {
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
            for (Production production : Workshops.of(scene.level()).productions()) {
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

    /**
     * Counts the items of the kind in the chest of the scene.
     */
    private static int chestCount(GameTestHelper helper, BlockPos pos, Item item) {
        BlockEntity entity = helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        return entity instanceof Container container ? container.countItem(item) : 0;
    }
}
