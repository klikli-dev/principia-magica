// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions.Start;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The resolving of productions each tick, staggered over a second, and the planning cost: a production that lost its order, its silo, or its owner
 * is resolved, one with items waits to return them, and nothing unloaded is touched. A workshop asks for a plan at most once per second per order.
 */
public final class ProductionResolveGameTests {

    private static final BlockPos SILO_POS = new BlockPos(8, 2, 0);
    private static final BlockPos FAR = new BlockPos(1000000, 0, 1000000);

    private ProductionResolveGameTests() {
    }

    /**
     * Adds the order to the scene's workshop, as the board has it.
     */
    private static void addOrder(ServerLevel level, ProductionStartGameTests.Scene scene, Order order) {
        Workshops.of(level).update(scene.id(), workshop -> {
            List<Order> orders = new ArrayList<>(workshop.orders());
            orders.add(order);
            return workshop.withOrders(orders);
        });
    }

    /**
     * A started chest production whose order is on the board, and whose silo is owned by it.
     */
    private static Order startedChest(GameTestHelper helper, ProductionStartGameTests.Scene scene) {
        ProductionStartGameTests.linkSilo(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        addOrder(scene.level(), scene, order);
        helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "The chest starts");
        return order;
    }

    /**
     * An order that is gone from the board ends its production when nothing was collected, and the empty silo is released.
     */
    public static void orderGoneEndsAnEmptyProduction(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        Order order = startedChest(helper, scene);
        Workshops.of(scene.level()).update(scene.id(), workshop -> workshop.removeOrder(order.id()));

        Productions.resolveAll(scene.level());
        helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "A production whose order is gone ends");
        helper.assertTrue(ProductionStartGameTests.silo(helper).owner().isEmpty(), "Its empty silo is released");
        helper.succeed();
    }

    /**
     * A silo that is gone takes its items with it: the record forgets them, so nothing is left to return, and the production with nothing left ends.
     * The items are the silo's, and they drop with it, see {@link SiloBlockEntity}.
     */
    public static void goneSiloWithItemsEndsAndForgetsThem(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        Order order = startedChest(helper, scene);
        Productions.collect(scene.level(), order.id(), new ItemStack(Items.OAK_LOG), 1);
        helper.assertTrue(ProductionStartGameTests.silo(helper).insert(new ItemStack(Items.OAK_LOG), 1) == 1, "The log goes into the silo");
        helper.setBlock(SILO_POS, Blocks.AIR);

        Productions.resolveAll(scene.level());
        Optional<Production> kept = Productions.of(scene.level(), order.id());
        helper.assertTrue(kept.isEmpty(), "The silo's log left with it: nothing is left to return, got " + kept);
        helper.succeed();
    }

    /**
     * A silo that is gone with nothing collected: the production is removed.
     */
    public static void goneSiloWithoutItemsEnds(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        Order order = startedChest(helper, scene);
        helper.setBlock(SILO_POS, Blocks.AIR);

        Productions.resolveAll(scene.level());
        helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "A production with nothing collected ends with its silo");
        helper.succeed();
    }

    /**
     * A loaded silo owned by an order that has no production is released.
     */
    public static void ownerWithoutProductionIsReleased(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkSilo(helper, scene);
        ProductionStartGameTests.silo(helper).setOwner(Optional.of(UUID.randomUUID()));

        Productions.resolveAll(scene.level());
        helper.assertTrue(ProductionStartGameTests.silo(helper).owner().isEmpty(), "A silo with no production behind its owner is released");
        helper.succeed();
    }

    /**
     * A production whose silo is unloaded is left alone, even when its order is gone.
     */
    public static void unloadedSiloIsLeftAlone(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        UUID order = UUID.randomUUID();
        Production production = new Production(order, scene.id(), scene.workshop().storage().orElseThrow(), ProductionRecordGameTests.planksPlan(),
                Production.Stage.COLLECTING, List.of(FAR), List.of());
        Workshops.of(scene.level()).putProduction(production);

        Productions.resolveAll(scene.level());
        helper.assertTrue(Productions.of(scene.level(), order).isPresent(), "A production with an unloaded silo is left alone");
        Workshops.of(scene.level()).removeProduction(order);
        helper.succeed();
    }

    /**
     * A production of a workshop whose board is unloaded is left alone, even when its order is gone.
     */
    public static void unloadedBoardIsLeftAlone(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        Order order = startedChest(helper, scene);
        Workshop original = scene.workshop();
        Workshops.of(scene.level()).update(scene.id(), workshop -> workshop.removeOrder(order.id()).withBoard(
                Optional.of(GlobalPos.of(scene.level().dimension(), FAR))));

        Productions.resolveAll(scene.level());
        helper.assertTrue(Productions.of(scene.level(), order.id()).isPresent(), "A production of an unloaded board is left alone");
        Workshops.of(scene.level()).update(scene.id(), workshop -> workshop.withBoard(original.board()));
        helper.succeed();
    }

    /**
     * Each order is resolved once in every second: over twenty ticks an order is due exactly once.
     */
    public static void resolvingIsStaggeredOverASecond(GameTestHelper helper) {
        for (int order = 0; order < 10; order++) {
            UUID id = UUID.randomUUID();
            int due = 0;
            for (long tick = 0; tick < 20; tick++) {
                if (Productions.dueAt(id, tick)) {
                    due++;
                }
            }
            helper.assertTrue(due == 1, "An order is due once in a second, got " + due);
        }
        helper.succeed();
    }

    /**
     * Asking for the same order many times in one second plans at most once.
     */
    public static void planningIsAskedOncePerSecond(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper);
        ProductionStartGameTests.linkSilo(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        int before = Productions.plans();
        for (int ask = 0; ask < 50; ask++) {
            Productions.ask(scene.level(), scene.workshop(), order);
        }
        int planned = Productions.plans() - before;
        helper.assertTrue(planned <= 1, "Fifty asks in one second plan at most once, got " + planned);
        helper.succeed();
    }

    /**
     * A workshop without a silo never plans: its asks are refused before any plan is made.
     */
    public static void workshopWithoutSiloNeverPlans(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        int before = Productions.plans();
        for (int ask = 0; ask < 5; ask++) {
            helper.assertTrue(Productions.ask(scene.level(), scene.workshop(), order).start() == Start.NO_PARTS, "Without a silo nothing is planned");
        }
        helper.assertTrue(Productions.plans() == before, "No plan is made without a silo");
        helper.succeed();
    }

    /**
     * An idle workshop, with a golem, a silo and a mat but no order, costs no plan while it is resolved: a second of resolving with nothing to do makes
     * no plan at all.
     */
    public static void idleWorkshopCostsNoPlan(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkSilo(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        int before = Productions.plans();
        for (int tick = 0; tick < 20; tick++) {
            Productions.resolveAll(scene.level());
        }
        helper.assertTrue(Productions.plans() == before, "An idle workshop plans nothing, got " + (Productions.plans() - before));
        helper.succeed();
    }
}
