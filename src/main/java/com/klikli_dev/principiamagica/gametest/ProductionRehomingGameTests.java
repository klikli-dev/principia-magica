// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions.Start;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveSlateBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * Rehoming of archives: an archive whose production is gone is released, and keeps its items. An archive that still holds items is not chosen by a new production
 * until it is empty, so items of another order are never mixed into it.
 */
public final class ProductionRehomingGameTests {

    private ProductionRehomingGameTests() {
    }

    /**
     * A live production keeps its archive's owner. Once the production is gone, the archive is released, its logs stay in it, and a new chest order does not
     * take it until it is empty.
     */
    public static void archiveWithItemsIsNotChosenUntilEmpty(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order first = scene.order(new ItemStack(Items.CHEST), 1);
        addOrder(scene, first);
        helper.assertTrue(scene.tryStart(first).start() == Start.STARTED, "The first chest starts");
        ArchiveSlateBlockEntity archive = ProductionStartGameTests.archiveSlate(helper);
        helper.assertTrue(archive.insert(new ItemStack(Items.OAK_LOG), 3) == 3, "Three logs go into the archive");

        Productions.resolveAll(scene.level());
        helper.assertTrue(archive.owner().isPresent(), "An archive of a live production keeps its owner");

        Workshops.of(scene.level()).removeProduction(first.id());
        Productions.resolveAll(scene.level());
        helper.assertTrue(archive.owner().isEmpty(), "An archive with no production behind its owner is released");
        helper.assertTrue(archive.count(new ItemStack(Items.OAK_LOG)) == 3, "Its logs stay in it, got " + archive.count(new ItemStack(Items.OAK_LOG)));

        // The other two slates of the wall hold items without an owner, so only the released slate with its logs could take the order
        ArchiveTestSupport.slateAt(helper, new BlockPos(8, 3, 0).east()).insert(new ItemStack(Items.DIRT), 1);
        ArchiveTestSupport.slateAt(helper, new BlockPos(8, 2, 0).east()).insert(new ItemStack(Items.DIRT), 1);
        Order second = scene.order(new ItemStack(Items.CHEST), 1);
        addOrder(scene, second);
        Start held = scene.tryStart(second).start();
        helper.assertTrue(held == Start.NO_ARCHIVE_SPACE, "A slate with items of another order is not chosen, got " + held);

        archive.clear();
        helper.assertTrue(scene.tryStart(second).start() == Start.STARTED, "Once it is empty the slate is chosen");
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
