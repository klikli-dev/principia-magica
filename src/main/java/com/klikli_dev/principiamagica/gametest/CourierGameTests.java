// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.DeliveryRecord;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.gametest.WorkshopLedgerGameTests.Scene;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Gametests of the courier: a golem brings a complete order to the player in person. The items stay in the record while the golem is on its way, and
 * the ledger counts them on every tick. Near scenes: the golem walks to the player and hands over, and what the inventory has no room for waits in the
 * record. The player's absence, or a full inventory that stays full, gives the courier up: the record falls back to pickup.
 */
public class CourierGameTests {

    private static final int COAL = 16;
    private static final int WINDOW = 600;
    /** A stretch of ticks: the walk, the room wait and the retry all fit in it. */
    private static final int ROOM_WAIT = 200;
    private static final BlockPos OWNER_POS = new BlockPos(2, 2, 1);

    /**
     * The ledger scene with its owner online, standing near the golem on the floor.
     */
    private static Scene scene(GameTestHelper helper) {
        Scene scene = WorkshopLedgerGameTests.build(helper, COAL, 0);
        ServerPlayer owner = scene.players().get(0);
        BlockPos pos = helper.absolutePos(OWNER_POS);
        owner.teleportTo(helper.getLevel(), pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, Set.of(), 0F, 0F, false);
        return scene;
    }

    /**
     * The delivery record of the player in the workshop, if one is kept, whatever its stage.
     */
    private static Optional<DeliveryRecord> recordOf(ServerLevel level, UUID workshop, UUID player) {
        return Workshops.of(level).records().stream()
                .filter(record -> record.workshop().equals(workshop) && record.player().equals(player))
                .findFirst();
    }

    /**
     * Fills the inventory so that nothing more fits.
     */
    private static void fillInventory(ServerPlayer player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            player.getInventory().setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
    }

    /**
     * The golem that walks to the player, walks within two blocks, and the player receives the four torches. The record leaves the save with them.
     */
    public static void nearCourierHandsOver(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        GolemEntity golem = scene.golems().get(0);
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);

        boolean[] onWay = {false};
        boolean[] given = {false};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            Optional<DeliveryRecord> record = recordOf(level, scene.workshop(), owner.getUUID());
            if (!onWay[0] && record.isPresent() && record.get().stage() == DeliveryRecord.Stage.ON_THE_WAY) {
                onWay[0] = true;
                helper.assertTrue(record.get().courier().equals(Optional.of(golem.getUUID())),
                        "The golem that collected the order is the courier");
            }
            if (onWay[0] && !given[0] && owner.getInventory().countItem(Items.TORCH) >= 4) {
                given[0] = true;
                helper.assertTrue(golem.distanceTo(owner) <= 2.5, "The courier hands over within two blocks, it is " + golem.distanceTo(owner)
                        + " blocks away");
            }
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(onWay[0], "The complete record goes on its way to the player");
            helper.assertTrue(given[0], "The player is handed the four torches");
            helper.assertTrue(recordOf(level, scene.workshop(), owner.getUUID()).isEmpty(), "The handed over record leaves the save");
            helper.succeed();
        });
    }

    /**
     * A full inventory: the courier waits for room, and the record keeps its items while it waits. The retry gives them when room has come.
     */
    public static void courierWaitsForRoomThenHandsOver(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        fillInventory(owner);
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);

        int[] onWay = {-1};
        boolean[] roomMade = {false};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            Optional<DeliveryRecord> record = recordOf(level, scene.workshop(), owner.getUUID());
            if (onWay[0] < 0 && record.isPresent() && record.get().stage() == DeliveryRecord.Stage.ON_THE_WAY) {
                onWay[0] = tick;
            }
            if (onWay[0] >= 0 && !roomMade[0] && tick == onWay[0] + 50) {
                roomMade[0] = true;
                owner.getInventory().setItem(0, ItemStack.EMPTY);
            }
            if (onWay[0] >= 0 && tick == onWay[0] + 50) {
                helper.assertTrue(record.isPresent() && record.get().stage() == DeliveryRecord.Stage.ON_THE_WAY,
                        "The record waits on its way while the inventory is full");
            }
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(onWay[0] >= 0, "The complete record goes on its way to the player");
            helper.assertTrue(owner.getInventory().countItem(Items.TORCH) == 4, "The room that came gets the four torches");
            helper.assertTrue(recordOf(level, scene.workshop(), owner.getUUID()).isEmpty(), "The handed over record leaves the save");
            helper.succeed();
        });
    }

    /**
     * A full inventory that stays full: after the wait the courier gives up, and the record falls back to pickup with its items, and stays there.
     */
    public static void courierGivesUpWhenNoRoomThenPickup(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        fillInventory(owner);
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);

        int[] onWay = {-1};
        boolean[] fellBack = {false};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            Optional<DeliveryRecord> record = recordOf(level, scene.workshop(), owner.getUUID());
            if (onWay[0] < 0 && record.isPresent() && record.get().stage() == DeliveryRecord.Stage.ON_THE_WAY) {
                onWay[0] = tick;
            }
            if (onWay[0] >= 0 && tick >= onWay[0] + ROOM_WAIT + 20 && record.isPresent()) {
                fellBack[0] = true;
                helper.assertTrue(record.get().stage() == DeliveryRecord.Stage.WAITING_PICKUP && record.get().courier().isEmpty(),
                        "After the wait the courier gives up, and the record waits for pickup without a courier");
            }
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(onWay[0] >= 0, "The complete record goes on its way to the player");
            helper.assertTrue(fellBack[0], "The record is seen after the courier gave up");
            helper.assertTrue(owner.getInventory().countItem(Items.TORCH) == 0, "A full inventory gets no torches");
            helper.assertTrue(recordOf(level, scene.workshop(), owner.getUUID()).orElseThrow().count() == 4, "The record keeps its four torches");
            helper.succeed();
        });
    }

    /**
     * Moves the player 12 blocks further from the golem, so the walk takes time: a golem that starts beside the player hands over before the event. The
     * golem stays in its workshop, where it can be claimed.
     */
    private static void golemAwayFromPlayer(Scene scene, ServerPlayer owner) {
        owner.teleportTo((ServerLevel) owner.level(), owner.getX() + 12, owner.getY(), owner.getZ(), Set.of(), 0F, 0F, false);
    }

    /**
     * The run of a record on its way, from the tick it is first seen, and a check that runs a number of ticks later: the record is back to waiting, with
     * no courier, and its four torches still in it.
     */
    private static void assertFellBackAfterTheEvent(GameTestHelper helper, Scene scene, ServerPlayer owner, int[] onWay) {
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(onWay[0] >= 0, "The complete record goes on its way to the player");
            Optional<DeliveryRecord> record = recordOf(helper.getLevel(), scene.workshop(), owner.getUUID());
            String state = record.map(r -> r.stage() + " courier " + r.courier() + " count " + r.count()).orElse("no record");
            helper.assertTrue(record.isPresent() && record.get().stage() == DeliveryRecord.Stage.WAITING_PICKUP && record.get().courier().isEmpty(),
                    "After the event the record waits again, with no courier: " + state);
            helper.assertTrue(record.isPresent() && record.get().count() == 4, "The record keeps its four torches");
            helper.succeed();
        });
    }

    /**
     * The player logs out on the way: the courier is given up, the record waits for pickup, and the items stay in it.
     */
    public static void courierGivesUpWhenPlayerLogsOut(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        golemAwayFromPlayer(scene, owner);
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);

        int[] onWay = {-1};
        boolean[] loggedOut = {false};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            Optional<DeliveryRecord> record = recordOf(level, scene.workshop(), owner.getUUID());
            if (onWay[0] < 0 && record.isPresent() && record.get().stage() == DeliveryRecord.Stage.ON_THE_WAY) {
                onWay[0] = tick;
            }
            if (onWay[0] >= 0 && !loggedOut[0] && tick == onWay[0] + 5) {
                loggedOut[0] = true;
                level.getServer().getPlayerList().remove(owner);
            }
        });
        assertFellBackAfterTheEvent(helper, scene, owner, onWay);
    }

    /**
     * The player changes dimension on the way: the courier is given up, and the record waits for pickup.
     */
    public static void courierGivesUpWhenPlayerChangesDimension(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        ServerLevel nether = level.getServer().getLevel(Level.NETHER);
        golemAwayFromPlayer(scene, owner);
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);

        int[] onWay = {-1};
        boolean[] moved = {false};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            Optional<DeliveryRecord> record = recordOf(level, scene.workshop(), owner.getUUID());
            if (onWay[0] < 0 && record.isPresent() && record.get().stage() == DeliveryRecord.Stage.ON_THE_WAY) {
                onWay[0] = tick;
            }
            if (onWay[0] >= 0 && !moved[0] && tick == onWay[0] + 5) {
                moved[0] = true;
                owner.teleportTo(nether, 0.5, 80, 0.5, Set.of(), 0F, 0F, false);
            }
        });
        assertFellBackAfterTheEvent(helper, scene, owner, onWay);
    }

    /**
     * The player walks away on the way, beyond the walk: the golem stops walking, and the record waits again.
     */
    public static void courierStopsWhenPlayerWalksAway(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        golemAwayFromPlayer(scene, owner);
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);

        int[] onWay = {-1};
        boolean[] walked = {false};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            Optional<DeliveryRecord> record = recordOf(level, scene.workshop(), owner.getUUID());
            if (onWay[0] < 0 && record.isPresent() && record.get().stage() == DeliveryRecord.Stage.ON_THE_WAY) {
                onWay[0] = tick;
            }
            if (onWay[0] >= 0 && !walked[0] && tick == onWay[0] + 2) {
                walked[0] = true;
                BlockPos far = helper.absolutePos(OWNER_POS).offset(40, 0, 0);
                owner.teleportTo(level, far.getX() + 0.5, far.getY(), far.getZ() + 0.5, Set.of(), 0F, 0F, false);
            }
        });
        assertFellBackAfterTheEvent(helper, scene, owner, onWay);
    }

    /**
     * The golem dies on the way: its record waits again, with the items in it, and no golem carries anything.
     */
    public static void courierGolemKilledLeavesRecordWaiting(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        GolemEntity golem = scene.golems().get(0);
        golemAwayFromPlayer(scene, owner);
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);

        int[] onWay = {-1};
        boolean[] killed = {false};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            Optional<DeliveryRecord> record = recordOf(level, scene.workshop(), owner.getUUID());
            if (onWay[0] < 0 && record.isPresent() && record.get().stage() == DeliveryRecord.Stage.ON_THE_WAY) {
                onWay[0] = tick;
            }
            if (onWay[0] >= 0 && !killed[0] && tick == onWay[0] + 5) {
                killed[0] = true;
                golem.kill(level);
            }
        });
        assertFellBackAfterTheEvent(helper, scene, owner, onWay);
    }

    /**
     * The golem's job is taken away on the way: the run ends, and the record waits again.
     */
    public static void courierJobTakenAwayLeavesRecordWaiting(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        GolemEntity golem = scene.golems().get(0);
        golemAwayFromPlayer(scene, owner);
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);

        int[] onWay = {-1};
        boolean[] taken = {false};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            Optional<DeliveryRecord> record = recordOf(level, scene.workshop(), owner.getUUID());
            if (onWay[0] < 0 && record.isPresent() && record.get().stage() == DeliveryRecord.Stage.ON_THE_WAY) {
                onWay[0] = tick;
            }
            if (onWay[0] >= 0 && !taken[0] && tick == onWay[0] + 5) {
                taken[0] = true;
                golem.takeJob();
            }
        });
        assertFellBackAfterTheEvent(helper, scene, owner, onWay);
    }

    /**
     * An offline player's complete record is not sent: it waits for pickup, and it is never on its way.
     */
    public static void offlinePlayersRecordIsNeverSent(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        UUID offline = UUID.randomUUID();
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, offline);
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);

        boolean[] sent = {false};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            Optional<DeliveryRecord> record = recordOf(level, scene.workshop(), offline);
            if (record.isPresent() && record.get().stage() == DeliveryRecord.Stage.ON_THE_WAY) {
                sent[0] = true;
            }
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(!sent[0], "A record of a player who is offline is not sent");
            Optional<DeliveryRecord> record = recordOf(level, scene.workshop(), offline);
            helper.assertTrue(record.isPresent() && record.get().stage() == DeliveryRecord.Stage.WAITING_PICKUP,
                    "The record waits for pickup");
            helper.succeed();
        });
    }
}
