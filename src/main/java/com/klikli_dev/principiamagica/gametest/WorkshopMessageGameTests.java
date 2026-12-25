// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderMessages;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Gametests of the order messages: a stuck order reports once per state after the state held, a done order reports once and only to the placer, a
 * cancelled order reports nothing, and the offline digest is summed, bounded and saved.
 */
public class WorkshopMessageGameTests {

    private static final UUID WORKSHOP = new UUID(7, 1);
    private static final UUID PLACER = new UUID(7, 2);
    private static final UUID OTHER = new UUID(7, 3);

    private static Order order(UUID id, Optional<UUID> placer) {
        return new Order(id, new ItemStack(Items.TORCH), 4, 0, Optional.empty(), placer, 0L);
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
        helper.assertTrue(tracker.observe(0L, WORKSHOP, seen(order, OrderAccounting.State.NO_GOLEM), Set.of()).isEmpty(),
                "A new stuck state does not report at once");
        helper.assertTrue(tracker.observe(599L, WORKSHOP, seen(order, OrderAccounting.State.NO_GOLEM), Set.of()).isEmpty(),
                "A stuck state does not report before it held for the hold time");

        List<OrderMessages.Event> events = tracker.observe(600L, WORKSHOP, seen(order, OrderAccounting.State.NO_GOLEM), Set.of());
        helper.assertTrue(events.size() == 1 && events.get(0).kind() == OrderMessages.Kind.STUCK, "The stuck state reports once it held");
        helper.assertTrue(events.get(0).state() == OrderAccounting.State.NO_GOLEM, "The report names the state");
        helper.assertTrue(tracker.observe(900L, WORKSHOP, seen(order, OrderAccounting.State.NO_GOLEM), Set.of()).isEmpty(),
                "The same state is not reported again");

        helper.assertTrue(tracker.observe(1000L, WORKSHOP, seen(order, OrderAccounting.State.NO_STORAGE), Set.of()).isEmpty(),
                "Another stuck state starts its own hold");
        List<OrderMessages.Event> next = tracker.observe(1600L, WORKSHOP, seen(order, OrderAccounting.State.NO_STORAGE), Set.of());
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
        tracker.observe(0L, WORKSHOP, seen(order, OrderAccounting.State.NO_GOLEM), Set.of());
        tracker.observe(300L, WORKSHOP, seen(order, OrderAccounting.State.WAITING_INGREDIENTS), Set.of());
        helper.assertTrue(tracker.observe(700L, WORKSHOP, seen(order, OrderAccounting.State.WAITING_INGREDIENTS), Set.of()).isEmpty(),
                "A waiting state is not stuck, and the passed stuck state does not report");

        tracker.observe(800L, WORKSHOP, seen(order, OrderAccounting.State.NO_GOLEM), Set.of());
        helper.assertTrue(tracker.observe(1200L, WORKSHOP, seen(order, OrderAccounting.State.NO_GOLEM), Set.of()).isEmpty(),
                "A state that came back starts its hold again, so it is not reported after 400 ticks");
        helper.assertTrue(tracker.observe(1400L, WORKSHOP, seen(order, OrderAccounting.State.NO_GOLEM), Set.of()).size() == 1,
                "It reports once it held for the hold time after coming back");
        helper.succeed();
    }

    /**
     * A finished order reports as done once, and a cancelled order, which leaves without finishing, reports nothing.
     */
    public static void doneReportsOnceCancelledIsSilent(GameTestHelper helper) {
        OrderMessages.Tracker tracker = new OrderMessages.Tracker();
        Order done = order(new UUID(1, 3), Optional.of(PLACER));
        Order cancelled = order(new UUID(1, 4), Optional.of(PLACER));
        List<OrderMessages.Seen> both = List.of(new OrderMessages.Seen(done, OrderAccounting.State.IN_PROGRESS),
                new OrderMessages.Seen(cancelled, OrderAccounting.State.IN_PROGRESS));
        tracker.observe(0L, WORKSHOP, both, Set.of());

        List<OrderMessages.Event> events = tracker.observe(100L, WORKSHOP, List.of(), Set.of(done.id()));
        helper.assertTrue(events.size() == 1 && events.get(0).kind() == OrderMessages.Kind.DONE, "A finished order reports as done");
        helper.assertTrue(tracker.observe(200L, WORKSHOP, List.of(), Set.of(done.id())).isEmpty(), "A done order reports once");
        helper.assertTrue(tracker.tracked(WORKSHOP) == 0, "A gone order is no longer tracked");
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
        tracker.observe(0L, WORKSHOP, List.of(new OrderMessages.Seen(mine, OrderAccounting.State.NO_GOLEM),
                new OrderMessages.Seen(theirs, OrderAccounting.State.NO_GOLEM),
                new OrderMessages.Seen(nobodys, OrderAccounting.State.NO_GOLEM)), Set.of());
        List<OrderMessages.Event> events = tracker.observe(600L, WORKSHOP, List.of(
                new OrderMessages.Seen(mine, OrderAccounting.State.NO_GOLEM),
                new OrderMessages.Seen(theirs, OrderAccounting.State.NO_GOLEM),
                new OrderMessages.Seen(nobodys, OrderAccounting.State.NO_GOLEM)), Set.of());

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
        Workshops data = Workshops.of(helper.getLevel());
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
        helper.assertTrue(data.takeDigest(new UUID(10, Workshops.MAX_DIGEST_PLAYERS + 5)).isEmpty(),
                "A player beyond the bound is not kept");
        helper.assertTrue(data.takeDigest(new UUID(10, 0)).isPresent(), "A player within the bound is kept");
        helper.succeed();
    }

    /**
     * A digest survives a save and a load, so a player who was offline across a restart is still told.
     */
    public static void digestIsSaved(GameTestHelper helper) {
        Workshops data = Workshops.of(helper.getLevel());
        UUID player = new UUID(11, 1);
        data.addDigest(player, 4, 2);
        Tag saved = Workshops.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        Workshops loaded = Workshops.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        Workshops.Digest back = loaded.takeDigest(player).orElseThrow(() -> new AssertionError("The digest is not saved"));
        helper.assertTrue(back.done() == 4 && back.stuck() == 2, "The saved digest keeps its counts");
        data.takeDigest(player);
        helper.succeed();
    }
}
