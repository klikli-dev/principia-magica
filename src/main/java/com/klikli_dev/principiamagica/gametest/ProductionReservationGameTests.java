// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageRank;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftContainer;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.crafting.StorageIndex;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions.Start;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.List;
import java.util.UUID;

/**
 * The reservation of a production's raw materials in its storage: what is still outstanding is not takeable and not in the pool, while players can
 * always take the items and put them back, and the reserved amount of the storage is exactly what the productions still need.
 */
public final class ProductionReservationGameTests {

    private ProductionReservationGameTests() {
    }

    private static UUID storage(ServerLevel level, ProductionStartGameTests.Scene scene) {
        return WorkshopBoards.liveStorage(level, scene.workshop()).orElseThrow();
    }

    /**
     * The storage's containers, in the order of its links, see {@link StorageIndex#linked}.
     */
    private static List<CraftContainer> containers(ServerLevel level, ProductionStartGameTests.Scene scene) {
        List<ContainerLink> links = SharedStorages.of(level).links(storage(level, scene)).orElseThrow();
        return new StorageIndex(level, Workplace.EMPTY.withLinks(links)).linked();
    }

    /**
     * What the storage's containers let golems take of the kind, summed.
     */
    private static int takeable(ServerLevel level, List<CraftContainer> containers, ItemStack kind) {
        int sum = 0;
        for (CraftContainer container : containers) {
            sum += CraftPlanning.takeable(level, container, kind);
        }
        return sum;
    }

    /**
     * The reserved amount of the kind, summed over the storage's containers.
     */
    private static int reserved(ServerLevel level, List<CraftContainer> containers, ItemStack kind) {
        int sum = 0;
        for (CraftContainer container : containers) {
            sum += Productions.reservedAt(level, container, kind);
        }
        return sum;
    }

    /**
     * A started chest production of two logs: both logs are reserved, so none are takeable.
     */
    public static void reservedLogsAreNotTakeable(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkSilo(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        ServerLevel level = scene.level();
        List<CraftContainer> containers = containers(level, scene);
        ItemStack log = new ItemStack(Items.OAK_LOG);

        helper.assertTrue(takeable(level, containers, log) == 2, "Before the start both logs are takeable, got " + takeable(level, containers, log));
        // A storage golem that sorts the same chest sees it through its own containers
        ContainerLink sorted = new ContainerLink(containers.getFirst().pos(), Direction.UP, ContainerRole.CATCH_ALL);
        StorageItems.StorageContainer sorter = StorageItems.containerOf(level, sorted, StorageRank.CATCH_ALL, containers.getFirst().handler());
        helper.assertTrue(StorageItems.takeable(level, sorter, log) == 2, "A storage golem may take both logs before the start");
        helper.assertTrue(scene.tryStart(scene.order(new ItemStack(Items.CHEST), 1)).start() == Start.STARTED, "The chest starts");
        helper.assertTrue(takeable(level, containers, log) == 0, "Reserved logs are not takeable, got " + takeable(level, containers, log));
        helper.assertTrue(StorageItems.takeable(level, sorter, log) == 0,
                "A storage golem may not take reserved logs, it may take " + StorageItems.takeable(level, sorter, log));
        helper.succeed();
    }

    /**
     * The pool that the golems craft from has no reserved logs: planks cannot be made from them by another order.
     */
    public static void reservedLogsAreNotInThePool(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkSilo(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        ServerLevel level = scene.level();
        StorageIndex index = new StorageIndex(level, Workplace.EMPTY.withLinks(SharedStorages.of(level).links(storage(level, scene)).orElseThrow()));
        ItemStack planks = new ItemStack(Items.OAK_PLANKS);

        helper.assertTrue(logsIn(CraftPlanning.poolOf(index, scene.golem(), planks)) == 2, "Before the start the pool has both logs");
        helper.assertTrue(scene.tryStart(scene.order(new ItemStack(Items.CHEST), 1)).start() == Start.STARTED, "The chest starts");
        helper.assertTrue(logsIn(CraftPlanning.poolOf(new StorageIndex(level, index.workplace()), scene.golem(), planks)) == 0,
                "The pool has no reserved logs");
        helper.succeed();
    }

    private static int logsIn(List<ItemStack> stacks) {
        int sum = 0;
        for (ItemStack stack : stacks) {
            if (stack.is(Items.OAK_LOG)) {
                sum += stack.getCount();
            }
        }
        return sum;
    }

    /**
     * Players are not limited by the reservation: they take the reserved logs out of the storage and put them back.
     */
    public static void playerTakesAndPutsBackReservedLogs(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkSilo(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        ServerLevel level = scene.level();
        helper.assertTrue(scene.tryStart(scene.order(new ItemStack(Items.CHEST), 1)).start() == Start.STARTED, "The chest starts");

        ItemStack log = new ItemStack(Items.OAK_LOG);
        for (CraftContainer container : containers(level, scene)) {
            ResourceHandler<ItemResource> handler = container.handler();
            int taken = 0;
            try (Transaction transaction = Transaction.openRoot()) {
                for (int slot = 0; slot < handler.size(); slot++) {
                    ItemResource resource = handler.getResource(slot);
                    if (!resource.isEmpty() && resource.toStack().is(Items.OAK_LOG)) {
                        taken += handler.extract(slot, resource, handler.getAmountAsInt(slot), transaction);
                    }
                }
                transaction.commit();
            }
            if (taken > 0) {
                helper.assertTrue(taken == 2, "The player takes both reserved logs, got " + taken);
                try (Transaction transaction = Transaction.openRoot()) {
                    int back = handler.insert(ItemResource.of(log), taken, transaction);
                    helper.assertTrue(back == taken, "The player puts the logs back, got " + back);
                    transaction.commit();
                }
                helper.succeed();
                return;
            }
        }
        helper.fail("The reserved logs are in a container of the storage");
    }

    /**
     * The reserved amount of the storage is the outstanding amount of its productions: 2 logs at the start, and 1 after one log is collected.
     */
    public static void reservedIsTheOutstanding(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkSilo(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        ServerLevel level = scene.level();
        List<CraftContainer> containers = containers(level, scene);
        ItemStack log = new ItemStack(Items.OAK_LOG);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "The chest starts");
        helper.assertTrue(reserved(level, containers, log) == 2, "Two logs are reserved, got " + reserved(level, containers, log));

        Productions.collect(level, order.id(), log, 1);
        helper.assertTrue(reserved(level, containers, log) == 1, "One log left after collecting one, got " + reserved(level, containers, log));
        helper.succeed();
    }

    /**
     * Two orders want the same logs: the first starts, the second is MISSING while they are reserved (two desks make a place for it), and it starts
     * once the first production is ended.
     */
    public static void secondOrderWaitsForTheReservedLogs(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkSilo(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        ProductionStartGameTests.linkDesk(helper, scene, new net.minecraft.core.BlockPos(8, 2, 4));
        ProductionStartGameTests.linkDesk(helper, scene, new net.minecraft.core.BlockPos(8, 2, 6));
        ServerLevel level = scene.level();
        Order first = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(first).start() == Start.STARTED, "The first chest starts");

        Order second = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(second).start() == Start.MISSING, "The second chest is missing the reserved logs, got " + scene.tryStart(second));

        Productions.end(level, first.id());
        helper.assertTrue(scene.tryStart(second).start() == Start.STARTED, "After the first ends the second starts, got " + scene.tryStart(second));
        helper.succeed();
    }
}
