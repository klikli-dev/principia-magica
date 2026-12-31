// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions.Start;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveSlateBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The ending of a production: what happens when its order is cancelled, its archive breaks, its storage is full, its order is placed again at once, or its
 * golem dies while it returns. Every scene checks the ledger on every tick up to its end, see {@link ProductionLedger}.
 */
public final class ProductionEndingGameTests {

    /** The ticks the golem needs to collect the two logs into the archive, see {@link ProductionCollectGameTests}. */
    private static final int COLLECT_TICKS = 300;
    /** The ticks the golem gets to return the archive's logs to the chest. */
    private static final int RETURN_TICKS = 600;
    private static final BlockPos ARCHIVE_POS = new BlockPos(8, 2, 0);
    private static final BlockPos CHEST_POS = new BlockPos(2, 2, 0);

    private ProductionEndingGameTests() {
    }

    /**
     * A production started for a chest from two logs, with its ledger running on every tick up to the scene's end.
     */
    private record Started(ProductionStartGameTests.Scene scene, Order order, List<GolemEntity> golems, List<ServerPlayer> players) {
    }

    /**
     * @param end the tick the scene finishes on; the ledger is checked on every tick before it
     */
    private static Started started(GameTestHelper helper, int end) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(scene.level()).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));
        List<GolemEntity> golems = List.of(scene.golem());
        List<ServerPlayer> players = List.of(scene.player());
        Map<Item, Integer> start = ProductionLedger.start(helper, golems, players, scene.id(), List.of(Items.OAK_LOG));
        helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "The chest starts");
        ProductionLedger.everyTick(helper, end - 1, scene.id(), order.id(), golems, players, start);
        return new Started(scene, order, golems, players);
    }

    /**
     * Moves the two logs from the chest into the owned archive and records them as fetched, so the production has real archive items to return. The world
     * ledger still counts the same logs, and the record balances.
     */
    private static void moveLogsToArchive(GameTestHelper helper, Started started) {
        Container chest = chest(helper);
        int moved = 0;
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            ItemStack stack = chest.getItem(slot);
            if (stack.is(Items.OAK_LOG)) {
                moved += stack.getCount();
                chest.setItem(slot, ItemStack.EMPTY);
            }
        }
        helper.assertTrue(moved == 2, "Two logs leave the chest, got " + moved);
        helper.assertTrue(archive(helper).insert(new ItemStack(Items.OAK_LOG), moved) == moved, "The logs enter the archive");
        helper.assertTrue(Productions.recordFetched(started.scene().level(), started.order().id(), new ItemStack(Items.OAK_LOG), moved),
                "The logs are in the fetched ledger");
    }

    /**
     * Cancelled at the tick: the production returns its logs to the chest, whichever stage it is in, and is gone when the return is done.
     */
    static void cancelAt(GameTestHelper helper, int tick) {
        int end = tick + RETURN_TICKS + 1;
        Started started = started(helper, end);
        ServerLevel level = started.scene().level();
        UUID workshop = started.scene().id();
        helper.runAfterDelay(tick, () -> WorkshopOrders.cancel(level, workshop, started.order().id()));
        helper.runAfterDelay(end, () -> {
            helper.assertTrue(Productions.of(level, started.order().id()).isEmpty(),
                    "The cancelled production is gone once its archive is empty, got " + Productions.of(level, started.order().id()));
            helper.assertTrue(archive(helper).used() == 0, "The archive is empty, got " + archive(helper).used());
            helper.assertTrue(logsIn(helper, CHEST_POS) == 2, "The two logs are back in the chest, got " + logsIn(helper, CHEST_POS));
            ProductionCollectGameTests.cleanUp(level, workshop, started.order().id());
            helper.succeed();
        });
    }

    /** Cancelled early, while the golem only walks to the chest. */
    public static void cancelEarlyReturnsAll(GameTestHelper helper) {
        cancelAt(helper, 20);
    }

    /** Cancelled in the middle of the collecting. */
    public static void cancelMidReturnsAll(GameTestHelper helper) {
        cancelAt(helper, 150);
    }

    /** Cancelled at the end of the collecting, when the archive holds both logs or is about to. */
    public static void cancelLateReturnsAll(GameTestHelper helper) {
        cancelAt(helper, COLLECT_TICKS - 10);
    }

    /**
     * An archive that breaks while the golems collect: its logs drop with it, the record forgets them, and the production ends with nothing left to return.
     */
    public static void archiveBrokenWhileCollectingEndsTheProduction(GameTestHelper helper) {
        int end = 150 + RETURN_TICKS + 1;
        Started started = started(helper, end);
        ServerLevel level = started.scene().level();
        UUID workshop = started.scene().id();
        helper.runAfterDelay(150, () -> helper.setBlock(ARCHIVE_POS, Blocks.AIR));
        helper.runAfterDelay(end, () -> {
            helper.assertTrue(Productions.of(level, started.order().id()).isEmpty(),
                    "The production ends once its archive is gone, got " + Productions.of(level, started.order().id()));
            ProductionCollectGameTests.cleanUp(level, workshop, started.order().id());
            helper.succeed();
        });
    }

    /**
     * A golem claims a log of a collecting production, and its archive breaks: the production returns, so the claim goes with the archive, at once.
     */
    public static void archiveBreakDropsTheClaim(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        ServerLevel level = scene.level();
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(level).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));
        helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "The chest starts");
        helper.setBlock(ARCHIVE_POS, Blocks.AIR);
        helper.assertTrue(Productions.of(level, order.id()).isEmpty(), "The production ends once its archive is gone, got " + Productions.of(level, order.id()));
        ProductionCollectGameTests.cleanUp(level, scene.id(), order.id());
        helper.succeed();
    }

    /**
     * Storage full: the chest has no room for the logs, so the archive keeps them. Once the chest has room, the golem returns them.
     */
    public static void storageFullKeepsTheArchiveUntilRoom(GameTestHelper helper) {
        int end = COLLECT_TICKS + 200 + RETURN_TICKS + 1;
        Started started = started(helper, end);
        moveLogsToArchive(helper, started);
        ServerLevel level = started.scene().level();
        UUID workshop = started.scene().id();
        UUID order = started.order().id();
        helper.runAfterDelay(COLLECT_TICKS, () -> {
            Container chest = chest(helper);
            for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                chest.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
            }
            WorkshopOrders.cancel(level, workshop, order);
        });
        helper.runAfterDelay(COLLECT_TICKS + 200, () -> {
            helper.assertTrue(Productions.of(level, order).map(Production::stage).orElse(null) == Production.Stage.RETURNING,
                    "The production waits to return the logs, got " + Productions.of(level, order));
            helper.assertTrue(archive(helper).count(new ItemStack(Items.OAK_LOG)) == 2, "The logs stay in the archive while the chest is full");
            chest(helper).setItem(0, ItemStack.EMPTY);
        });
        helper.runAfterDelay(end, () -> {
            helper.assertTrue(Productions.of(level, order).isEmpty(), "The production ends once the logs are back, got " + Productions.of(level, order));
            helper.assertTrue(logsIn(helper, CHEST_POS) == 2, "The two logs are back in the chest, got " + logsIn(helper, CHEST_POS));
            ProductionCollectGameTests.cleanUp(level, workshop, order);
            helper.succeed();
        });
    }

    /**
     * The order is cancelled and placed again at once: the archive is still the old production's while its logs return, so the new order does not start
     * at once, and once the logs are back the archive belongs to no old order.
     */
    public static void cancelAndOrderAgainAtOnceWaitsForTheArchive(GameTestHelper helper) {
        int end = COLLECT_TICKS + RETURN_TICKS + 1;
        Started started = started(helper, end);
        moveLogsToArchive(helper, started);
        ServerLevel level = started.scene().level();
        UUID workshop = started.scene().id();
        Order[] again = new Order[1];
        helper.runAfterDelay(COLLECT_TICKS, () -> {
            WorkshopOrders.cancel(level, workshop, started.order().id());
            again[0] = started.scene().order(new ItemStack(Items.CHEST), 1);
            Workshops.of(level).update(workshop, found -> found.withOrders(List.of(again[0])));
            Start first = started.scene().tryStart(again[0]).start();
            helper.assertTrue(first != Start.STARTED, "The archive is not free while its logs return, got " + first);
        });
        helper.runAfterDelay(end, () -> {
            helper.assertTrue(Productions.of(level, started.order().id()).isEmpty(), "The old production is gone");
            Optional<UUID> owner = archive(helper).owner();
            helper.assertTrue(owner.isEmpty() || owner.get().equals(again[0].id()), "The archive belongs to no old order, got " + owner);
            ProductionCollectGameTests.cleanUp(level, workshop, again[0].id());
            ProductionCollectGameTests.cleanUp(level, workshop, started.order().id());
            helper.succeed();
        });
    }

    /**
     * The golem dies while its archive returns: nothing returns the logs, so the production keeps its archive and its logs, and stays returning.
     */
    public static void golemKilledWhileReturningKeepsTheArchive(GameTestHelper helper) {
        int end = COLLECT_TICKS + 40 + RETURN_TICKS + 1;
        Started started = started(helper, end);
        moveLogsToArchive(helper, started);
        ServerLevel level = started.scene().level();
        UUID workshop = started.scene().id();
        UUID order = started.order().id();
        helper.runAfterDelay(COLLECT_TICKS, () -> WorkshopOrders.cancel(level, workshop, order));
        helper.runAfterDelay(COLLECT_TICKS + 40, () -> started.golems().get(0).hurtServer(level, level.damageSources().generic(), Float.MAX_VALUE));
        helper.runAfterDelay(end, () -> {
            Optional<Production> kept = Productions.of(level, order);
            if (archive(helper).used() > 0) {
                helper.assertTrue(kept.isPresent() && kept.get().stage() == Production.Stage.RETURNING,
                        "The archive's logs wait for a golem, the production is kept as returning, got " + kept);
                helper.assertTrue(archive(helper).owner().equals(Optional.of(order)), "The archive keeps its owner");
            }
            ProductionCollectGameTests.cleanUp(level, workshop, order);
            helper.succeed();
        });
    }

    private static ArchiveSlateBlockEntity archive(GameTestHelper helper) {
        return ProductionStartGameTests.archiveSlate(helper);
    }

    private static Container chest(GameTestHelper helper) {
        return (Container) helper.getLevel().getBlockEntity(helper.absolutePos(CHEST_POS));
    }

    /**
     * @return how many logs the chest at the relative position holds
     */
    private static int logsIn(GameTestHelper helper, BlockPos pos) {
        Container chest = (Container) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        int total = 0;
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            ItemStack stack = chest.getItem(slot);
            if (stack.is(Items.OAK_LOG)) {
                total += stack.getCount();
            }
        }
        return total;
    }
}
