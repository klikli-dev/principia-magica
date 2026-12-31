// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions.Start;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveSlateBlockEntity;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * A workshop dissolved while its production runs, as when its board is broken: the production ends, its archive is released, and the items in the archive stay
 * in it, as those of any orphan archive do.
 */
public final class ProductionDissolveGameTests {

    private ProductionDissolveGameTests() {
    }

    /**
     * A chest production collecting, with a log in its archive, when the workshop is dissolved: the production ends and the archive is released with its log.
     */
    public static void dissolvedWhileCollectingEndsAndFreesTheArchive(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        Order order = startedChest(helper, scene);
        helper.assertTrue(ProductionStartGameTests.archiveSlate(helper).insert(new ItemStack(Items.OAK_LOG), 1) == 1, "A log goes into the archive");

        WorkshopBoards.dissolve(scene.level(), scene.id());
        Productions.resolveAll(scene.level());
        helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(),
                "A dissolved workshop's production ends, got " + Productions.of(scene.level(), order.id()));
        ArchiveSlateBlockEntity archive = ProductionStartGameTests.archiveSlate(helper);
        helper.assertTrue(archive.owner().isEmpty(), "The archive is released");
        helper.assertTrue(archive.count(new ItemStack(Items.OAK_LOG)) == 1, "The log stays in the archive, got " + archive.count(new ItemStack(Items.OAK_LOG)));
        helper.succeed();
    }

    /**
     * A chest production returning its log from the archive when the workshop is dissolved: no golem of the workshop is left to carry it, so the
     * production ends and the log stays in the archive.
     */
    public static void dissolvedWhileReturningEndsAndKeepsItsItems(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        Order order = startedChest(helper, scene);
        helper.assertTrue(ProductionStartGameTests.archiveSlate(helper).insert(new ItemStack(Items.OAK_LOG), 1) == 1, "A log goes into the archive");
        WorkshopOrders.cancel(scene.level(), scene.id(), order.id());
        helper.assertTrue(Productions.of(scene.level(), order.id()).map(Production::stage).orElse(null) == Production.Stage.RETURNING,
                "The production returns, got " + Productions.of(scene.level(), order.id()));

        WorkshopBoards.dissolve(scene.level(), scene.id());
        Productions.resolveAll(scene.level());
        helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(),
                "A dissolved workshop's returning production ends, got " + Productions.of(scene.level(), order.id()));
        ArchiveSlateBlockEntity archive = ProductionStartGameTests.archiveSlate(helper);
        helper.assertTrue(archive.owner().isEmpty(), "The archive is released");
        helper.assertTrue(archive.count(new ItemStack(Items.OAK_LOG)) == 1, "The log stays in the archive, got " + archive.count(new ItemStack(Items.OAK_LOG)));
        helper.succeed();
    }

    /**
     * A started chest production, its order on the board.
     */
    private static Order startedChest(GameTestHelper helper, ProductionStartGameTests.Scene scene) {
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(scene.level()).update(scene.id(), workshop -> {
            List<Order> orders = new ArrayList<>(workshop.orders());
            orders.add(order);
            return workshop.withOrders(orders);
        });
        Productions.Result result = scene.tryStart(order);
        helper.assertTrue(result.start() == Start.STARTED, "The chest starts, got " + result + " (productions=" + Workshops.of(scene.level()).productions().size() + ")");
        return order;
    }
}
