// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionCrafts;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopProductions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Amount;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Cell;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Method;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Step;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The recipes of a production are those of the whole workshop: the tablets of all its crafting golems and of its shelves.
 */
public final class ProductionUnionGameTests {

    private static final BlockPos CHEST = new BlockPos(2, 2, 0);
    private static final BlockPos TARGET = ProductionHandoverGameTests.CATCH_ALL_REL;
    /** The tick the tablet is taken away on: the logs are collected by then. */
    private static final int TAKEN = 700;

    private ProductionUnionGameTests() {
    }

    /**
     * The chest's recipe is on the tablet of the second golem only, which does not move: the plan knows it, and the first golem crafts it.
     */
    public static void anotherGolemsTabletIsCraftedFrom(GameTestHelper helper) {
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 2,
                List.of(new ProductionHandoverGameTests.Chest(CHEST, null, new ItemStack(Items.OAK_LOG, 2)),
                        new ProductionHandoverGameTests.Chest(TARGET, null)),
                List.of(CraftingGameTests.torchTablet(helper), ProductionStartGameTests.chestTablet(helper)));
        scene.golems().get(1).setNoAi(true);
        Order order = scene.order(1);
        ProductionCraftFlowGameTests.startCrafting(helper, scene, order);
        helper.runAfterDelay(ProductionCraftFlowGameTests.END - 1, () -> {
            helper.assertTrue(ProductionCraftFlowGameTests.chestCount(helper, TARGET, Items.CHEST) == 1,
                    "The order got its chest, got " + Productions.of(scene.level(), order.id()));
            helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "The production is done and gone");
            helper.succeed();
        });
    }

    /**
     * Only the second golem's tablet makes torches, in one step: no production starts for them. Tablets with the same result are different methods,
     * on the golems as on a shelf.
     */
    public static void anyGolemCoversOneStep(GameTestHelper helper) {
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 3,
                List.of(new ProductionHandoverGameTests.Chest(CHEST, null, new ItemStack(Items.COAL, 8), new ItemStack(Items.STICK, 2))),
                List.of(ProductionStartGameTests.chestTablet(helper), CraftingGameTests.torchTablet(helper),
                        CraftingGameTests.tablet(helper, null, Items.CHARCOAL, null, null, Items.STICK, null, null, null, null)));
        Order order = new Order(UUID.randomUUID(), new ItemStack(Items.TORCH), 4, 0, Optional.empty(), Optional.empty(), 0L, false);
        Workshops.of(scene.level()).update(scene.workshop(), workshop -> workshop.withOrders(List.of(order)));
        var workshop = Workshops.of(scene.level()).get(scene.workshop()).orElseThrow();
        Productions.Result result = Productions.tryStart(scene.level(), workshop, order);
        helper.assertTrue(result.start() == Productions.Start.NOT_NEEDED, "One golem makes the torches in one step, got " + result);

        List<String> names = WorkshopProductions.methodsOf(scene.level(), workshop).stream().map(Method::id).toList();
        long torches = names.stream().filter(name -> name.startsWith("minecraft:torch#own/")).count();
        helper.assertTrue(torches == 2, "Two tablets that make torches are two methods, got " + names);
        helper.assertTrue(names.size() == 4 && !names.get(0).contains("#own"),
                "With tablets on several golems, the shelf comes first, got " + names);

        WorkshopRecipeGameTests.shelf(helper).addTablet(CraftingGameTests.torchTablet(helper));
        WorkshopRecipeGameTests.shelf(helper).addTablet(
                CraftingGameTests.tablet(helper, null, Items.CHARCOAL, null, null, Items.STICK, null, null, null, null));
        // PRINCIPIA-83: identical recipes on a shelf and on a golem count once, keeping the shelf's entry first.
        List<String> shelved = WorkshopProductions.methodsOf(scene.level(), workshop).stream().map(Method::id).toList();
        long shelfTorches = shelved.stream().filter(name -> name.startsWith("minecraft:torch#") && !name.contains("#own")).count();
        helper.assertTrue(shelved.size() == 4 && shelfTorches == 2 && shelved.stream().distinct().count() == 4,
                "Duplicate recipes on golems and shelves count once with shelf priority, got " + shelved);
        helper.succeed();
    }

    /**
     * The only tablet with the chest's recipe is taken away before any golem claims the step. The production makes the step it still can, waits a while, then
     * ends and returns the planks: it does not hold its archive for good.
     */
    public static void tabletGoneEndsTheProduction(GameTestHelper helper) {
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, 2,
                List.of(new ProductionHandoverGameTests.Chest(CHEST, null, new ItemStack(Items.OAK_LOG, 2))),
                List.of(CraftingGameTests.torchTablet(helper), ProductionStartGameTests.chestTablet(helper)));
        Order order = scene.order(1);
        Workshops.of(scene.level()).update(scene.workshop(), workshop -> workshop.withOrders(List.of(order)));
        var start = ProductionLedger.start(helper, scene.golems(), scene.players(), scene.workshop(), List.of(Items.OAK_LOG));
        helper.assertTrue(Productions.tryStart(scene.level(), Workshops.of(scene.level()).get(scene.workshop()).orElseThrow(), order).start()
                == Productions.Start.STARTED, "The production starts");
        ProductionLedger.everyTick(helper, ProductionCraftFlowGameTests.END - 2, scene.workshop(), order.id(), scene.golems(), scene.players(), start);
        GolemEntity holder = scene.golems().get(1);
        helper.runAfterDelay(TAKEN, () -> {
            helper.assertTrue(Productions.of(scene.level(), order.id()).map(Production::stage).orElse(null) == Production.Stage.CRAFTING,
                    "The logs are collected, got " + Productions.of(scene.level(), order.id()));
            holder.setTablet(CraftingGameTests.torchTablet(helper));
            Productions.enableCraftingFor(scene.workshop());
        });
        helper.runAfterDelay(TAKEN + (int) Productions.ORPHAN_TICKS / 2, () -> helper.assertTrue(
                Productions.of(scene.level(), order.id()).map(Production::stage).orElse(null) == Production.Stage.CRAFTING,
                "The production waits for the recipe for a while, got " + Productions.of(scene.level(), order.id())));
        helper.runAfterDelay(ProductionCraftFlowGameTests.END - 1, () -> {
            helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "The production ended and is gone, got "
                    + Productions.of(scene.level(), order.id()));
            // The planks step is on the shelf, so it is still made: its planks go back instead of the logs
            int planks = ProductionCraftFlowGameTests.chestCount(helper, CHEST, Items.OAK_PLANKS);
            helper.assertTrue(planks == 8, "The planks of the logs are in the chest, got " + planks);
            helper.succeed();
        });
    }

    /**
     * A step of thousands of crafts of many cells gets its picks: the search neither gives up nor nests its calls.
     */
    public static void largeStepGetsItsPicks(GameTestHelper helper) {
        List<Cell> cells = new ArrayList<>();
        for (int cell = 0; cell < 9; cell++) {
            cells.add(new Cell(stack -> stack.is(Items.IRON_INGOT), List.of(new ItemStack(Items.IRON_INGOT)), 1, null));
        }
        Method method = new Method("block", false, cells, List.of(new ItemStack(Items.IRON_BLOCK)),
                picks -> Optional.of(List.of(new ItemStack(Items.IRON_BLOCK))));
        Step step = new Step("block", false, 4000, 1, List.of(new Amount(new ItemStack(Items.IRON_INGOT), 36000)),
                List.of(new Amount(new ItemStack(Items.IRON_BLOCK), 4000)), List.of());
        var picks = ProductionCrafts.crafts(method, step);
        helper.assertTrue(picks.map(List::size).orElse(0) == 4000, "Every craft has its picks, got " + picks.map(List::size));
        helper.succeed();
    }
}
