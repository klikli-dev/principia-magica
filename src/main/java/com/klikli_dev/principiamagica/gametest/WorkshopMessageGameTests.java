// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderMessages;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of the order messages: a stuck order reports once per state after the state held, a finished order is queued where it finishes, a
 * cancelled order reports nothing, and the offline digest is summed, bounded and saved.
 */
public class WorkshopMessageGameTests {

    private static final UUID WORKSHOP = new UUID(7, 1);
    private static final UUID PLACER = new UUID(7, 2);
    private static final UUID OTHER = new UUID(7, 3);

    private static Order order(UUID id, Optional<UUID> placer) {
        return new Order(id, new ItemStack(Items.TORCH), 4, 0, Optional.empty(), placer, 0L, false);
    }

    private static List<OrderMessages.Seen> seen(Order order, OrderAccounting.State state) {
        return List.of(new OrderMessages.Seen(order, state));
    }

    /**
     * A stuck order reports once, after its state held for the hold time, and not again while the state stays.
     */
    public static void stuckReportsOnceAfterHold(GameTestHelper helper) {
        OrderMessages.Tracker tracker = new OrderMessages.Tracker();
        Order order = order(new UUID(1, 1), Optional.of(PLACER));
        helper.assertTrue(tracker.observe(0L, WORKSHOP, seen(order, OrderAccounting.State.NO_GOLEM)).isEmpty(),
                "A new stuck state does not report at once");
        helper.assertTrue(tracker.observe(599L, WORKSHOP, seen(order, OrderAccounting.State.NO_GOLEM)).isEmpty(),
                "A stuck state does not report before it held for the hold time");

        List<OrderMessages.Event> events = tracker.observe(600L, WORKSHOP, seen(order, OrderAccounting.State.NO_GOLEM));
        helper.assertTrue(events.size() == 1 && events.get(0).kind() == OrderMessages.Kind.STUCK, "The stuck state reports once it held");
        helper.assertTrue(events.get(0).state() == OrderAccounting.State.NO_GOLEM, "The report names the state");
        helper.assertTrue(tracker.observe(900L, WORKSHOP, seen(order, OrderAccounting.State.NO_GOLEM)).isEmpty(),
                "The same state is not reported again");

        helper.assertTrue(tracker.observe(1000L, WORKSHOP, seen(order, OrderAccounting.State.NO_STORAGE)).isEmpty(),
                "Another stuck state starts its own hold");
        List<OrderMessages.Event> next = tracker.observe(1600L, WORKSHOP, seen(order, OrderAccounting.State.NO_STORAGE));
        helper.assertTrue(next.size() == 1 && next.get(0).state() == OrderAccounting.State.NO_STORAGE,
                "Each stuck state reports once, when it has held");
        helper.succeed();
    }

    /**
     * A state that passes before the hold time does not report, and a state that comes back starts its hold again.
     */
    public static void passingStateDoesNotReport(GameTestHelper helper) {
        OrderMessages.Tracker tracker = new OrderMessages.Tracker();
        Order order = order(new UUID(1, 2), Optional.of(PLACER));
        tracker.observe(0L, WORKSHOP, seen(order, OrderAccounting.State.NO_GOLEM));
        tracker.observe(300L, WORKSHOP, seen(order, OrderAccounting.State.QUEUED));
        helper.assertTrue(tracker.observe(700L, WORKSHOP, seen(order, OrderAccounting.State.QUEUED)).isEmpty(),
                "A waiting state is not stuck, and the passed stuck state does not report");

        tracker.observe(800L, WORKSHOP, seen(order, OrderAccounting.State.NO_GOLEM));
        helper.assertTrue(tracker.observe(1200L, WORKSHOP, seen(order, OrderAccounting.State.NO_GOLEM)).isEmpty(),
                "A state that came back starts its hold again, so it is not reported after 400 ticks");
        helper.assertTrue(tracker.observe(1400L, WORKSHOP, seen(order, OrderAccounting.State.NO_GOLEM)).size() == 1,
                "It reports once it held for the hold time after coming back");
        helper.succeed();
    }

    /**
     * Each workshop is checked once in every check period, and the workshops do not all share one tick: their checks are spread over the period.
     */
    public static void checksAreSpreadByWorkshop(GameTestHelper helper) {
        int spread = 0;
        for (int index = 0; index < 16; index++) {
            UUID workshop = new UUID(15, index);
            int due = 0;
            long firstDue = -1;
            for (long tick = 1000; tick < 1000 + OrderMessages.CHECK_TICKS; tick++) {
                if (OrderMessages.dueAt(tick, workshop)) {
                    due++;
                    firstDue = firstDue < 0 ? tick : firstDue;
                }
            }
            helper.assertTrue(due == 1, "A workshop is checked once in each check period");
            spread |= 1 << (int) (firstDue - 1000);
        }
        helper.assertTrue(Integer.bitCount(spread) >= 4, "The checks of the workshops are not all on the same ticks");
        helper.succeed();
    }

    /**
     * An order waiting for ingredients is reported once its wait held, and the report names the first missing ingredient and how many are missing.
     */
    public static void waitingForIngredientsNamesTheMissing(GameTestHelper helper) {
        OrderMessages.Tracker tracker = new OrderMessages.Tracker();
        Order order = order(new UUID(1, 9), Optional.of(PLACER));
        List<OrderMessages.Seen> waiting = List.of(new OrderMessages.Seen(order, OrderAccounting.State.WAITING_INGREDIENTS,
                new ItemStack(Items.STICK), 3));
        tracker.observe(0L, WORKSHOP, waiting);
        List<OrderMessages.Event> events = tracker.observe(600L, WORKSHOP, waiting);
        helper.assertTrue(events.size() == 1 && events.get(0).state() == OrderAccounting.State.WAITING_INGREDIENTS,
                "A wait for ingredients is reported once it held");
        helper.assertTrue(events.get(0).missing().is(Items.STICK) && events.get(0).missingAmount() == 3,
                "The report names the first missing ingredient and how many are missing");
        helper.succeed();
    }

    /**
     * An order that goes back and forth between two stuck states reports each state once for the order, not once per visit: a state that came back
     * after another one does not report again.
     */
    public static void stuckStateReportsOncePerOrder(GameTestHelper helper) {
        OrderMessages.Tracker tracker = new OrderMessages.Tracker();
        Order order = order(new UUID(1, 8), Optional.of(PLACER));
        tracker.observe(0L, WORKSHOP, seen(order, OrderAccounting.State.NO_GOLEM));
        helper.assertTrue(tracker.observe(600L, WORKSHOP, seen(order, OrderAccounting.State.NO_GOLEM)).size() == 1,
                "The first stuck state reports once it held");

        tracker.observe(700L, WORKSHOP, seen(order, OrderAccounting.State.NO_STORAGE));
        helper.assertTrue(tracker.observe(1300L, WORKSHOP, seen(order, OrderAccounting.State.NO_STORAGE)).size() == 1,
                "The other stuck state reports once it held");

        tracker.observe(1400L, WORKSHOP, seen(order, OrderAccounting.State.NO_GOLEM));
        helper.assertTrue(tracker.observe(2000L, WORKSHOP, seen(order, OrderAccounting.State.NO_GOLEM)).isEmpty(),
                "The first state came back, but it was already reported for this order");
        helper.succeed();
    }

    /**
     * An order that leaves the open list without finishing, which is a cancel, reports nothing and is no longer tracked.
     */
    public static void cancelledOrderIsSilent(GameTestHelper helper) {
        OrderMessages.Tracker tracker = new OrderMessages.Tracker();
        Order cancelled = order(new UUID(1, 4), Optional.of(PLACER));
        tracker.observe(0L, WORKSHOP, seen(cancelled, OrderAccounting.State.NO_GOLEM));
        helper.assertTrue(tracker.observe(700L, WORKSHOP, List.of()).isEmpty(), "A cancelled order reports nothing");
        helper.assertTrue(tracker.tracked(WORKSHOP) == 0, "A cancelled order is no longer tracked");
        helper.succeed();
    }

    /**
     * An order is queued as done where it becomes finished in the workshop, so a finish between two checks is not missed, and the queue is handed out
     * once. A load does not queue the finished orders it already holds.
     */
    public static void finishedOrderIsQueuedWhereItFinishes(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        Workshops data = Workshops.of(scene.level());
        UUID id = scene.workshop().id();
        data.drainFinished();

        Order order = order(new UUID(14, 1), Optional.of(PLACER));
        Workshop open = data.get(id).orElseThrow().withOrders(List.of(order));
        data.put(open);
        helper.assertTrue(data.drainFinished().isEmpty(), "An order that is only placed is not done");

        data.put(open.updateOrder(order.withDelivered(4)));
        List<Workshops.Finished> done = data.drainFinished();
        helper.assertTrue(done.size() == 1 && done.get(0).order().id().equals(order.id()) && done.get(0).workshop().equals(id),
                "A finished order is queued where it finishes");
        helper.assertTrue(data.drainFinished().isEmpty(), "A queued finish is handed out once");

        Tag saved = Workshops.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        Workshops loaded = Workshops.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        helper.assertTrue(loaded.drainFinished().isEmpty(), "A load does not queue the orders it already holds as done");
        data.put(open);
        helper.succeed();
    }

    /**
     * The message goes to the player who placed the order, and only to them: an order of another player reports to that player.
     */
    public static void messageGoesOnlyToPlacer(GameTestHelper helper) {
        OrderMessages.Tracker tracker = new OrderMessages.Tracker();
        Order mine = order(new UUID(1, 5), Optional.of(PLACER));
        Order theirs = order(new UUID(1, 6), Optional.of(OTHER));
        Order nobodys = order(new UUID(1, 7), Optional.empty());
        List<OrderMessages.Seen> open = List.of(new OrderMessages.Seen(mine, OrderAccounting.State.NO_GOLEM),
                new OrderMessages.Seen(theirs, OrderAccounting.State.NO_GOLEM),
                new OrderMessages.Seen(nobodys, OrderAccounting.State.NO_GOLEM));
        tracker.observe(0L, WORKSHOP, open);
        List<OrderMessages.Event> events = tracker.observe(600L, WORKSHOP, open);

        helper.assertTrue(events.size() == 2, "Each placed order reports, and an order nobody placed does not");
        helper.assertTrue(events.stream().anyMatch(event -> event.placer().equals(PLACER) && event.order().equals(mine.id())),
                "The placer of the first order gets its message");
        helper.assertTrue(events.stream().anyMatch(event -> event.placer().equals(OTHER) && event.order().equals(theirs.id())),
                "The other player gets their own order's message, and not the first player's");
        helper.succeed();
    }

    /**
     * The offline digest of a player is summed, each count is capped, and the player's digest is taken once. Players beyond the bound are not kept.
     */
    public static void digestIsSummedBoundedAndTakenOnce(GameTestHelper helper) {
        // A store of its own: the save-wide digests of the other tests of the batch must not push these players out
        Workshops data = new Workshops();
        UUID first = new UUID(9, 1);
        UUID second = new UUID(9, 2);
        data.addDigest(first, 2, 1);
        data.addDigest(first, 1, 0);
        data.addDigest(second, 0, 3);
        Workshops.Digest summed = data.takeDigest(first).orElseThrow();
        helper.assertTrue(summed.done() == 3 && summed.stuck() == 1, "The digest sums what the player missed");
        helper.assertTrue(data.takeDigest(first).isEmpty(), "The digest is taken once");
        helper.assertTrue(data.takeDigest(second).orElseThrow().stuck() == 3, "Another player's digest is not touched");

        data.addDigest(first, 5000, 0);
        helper.assertTrue(data.takeDigest(first).orElseThrow().done() == OrderMessages.MAX_COUNT, "A count is capped");

        for (int index = 0; index < Workshops.MAX_DIGEST_PLAYERS + 6; index++) {
            data.addDigest(new UUID(10, index), 1, 0);
        }
        helper.assertTrue(data.takeDigest(new UUID(10, Workshops.MAX_DIGEST_PLAYERS + 5)).isPresent(),
                "The newest player gets a digest, even when the store is full");
        helper.assertTrue(data.takeDigest(new UUID(10, 0)).isEmpty(), "The oldest digest is dropped for it");
        helper.assertTrue(data.takeDigest(new UUID(10, 6)).isPresent(), "The digests after the dropped oldest are kept");
        helper.succeed();
    }

    /**
     * A digest survives a save and a load, so a player who was offline across a restart is still told.
     */
    public static void digestIsSaved(GameTestHelper helper) {
        // A store of its own: the save-wide digests of the other tests of the batch must not push these players out
        Workshops data = new Workshops();
        UUID player = new UUID(11, 1);
        // A give-up whose items went to a pickup chest: the place is saved with the counts
        BlockPos chest = new BlockPos(3, 64, -7);
        data.addDigest(player, 4, 2, 0, 1, Optional.of(chest));
        data.addInterruption(player, new OrderMessages.Interruption(new ItemStack(Items.GLASS), new ItemStack(Items.FURNACE), 60));
        Tag saved = Workshops.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        Workshops loaded = Workshops.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        Workshops.Digest back = loaded.takeDigest(player).orElseThrow(() -> new AssertionError("The digest is not saved"));
        helper.assertTrue(back.done() == 4 && back.stuck() == 2, "The saved digest keeps its counts");
        helper.assertTrue(back.gaveUp() == 1 && back.chest().equals(Optional.of(chest)), "The saved digest keeps the give-ups and the chest they went to");
        helper.assertTrue(back.interrupted().size() == 1 && back.interrupted().getFirst().seconds() == 60
                        && back.interrupted().getFirst().machine().is(Items.FURNACE),
                "The saved digest keeps the interruption notice, it has " + back.interrupted());
        data.takeDigest(player);
        helper.succeed();
    }

    /**
     * The key a message is built from, and the key of one of its arguments when that is a counted text: each count of orders picks its own form, so one
     * order reads as one order and two as two.
     */
    private static String keyOf(Component text) {
        return ((TranslatableContents) text.getContents()).getKey();
    }

    private static String formOf(Component text, int argument) {
        Object value = ((TranslatableContents) text.getContents()).getArgs()[argument];
        return value instanceof Component part && part.getContents() instanceof TranslatableContents form ? form.getKey() : String.valueOf(value);
    }

    /**
     * The summed lines pick the form of each count: one order finished and one got stuck read as one order each, and no line says "1 orders".
     */
    public static void digestLinesPickTheCountedForm(GameTestHelper helper) {
        Workshops.Digest oneEach = new Workshops.Digest(1, 1, 0, 0, Optional.empty());
        helper.assertTrue(formOf(OrderMessages.awayText(oneEach), 0).endsWith("away_done.one"), "One finished order reads in the one form");
        helper.assertTrue(formOf(OrderMessages.awayText(oneEach), 1).endsWith("away_stuck.one"), "One stuck order reads in the one form");

        Workshops.Digest twoFinished = new Workshops.Digest(2, 0, 0, 0, Optional.empty());
        helper.assertTrue(formOf(OrderMessages.awayText(twoFinished), 0).endsWith("away_done.other"), "Two finished orders read in the other form");
        helper.assertTrue(formOf(OrderMessages.awayText(twoFinished), 1).endsWith("away_stuck.zero"), "No stuck order reads in the zero form");

        Workshops.Digest onePickup = new Workshops.Digest(0, 0, 1, 0, Optional.empty());
        helper.assertTrue(keyOf(OrderMessages.awayPickupText(onePickup)).endsWith("away_pickup.one"), "One record waiting reads in the one form");
        Workshops.Digest twoPickup = new Workshops.Digest(0, 0, 2, 0, Optional.empty());
        helper.assertTrue(keyOf(OrderMessages.awayPickupText(twoPickup)).endsWith("away_pickup.other"), "Two records waiting read in the other form");

        Workshops.Digest oneGaveUp = new Workshops.Digest(0, 0, 0, 1, Optional.empty());
        helper.assertTrue(keyOf(OrderMessages.giveUpAway(oneGaveUp)).endsWith("away_gave_up_board.one"), "One order the golem could not bring reads in the one form");

        Order placed = order(new UUID(1, 4), Optional.of(PLACER));
        Component notice = OrderMessages.text(OrderMessages.interruptionEvent(placed, new ItemStack(Items.FURNACE), 60));
        helper.assertTrue(keyOf(notice).equals("message.principiamagica.workshop.notice.interrupted"),
                "The interruption notice uses the interruption text, it is " + keyOf(notice));
        TranslatableContents args = (TranslatableContents) notice.getContents();
        helper.assertTrue(args.getArgs().length == 3 && args.getArgs()[2].equals(60),
                "The interruption notice names the time limit in seconds");
        helper.succeed();
    }
}
