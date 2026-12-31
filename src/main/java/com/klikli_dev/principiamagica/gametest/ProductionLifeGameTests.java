// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Work;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The life of a golem's production work: death, a job change, a stylus pickup, an unload and an orphan. The record is the truth about the work and
 * the fetched ledger, and a work whose golem is gone is released safely.
 */
public final class ProductionLifeGameTests {

    private ProductionLifeGameTests() {
    }

    private static Production workOfOneLog(GameTestHelper helper, ProductionStartGameTests.Scene scene, Order order, UUID golem) {
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Workshops.of(scene.level()).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));
        helper.assertTrue(scene.tryStart(order).start() == Productions.Start.STARTED, "The chest starts");
        Production initial = Productions.of(scene.level(), order.id()).orElseThrow();
        Work work = new Work(golem, helper.absolutePos(ProductionStartGameTests.matPos()), 0, 0, 0, 1, List.of(), List.of());
        Workshops.of(scene.level()).putProduction(initial.withWorking(List.of(work)));
        helper.assertTrue(Productions.recordFetched(scene.level(), order.id(), golem, new ItemStack(Items.OAK_LOG), 1),
                "The log is in the fetched ledger and the work raw account");
        return Productions.of(scene.level(), order.id()).orElseThrow();
    }

    private static void assertEnded(GameTestHelper helper, ServerLevel level, Order order, String when) {
        Optional<Production> ended = Productions.of(level, order.id());
        helper.assertTrue(ended.map(found -> found.stage() == Production.Stage.RETURNING && found.working().isEmpty()).orElse(true),
                "The work is ended and the production returns after " + when + ", got " + ended);
    }

    private static void cleanUp(ServerLevel level, ProductionStartGameTests.Scene scene, Order order) {
        ProductionCollectGameTests.cleanUp(level, scene.id(), order.id());
    }

    /**
     * A golem that dies takes its work with it: its pouch drops, and the production ends so the record never waits for a dead golem.
     */
    public static void deathReleasesTheWork(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        GolemEntity golem = scene.golem();
        Production prepared = workOfOneLog(helper, scene, order, golem.getUUID());
        helper.assertTrue(prepared.workOf(golem.getUUID()).orElseThrow().raws().size() == 1, "The work holds a fetched raw log");
        golem.getPouch().insert(new ItemStack(Items.OAK_LOG, 1));
        golem.die(scene.level().damageSources().generic());
        assertEnded(helper, scene.level(), order, "the death");
        cleanUp(scene.level(), scene, order);
        helper.succeed();
    }

    /**
     * A job change drops the pouch at the golem and ends its production work the same way, so nothing is left without a crafting job.
     */
    public static void jobChangeReleasesTheWork(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        GolemEntity golem = scene.golem();
        workOfOneLog(helper, scene, order, golem.getUUID());
        golem.getPouch().insert(new ItemStack(Items.OAK_LOG, 1));
        golem.takeJob();
        assertEnded(helper, scene.level(), order, "the job changed");
        helper.assertTrue(golem.getPouch().isEmpty(), "The job change dropped the pouch");
        cleanUp(scene.level(), scene, order);
        helper.succeed();
    }

    /**
     * A golem picked up with a stylus keeps its pouch in the item, and its work ends: placed again, the items are the golem's leftovers.
     */
    public static void pickupMakesTheWorkLeftovers(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        GolemEntity golem = scene.golem();
        workOfOneLog(helper, scene, order, golem.getUUID());
        golem.getPouch().insert(new ItemStack(Items.OAK_LOG, 1));
        golem.releaseFromProduction();
        assertEnded(helper, scene.level(), order, "the pickup");
        helper.assertTrue(golem.getPouch().count(stack -> stack.is(Items.OAK_LOG)) == 1, "The pouch keeps its log for the item");
        cleanUp(scene.level(), scene, order);
        helper.succeed();
    }

    /**
     * A golem that unloads keeps its work and fetched ledger while it is away, and is lost as an orphan after a minute: its work is free and the
     * production ends.
     */
    public static void unloadKeepsWorkUntilOrphaned(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ServerLevel level = scene.level();
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        GolemEntity golem = scene.golem();
        workOfOneLog(helper, scene, order, golem.getUUID());
        golem.getPouch().insert(new ItemStack(Items.OAK_LOG, 1));
        golem.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        Production kept = Productions.of(level, order.id()).orElseThrow();
        helper.assertTrue(kept.workOf(golem.getUUID()).isPresent() && kept.fetchedOf(new ItemStack(Items.OAK_LOG)) == 1,
                "The unloaded golem keeps its work and fetched ledger, got " + kept);
        helper.runAfterDelay((int) Productions.ORPHAN_TICKS + 60, () -> {
            assertEnded(helper, level, order, "the orphan wait");
            cleanUp(level, scene, order);
            helper.succeed();
        });
    }

    /**
     * A work whose golem never comes back is ended after a minute, so its crafts and fetched raws do not stay blocked for good.
     */
    public static void orphanWorkEndsAfterAMinute(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ServerLevel level = scene.level();
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        UUID gone = UUID.randomUUID();
        workOfOneLog(helper, scene, order, gone);
        // Close the order so no new production starts after the orphan ends
        Workshops.of(level).update(scene.id(), workshop -> workshop.withOrders(List.of()));
        helper.runAfterDelay((int) Productions.ORPHAN_TICKS + 60, () -> {
            assertEnded(helper, level, order, "the orphan wait");
            cleanUp(level, scene, order);
            helper.succeed();
        });
    }
}
