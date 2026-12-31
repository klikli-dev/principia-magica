// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.StockOrder;
import com.klikli_dev.principiamagica.content.golem.workshop.StockProductions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.gametest.ProductionStockScene.Keep;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * How a stock production ends before it is done, and how it gives way to an order of a player. Every scene checks its ledger on every tick, see
 * {@link ProductionStockScene#check}.
 */
public final class ProductionStockEndGameTests {

    private static final int FINISH = 1600;

    /**
     * Long enough for a target to rest, see {@link StockProductions#REST_TICKS}, and be made then.
     */
    private static final int AFTER_REST = 2200;

    private ProductionStockEndGameTests() {
    }

    private static ProductionStockScene sticksFromLogs(GameTestHelper helper) {
        return new ProductionStockScene(helper, 4, 0, new Keep(ProductionStockScene.FIRST_TARGET, Items.STICK, 16));
    }

    /**
     * Does something once, the first time a production of the stock order is in the stage, and checks the ledger on every tick.
     *
     * @return whether it was done
     */
    private static boolean[] once(ProductionStockScene scene, int end, Production.Stage stage, Consumer<ProductionStockScene> action) {
        boolean[] done = {false};
        scene.checkUntil(end);
        for (int tick = 1; tick < end; tick++) {
            scene.helper.runAfterDelay(tick, () -> {
                if (!done[0] && scene.production().map(production -> production.stage() == stage).orElse(false)) {
                    done[0] = true;
                    action.accept(scene);
                }
            });
        }
        return done;
    }

    private static UUID placeOrder(ProductionStockScene scene, Item item, int amount) {
        Order order = new Order(UUID.randomUUID(), new ItemStack(item), amount, 0, Optional.empty(), Optional.empty(), 0L, false);
        Workshops.of(scene.level).update(scene.workshop, workshop -> workshop.withOrders(List.of(order)));
        return order.id();
    }

    private static boolean delivered(ProductionStockScene scene, UUID order) {
        return scene.workshop().finishedOrder(order).isPresent();
    }

    /**
     * The order's chest needs the only place while the stock production collects: the stock production ends, its items come back, and the order is
     * made. The target is made afterwards, once it rested.
     */
    public static void orderTakesThePlaceWhileCollecting(GameTestHelper helper) {
        ProductionStockScene scene = sticksFromLogs(helper);
        UUID[] order = {null};
        StockOrder[] first = {null};
        boolean[] done = once(scene, AFTER_REST, Production.Stage.CRAFTING, found -> {
            first[0] = found.stock().orElseThrow();
            order[0] = placeOrder(found, Items.CHEST, 1);
        });
        // Before the target has rested
        helper.runAfterDelay(StockProductions.REST_TICKS - 100, () -> {
            helper.assertTrue(done[0], "The stock production collected");
            helper.assertTrue(delivered(scene, order[0]), "The order is made, open orders " + scene.workshop().orders() + ", production "
                    + scene.production());
            helper.assertTrue(scene.in(ProductionStockScene.FIRST_TARGET, Items.STICK) == 0 && scene.stock().isEmpty()
                    && scene.started.size() == 1, "The stock production gave way and rests: " + scene.started + ", "
                    + scene.in(ProductionStockScene.FIRST_TARGET, Items.STICK) + " sticks");
        });
        helper.runAfterDelay(AFTER_REST, () -> {
            helper.assertTrue(scene.in(ProductionStockScene.FIRST_TARGET, Items.STICK) == 16 && scene.started.size() == 2
                    && !scene.started.keySet().stream().toList().get(1).equals(first[0].order().id()), "The target is made after the rest, got "
                    + scene.in(ProductionStockScene.FIRST_TARGET, Items.STICK) + " sticks, production " + scene.production());
            scene.finish();
        });
    }

    /**
     * A stock production that already crafts finishes, and the order is made after it.
     */
    public static void orderWaitsForACraftingProduction(GameTestHelper helper) {
        ProductionStockScene scene = sticksFromLogs(helper);
        UUID[] order = {null};
        boolean[] done = {false};
        scene.checkUntil(FINISH);
        for (int tick = 1; tick < FINISH; tick++) {
            helper.runAfterDelay(tick, () -> {
                if (!done[0] && scene.production().map(production -> !production.finished().isEmpty()).orElse(false)) {
                    done[0] = true;
                    order[0] = placeOrder(scene, Items.CHEST, 1);
                }
            });
        }
        helper.runAfterDelay(FINISH, () -> {
            helper.assertTrue(done[0], "The stock production consumed something by crafting");
            helper.assertTrue(scene.in(ProductionStockScene.FIRST_TARGET, Items.STICK) == 16, "The sticks are finished, got "
                    + scene.in(ProductionStockScene.FIRST_TARGET, Items.STICK) + ", production " + scene.production());
            helper.assertTrue(delivered(scene, order[0]), "And the order is made, open orders " + scene.workshop().orders());
            scene.finish();
        });
    }

    /**
     * The target is lowered while the production collects: it ends, everything goes back, and the lower target is made after the rest.
     */
    public static void loweredTargetEndsTheProduction(GameTestHelper helper) {
        ProductionStockScene scene = sticksFromLogs(helper);
        UUID[] first = {null};
        boolean[] done = once(scene, AFTER_REST, Production.Stage.CRAFTING, found -> {
            first[0] = found.stock().orElseThrow().order().id();
            Workshops.of(found.level).update(found.workshop, w -> w.withStockTarget(new ItemStack(Items.STICK), 8));
        });
        helper.runAfterDelay(200, () -> helper.assertTrue(done[0] && scene.stock().isEmpty()
                && scene.in(ProductionStockScene.LOG_CHEST, Items.OAK_LOG) == 4, "The production ended and gave the logs back: "
                + scene.production() + ", logs " + scene.in(ProductionStockScene.LOG_CHEST, Items.OAK_LOG)));
        helper.runAfterDelay(AFTER_REST, () -> {
            helper.assertTrue(scene.in(ProductionStockScene.FIRST_TARGET, Items.STICK) == 8, "Eight sticks are kept after the rest, got "
                    + scene.in(ProductionStockScene.FIRST_TARGET, Items.STICK) + ", production " + scene.production());
            helper.assertTrue(scene.started.size() == 2 && !scene.started.keySet().stream().toList().get(1).equals(first[0]),
                    "A second production made them: " + scene.started);
            scene.finish();
        });
    }

    /**
     * The stock target is removed while the production crafts: it ends and everything goes back to the storage.
     */
    public static void removedSealEndsTheProduction(GameTestHelper helper) {
        ProductionStockScene scene = sticksFromLogs(helper);
        boolean[] done = once(scene, FINISH, Production.Stage.CRAFTING,
                found -> Workshops.of(found.level).update(found.workshop, w -> w.withStockTarget(new ItemStack(Items.STICK), 0)));
        endsWithEverythingBack(scene, done);
    }

    /**
     * The container is broken while the production collects: it ends and everything goes back to the storage.
     */
    public static void brokenContainerEndsTheProduction(GameTestHelper helper) {
        ProductionStockScene scene = sticksFromLogs(helper);
        boolean[] done = once(scene, FINISH, Production.Stage.CRAFTING,
                found -> helper.setBlock(ProductionStockScene.FIRST_TARGET, Blocks.AIR));
        endsWithEverythingBack(scene, done);
    }

    private static void endsWithEverythingBack(ProductionStockScene scene, boolean[] done) {
        scene.helper.runAfterDelay(FINISH, () -> {
            scene.helper.assertTrue(done[0], "The stage was reached");
            scene.helper.assertTrue(scene.stock().isEmpty() && scene.production().isEmpty() && scene.started.size() == 1,
                    "The production ended and none followed: " + scene.started + ", production " + scene.production());
            // A log that was crafted into planks before the end stays planks
            scene.helper.assertTrue(8 * scene.in(ProductionStockScene.LOG_CHEST, Items.OAK_LOG)
                    + 2 * scene.in(ProductionStockScene.LOG_CHEST, Items.OAK_PLANKS)
                    + scene.in(ProductionStockScene.LOG_CHEST, Items.STICK) == 32, "Everything is back in the storage: logs "
                    + scene.in(ProductionStockScene.LOG_CHEST, Items.OAK_LOG) + ", planks "
                    + scene.in(ProductionStockScene.LOG_CHEST, Items.OAK_PLANKS));
            scene.finish();
        });
    }
}
