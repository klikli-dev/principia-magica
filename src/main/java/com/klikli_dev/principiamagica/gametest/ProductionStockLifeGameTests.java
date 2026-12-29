// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.gametest.ProductionStockScene.Keep;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.EnumSet;
import java.util.Set;

/**
 * A stock production over a save and load, and over the death of its golem. Every scene checks its ledger on every tick, see
 * {@link ProductionStockScene#check}.
 */
public final class ProductionStockLifeGameTests {

    private static final int FINISH = 2600;

    private ProductionStockLifeGameTests() {
    }

    /**
     * The workshop and the production are saved and loaded once in each stage, and put back as loaded: the hidden order comes back as it was, and
     * the target is still filled.
     */
    public static void savedAndLoadedInEveryStage(GameTestHelper helper) {
        ProductionStockScene scene = new ProductionStockScene(helper, 4, 0, new Keep(ProductionStockScene.FIRST_TARGET, Items.STICK, 16));
        Set<Production.Stage> loaded = EnumSet.noneOf(Production.Stage.class);
        scene.checkUntil(FINISH);
        for (int tick = 1; tick < FINISH; tick++) {
            helper.runAfterDelay(tick, () -> scene.production().ifPresent(production -> {
                if (loaded.add(production.stage())) {
                    reload(scene);
                }
            }));
        }
        helper.runAfterDelay(FINISH, () -> {
            helper.assertTrue(loaded.containsAll(Set.of(Production.Stage.COLLECTING, Production.Stage.CRAFTING)), "Loaded in " + loaded);
            helper.assertTrue(scene.in(ProductionStockScene.FIRST_TARGET, Items.STICK) == 16 && scene.started.size() == 1
                    && scene.stock().isEmpty(), "One production filled the target over the loads, got "
                    + scene.in(ProductionStockScene.FIRST_TARGET, Items.STICK) + " sticks, " + scene.started + ", stages " + loaded);
            scene.finish();
        });
    }

    /**
     * A production that returns its items is saved and loaded, and still returns them.
     */
    public static void savedAndLoadedWhileReturning(GameTestHelper helper) {
        ProductionStockScene scene = new ProductionStockScene(helper, 4, 0, new Keep(ProductionStockScene.FIRST_TARGET, Items.STICK, 16));
        boolean[] done = {false, false};
        scene.checkUntil(FINISH);
        for (int tick = 1; tick < FINISH; tick++) {
            helper.runAfterDelay(tick, () -> scene.production().ifPresent(production -> {
                if (!done[0] && production.stage() == Production.Stage.CRAFTING) {
                    done[0] = true;
                    helper.setBlock(ProductionStockScene.FIRST_TARGET.east(), Blocks.AIR);
                } else if (!done[1] && production.stage() == Production.Stage.RETURNING) {
                    done[1] = true;
                    reload(scene);
                }
            }));
        }
        helper.runAfterDelay(FINISH, () -> {
            helper.assertTrue(done[1], "It was loaded while returning");
            helper.assertTrue(scene.stock().isEmpty() && scene.production().isEmpty(), "It returned everything and left: " + scene.production());
            scene.finish();
        });
    }

    private static void reload(ProductionStockScene scene) {
        Workshops data = Workshops.of(scene.level);
        Tag saved = Workshops.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        Workshops back = Workshops.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        Workshop workshop = back.get(scene.workshop).orElseThrow();
        Production production = back.production(workshop.stock().orElseThrow().order().id()).orElseThrow();
        scene.helper.assertTrue(workshop.stock().equals(scene.stock()), "The hidden order loads as it was: " + workshop.stock() + " against "
                + scene.stock());
        data.put(workshop);
        data.putProduction(production);
    }

    /**
     * The golem that carries logs for the production dies: what it carried lies on the ground, and the other golem makes the target from the logs
     * that are left.
     */
    public static void golemKilledWhileCollecting(GameTestHelper helper) {
        killed(helper, Production.Stage.COLLECTING);
    }

    /**
     * The golem that crafts for the production dies: what it held lies on the ground, and the other golem makes the target.
     */
    public static void golemKilledWhileCrafting(GameTestHelper helper) {
        killed(helper, Production.Stage.CRAFTING);
    }

    private static void killed(GameTestHelper helper, Production.Stage stage) {
        ProductionStockScene scene = new ProductionStockScene(helper, 6, 0, new Keep(ProductionStockScene.FIRST_TARGET, Items.STICK, 16));
        scene.addGolem();
        boolean[] done = {false};
        scene.checkUntil(FINISH);
        for (int tick = 1; tick < FINISH; tick++) {
            helper.runAfterDelay(tick, () -> {
                if (done[0] || scene.production().map(production -> production.stage() != stage).orElse(true)) {
                    return;
                }
                for (GolemEntity golem : scene.golems) {
                    if (!golem.getPouch().stacks().isEmpty() || golem.getLoad() != null) {
                        done[0] = true;
                        golem.kill(helper.getLevel());
                        return;
                    }
                }
            });
        }
        helper.runAfterDelay(FINISH, () -> {
            helper.assertTrue(done[0], "A golem was killed while " + stage);
            helper.assertTrue(scene.in(ProductionStockScene.FIRST_TARGET, Items.STICK) == 16, "The target is filled, got "
                    + scene.in(ProductionStockScene.FIRST_TARGET, Items.STICK) + ", production " + scene.production());
            scene.finish();
        });
    }
}
