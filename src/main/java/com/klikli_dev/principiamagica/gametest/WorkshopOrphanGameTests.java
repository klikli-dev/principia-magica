// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.DeliveryRecord;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.DeliveryRecords;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import com.klikli_dev.principiamagica.gametest.WorkshopLedgerGameTests.Scene;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Gametests of a record whose workshop is gone: the board breaks while the record collects or waits, the record is completed, and the player takes
 * it at another order board of their own. A player who is offline is told in the digest, and a spectator's take says why it is refused.
 */
public class WorkshopOrphanGameTests {

    private static final BlockPos BOARD2_POS = new BlockPos(2, 2, 4);
    private static final BlockPos GOLEM3_POS = new BlockPos(0, 2, 4);
    private static final int WINDOW = 600;
    private static final int COAL = 16;

    /**
     * A second workshop of the same owner, with its own board: the board the player takes the orphaned record at.
     */
    private static UUID secondWorkshop(GameTestHelper helper, ServerPlayer owner) {
        ServerLevel level = helper.getLevel();
        GolemEntity golem = WorkshopLinkGameTests.golem(helper, GOLEM3_POS);
        golem.setOwnerUUID(owner.getUUID());
        WorkshopLinkGameTests.placeBoard(helper, BOARD2_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(owner, level, helper.absolutePos(BOARD2_POS), golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The second board connects its golem");
        owner.teleportTo(level, helper.absolutePos(BOARD2_POS).getX() + 0.5, helper.absolutePos(BOARD2_POS).getY(),
                helper.absolutePos(BOARD2_POS).getZ() + 1.5, Set.of(), 0F, 0F, false);
        return WorkshopBoards.at(level, helper.absolutePos(BOARD2_POS)).orElseThrow().id();
    }

    /**
     * The record of the player in the workshop, in the stage, if one exists.
     */
    private static Optional<DeliveryRecord> recordOf(ServerLevel level, UUID workshop, UUID player, DeliveryRecord.Stage stage) {
        return Workshops.of(level).records().stream()
                .filter(record -> record.workshop().equals(workshop) && record.player().equals(player) && record.stage() == stage)
                .findFirst();
    }

    /**
     * The break, then the take: the record is offered at the second board, the player takes it there, and it leaves the save.
     */
    private static void breakThenTakeAtSecondBoard(GameTestHelper helper, Scene scene, ServerPlayer owner, DeliveryRecord.Stage whileIn,
                                                   int whileCount) {
        ServerLevel level = helper.getLevel();
        UUID first = scene.workshop();
        UUID second = secondWorkshop(helper, owner);
        BlockPos board2 = helper.absolutePos(BOARD2_POS);
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);
        UUID[] record = {null};
        boolean[] broken = {false};
        boolean[] taken = {false};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            if (!broken[0]) {
                Optional<DeliveryRecord> found = recordOf(level, first, owner.getUUID(), whileIn);
                if (found.isPresent() && found.get().count() >= whileCount) {
                    record[0] = found.get().id();
                    WorkshopBoards.dissolve(level, first);
                    broken[0] = true;
                }
                return;
            }
            if (!taken[0] && WorkshopSnapshot.recordsFor(level, Workshops.of(level).get(second).orElseThrow(), owner.getUUID()).stream()
                    .anyMatch(row -> row.id().equals(record[0]))) {
                taken[0] = WorkshopBoardActions.apply(owner, board2, WorkshopAction.takeRecord(record[0])) == WorkshopBoardActions.Outcome.DONE;
            }
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(broken[0], "The board breaks while the record is " + whileIn + " with " + whileCount + " items");
            helper.assertTrue(Workshops.of(level).get(first).isEmpty(), "The workshop is gone with its board");
            helper.assertTrue(taken[0], "The record is offered at the second board, and the player takes it there");
            helper.assertTrue(Workshops.of(level).record(record[0]).isEmpty(), "The taken record leaves the save");
            helper.succeed();
        });
    }

    /**
     * The board breaks while the order's record collects: the record is completed, and the player takes its items at another board.
     */
    public static void breakWhileCollectingTakenAtAnotherBoard(GameTestHelper helper) {
        Scene scene = WorkshopLedgerGameTests.build(helper, COAL, 0);
        ServerPlayer owner = scene.players().get(0);
        WorkshopOrders.placeToPlayer(helper.getLevel(), scene.workshop(), new ItemStack(Items.TORCH), 16, owner.getUUID());
        breakThenTakeAtSecondBoard(helper, scene, owner, DeliveryRecord.Stage.COLLECTING, 1);
    }

    /**
     * The board breaks while the complete record waits for pickup: the record stays, and the player takes it at another board.
     */
    public static void breakWhileWaitingTakenAtAnotherBoard(GameTestHelper helper) {
        Scene scene = WorkshopLedgerGameTests.build(helper, COAL, 0);
        ServerPlayer owner = scene.players().get(0);
        WorkshopOrders.placeToPlayer(helper.getLevel(), scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());
        breakThenTakeAtSecondBoard(helper, scene, owner, DeliveryRecord.Stage.WAITING_PICKUP, 4);
    }

    /**
     * An offline player whose record waits, with the pickup chest full, is told in the digest that items wait for them.
     */
    public static void offlinePlayerIsToldInDigest(GameTestHelper helper) {
        Scene scene = WorkshopLedgerGameTests.build(helper, COAL, 0);
        ServerLevel level = helper.getLevel();
        UUID offline = UUID.randomUUID();
        BlockPos chest = helper.absolutePos(new BlockPos(4, 2, 0));
        WorkshopPickupGameTests.fillWithStoneChest(level, chest);
        WorkshopPickupGameTests.setPickup(level, scene.workshop(), Optional.of(chest));
        WorkshopPickupGameTests.waitingRecord(level, scene.workshop(), offline, new ItemStack(Items.TORCH, 4));
        helper.runAfterDelay(60, () -> {
            Optional<Workshops.Digest> digest = Workshops.of(level).takeDigest(offline);
            helper.assertTrue(digest.isPresent(), "The offline player's digest holds the pickup notice");
            helper.assertTrue(digest.get().pickup() == 1, "The digest counts one record waiting for pickup, it counts " + digest.get().pickup());
            helper.succeed();
        });
    }

    /**
     * A spectator may not take a record: the hand-over says that a spectator is not given items, and the record keeps them. The take at the board
     * maps that result to its own refusal text, see {@code WorkshopBoardActions}.
     */
    public static void spectatorTakeIsRefusedAsSpectator(GameTestHelper helper) {
        Scene scene = WorkshopLedgerGameTests.build(helper, COAL, 0);
        ServerLevel level = helper.getLevel();
        Player spectator = helper.makeMockPlayer(GameType.SPECTATOR);
        WorkshopPickupGameTests.waitingRecord(level, scene.workshop(), spectator.getUUID(), new ItemStack(Items.TORCH, 4));
        UUID record = WorkshopPickupGameTests.onlyRecord(level, scene.workshop()).id();
        helper.assertTrue(DeliveryRecords.handOver(level, spectator, record) == DeliveryRecords.Result.UNAVAILABLE, "A spectator is not given items");
        helper.assertTrue(spectator.getInventory().countItem(Items.TORCH) == 0, "The spectator's inventory stays empty");
        helper.assertTrue(WorkshopPickupGameTests.onlyRecord(level, scene.workshop()).count() == 4, "The record keeps its four torches");
        helper.succeed();
    }
}
