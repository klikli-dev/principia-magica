// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftRun;
import com.klikli_dev.principiamagica.content.golem.job.crafting.RunChooser;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Gametests of how a golem chooses its run: an idle golem does not scan on every tick, a new order wakes the idle golems at once, an order far down
 * the priority list is still reached, and the storage a choice scans does not grow with the number of orders.
 */
public class WorkshopChooseGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos CATCH_ALL_POS = new BlockPos(2, 2, 0);
    private static final BlockPos SHELF_POS = new BlockPos(6, 2, 0);

    /**
     * A golem with a torch tablet, linked to a catch-all chest of coal and sticks, connected to a board of its owner.
     */
    private record Connected(ServerLevel level, ServerPlayer owner, GolemEntity golem, UUID workshop, BlockPos board) {
    }

    private static Connected connect(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CATCH_ALL_POS, new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        ContainerLink link = StorageGameTests.link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL);
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(link), CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        helper.assertTrue(WorkshopBoards.connect(owner, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED, "The golem connects to the board");
        UUID workshop = WorkshopBoards.at(level, board).orElseThrow().id();
        return new Connected(level, owner, golem, workshop, board);
    }

    private static Workplace placeOf(Connected connected) {
        return connected.golem().getWorkplace(connected.level()).orElseThrow();
    }

    /**
     * The run choice, called directly: a choice starts nothing, see {@link RunChooser#choose}.
     */
    private static RunChooser.Outcome choose(Connected connected) {
        return RunChooser.choose(connected.level(), connected.golem(), placeOf(connected));
    }

    /**
     * An idle golem with nothing to do does not scan on every tick: after a finished pass it waits {@link RunChooser#IDLE_WAIT_TICKS} or more, so
     * over 40 ticks of calls there is a stretch of about that length without a scan.
     */
    public static void idleGolemWaitsBeforeNextScan(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(), CraftingGameTests.torchTablet(helper));
        ServerLevel level = helper.getLevel();
        Workplace place = golem.getWorkplace(level).orElseThrow();
        long[] counts = new long[41];
        long base = RunChooser.scanCount(golem.getUUID());
        for (int tick = 1; tick <= 40; tick++) {
            int at = tick;
            helper.runAfterDelay(tick, () -> {
                RunChooser.choose(level, golem, place);
                counts[at] = RunChooser.scanCount(golem.getUUID());
            });
        }
        helper.runAfterDelay(42, () -> {
            // The longest stretch of ticks without a scan: a finished pass makes the golem wait this long, the cap may hold a tick back
            int longest = 0;
            int run = 0;
            for (int tick = 1; tick <= 40; tick++) {
                long previous = tick == 1 ? base : counts[tick - 1];
                if (counts[tick] == previous) {
                    run++;
                    longest = Math.max(longest, run);
                } else {
                    run = 0;
                }
            }
            helper.assertTrue(longest >= RunChooser.IDLE_WAIT_TICKS - 1,
                    "An idle golem waits at least the idle wait after a finished pass, its longest wait in 40 ticks is " + longest + " ticks");
            helper.succeed();
        });
    }

    /**
     * An order placed while the golem idles is chosen within a few ticks: the placement wakes the idle golem, which looks again within the wake
     * stagger, see {@link RunChooser#wakeAll}.
     */
    public static void placedOrderWakesIdleGolem(GameTestHelper helper) {
        Connected connected = connect(helper);
        helper.assertTrue(choose(connected).choice().isEmpty(), "Without an order the golem has no run");
        for (int i = 0; i < 3; i++) {
            choose(connected);
        }

        WorkshopOrders.place(connected.level(), connected.workshop(), new ItemStack(Items.TORCH), 4, Optional.empty(), Optional.empty());
        AtomicBoolean chosen = new AtomicBoolean();
        for (int tick = 1; tick <= 2; tick++) {
            helper.runAfterDelay(tick, () -> {
                if (choose(connected).choice().isPresent()) {
                    chosen.set(true);
                }
            });
        }
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(chosen.get(), "The order placed while the golem idles is chosen within 2 ticks");
            helper.succeed();
        });
    }

    /**
     * With 63 orders blocked (for sticks, with no planks in storage) and a torch order last, the torch order is still reached: the golem makes its run
     * for it, and the order is not starved by the ones before it.
     */
    public static void sixtyFourthOrderIsReachedWhileFirstBlocked(GameTestHelper helper) {
        Connected connected = connect(helper);
        // A shelf with a stick tablet, made from planks the storage does not hold
        WorkshopLinkGameTests.placeShelf(helper, SHELF_POS);
        helper.assertTrue(WorkshopBoards.togglePart(connected.owner(), connected.level(), connected.board(), helper.absolutePos(SHELF_POS),
                connected.golem()) == WorkshopBoards.PartResult.LINKED, "The shelf links");
        TabletShelfBlockEntity shelf = (TabletShelfBlockEntity) connected.level().getBlockEntity(helper.absolutePos(SHELF_POS));
        shelf.addTablet(CraftingGameTests.tablet(helper, Items.OAK_PLANKS, null, null, Items.OAK_PLANKS, null, null, null, null, null));

        for (int i = 0; i < 63; i++) {
            WorkshopOrders.place(connected.level(), connected.workshop(), new ItemStack(Items.STICK), 4, Optional.empty(), Optional.empty());
        }
        UUID last = WorkshopOrders.place(connected.level(), connected.workshop(), new ItemStack(Items.TORCH), 4, Optional.empty(), Optional.empty())
                .order().orElseThrow().id();

        helper.succeedWhen(() -> {
            CraftRun run = connected.golem().getCraftRun();
            helper.assertTrue(run != null && run.purpose() instanceof CraftPurpose.Order order && order.order().equals(last),
                    "The torch order, the 64th, gets its run while the 63 sticks wait for planks");
        });
    }

    /**
     * One choice scans the storage as often with 64 open orders as with 16: its lookups are shared, and the orders it looks at are bounded.
     */
    public static void choiceScansDoNotGrowWithOrders(GameTestHelper helper) {
        Connected connected = connect(helper);
        List<Order> orders = new ArrayList<>();
        for (int i = 0; i < 64; i++) {
            orders.add(new Order(UUID.randomUUID(), new ItemStack(Items.TORCH), 4, 0, Optional.empty(), Optional.empty(), 0L));
        }
        Workshops.of(connected.level()).update(connected.workshop(), current -> current.withOrders(orders));
        long scans64 = scansOfOneChoice(connected);

        Workshops.of(connected.level()).update(connected.workshop(), current -> current.withOrders(orders.subList(0, 16)));
        long scans16 = scansOfOneChoice(connected);

        helper.assertTrue(scans64 == scans16, "A choice scans the containers as often with 64 orders as with 16: " + scans64 + " against " + scans16);
        helper.succeed();
    }

    /**
     * A pass that stops at the place limit is not a finished pass, so the golem does not wait: with 40 blocked stick orders before a torch order, the
     * golem's own brain starts the torch run within 12 ticks. Without the retry the brain's cooldown from the unfinished pass delays it past that.
     */
    public static void incompletePassLooksAgainNextTick(GameTestHelper helper) {
        Connected connected = connect(helper);
        WorkshopLinkGameTests.placeShelf(helper, SHELF_POS);
        helper.assertTrue(WorkshopBoards.togglePart(connected.owner(), connected.level(), connected.board(), helper.absolutePos(SHELF_POS),
                connected.golem()) == WorkshopBoards.PartResult.LINKED, "The shelf links");
        TabletShelfBlockEntity shelf = (TabletShelfBlockEntity) connected.level().getBlockEntity(helper.absolutePos(SHELF_POS));
        shelf.addTablet(CraftingGameTests.tablet(helper, Items.OAK_PLANKS, null, null, Items.OAK_PLANKS, null, null, null, null, null));

        // No planks in storage: the sticks are blocked, and there are more of them than one scan looks at
        for (int i = 0; i < 40; i++) {
            WorkshopOrders.place(connected.level(), connected.workshop(), new ItemStack(Items.STICK), 4, Optional.empty(), Optional.empty());
        }
        WorkshopOrders.place(connected.level(), connected.workshop(), new ItemStack(Items.TORCH), 4, Optional.empty(), Optional.empty());

        // The golem runs its own brain here: the torch run must start within 12 ticks, which needs the unfinished passes to continue
        GolemEntity golem = connected.golem();
        AtomicBoolean started = new AtomicBoolean();
        for (int tick = 1; tick <= 12; tick++) {
            helper.runAfterDelay(tick, () -> {
                if (golem.getCraftRun() != null) {
                    started.set(true);
                }
            });
        }
        helper.runAfterDelay(13, () -> {
            helper.assertTrue(started.get(), "The torch run past the first 40 blocked sticks starts within 12 ticks, not after an idle wait");
            helper.succeed();
        });
    }

    private static long scansOfOneChoice(Connected connected) {
        long before = StorageItems.containerScans();
        choose(connected);
        return StorageItems.containerScans() - before;
    }
}
