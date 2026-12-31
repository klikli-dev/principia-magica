// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.job.crafting.StorageIndex;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemMode;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftRun;
import com.klikli_dev.principiamagica.content.golem.job.crafting.RunChooser;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPouch;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import net.minecraft.world.item.Item;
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
    private static final BlockPos SORTED_POS = new BlockPos(4, 2, 0);
    private static final BlockPos SECOND_GOLEM_POS = new BlockPos(0, 2, 2);
    private static final BlockPos ALONE_GOLEM_POS = new BlockPos(10, 2, 6);
    private static final BlockPos ALONE_OTHER_POS = new BlockPos(10, 2, 8);

    /**
     * A golem with a torch tablet, linked to a catch-all chest of coal and sticks, connected to a board of its owner.
     */
    private record Connected(ServerLevel level, ServerPlayer owner, GolemEntity golem, UUID workshop, BlockPos board) {
    }

    private static Connected connect(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CATCH_ALL_POS, new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        ContainerLink link = StorageGameTests.link(helper, CATCH_ALL_POS, ContainerRole.BOTH);
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(link), CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(owner, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED, "The golem connects to the board");
        WorkshopLinkGameTests.addMat(helper, board, new BlockPos(2, 2, 2));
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
     * stagger, see {@link RunChooser#wakeWorkshop}.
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
            orders.add(new Order(UUID.randomUUID(), new ItemStack(Items.TORCH), 4, 0, Optional.empty(), Optional.empty(), 0L, false));
        }
        Workshops.of(connected.level()).update(connected.workshop(), current -> current.withOrders(orders));
        long scans64 = scansOfOneChoice(connected);

        Workshops.of(connected.level()).update(connected.workshop(), current -> current.withOrders(orders.subList(0, 16)));
        long scans16 = scansOfOneChoice(connected);

        helper.assertTrue(scans64 > 0, "A choice scans the containers at all, the counter counts " + scans64);
        helper.assertTrue(scans64 == scans16, "A choice scans the containers as often with 64 orders as with 16: " + scans64 + " against " + scans16);
        helper.succeed();
    }

    /**
     * A pass that stops at the place limit is not a finished pass, so the golem does not wait: with 40 blocked stick orders before a torch order, the
     * golem's own brain starts the torch run within 9 ticks. The six scans of the pass each run on the tick after the one before. A one-tick cooldown
     * between the scans would take two ticks each, twelve in all.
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

        // The golem runs its own brain here: the torch run must start within 9 ticks, which needs the unfinished passes to continue on the next tick
        GolemEntity golem = connected.golem();
        AtomicBoolean started = new AtomicBoolean();
        for (int tick = 1; tick <= 9; tick++) {
            helper.runAfterDelay(tick, () -> {
                if (golem.getCraftRun() != null) {
                    started.set(true);
                }
            });
        }
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(started.get(), "The torch run past the first 40 blocked sticks starts within 9 ticks, not after an idle wait");
            helper.succeed();
        });
    }

    /**
     * The run a choice is for: the order's id, empty for a stock run.
     */
    private static Optional<UUID> orderOf(RunChooser.Outcome outcome) {
        return outcome.choice().flatMap(choice -> choice.purpose() instanceof CraftPurpose.Order order ? Optional.of(order.order()) : Optional.empty());
    }

    /**
     * The priority is respected: with orders A and B for the same item, the golem's runs go to A while A still has a free amount. Checked on the golem's
     * own runs: whenever a run for B is active, A must have no free amount left.
     */
    public static void firstOrderIsServedBeforeSecond(GameTestHelper helper) {
        Connected connected = connect(helper);
        WorkshopOrders.place(connected.level(), connected.workshop(), new ItemStack(Items.TORCH), 64, Optional.empty(), Optional.empty());
        WorkshopOrders.place(connected.level(), connected.workshop(), new ItemStack(Items.TORCH), 4, Optional.empty(), Optional.empty());
        UUID first = Workshops.of(connected.level()).get(connected.workshop()).orElseThrow().orders().get(0).id();
        UUID second = Workshops.of(connected.level()).get(connected.workshop()).orElseThrow().orders().get(1).id();

        AtomicBoolean servedFirst = new AtomicBoolean();
        AtomicBoolean secondWhileFirstFree = new AtomicBoolean();
        for (int tick = 1; tick <= 600; tick++) {
            helper.runAfterDelay(tick, () -> {
                CraftRun run = connected.golem().getCraftRun();
                if (run == null || !(run.purpose() instanceof CraftPurpose.Order order)) {
                    return;
                }
                if (order.order().equals(first)) {
                    servedFirst.set(true);
                } else if (order.order().equals(second)) {
                    Workshop current = Workshops.of(connected.level()).get(connected.workshop()).orElseThrow();
                    if (OrderAccounting.free(connected.level(), current, current.order(first).orElseThrow()) > 0) {
                        secondWhileFirstFree.set(true);
                    }
                }
            });
        }
        helper.runAfterDelay(601, () -> {
            helper.assertTrue(servedFirst.get(), "The golem runs for the first order");
            helper.assertTrue(!secondWhileFirstFree.get(), "No run for the second order while the first still has a free amount");
            helper.succeed();
        });
    }

    /**
     * A moved order is the next run: after the golem chose the second order, moving it to the top makes it the first candidate again, so the next
     * choice is for it, not for the order the golem's last scan ended at.
     */
    public static void movedOrderIsChosenNext(GameTestHelper helper) {
        Connected connected = connect(helper);
        WorkshopOrders.place(connected.level(), connected.workshop(), new ItemStack(Items.TORCH), 4, Optional.empty(), Optional.empty());
        WorkshopOrders.place(connected.level(), connected.workshop(), new ItemStack(Items.TORCH), 4, Optional.empty(), Optional.empty());
        UUID second = Workshops.of(connected.level()).get(connected.workshop()).orElseThrow().orders().get(1).id();

        RunChooser.Outcome before = choose(connected);
        helper.assertTrue(orderOf(before).isPresent(), "A run is chosen before the move");
        WorkshopOrders.moveToTop(connected.level(), connected.workshop(), second);
        RunChooser.Outcome after = choose(connected);
        helper.assertTrue(orderOf(after).equals(Optional.of(second)), "The moved order is the next run, it is " + orderOf(after));
        helper.succeed();
    }

    /**
     * The order setting is respected: with orders first, a golem chooses the order and keeps choosing it while it has a free amount; with stock first,
     * it chooses the stock run and keeps choosing it.
     */
    public static void orderSettingDecidesTheFirstGroup(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CATCH_ALL_POS, new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        ContainerLink catchAll = StorageGameTests.link(helper, CATCH_ALL_POS, ContainerRole.BOTH);
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.TORCH}, 8));
        ContainerLink sorted = CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH);
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(catchAll, sorted), CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(owner, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED, "The golem connects");
        WorkshopLinkGameTests.addMat(helper, board, new BlockPos(2, 2, 2));
        UUID workshop = WorkshopBoards.at(level, board).orElseThrow().id();
        WorkshopOrders.place(level, workshop, new ItemStack(Items.TORCH), 64, Optional.empty(), Optional.empty());
        Connected connected = new Connected(level, owner, golem, workshop, board);

        // Orders first is the default
        RunChooser.Outcome orderFirst = choose(connected);
        helper.assertTrue(orderOf(orderFirst).isPresent(), "With orders first, the first run is for the order");
        helper.assertTrue(orderOf(choose(connected)).isPresent(), "With orders first, the order is still chosen while it has a free amount");

        Workshops.of(level).update(workshop, current -> current.withSettings(current.settings().withOrdersFirst(false)));
        RunChooser.Outcome stockFirst = choose(connected);
        helper.assertTrue(orderOf(stockFirst).isEmpty(), "With stock first, the first run is for the stock, it is " + orderOf(stockFirst));
        helper.assertTrue(orderOf(choose(connected)).isEmpty(), "With stock first, the stock is still chosen");
        helper.succeed();
    }

    /**
     * A wake every five ticks does not starve the places after the first sixteen: the pass goes on across the wakes, and the 41st place, a torch
     * order, is reached within 40 ticks, with 40 stick orders blocked before it.
     */
    public static void wakesDoNotStarveLaterPlaces(GameTestHelper helper) {
        Connected connected = connect(helper);
        WorkshopLinkGameTests.placeShelf(helper, SHELF_POS);
        helper.assertTrue(WorkshopBoards.togglePart(connected.owner(), connected.level(), connected.board(), helper.absolutePos(SHELF_POS),
                connected.golem()) == WorkshopBoards.PartResult.LINKED, "The shelf links");
        TabletShelfBlockEntity shelf = (TabletShelfBlockEntity) connected.level().getBlockEntity(helper.absolutePos(SHELF_POS));
        shelf.addTablet(CraftingGameTests.tablet(helper, Items.OAK_PLANKS, null, null, Items.OAK_PLANKS, null, null, null, null, null));
        for (int i = 0; i < 40; i++) {
            WorkshopOrders.place(connected.level(), connected.workshop(), new ItemStack(Items.STICK), 4, Optional.empty(), Optional.empty());
        }
        WorkshopOrders.place(connected.level(), connected.workshop(), new ItemStack(Items.TORCH), 4, Optional.empty(), Optional.empty());

        // The test makes the choices itself: the golem's own brain must not start a run, which would claim the torch order's free amount
        connected.golem().setMode(GolemMode.STAY);
        AtomicBoolean chosen = new AtomicBoolean();
        for (int tick = 1; tick <= 40; tick++) {
            int at = tick;
            helper.runAfterDelay(tick, () -> {
                if (at % 5 == 0) {
                    // A change of a setting is a change of the workshop: it wakes the golems
                    Workshops.of(connected.level()).update(connected.workshop(),
                            current -> current.withSettings(current.settings().withFavourite(new ItemStack(Items.DIRT), (at / 5) % 2 == 0)));
                }
                if (choose(connected).choice().isPresent()) {
                    chosen.set(true);
                }
            });
        }
        helper.runAfterDelay(41, () -> {
            helper.assertTrue(chosen.get(), "The torch order past 40 blocked sticks is reached within 40 ticks, despite a wake every five ticks");
            helper.succeed();
        });
    }

    /**
     * Two golems on one workshop: the second golem helps with the first order while it still has a free amount.
     */
    public static void secondGolemHelpsWithFirstOrder(GameTestHelper helper) {
        secondGolemRuns(helper, 64, true);
    }

    /**
     * Two golems on one workshop: once the first order has no free amount left after the first golem's run, the second golem takes the second order.
     */
    public static void secondGolemTakesSecondOrderWhenFirstIsClaimed(GameTestHelper helper) {
        secondGolemRuns(helper, 4, false);
    }

    private static void secondGolemRuns(GameTestHelper helper, int firstAmount, boolean secondTakesFirst) {
        Connected connected = connect(helper);
        ServerLevel level = connected.level();
        ContainerLink catchAll = StorageGameTests.link(helper, CATCH_ALL_POS, ContainerRole.BOTH);
        GolemEntity second = CraftingGameTests.craftingGolem(helper, SECOND_GOLEM_POS, List.of(catchAll), CraftingGameTests.torchTablet(helper));
        second.setOwnerUUID(connected.owner().getUUID());
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(connected.owner(), level, connected.board(), second) == WorkshopBoards.ConnectResult.CONNECTED,
                "The second golem connects");
        WorkshopOrders.place(level, connected.workshop(), new ItemStack(Items.TORCH), firstAmount, Optional.empty(), Optional.empty());
        WorkshopOrders.place(level, connected.workshop(), new ItemStack(Items.TORCH), 4, Optional.empty(), Optional.empty());
        UUID first = Workshops.of(level).get(connected.workshop()).orElseThrow().orders().get(0).id();
        UUID other = Workshops.of(level).get(connected.workshop()).orElseThrow().orders().get(1).id();

        AtomicBoolean firstBusy = new AtomicBoolean();
        AtomicBoolean rightForSecond = new AtomicBoolean();
        for (int tick = 1; tick <= 600; tick++) {
            helper.runAfterDelay(tick, () -> {
                CraftRun firstRun = connected.golem().getCraftRun();
                CraftRun secondRun = second.getCraftRun();
                if (firstRun != null && firstRun.purpose() instanceof CraftPurpose.Order order && order.order().equals(first)
                        && secondRun != null && secondRun.purpose() instanceof CraftPurpose.Order secondOrder) {
                    firstBusy.set(true);
                    if (secondOrder.order().equals(secondTakesFirst ? first : other)) {
                        rightForSecond.set(true);
                    }
                }
            });
        }
        helper.runAfterDelay(601, () -> {
            helper.assertTrue(firstBusy.get() && rightForSecond.get(), secondTakesFirst
                    ? "The second golem helps with the first order while it has a free amount"
                    : "The second golem takes the second order while the first has no free amount");
            helper.succeed();
        });
    }

    /**
     * A wake reaches only the golems it is for: an idle golem waits through a wake of another workshop, and looks again at once after a wake of its own
     * workshop. A golem with no workshop is woken only by a wake of its own scope.
     */
    public static void wakeReachesOnlyItsScope(GameTestHelper helper) {
        Connected connected = connect(helper);
        choose(connected);
        UUID golem = connected.golem().getUUID();
        long idle = RunChooser.scanCount(golem);
        RunChooser.wakeWorkshop(UUID.randomUUID());
        choose(connected);
        helper.assertTrue(RunChooser.scanCount(golem) == idle, "A wake of another workshop does not end the golem's wait");
        RunChooser.wakeWorkshop(connected.workshop());
        choose(connected);
        helper.assertTrue(RunChooser.scanCount(golem) == idle + 1, "A wake of its own workshop ends the golem's wait");

        StorageGameTests.buildFloor(helper);
        GolemEntity alone = CraftingGameTests.craftingGolem(helper, ALONE_GOLEM_POS, List.of(), CraftingGameTests.torchTablet(helper));
        GolemEntity other = CraftingGameTests.craftingGolem(helper, ALONE_OTHER_POS, List.of(), CraftingGameTests.torchTablet(helper));
        ServerLevel level = helper.getLevel();
        Workplace place = alone.getWorkplace(level).orElseThrow();
        RunChooser.choose(level, alone, place);
        long aloneIdle = RunChooser.scanCount(alone.getUUID());
        RunChooser.wakeScope(level, other);
        RunChooser.choose(level, alone, place);
        helper.assertTrue(RunChooser.scanCount(alone.getUUID()) == aloneIdle, "A golem without a workshop is not woken by another golem's wake");
        RunChooser.wakeScope(level, alone);
        RunChooser.choose(level, alone, place);
        helper.assertTrue(RunChooser.scanCount(alone.getUUID()) == aloneIdle + 1, "A golem without a workshop is woken by its own wake");
        helper.succeed();
    }

    /**
     * A golem that changes its scope is woken, even when its own number and the workshop's number are equal: the scope and the number are compared
     * together. The golem idles alone, its own number is raised to the workshop's, then it joins the workshop and must scan at once.
     */
    public static void scopeChangeCountsAsAWake(GameTestHelper helper) {
        Connected connected = connect(helper);
        ServerLevel level = connected.level();
        GolemEntity alone = CraftingGameTests.craftingGolem(helper, ALONE_GOLEM_POS, List.of(), CraftingGameTests.torchTablet(helper));
        alone.setOwnerUUID(connected.owner().getUUID());
        RunChooser.choose(level, alone, alone.getWorkplace(level).orElseThrow());
        long workshopNumber = RunChooser.scope(level, connected.golem()).number();
        while (RunChooser.scope(level, alone).number() < workshopNumber) {
            RunChooser.wakeScope(level, alone);
        }
        helper.assertTrue(RunChooser.scope(level, alone).number() == workshopNumber,
                "The golem's own number is raised to the workshop's: both are " + workshopNumber);
        RunChooser.choose(level, alone, alone.getWorkplace(level).orElseThrow());
        long idle = RunChooser.scanCount(alone.getUUID());

        helper.assertTrue(WorkshopLinkGameTests.connectForTest(connected.owner(), level, connected.board(), alone) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem joins the workshop");
        RunChooser.choose(level, alone, alone.getWorkplace(level).orElseThrow());
        helper.assertTrue(RunChooser.scanCount(alone.getUUID()) == idle + 1,
                "A change of scope counts as a wake: the golem scans at once, its scans are " + RunChooser.scanCount(alone.getUUID()) + " against " + idle);
        helper.succeed();
    }

    /**
     * The state a golem and a workshop keep is removed with them: the golem's state goes when it is removed, the workshop's when it is removed, and
     * everything goes when the server stops.
     */
    public static void stateIsRemovedWithItsGolemAndWorkshop(GameTestHelper helper) {
        Connected connected = connect(helper);
        choose(connected);
        UUID golem = connected.golem().getUUID();
        helper.assertTrue(RunChooser.retainsGolem(golem), "The golem's state is kept while it lives");
        RunChooser.wakeWorkshop(connected.workshop());
        helper.assertTrue(RunChooser.retainsWorkshop(connected.workshop()), "The workshop's state is kept while it lives");

        connected.golem().remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        helper.assertTrue(!RunChooser.retainsGolem(golem), "The golem's state is removed with the golem");

        Workshops.of(connected.level()).remove(connected.workshop());
        helper.assertTrue(!RunChooser.retainsWorkshop(connected.workshop()), "The workshop's state is removed with the workshop");

        StorageGameTests.buildFloor(helper);
        GolemEntity again = CraftingGameTests.craftingGolem(helper, ALONE_GOLEM_POS, List.of(), CraftingGameTests.torchTablet(helper));
        RunChooser.choose(connected.level(), again, again.getWorkplace(connected.level()).orElseThrow());
        RunChooser.wakeWorkshop(connected.workshop());
        RunChooser.forgetAll();
        helper.assertTrue(!RunChooser.retainsGolem(again.getUUID()) && !RunChooser.retainsWorkshop(connected.workshop()),
                "Everything is removed when the server stops");
        helper.succeed();
    }

    /**
     * A workshop with a golem, a catch-all chest with coal and sticks, and the given sorted link. The order for torches is placed with the given target,
     * relative to the test. Returns the workshop's id.
     */
    private static UUID stallScene(GameTestHelper helper, BlockPos target, ContainerLink sorted) {
        ServerLevel level = helper.getLevel();
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CATCH_ALL_POS, new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        ContainerLink catchAll = StorageGameTests.link(helper, CATCH_ALL_POS, ContainerRole.BOTH);
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(catchAll, sorted), CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        BlockPos board = helper.absolutePos(BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(owner, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED, "The golem connects");
        WorkshopLinkGameTests.addMat(helper, board, new BlockPos(2, 2, 2));
        UUID workshop = WorkshopBoards.at(level, board).orElseThrow().id();
        WorkshopOrders.Placement placed = WorkshopOrders.place(level, workshop, new ItemStack(Items.TORCH), 4, Optional.of(helper.absolutePos(target)), Optional.empty());
        helper.assertTrue(placed.result() == WorkshopOrders.PlaceResult.PLACED, "The order is placed, the result is " + placed.result());
        return workshop;
    }

    /**
     * The order of the workshop with the first id, looked up now: the first order is the one placed by {@link #stallScene}.
     */
    private static Order firstOrder(ServerLevel level, UUID workshop) {
        return Workshops.of(level).get(workshop).orElseThrow().orders().get(0);
    }

    /**
     * Checks that the order is delivered in full within the ticks: its delivered count is the amount, and the order is never shown as stuck in
     * progress for the whole time, see {@link #stallScene}.
     */
    private static void deliveredInFull(GameTestHelper helper, UUID workshop, int ticks) {
        ServerLevel level = helper.getLevel();
        helper.runAfterDelay(ticks, () -> {
            // a delivered order is completed and taken off the board, so an order that is gone is delivered
            Optional<Order> order = Workshops.of(level).get(workshop).orElseThrow().orders().stream().findFirst();
            helper.assertTrue(order.map(o -> o.delivered() == o.amount()).orElse(true),
                    "The order is delivered in full within " + ticks + " ticks, it has " + order.map(Order::delivered).orElse(0) + " of "
                            + order.map(Order::amount).orElse(0));
            helper.succeed();
        });
    }

    /**
     * An order whose target is a sorted chest that holds nothing and has no seal: the chest is chosen, so the golem delivers into it.
     */
    public static void stallSortedChestWithoutItem(GameTestHelper helper) {
        StorageGameTests.chest(helper, SORTED_POS);
        ContainerLink sorted = StorageGameTests.link(helper, SORTED_POS, ContainerRole.BOTH);
        UUID workshop = stallScene(helper, SORTED_POS, sorted);
        deliveredInFull(helper, workshop, 500);
    }

    /**
     * An order whose target is a sorted chest with a seal that refuses the item: the seal does not decide the target, so the golem delivers.
     */
    public static void stallSortedChestRefusingSeal(GameTestHelper helper) {
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.STICK}, 0));
        ContainerLink sorted = CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH);
        UUID workshop = stallScene(helper, SORTED_POS, sorted);
        deliveredInFull(helper, workshop, 500);
    }

    /**
     * An order whose target is a sorted chest that already holds the item, with its stock target met: the golem delivers into it.
     */
    public static void stallSortedChestHoldingItem(GameTestHelper helper) {
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.TORCH}, 8), new ItemStack(Items.TORCH, 8));
        ContainerLink sorted = CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH);
        UUID workshop = stallScene(helper, SORTED_POS, sorted);
        deliveredInFull(helper, workshop, 500);
    }

    /**
     * An order whose target is a full sorted chest: while it is full the order says NO_ROOM, not IN_PROGRESS, and the results stay safe; once the
     * chest has room, the delivery continues and the order is delivered in full.
     */
    public static void stallFullChestSaysNoRoomThenDelivers(GameTestHelper helper) {
        ItemStack[] full = new ItemStack[27];
        for (int i = 0; i < full.length; i++) {
            full[i] = new ItemStack(Items.TORCH, 64);
        }
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.TORCH}, 8), full);
        ContainerLink sorted = CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH);
        UUID workshop = stallScene(helper, SORTED_POS, sorted);
        ServerLevel level = helper.getLevel();
        BlockPos target = helper.absolutePos(SORTED_POS);
        helper.runAfterDelay(300, () -> {
            Workshop current = Workshops.of(level).get(workshop).orElseThrow();
            Optional<Order> order = current.orders().stream().findFirst();
            helper.assertTrue(order.isPresent(), "The order is still on the board while the target is full");
            helper.assertTrue(OrderAccounting.stateOf(level, current, order.get()) == OrderAccounting.State.NO_ROOM,
                    "A full target says NO_ROOM, the state is " + OrderAccounting.stateOf(level, current, order.get()));
            ((Container) level.getBlockEntity(target)).clearContent();
        });
        deliveredInFull(helper, workshop, 800);
    }

    /**
     * An order whose target is the half of a double chest that is not the one linked as sorted: the other half's link is the chest, so the order
     * is delivered there.
     */
    public static void stallDoubleChestOtherHalf(GameTestHelper helper) {
        StorageGameTests.doubleChest(helper);
        ContainerLink sorted = StorageGameTests.link(helper, StorageGameTests.DOUBLE_LEFT, ContainerRole.BOTH);
        UUID workshop = stallScene(helper, StorageGameTests.DOUBLE_RIGHT, sorted);
        deliveredInFull(helper, workshop, 500);
    }

    /**
     * Cancelling an order mid-run returns every ingredient and result to storage, counted exactly: the chest and the golem's pouch hold coal and sticks
     * that are used up one for one by the crafts, and four torches for each craft, and the golem's run and pouch are empty afterwards.
     */
    public static void cancelReturnsEverythingExactly(GameTestHelper helper) {
        Connected connected = connect(helper);
        ServerLevel level = connected.level();
        GolemEntity golem = connected.golem();
        WorkshopOrders.place(level, connected.workshop(), new ItemStack(Items.TORCH), 16, Optional.empty(), Optional.empty());
        UUID order = Workshops.of(level).get(connected.workshop()).orElseThrow().orders().get(0).id();
        Container chest = (Container) level.getBlockEntity(helper.absolutePos(CATCH_ALL_POS));

        AtomicBoolean cancelled = new AtomicBoolean();
        for (int tick = 1; tick <= 200; tick++) {
            helper.runAfterDelay(tick, () -> {
                if (!cancelled.get() && golem.getCraftRun() != null && holdsItems(golem)) {
                    WorkshopOrders.cancel(level, connected.workshop(), order);
                    cancelled.set(true);
                }
            });
        }
        helper.runAfterDelay(500, () -> {
            helper.assertTrue(cancelled.get(), "The order was cancelled while the golem held items");
            helper.assertTrue(golem.getCraftRun() == null, "The golem's run is over after the cancel");
            int coal = countKind(chest, Items.COAL);
            int sticks = countKind(chest, Items.STICK);
            int torches = countKind(chest, Items.TORCH);
            for (int slot = 0; slot < CraftPouch.SIZE; slot++) {
                ItemStack held = golem.getPouch().get(slot);
                if (!held.isEmpty()) {
                    helper.fail("The golem's pouch is empty after the cancel, it holds " + held);
                }
            }
            int crafts = 16 - coal;
            helper.assertTrue(sticks == 16 - crafts, "Sticks are back in storage, one per craft: " + sticks + " against " + (16 - crafts));
            helper.assertTrue(torches == 4 * crafts, "Torches are back in storage, four per craft: " + torches + " against " + 4 * crafts);
            helper.succeed();
        });
    }

    private static boolean holdsItems(GolemEntity golem) {
        for (int slot = 0; slot < CraftPouch.SIZE; slot++) {
            if (!golem.getPouch().get(slot).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private static int countKind(Container container, Item kind) {
        int total = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (stack.is(kind)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static long scansOfOneChoice(Connected connected) {
        long before = StorageIndex.scans();
        choose(connected);
        return StorageIndex.scans() - before;
    }
}