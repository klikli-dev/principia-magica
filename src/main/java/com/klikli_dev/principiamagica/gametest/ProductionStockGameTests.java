// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.StockProductions;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import com.klikli_dev.principiamagica.gametest.ProductionStockScene.Keep;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Stock targets that are made in several steps: when a production starts, what it fills, and when none is needed. Every scene checks its ledger on
 * every tick, see {@link ProductionStockScene#check}.
 */
public final class ProductionStockGameTests {

    private static final int FINISH = 1600;

    private ProductionStockGameTests() {
    }

    /**
     * Sixteen sticks are kept from logs alone: one production of the hidden order makes them in two steps and takes two of four logs.
     */
    public static void keepsSticksFromLogs(GameTestHelper helper) {
        ProductionStockScene scene = new ProductionStockScene(helper, 4, 0, new Keep(ProductionStockScene.FIRST_TARGET, Items.STICK, 16));
        scene.checkUntil(FINISH);
        helper.runAfterDelay(FINISH, () -> {
            helper.assertTrue(scene.in(ProductionStockScene.FIRST_TARGET, Items.STICK) == 16, "Sixteen sticks are kept, got "
                    + scene.in(ProductionStockScene.FIRST_TARGET, Items.STICK) + ", production " + scene.production());
            helper.assertTrue(scene.started.size() == 1, "One production made them, got " + scene.started.size());
            helper.assertTrue(scene.stock().isEmpty(), "The hidden order is gone, got " + scene.stock());
            helper.assertTrue(scene.in(ProductionStockScene.LOG_CHEST, Items.OAK_LOG) == 2, "Two logs are left");
            helper.assertTrue(scene.workshop().orders().isEmpty() && scene.workshop().finished().isEmpty(), "No order shows");
            scene.finish();
        });
    }

    /**
     * Two targets are made one after the other, although the workshop has two places and two silos: the first in the list first.
     */
    public static void twoTargetsOneAtATime(GameTestHelper helper) {
        ProductionStockScene scene = new ProductionStockScene(helper, 3, 0, new Keep(ProductionStockScene.FIRST_TARGET, Items.STICK, 8),
                new Keep(ProductionStockScene.SECOND_TARGET, Items.CHEST, 1));
        ProductionStartGameTests.Scene desks = new ProductionStartGameTests.Scene(scene.level, scene.golems.getFirst(), scene.player,
                helper.absolutePos(new BlockPos(4, 2, 0)), scene.workshop);
        ProductionStartGameTests.linkDesk(helper, desks, ProductionStartGameTests.deskPos(0));
        ProductionStartGameTests.linkDesk(helper, desks, ProductionStartGameTests.deskPos(1));
        scene.linkSilo(ProductionStockScene.SECOND_SILO);
        scene.checkUntil(FINISH);
        helper.runAfterDelay(FINISH, () -> {
            helper.assertTrue(scene.in(ProductionStockScene.FIRST_TARGET, Items.STICK) == 8
                    && scene.in(ProductionStockScene.SECOND_TARGET, Items.CHEST) == 1, "Both targets are filled: "
                    + scene.in(ProductionStockScene.FIRST_TARGET, Items.STICK) + " sticks, "
                    + scene.in(ProductionStockScene.SECOND_TARGET, Items.CHEST) + " chests, production " + scene.production());
            helper.assertTrue(List.copyOf(scene.started.values()).equals(List.of(helper.absolutePos(ProductionStockScene.FIRST_TARGET),
                    helper.absolutePos(ProductionStockScene.SECOND_TARGET))), "First the first target, then the second: " + scene.started);
            scene.finish();
        });
    }

    /**
     * While the golem can make the sticks in one step from the planks at hand, no production starts.
     */
    public static void singleStepMakesNoProduction(GameTestHelper helper) {
        ProductionStockScene scene = new ProductionStockScene(helper, 2, 8, new Keep(ProductionStockScene.FIRST_TARGET, Items.STICK, 16));
        scene.checkUntil(FINISH);
        helper.runAfterDelay(FINISH, () -> {
            helper.assertTrue(scene.in(ProductionStockScene.FIRST_TARGET, Items.STICK) == 16, "The golem keeps the sticks in one step, got "
                    + scene.in(ProductionStockScene.FIRST_TARGET, Items.STICK));
            helper.assertTrue(scene.started.isEmpty(), "No production started: " + scene.started);
            scene.finish();
        });
    }

    /**
     * A stock run takes the two planks at hand, and the production makes only the rest of the gap. Planks that come in while it runs would let a
     * golem make the sticks in one step, but what the production still owes counts as claimed, so the gap is filled once.
     */
    public static void stockRunAndProductionFillTheGapOnce(GameTestHelper helper) {
        ProductionStockScene scene = new ProductionStockScene(helper, 2, 2, new Keep(ProductionStockScene.FIRST_TARGET, Items.STICK, 16));
        scene.addGolem();
        scene.checkUntil(FINISH);
        boolean[] added = {false};
        for (int tick = 1; tick < FINISH; tick++) {
            helper.runAfterDelay(tick, () -> {
                if (!added[0] && scene.stock().isPresent()) {
                    added[0] = true;
                    helper.assertTrue(scene.stock().get().order().amount() == 12, "The production makes what the stock run does not: "
                            + scene.stock().get().order().amount());
                    scene.addToLogChest(Items.OAK_PLANKS, 8);
                }
            });
        }
        helper.runAfterDelay(FINISH, () -> {
            helper.assertTrue(added[0], "A production started");
            helper.assertTrue(scene.in(ProductionStockScene.FIRST_TARGET, Items.STICK) == 16, "The gap is filled once: "
                    + scene.in(ProductionStockScene.FIRST_TARGET, Items.STICK));
            scene.finish();
        });
    }

    /**
     * Without logs nothing starts, and the target is planned a few times only, not once a second. Once logs come in, the production starts.
     */
    public static void missingRawMaterialDoesNotLoop(GameTestHelper helper) {
        ProductionStockScene scene = new ProductionStockScene(helper, 0, 0, new Keep(ProductionStockScene.FIRST_TARGET, Items.STICK, 16));
        int back = 600;
        scene.checkUntil(FINISH);
        helper.runAfterDelay(back, () -> {
            int plans = StockProductions.plansOf(scene.workshop);
            // One plan each time the refused answer expires, see Productions.ASK_KEPT_TICKS
            helper.assertTrue(plans >= 1 && plans <= back / Productions.ASK_KEPT_TICKS + 2, "Planned " + plans + " times in " + back + " ticks");
            helper.assertTrue(scene.started.isEmpty(), "Nothing starts without logs");
            scene.addToLogChest(Items.OAK_LOG, 2);
        });
        helper.runAfterDelay(FINISH, () -> {
            helper.assertTrue(scene.in(ProductionStockScene.FIRST_TARGET, Items.STICK) == 16, "The logs that came in are used, got "
                    + scene.in(ProductionStockScene.FIRST_TARGET, Items.STICK) + ", production " + scene.production());
            scene.finish();
        });
    }

    /**
     * The board shows the production in the row of its target, through collecting and crafting, and no order of it.
     */
    public static void boardShowsTheProductionInItsRow(GameTestHelper helper) {
        ProductionStockScene scene = new ProductionStockScene(helper, 4, 0, new Keep(ProductionStockScene.FIRST_TARGET, Items.STICK, 16),
                new Keep(ProductionStockScene.SECOND_TARGET, Items.CHEST, 0));
        Set<OrderAccounting.State> shown = EnumSet.noneOf(OrderAccounting.State.class);
        scene.checkUntil(FINISH);
        for (int tick = 1; tick < FINISH; tick++) {
            helper.runAfterDelay(tick, () -> {
                if (scene.production().isEmpty()) {
                    return;
                }
                WorkshopSnapshot snapshot = WorkshopSnapshot.build(scene.level, scene.workshop(), List.of(), List.of());
                helper.assertTrue(snapshot.standing().size() == 1 && snapshot.standing().getFirst().making().isPresent(),
                        "The row of the target shows the production: " + snapshot.standing());
                helper.assertTrue(snapshot.active().isEmpty() && snapshot.finished().isEmpty(), "The orders show nothing");
                shown.add(snapshot.standing().getFirst().making().get().state());
            });
        }
        helper.runAfterDelay(FINISH, () -> {
            helper.assertTrue(shown.contains(OrderAccounting.State.COLLECTING) && shown.contains(OrderAccounting.State.CRAFTING),
                    "Collecting and crafting showed: " + shown);
            helper.assertTrue(WorkshopSnapshot.build(scene.level, scene.workshop(), List.of(), List.of()).standing().getFirst().making().isEmpty(),
                    "Nothing shows once it is done");
            scene.finish();
        });
    }

    /**
     * With the feature off no target is planned and none is made in steps.
     */
    public static void featureOffDoesNothing(GameTestHelper helper) {
        ProductionStockScene scene = new ProductionStockScene(helper, 4, 0, new Keep(ProductionStockScene.FIRST_TARGET, Items.STICK, 16));
        Productions.disableFor(scene.workshop);
        scene.checkUntil(300);
        helper.runAfterDelay(300, () -> {
            helper.assertTrue(scene.started.isEmpty() && StockProductions.plansOf(scene.workshop) == 0, "Nothing is planned with the feature off");
            helper.assertTrue(scene.in(ProductionStockScene.LOG_CHEST, Items.OAK_LOG) == 4, "The logs stay");
            scene.finish();
        });
    }
}
