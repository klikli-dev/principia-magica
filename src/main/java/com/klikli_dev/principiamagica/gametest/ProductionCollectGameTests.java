// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions.Start;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The collecting of a production by the golems: the start by the golems' own scans, the claims of the idle golems, the load they carry into a silo, and
 * the stage once every raw item is collected.
 */
public final class ProductionCollectGameTests {

    /**
     * How long the golems get to scan the board: a few scans of an idle golem, see {@link com.klikli_dev.principiamagica.content.golem.job.crafting.RunChooser}.
     */
    private static final int SCAN_TICKS = 100;

    private ProductionCollectGameTests() {
    }

    /**
     * B1: an order that no run of the golem can serve starts its production by itself, when the golems scan the board. Nothing asks for it but the scan.
     */
    public static void productionStartsByItselfOnTheScan(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkSilo(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(scene.level()).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));

        helper.runAfterDelay(SCAN_TICKS, () -> {
            helper.assertTrue(Productions.of(scene.level(), order.id()).map(Production::stage).isPresent(),
                    "The golems' scan starts the production of the chest");
            cleanUp(scene.level(), scene.id(), order.id());
            helper.succeed();
        });
    }

    /**
     * How long the golem gets to walk to the chest and the silo and back, see the test.
     */
    private static final int COLLECT_TICKS = 300;

    /**
     * B2: a golem collects the reserved logs of a started production from the chest into the silo, and once all of them are in, the production is
     * crafting: nothing is carried any more, and the silo holds both logs.
     */
    public static void golemCollectsTheReservedLogsIntoTheSilo(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkSilo(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        ServerLevel level = scene.level();
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(level).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));
        List<GolemEntity> golems = List.of(scene.golem());
        Map<Item, Integer> start = ProductionLedger.start(helper, golems, List.of(scene.player()), scene.id(), List.of(Items.OAK_LOG));
        helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "The chest starts");
        helper.onEachTick(() -> ProductionLedger.check(helper, scene.id(), order.id(), golems, List.of(scene.player()), start));

        helper.runAfterDelay(COLLECT_TICKS, () -> {
            ItemStack log = new ItemStack(Items.OAK_LOG);
            int inSilo = ProductionStartGameTests.silo(helper).count(log);
            helper.assertTrue(inSilo == 2, "Both logs are collected into the silo, got " + inSilo);
            Production production = Productions.of(level, order.id()).orElseThrow();
            helper.assertTrue(production.stage() == Production.Stage.CRAFTING, "All collected: the production is crafting, got " + production.stage());
            helper.assertTrue(production.carried().isEmpty(), "Nothing is carried once the silo holds the logs, got " + production.carried());
            cleanUp(level, scene.id(), order.id());
            helper.succeed();
        });
    }

    /**
     * E1: the board's progress of a production counts what its silos hold of what the plan needs: two logs needed, and one collected leaves one.
     */
    public static void progressCountsCollectedAndNeeded(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkSilo(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        ServerLevel level = scene.level();
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(level).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));
        helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "The chest starts");
        Production production = Productions.of(level, order.id()).orElseThrow();
        helper.assertTrue(Productions.neededTotal(production) == 2, "Two logs are needed, got " + Productions.neededTotal(production));
        helper.assertTrue(Productions.collectedTotal(production) == 0, "Nothing is collected yet, got " + Productions.collectedTotal(production));

        helper.assertTrue(Productions.collect(level, order.id(), new ItemStack(Items.OAK_LOG), 1) == 1, "One log is collected");
        production = Productions.of(level, order.id()).orElseThrow();
        helper.assertTrue(Productions.collectedTotal(production) == 1, "One log is collected, got " + Productions.collectedTotal(production));
        cleanUp(level, scene.id(), order.id());
        helper.succeed();
    }

    /**
     * Removes what a test put in the saved data: the order's production and the workshop's orders. The saved data is shared by every scene.
     */
    static void cleanUp(ServerLevel level, UUID workshop, UUID order) {
        Workshops.of(level).removeProduction(order);
        Workshops.of(level).update(workshop, found -> found.withOrders(new ArrayList<>()));
    }
}
