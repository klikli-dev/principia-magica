// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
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
     * Removes what a test put in the saved data: the order's production and the workshop's orders. The saved data is shared by every scene.
     */
    private static void cleanUp(ServerLevel level, UUID workshop, UUID order) {
        Workshops.of(level).removeProduction(order);
        Workshops.of(level).update(workshop, found -> found.withOrders(new ArrayList<>()));
    }
}
