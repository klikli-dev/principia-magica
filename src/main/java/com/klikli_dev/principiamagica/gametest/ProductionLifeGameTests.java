// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import java.util.Optional;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionStall;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions.Start;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionLoad;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.UUID;

/**
 * The life of a golem's load: death, a job change, a stylus pickup, an unload, and a save whose record and golem disagree. The load and its record
 * entry change together, and an entry whose golem is gone is forgotten, so the storage reserves the items again.
 */
public final class ProductionLifeGameTests {

    private static final BlockPos CONTAINER_POS = new BlockPos(2, 2, 0);
    private static final BlockPos SILO_POS = new BlockPos(8, 2, 0);

    private ProductionLifeGameTests() {
    }

    /**
     * A started chest production of two logs, its order open in the workshop, and a golem carrying one of them for it.
     */
    private static Order carrying(GameTestHelper helper, ProductionStartGameTests.Scene scene) {
        ProductionStartGameTests.linkSilo(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(scene.level()).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));
        helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "The chest starts");

        GolemEntity golem = scene.golem();
        ItemStack log = new ItemStack(Items.OAK_LOG);
        golem.getPouch().insert(log.copyWithCount(1));
        helper.assertTrue(Productions.setCarry(scene.level(), order.id(), golem.getUUID(), log, 1), "The golem carries a log");
        golem.setLoad(new ProductionLoad(order.id(), log, 1));
        return order;
    }

    private static void assertReleased(GameTestHelper helper, ServerLevel level, Order order, GolemEntity golem, String when) {
        helper.assertTrue(Productions.of(level, order.id()).orElseThrow().carried().isEmpty(), "Nothing is carried after " + when);
        helper.assertTrue(golem.getLoad() == null, "The load is gone after " + when);
    }

    /**
     * A golem that dies takes its load with it: the pouch drops, so the record forgets the items and the storage reserves them again.
     */
    public static void deathReleasesTheLoad(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ServerLevel level = scene.level();
        Order order = carrying(helper, scene);
        scene.golem().die(level.damageSources().generic());
        assertReleased(helper, level, order, scene.golem(), "the death");
        Workshops.of(level).removeProduction(order.id());
        helper.succeed();
    }

    /**
     * A job change drops the pouch at the golem, so its load is released the same way.
     */
    public static void jobChangeReleasesTheLoad(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ServerLevel level = scene.level();
        Order order = carrying(helper, scene);
        scene.golem().takeJob();
        assertReleased(helper, level, order, scene.golem(), "the job changed");
        Workshops.of(level).removeProduction(order.id());
        helper.succeed();
    }

    /**
     * A golem picked up with a stylus keeps its pouch in the item, and its load becomes leftovers: placed again, the items are the golem's leftovers.
     */
    public static void pickupMakesTheLoadLeftovers(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ServerLevel level = scene.level();
        Order order = carrying(helper, scene);
        scene.golem().releaseFromProduction();
        assertReleased(helper, level, order, scene.golem(), "the pickup");
        helper.assertTrue(scene.golem().getPouch().count(stack -> ItemStack.isSameItemSameComponents(stack, new ItemStack(Items.OAK_LOG))) == 1,
                "The pouch keeps its log for the item");
        Workshops.of(level).removeProduction(order.id());
        helper.succeed();
    }

    /**
     * An unloaded golem keeps its load, which it saves with itself, but gives up its claim: nothing waits for a golem that is not there.
     */
    public static void unloadDropsTheClaimAndKeepsTheLoad(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ServerLevel level = scene.level();
        Order order = carrying(helper, scene);
        ItemStack log = new ItemStack(Items.OAK_LOG);
        helper.assertTrue(Productions.claim(level, scene.golem().getUUID(), order.id(), log, 1, helper.absolutePos(CONTAINER_POS),
                helper.absolutePos(SILO_POS)), "The golem claims a log beyond its load");
        helper.assertTrue(Productions.claimOf(scene.golem().getUUID()).isPresent(), "The claim is held before the unload");

        scene.golem().remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        helper.assertTrue(Productions.claimOf(scene.golem().getUUID()).isEmpty(), "The unload drops the claim");
        helper.assertTrue(scene.golem().getLoad() != null, "The load stays with the golem");
        helper.assertTrue(Productions.of(level, order.id()).orElseThrow().carried().size() == 1, "The record keeps the golem's entry");
        Workshops.of(level).removeProduction(order.id());
        helper.succeed();
    }

    /**
     * A load without a record entry, as a save can leave it, becomes leftovers: the record is the truth about what the golem carries.
     */
    public static void loadWithoutRecordBecomesLeftovers(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ServerLevel level = scene.level();
        ProductionStartGameTests.linkSilo(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(level).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));
        helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "The chest starts");
        GolemEntity golem = scene.golem();
        ItemStack log = new ItemStack(Items.OAK_LOG);

        // The record holds no entry for the golem: the load is not real, so it is released
        golem.setLoad(new ProductionLoad(order.id(), log, 1));
        Productions.reconcileLoad(level, golem);
        helper.assertTrue(golem.getLoad() == null, "A load without its record entry is leftovers, got " + golem.getLoad());

        // The record holds the same entry: the load stays
        helper.assertTrue(Productions.setCarry(level, order.id(), golem.getUUID(), log, 1), "The golem's entry is recorded");
        golem.setLoad(new ProductionLoad(order.id(), log, 1));
        Productions.reconcileLoad(level, golem);
        helper.assertTrue(golem.getLoad() != null, "A load the record holds is kept, got " + golem.getLoad());

        golem.setLoad(null);
        Productions.setCarry(level, order.id(), golem.getUUID(), log, 0);
        Workshops.of(level).removeProduction(order.id());
        helper.succeed();
    }

    /**
     * A record entry whose golem never comes back is forgotten after a minute, so the storage reserves its items again. The golem carried items of the
     * production, so the production ends, see {@link ProductionStall}.
     */
    public static void orphanEntryIsForgottenAfterAMinute(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ServerLevel level = scene.level();
        ProductionStartGameTests.linkSilo(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(level).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));
        helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "The chest starts");
        UUID gone = UUID.randomUUID();
        helper.assertTrue(Productions.setCarry(level, order.id(), gone, new ItemStack(Items.OAK_LOG), 1), "A golem that is gone carries a log");

        helper.runAfterDelay(Productions.ORPHAN_TICKS + 40, () -> {
            Optional<Production> ended = Productions.of(level, order.id());
            helper.assertTrue(ended.map(found -> found.stage() == Production.Stage.RETURNING && found.carried().isEmpty()).orElse(true),
                    "The entry of a golem that never came back is forgotten and its production ends, got " + ended);
            Workshops.of(level).removeProduction(order.id());
            helper.succeed();
        });
    }
}
