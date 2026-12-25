// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopSnapshot;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Gametests of the order board's records and settings: the snapshot carries the pickup chest and the waiting records over the network, a record is
 * shown to its player and the workshop's owner only and taken by the same two, and an order placed with the "bring it to me" flag goes to the player.
 */
public class WorkshopRecordsOnBoardGameTests {

    /**
     * The settings carry the pickup chest, and a viewer's waiting record with its items survives the network, in the snapshot message beside it.
     */
    public static void snapshotCarriesPickupAndRecords(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID workshop = scene.workshop().id();
        BlockPos chest = helper.absolutePos(WorkshopPortableGameTests.SORTED_POS);
        WorkshopPickupGameTests.setPickup(level, workshop, Optional.of(chest));
        WorkshopPickupGameTests.waitingRecord(level, workshop, scene.owner().getUUID(), new ItemStack(Items.TORCH, 4));

        Workshop current = Workshops.of(level).get(workshop).orElseThrow();
        List<WorkshopSnapshot.RecordRow> rows = WorkshopSnapshot.recordsFor(level, current, scene.owner().getUUID());
        helper.assertTrue(rows.size() == 1, "The owner sees the waiting record, it is " + rows.size());
        WorkshopSnapshot snapshot = WorkshopSnapshot.build(level, current, List.of(), List.of());
        helper.assertTrue(snapshot.settings().pickup().equals(Optional.of(chest)), "The settings carry the pickup chest");

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        MessageWorkshopSnapshot.STREAM_CODEC.encode(buf, new MessageWorkshopSnapshot(Optional.of(snapshot), true, rows));
        MessageWorkshopSnapshot decoded = MessageWorkshopSnapshot.STREAM_CODEC.decode(buf);
        helper.assertTrue(decoded.records().size() == 1 && decoded.records().get(0).id().equals(rows.get(0).id()),
                "The record survives the network");
        helper.assertTrue(decoded.records().get(0).stacks().get(0).getCount() == 4, "The items of the record survive the network");
        helper.assertTrue(decoded.snapshot().orElseThrow().settings().pickup().equals(Optional.of(chest)),
                "The pickup chest survives the network");
        helper.succeed();
    }

    /**
     * A waiting record is shown to its player and to the workshop's owner, and to nobody else. A stranger's take is refused, and the record's player may
     * take it, so every row offered is one the server accepts.
     */
    public static void recordsShowOnlyToTheirPlayerAndTheOwner(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID workshop = scene.workshop().id();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ServerPlayer stranger = helper.makeMockServerPlayerInLevel();
        for (ServerPlayer near : List.of(player, stranger)) {
            near.teleportTo(level, scene.board().getX() + 0.5, scene.board().getY(), scene.board().getZ() + 1.5, Set.of(), 0F, 0F, false);
        }
        WorkshopPickupGameTests.waitingRecord(level, workshop, player.getUUID(), new ItemStack(Items.TORCH, 4));
        UUID record = WorkshopPickupGameTests.onlyRecord(level, workshop).id();
        Workshop current = Workshops.of(level).get(workshop).orElseThrow();

        helper.assertTrue(WorkshopSnapshot.recordsFor(level, current, player.getUUID()).size() == 1, "The record's player sees the record");
        helper.assertTrue(WorkshopSnapshot.recordsFor(level, current, scene.owner().getUUID()).size() == 1, "The owner sees the record");
        helper.assertTrue(WorkshopSnapshot.recordsFor(level, current, stranger.getUUID()).isEmpty(), "Another player does not see the record");
        helper.assertTrue(WorkshopBoardActions.apply(stranger, scene.board(), WorkshopAction.takeRecord(record)) == WorkshopBoardActions.Outcome.NOT_YOURS,
                "Another player may not take the record");
        helper.assertTrue(WorkshopBoardActions.apply(player, scene.board(), WorkshopAction.takeRecord(record)) == WorkshopBoardActions.Outcome.DONE,
                "The record's player takes the record");
        helper.assertTrue(WorkshopSnapshot.recordsFor(level, Workshops.of(level).get(workshop).orElseThrow(), player.getUUID()).isEmpty(),
                "A taken record is no longer offered");
        helper.succeed();
    }

    /**
     * An order placed with the "bring it to me" flag is an order to the player who placed it, with no container as its target.
     */
    public static void placeToPlayerFlagMakesAnOrderToThePlayer(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID workshop = scene.workshop().id();
        ServerPlayer owner = scene.owner();

        WorkshopBoardActions.Outcome outcome = WorkshopBoardActions.apply(owner, scene.board(),
                WorkshopAction.placeOrder(new ItemStack(Items.TORCH), 4, Optional.empty(), true));
        helper.assertTrue(outcome == WorkshopBoardActions.Outcome.DONE, "The order is placed, it is " + outcome);

        Optional<Order> order = Workshops.of(level).get(workshop).orElseThrow().orders().stream().findFirst();
        helper.assertTrue(order.isPresent(), "The order is in the workshop");
        helper.assertTrue(order.get().toPlayer(), "The order goes to the player");
        helper.assertTrue(order.get().target().isEmpty(), "The order has no container as its target");
        helper.assertTrue(order.get().placedBy().equals(Optional.of(owner.getUUID())), "The order is placed by the player");
        helper.succeed();
    }
}
