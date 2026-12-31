// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftContainer;
import com.klikli_dev.principiamagica.content.golem.job.crafting.StorageIndex;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions.Start;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/**
 * The fetched ledger of a production: a fetched raw is no longer reserved in storage, and the ledger stays within the plan.
 */
public final class ProductionLoadGameTests {

    private ProductionLoadGameTests() {
    }

    private static List<CraftContainer> containers(ServerLevel level, ProductionStartGameTests.Scene scene) {
        return new StorageIndex(level, Workplace.EMPTY.withLinks(scene.workshop().links())).linked();
    }

    private static int reserved(ServerLevel level, List<CraftContainer> containers, ItemStack kind) {
        int sum = 0;
        for (CraftContainer container : containers) {
            sum += Productions.reservedAt(level, container, kind);
        }
        return sum;
    }

    /**
     * A started chest production of two logs reserves both; once a raw is recorded in the fetched ledger, one is reserved and the storage still holds
     * what the plan needs.
     */
    public static void fetchedItemsAreNotReserved(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        ServerLevel level = scene.level();
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "The chest starts");
        List<CraftContainer> containers = containers(level, scene);
        ItemStack log = new ItemStack(Items.OAK_LOG);
        helper.assertTrue(reserved(level, containers, log) == 2, "Two logs are reserved at the start, got " + reserved(level, containers, log));

        helper.assertTrue(Productions.recordFetched(level, order.id(), log, 1), "One log is fetched");
        helper.assertTrue(reserved(level, containers, log) == 1, "A fetched log is not reserved in the storage, got " + reserved(level, containers, log));
        helper.assertTrue(Productions.missingOf(level, Productions.of(level, order.id()).orElseThrow()).isEmpty(),
                "The storage holds what the production still needs");
        Workshops.of(level).removeProduction(order.id());
        helper.succeed();
    }

    /**
     * The fetched ledger never holds more than its plan takes: two golems cannot fetch three logs of two, and further fetches are refused.
     */
    public static void fetchedStaysWithinPlan(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        ServerLevel level = scene.level();
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "The chest starts");
        ItemStack log = new ItemStack(Items.OAK_LOG);

        helper.assertTrue(!Productions.recordFetched(level, order.id(), log, 3), "Three logs are more than the plan takes");
        helper.assertTrue(Productions.recordFetched(level, order.id(), log, 2), "Two logs fit the plan");
        helper.assertTrue(Productions.of(level, order.id()).orElseThrow().fetchedOf(log) == 2, "Both logs are fetched");
        helper.assertTrue(!Productions.recordFetched(level, order.id(), log, 1), "No log is left to fetch");
        Workshops.of(level).removeProduction(order.id());
        helper.succeed();
    }
}
