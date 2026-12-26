// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems.StorageContainer;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import com.klikli_dev.principiamagica.content.golem.job.crafting.StorageIndex;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting.State;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions.Start;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.List;

/**
 * The accounting of an order with a production: the runs see nothing free, and the order is collecting, or waiting for ingredients when the storage
 * lacks what the production still needs.
 */
public final class ProductionAccountingGameTests {

    private ProductionAccountingGameTests() {
    }

    /**
     * A started production leaves no free amount for a single-step run, and the order is collecting.
     */
    public static void startedOrderIsBusyAndCollecting(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkSilo(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        ServerLevel level = scene.level();
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(OrderAccounting.free(level, scene.workshop(), order) == 1, "Before the start the chest is free to craft");
        helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "The chest starts");

        helper.assertTrue(OrderAccounting.free(level, scene.workshop(), order) == 0,
                "A production leaves nothing free for a run, got " + OrderAccounting.free(level, scene.workshop(), order));
        State state = OrderAccounting.stateOf(level, scene.workshop(), order);
        helper.assertTrue(state == State.COLLECTING, "The order is collecting, got " + state);
        helper.succeed();
    }

    /**
     * When the storage loses a reserved log, the order waits for ingredients instead of collecting.
     */
    public static void missingReservedItemsAreWaiting(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkSilo(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        ServerLevel level = scene.level();
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "The chest starts");

        List<StorageContainer> containers = new StorageIndex(level, Workplace.EMPTY.withLinks(
                SharedStorages.of(level).links(WorkshopBoards.liveStorage(level, scene.workshop()).orElseThrow()).orElseThrow())).linked();
        boolean taken = false;
        for (StorageContainer container : containers) {
            ResourceHandler<ItemResource> handler = container.handler();
            try (Transaction transaction = Transaction.openRoot()) {
                for (int slot = 0; slot < handler.size() && !taken; slot++) {
                    ItemResource resource = handler.getResource(slot);
                    if (!resource.isEmpty() && resource.toStack().is(Items.OAK_LOG)) {
                        taken = handler.extract(slot, resource, 1, transaction) == 1;
                    }
                }
                transaction.commit();
            }
        }
        helper.assertTrue(taken, "One reserved log is taken out of the storage");
        State state = OrderAccounting.stateOf(level, scene.workshop(), order);
        helper.assertTrue(state == State.WAITING_INGREDIENTS, "With a reserved log gone the order waits for ingredients, got " + state);
        helper.succeed();
    }
}
