// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions.Start;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.silo.SiloBlockEntity;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * Rehoming of silos: a silo whose production is gone is released, and keeps its items. A silo that still holds items is not chosen by a new production
 * until it is empty, so items of another order are never mixed into it.
 */
public final class ProductionRehomingGameTests {

    private ProductionRehomingGameTests() {
    }

    /**
     * A live production keeps its silo's owner. Once the production is gone, the silo is released, its logs stay in it, and a new chest order does not
     * take it until it is empty.
     */
    public static void siloWithItemsIsNotChosenUntilEmpty(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkSilo(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order first = scene.order(new ItemStack(Items.CHEST), 1);
        addOrder(scene, first);
        helper.assertTrue(scene.tryStart(first).start() == Start.STARTED, "The first chest starts");
        SiloBlockEntity silo = ProductionStartGameTests.silo(helper);
        helper.assertTrue(silo.insert(new ItemStack(Items.OAK_LOG), 3) == 3, "Three logs go into the silo");

        Productions.resolveAll(scene.level());
        helper.assertTrue(silo.owner().isPresent(), "A silo of a live production keeps its owner");

        Workshops.of(scene.level()).removeProduction(first.id());
        Productions.resolveAll(scene.level());
        helper.assertTrue(silo.owner().isEmpty(), "A silo with no production behind its owner is released");
        helper.assertTrue(silo.count(new ItemStack(Items.OAK_LOG)) == 3, "Its logs stay in it, got " + silo.count(new ItemStack(Items.OAK_LOG)));

        Order second = scene.order(new ItemStack(Items.CHEST), 1);
        addOrder(scene, second);
        Start held = scene.tryStart(second).start();
        helper.assertTrue(held == Start.NO_SILO_SPACE, "A silo with items of another order is not chosen, got " + held);

        silo.clear();
        helper.assertTrue(scene.tryStart(second).start() == Start.STARTED, "Once it is empty the silo is chosen");
        helper.succeed();
    }

    private static void addOrder(ProductionStartGameTests.Scene scene, Order order) {
        Workshops.of(scene.level()).update(scene.id(), workshop -> {
            List<Order> orders = new ArrayList<>(workshop.orders());
            orders.add(order);
            return workshop.withOrders(orders);
        });
    }
}
