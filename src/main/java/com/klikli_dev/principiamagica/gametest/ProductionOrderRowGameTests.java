// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions.Start;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardSnapshots;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot.OrderRow;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The board's row of a cancelled order whose production returns its items: the row stays with the items still to return, cancelling it again changes
 * nothing, and a new order of the same item is a second row.
 */
public final class ProductionOrderRowGameTests {

    private ProductionOrderRowGameTests() {
    }

    /**
     * A chest production with one log in its silo is cancelled: its row is RETURNING with one item to return. A second cancel leaves the production and
     * the row as they were. A new order of the chest is a second row next to it.
     */
    public static void returningRowKeepsItsCountAndReorderAddsARow(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkSilo(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        addOrder(scene, order);
        Productions.Result result = scene.tryStart(order);
        helper.assertTrue(result.start() == Start.STARTED, "The chest starts, got " + result + " (productions=" + Workshops.of(scene.level()).productions().size() + ")");
        Productions.collect(scene.level(), order.id(), new ItemStack(Items.OAK_LOG), 1);
        helper.assertTrue(ProductionStartGameTests.silo(helper).insert(new ItemStack(Items.OAK_LOG), 1) == 1, "A log goes into the silo");

        WorkshopOrders.cancel(scene.level(), scene.id(), order.id());
        OrderRow row = rowOf(helper, scene.level(), scene.id(), order.id());
        helper.assertTrue(row != null, "A cancelled order keeps its row while its production returns");
        helper.assertTrue(row.state() == OrderAccounting.State.RETURNING, "The row says returning, got " + row.state());
        helper.assertTrue(row.cancelled(), "The row says its order is cancelled, so the board offers no buttons for it");
        helper.assertTrue(row.progress().isPresent() && row.progress().get().collected() == 1 && row.progress().get().needed() == 0,
                "The row counts the one item to return, got " + row.progress());

        WorkshopOrders.cancel(scene.level(), scene.id(), order.id());
        helper.assertTrue(Productions.of(scene.level(), order.id()).map(Production::stage).orElse(null) == Production.Stage.RETURNING,
                "A second cancel keeps the production returning, got " + Productions.of(scene.level(), order.id()));
        OrderRow again = rowOf(helper, scene.level(), scene.id(), order.id());
        helper.assertTrue(again != null && again.progress().isPresent() && again.progress().get().collected() == 1,
                "A second cancel leaves the row as it was, got " + again);

        Order reorder = scene.order(new ItemStack(Items.CHEST), 1);
        addOrder(scene, reorder);
        List<OrderRow> rows = rows(scene.level(), scene.id());
        helper.assertTrue(rows.size() == 2, "A new order is a second row next to the returning one, got " + rows.size());
        helper.assertTrue(rows.stream().anyMatch(each -> each.id().equals(order.id()) && each.state() == OrderAccounting.State.RETURNING),
                "The returning row is still there");
        helper.assertTrue(rows.stream().anyMatch(each -> each.id().equals(reorder.id()) && !each.cancelled()), "The new order's row is not cancelled");
        helper.succeed();
    }

    private static OrderRow rowOf(GameTestHelper helper, ServerLevel level, UUID workshop, UUID order) {
        List<OrderRow> rows = rows(level, workshop);
        helper.assertTrue(rows.stream().filter(row -> row.id().equals(order)).count() <= 1, "An order has one row");
        return rows.stream().filter(row -> row.id().equals(order)).findFirst().orElse(null);
    }

    private static List<OrderRow> rows(ServerLevel level, UUID workshop) {
        return BoardSnapshots.rebuild(level, Workshops.of(level).get(workshop).orElseThrow()).snapshot().active();
    }

    private static void addOrder(ProductionStartGameTests.Scene scene, Order order) {
        Workshops.of(scene.level()).update(scene.id(), workshop -> {
            List<Order> orders = new ArrayList<>(workshop.orders());
            orders.add(order);
            return workshop.withOrders(orders);
        });
    }
}
