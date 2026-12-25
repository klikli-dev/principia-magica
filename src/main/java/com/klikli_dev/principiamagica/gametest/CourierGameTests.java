// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.Config;
import com.klikli_dev.principiamagica.content.golem.entity.CourierDouble;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import com.klikli_dev.principiamagica.content.golem.workshop.Couriers;
import com.klikli_dev.principiamagica.content.golem.workshop.DeliveryRecord;
import com.klikli_dev.principiamagica.content.golem.workshop.DeliveryRecords;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.gametest.WorkshopLedgerGameTests.Scene;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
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
    /** The sorted chest of the ledger scene, see WorkshopLedgerGameTests: the pickup chest of the scenes that set one. */
    private static final BlockPos PICKUP_CHEST = new BlockPos(4, 2, 0);
    /** A board position far away, outside any loaded chunk: a workshop saved there is asleep. */
    private static final BlockPos ASLEEP_POS = new BlockPos(20000, 64, 20000);
    /** The tick the asleep workshop wakes: after it, the golem may carry the record. */
    private static final int ASLEEP_TICKS = 200;

    /**
     * The ledger scene with its owner online, standing near the golem on the floor.
     */
    private static Scene scene(GameTestHelper helper) {
        Scene scene = WorkshopLedgerGameTests.build(helper, COAL, 0);
        ServerPlayer owner = scene.players().get(0);
        // The owner's connection takes the mods' payloads, as a double's animation trigger is sent to the players that see it
        MockPlayers.adopt(helper, owner);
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
     * A record the courier gave up for lack of room gets a second order that joins it: the room is back, and the courier tries again for the joined
     * record, so all eight torches reach the player.
     */
    public static void courierJoinedOrderGetsAFreshTry(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        fillInventory(owner);
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);

        int[] onWay = {-1};
        boolean[] joined = {false};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            Optional<DeliveryRecord> record = recordOf(level, scene.workshop(), owner.getUUID());
            if (onWay[0] < 0 && record.isPresent() && record.get().stage() == DeliveryRecord.Stage.ON_THE_WAY) {
                onWay[0] = tick;
            }
            // The courier gave up after its wait: the room comes, and a second order joins the waiting record
            if (onWay[0] >= 0 && !joined[0] && tick >= onWay[0] + ROOM_WAIT + 20 && record.isPresent()
                    && record.get().stage() == DeliveryRecord.Stage.WAITING_PICKUP) {
                joined[0] = true;
                for (int slot = 0; slot < owner.getInventory().getContainerSize(); slot++) {
                    owner.getInventory().setItem(slot, ItemStack.EMPTY);
                }
                WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());
            }
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(joined[0], "The room came and the second order was placed after the courier gave up");
            helper.assertTrue(heldTorches(owner) == 8, "The joined record gets a fresh try: all eight torches reach the player, it holds "
                    + heldTorches(owner));
            helper.assertTrue(recordOf(level, scene.workshop(), owner.getUUID()).isEmpty(), "The record leaves with the items");
            helper.succeed();
        });
    }

    /** The ticks the courier's cost is measured over, see {@link #courierCostStaysSmall}. */
    private static final int COST_TICKS = 300;

    /** The ticks before the measured ones, in which the reach cache is filled. */
    private static final int COST_WARM_UP = 40;

    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * Ten golems and twenty waiting records, whose players stand in a sealed room with no path and no safe spot: no courier can come, so the records
     * stay. The courier's checks, every tick, cost an average below 0.3 ms.
     */
    public static void courierCostStaysSmall(GameTestHelper helper) {
        Scene scene = WorkshopLedgerGameTests.build(helper, COAL, 0);
        ServerLevel level = helper.getLevel();
        UUID workshop = scene.workshop();
        for (int i = 0; i < 9; i++) {
            GolemEntity golem = CraftingGameTests.craftingGolem(helper, new BlockPos(-2, 2, -4 + i), scene.links(), CraftingGameTests.torchTablet(helper));
            golem.setOwnerUUID(scene.players().get(0).getUUID());
            helper.assertTrue(WorkshopBoards.connect(scene.players().get(0), level, helper.absolutePos(WorkshopLedgerGameTests.BOARD_POS), golem)
                    == WorkshopBoards.ConnectResult.CONNECTED, "The golem connects to the board");
            scene.golems().add(golem);
        }

        BlockPos room = helper.absolutePos(new BlockPos(20, 2, 0));
        sealRoom(level, room);
        floorAround(level, room, Blocks.STONE_PRESSURE_PLATE.defaultBlockState());
        level.setChunkForced(room.getX() >> 4, room.getZ() >> 4, true);
        for (int i = 0; i < 20; i++) {
            ServerPlayer player = MockPlayers.spawn(helper);
            player.teleportTo(level, room.getX() + 0.5, room.getY(), room.getZ() + 0.5, Set.of(), 0F, 0F, false);
            UUID order = UUID.randomUUID();
            helper.assertTrue(DeliveryRecords.deposit(level, workshop, player.getUUID(), order, new ItemStack(Items.TORCH, 4)) == 0,
                    "The record takes its four torches");
            DeliveryRecords.collected(level, order);
        }

        List<Long> samples = new ArrayList<>();
        List<Long> claims = new ArrayList<>();
        List<Long> keeps = new ArrayList<>();
        List<Long> paths = new ArrayList<>();
        List<Long> spots = new ArrayList<>();
        // The records of this workshop, as the pickup pass sees them: the save keeps other scenes' records too
        List<DeliveryRecord> ours = Workshops.of(level).records().stream().filter(record -> record.workshop().equals(workshop)).toList();
        List<ServerPlayer> players = ours.stream().map(record -> level.getServer().getPlayerList().getPlayer(record.player()))
                .filter(player -> player != null).toList();
        WorkshopLedgerMoreGameTests.eachTick(helper, COST_TICKS, tick -> {
            long start = System.nanoTime();
            Workshop board = Workshops.of(level).get(workshop).orElseThrow();
            for (GolemEntity golem : scene.golems()) {
                Couriers.claim(level, golem, false);
            }
            long afterClaims = System.nanoTime();
            for (DeliveryRecord record : ours) {
                Couriers.keepsForCourier(level, board, record);
            }
            long afterKeeps = System.nanoTime();
            // For comparison: one path plan and one safe spot search per record, the parts that cost
            for (ServerPlayer player : players) {
                scene.golems().get(0).getNavigation().createPath(player, 0);
            }
            long afterPaths = System.nanoTime();
            for (ServerPlayer player : players) {
                Couriers.safeSpot(level, player);
            }
            long afterSpots = System.nanoTime();
            // The first ticks fill the reach cache: only the steady state after them is measured
            if (tick >= COST_WARM_UP) {
                claims.add(afterClaims - start);
                keeps.add(afterKeeps - afterClaims);
                paths.add(afterPaths - afterKeeps);
                spots.add(afterSpots - afterPaths);
                samples.add(afterKeeps - start);
            }
        });
        helper.runAfterDelay(COST_TICKS + 1, () -> {
            List<Long> sorted = samples.stream().sorted().toList();
            double average = samples.stream().mapToLong(Long::longValue).average().orElse(0.0);
            double p99 = sorted.get((int) Math.min(sorted.size() - 1, Math.ceil(sorted.size() * 0.99) - 1)) / 1_000_000.0;
            String cost = "average " + average / 1_000_000.0 + " ms, p99 " + p99 + " ms over " + samples.size() + " ticks; claims "
                    + claims.stream().mapToLong(Long::longValue).average().orElse(0.0) / 1_000_000.0 + ", keeps "
                    + keeps.stream().mapToLong(Long::longValue).average().orElse(0.0) / 1_000_000.0 + ", 20 paths "
                    + paths.stream().mapToLong(Long::longValue).average().orElse(0.0) / 1_000_000.0 + ", 20 spots "
                    + spots.stream().mapToLong(Long::longValue).average().orElse(0.0) / 1_000_000.0 + ", players " + players.size();
            LOGGER.info("COURIER COST {}", cost);
            helper.assertTrue(average < 300_000.0, "The courier's checks cost below 0.3 ms on average: " + cost);
            helper.assertTrue(ours.stream().allMatch(record -> record.stage() == DeliveryRecord.Stage.WAITING_PICKUP),
                    "No record goes on its way: no courier can come");
            level.setChunkForced(room.getX() >> 4, room.getZ() >> 4, false);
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
                farFromGolem(owner);
            }
            // From the moment the record is on its way, the four torches are in the record or in the player's hands, on every tick
            if (onWay[0] >= 0) {
                int held = recordOf(level, scene.workshop(), owner.getUUID()).map(DeliveryRecord::count).orElse(0) + heldTorches(owner);
                helper.assertTrue(held == 4, "No torch is lost or made once the record is on its way: " + held);
            }
        });
        // Beyond the walk the record waits again; a far courier may bring it later, and the golem never walked up to the player
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(onWay[0] >= 0 && walked[0], "The record went on its way, and the player walked away on it");
            clearFarFloor(level, owner);
            helper.succeed();
        });
    }

    private static int heldTorches(ServerPlayer player) {
        int count = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(Items.TORCH)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    /**
     * Moves the player 40 blocks along x, beyond the walk: the golem's courier goes hidden, and its double stands by the player. The far area is void
     * outside the test plot, so a stone floor of nine blocks square is laid under the player: a safe spot needs solid ground.
     */
    private static void farFromGolem(ServerPlayer owner) {
        ServerLevel level = (ServerLevel) owner.level();
        owner.teleportTo(level, owner.getX() + 40, owner.getY(), owner.getZ(), Set.of(), 0F, 0F, false);
        setFarFloor(level, owner, Blocks.STONE.defaultBlockState());
    }

    /**
     * Takes the floor under the far player away again: the scene ends, and no other scene finds a safe spot where this one stood.
     */
    private static void clearFarFloor(ServerLevel level, ServerPlayer owner) {
        setFarFloor(level, owner, Blocks.AIR.defaultBlockState());
    }

    private static void setFarFloor(ServerLevel level, ServerPlayer owner, BlockState state) {
        floorAround(level, owner.blockPosition(), state);
    }

    /**
     * @return the block in the middle of the chunk of the position, at the position's height
     */
    private static BlockPos chunkCentre(BlockPos pos) {
        return new BlockPos((pos.getX() & ~15) + 8, pos.getY(), (pos.getZ() & ~15) + 8);
    }

    /**
     * Lays nine blocks square of the state, one block under the centre: a floor at a place of the far area.
     */
    private static void floorAround(ServerLevel level, BlockPos centre, BlockState state) {
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                level.setBlock(centre.offset(dx, -1, dz), state, 3);
            }
        }
    }

    /**
     * @return the double that stands nearest to the player, if it stands within six blocks of them
     */
    private static Optional<CourierDouble> doubleBeside(ServerLevel level, ServerPlayer player) {
        return level.getEntitiesOfClass(CourierDouble.class, player.getBoundingBox().inflate(6)).stream()
                .min(Comparator.comparingDouble(courier -> courier.distanceToSqr(player)));
    }

    /**
     * The player is beyond the walk: the golem is hidden, its double stands by the player, and the double gives the four torches. Then both are gone.
     */
    public static void courierFarDoubleHandsOver(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        GolemEntity golem = scene.golems().get(0);
        farFromGolem(owner);
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);

        CourierDouble[] courier = {null};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            if (courier[0] == null && golem.isCourierHidden()) {
                courier[0] = doubleBeside(level, owner).orElse(null);
            }
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(courier[0] != null, "While the golem is hidden, its double stands within six blocks of the player");
            helper.assertTrue(heldTorches(owner) == 4, "The player holds the four torches");
            helper.assertTrue(recordOf(level, scene.workshop(), owner.getUUID()).isEmpty(), "The record leaves with the items");
            helper.assertTrue(!golem.isCourierHidden(), "The golem shows again after the run");
            helper.assertTrue(courier[0] == null || courier[0].isRemoved(), "The double is gone after the run");
            clearFarFloor(level, owner);
            helper.succeed();
        });
    }

    /**
     * An unnamed golem's double is called like the golem entity, has the golem's health and is pickable like the golem is, so Jade reads it the same.
     */
    public static void courierDoubleReadsLikeTheGolem(GameTestHelper helper) {
        farDoubleReadsLikeGolem(helper, false);
    }

    /**
     * A named golem's double carries the golem's name, not the entity type's.
     */
    public static void courierDoubleKeepsTheGolemsName(GameTestHelper helper) {
        farDoubleReadsLikeGolem(helper, true);
    }

    private static void farDoubleReadsLikeGolem(GameTestHelper helper, boolean named) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        GolemEntity golem = scene.golems().get(0);
        if (named) {
            golem.setCustomName(Component.literal("Bob"));
        }
        // Read while the golem is visible, as the golem is then shown
        Component golemName = golem.getName();
        float golemMaxHealth = golem.getMaxHealth();
        farFromGolem(owner);
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);

        CourierDouble[] courier = {null};
        boolean[] hiddenSeen = {false};
        boolean[] visibleWhileHidden = {false};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            if (courier[0] == null && golem.isCourierHidden()) {
                courier[0] = doubleBeside(level, owner).orElse(null);
            }
            if (golem.isCourierHidden()) {
                hiddenSeen[0] = true;
                // Jade and other tooltips target an entity that is invisible to them, not one that is merely not pickable
                visibleWhileHidden[0] |= !golem.isInvisible();
            }
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(hiddenSeen[0] && !visibleWhileHidden[0], "A hidden golem is invisible, so no tooltip finds it");
            helper.assertTrue(courier[0] != null, "While the golem is hidden, its double stands within six blocks of the player");
            if (courier[0] != null) {
                helper.assertTrue(courier[0].getName().equals(golemName), "The double is called like the golem: " + golemName.getString());
                helper.assertTrue(courier[0].getMaxHealth() == golemMaxHealth, "The double has the golem's max health");
            }
            clearFarFloor(level, owner);
            helper.succeed();
        });
    }

    /**
     * The double wears the golem's back item and carries its name, so the player sees the golem it stands for.
     */
    public static void courierDoubleShowsTheGolem(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        GolemEntity golem = scene.golems().get(0);
        golem.setBackItem(new ItemStack(Items.TORCH));
        golem.setCustomName(Component.literal("Ada"));
        farFromGolem(owner);
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);

        boolean[] shown = {false};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            Optional<CourierDouble> courier = golem.isCourierHidden() ? doubleBeside(level, owner) : Optional.empty();
            if (!shown[0] && courier.isPresent()) {
                shown[0] = courier.get().getBackItem().is(Items.TORCH) && courier.get().getCustomName() != null
                        && "Ada".equals(courier.get().getCustomName().getString());
            }
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(shown[0], "While the golem is hidden, its double wears the golem's back item and carries its name");
            clearFarFloor(level, owner);
            helper.succeed();
        });
    }

    /**
     * Two players are beyond the walk at once: each gets the torches of their own order, one courier run after the other.
     */
    public static void courierTwoPlayersEachGetTheirOrder(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer first = scene.players().get(0);
        ServerPlayer second = MockPlayers.spawn(helper);
        // The ledger counts the coal and torches of the scene's players: the second one is counted too
        scene.players().add(second);
        farFromGolem(first);
        farFromGolem(second);
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, first.getUUID());
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, second.getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);

        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(heldTorches(first) == 4, "The first player holds the four torches of their order: " + heldTorches(first));
            helper.assertTrue(heldTorches(second) == 4, "The second player holds the four torches of their order: " + heldTorches(second));
            helper.assertTrue(Workshops.of(level).records().stream().noneMatch(record -> record.workshop().equals(scene.workshop())),
                    "Both records leave with their items");
            clearFarFloor(level, first);
            helper.succeed();
        });
    }

    /**
     * Two golems on one workshop and one far order: one courier run takes the order, and the golems never hide for it together.
     */
    public static void courierTwoGolemsOneRunPerOrder(GameTestHelper helper) {
        Scene scene = scene(helper);
        WorkshopLedgerGameTests.addGolem(helper, scene);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        GolemEntity first = scene.golems().get(0);
        GolemEntity second = scene.golems().get(1);
        farFromGolem(owner);
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);

        boolean[] bothHidden = {false};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            bothHidden[0] |= first.isCourierHidden() && second.isCourierHidden();
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(!bothHidden[0], "The two golems never hide together for one order");
            helper.assertTrue(heldTorches(owner) == 4, "The player holds the four torches: " + heldTorches(owner));
            clearFarFloor(level, owner);
            helper.succeed();
        });
    }

    /**
     * A golem on a courier run is hidden: the stylus does not reach it, so a click on it selects nothing and passes.
     */
    public static void courierStylusPassesOnHiddenGolem(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerPlayer owner = scene.players().get(0);
        GolemEntity golem = scene.golems().get(0);
        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        golem.setCourierHidden(true);

        InteractionResult result = ((StylusItem) stylus.getItem()).interactLivingEntity(stylus, owner, golem, InteractionHand.MAIN_HAND);
        helper.assertTrue(result == InteractionResult.PASS, "A hidden golem is passed by the stylus: " + result);
        helper.assertTrue(stylus.get(DataComponentRegistry.STYLUS_SELECTION.get()) == null, "The stylus selects nothing");
        golem.setCourierHidden(false);
        helper.succeed();
    }

    /**
     * While the golem is hidden it is untouchable: invulnerable, not pickable, no use, and no mob sees it as an enemy.
     */
    public static void courierFarHiddenGolemIsUntouchable(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        GolemEntity golem = scene.golems().get(0);
        farFromGolem(owner);
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);

        boolean[] checked = {false};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            if (!checked[0] && golem.isCourierHidden()) {
                checked[0] = true;
                helper.assertTrue(golem.isInvulnerable(), "A hidden golem is invulnerable");
                helper.assertTrue(!golem.isPickable(), "A hidden golem can not be picked");
                helper.assertTrue(!golem.canBeSeenAsEnemy(), "No mob sees a hidden golem as an enemy");
                helper.assertTrue(!golem.hurtServer(level, level.damageSources().generic(), 4.0F), "A hidden golem takes no damage");
                helper.assertTrue(golem.mobInteract(owner, InteractionHand.MAIN_HAND) == InteractionResult.PASS, "A hidden golem can not be used");
            }
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(checked[0], "The golem was hidden at some tick");
            clearFarFloor(level, owner);
            helper.succeed();
        });
    }

    /**
     * The double is never saved: its type does not serialize, and it is invulnerable and not pickable.
     */
    public static void courierFarDoubleIsNeverSaved(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        farFromGolem(owner);
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);

        CourierDouble[] courier = {null};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            if (courier[0] == null) {
                courier[0] = doubleBeside(level, owner).orElse(null);
                if (courier[0] != null) {
                    helper.assertTrue(courier[0].isInvulnerable(), "A double is invulnerable");
                    helper.assertTrue(!courier[0].isPickable(), "A double can not be picked");
                }
            }
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(courier[0] != null, "A double stood by the player");
            helper.assertTrue(!EntityTypeRegistry.COURIER_DOUBLE.get().canSerialize(), "The double's type is never saved");
            clearFarFloor(level, owner);
            helper.succeed();
        });
    }

    /**
     * The player logs out while the golem is hidden: the double is gone, the golem shows again, and the record waits for pickup with its items.
     */
    public static void courierFarLogoutRestoresGolem(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        GolemEntity golem = scene.golems().get(0);
        farFromGolem(owner);
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);

        CourierDouble[] courier = {null};
        boolean[] loggedOut = {false};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            if (courier[0] == null && golem.isCourierHidden()) {
                courier[0] = doubleBeside(level, owner).orElse(null);
            }
            if (courier[0] != null && !loggedOut[0]) {
                loggedOut[0] = true;
                level.getServer().getPlayerList().remove(owner);
            }
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(loggedOut[0], "The player logged out while the golem was hidden");
            Optional<DeliveryRecord> record = recordOf(level, scene.workshop(), owner.getUUID());
            helper.assertTrue(record.isPresent() && record.get().stage() == DeliveryRecord.Stage.WAITING_PICKUP && record.get().courier().isEmpty(),
                    "The record waits for pickup with no courier");
            helper.assertTrue(record.isPresent() && record.get().count() == 4, "The record keeps its four torches");
            helper.assertTrue(!golem.isCourierHidden(), "The golem shows again");
            helper.assertTrue(courier[0] == null || courier[0].isRemoved(), "The double is gone");
            clearFarFloor(level, owner);
            helper.succeed();
        });
    }

    /**
     * The inventory stays full: the far double gives up after ten seconds, the golem shows again, and the record waits for pickup.
     */
    public static void courierFarNoRoomGivesUpAfterTenSeconds(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        GolemEntity golem = scene.golems().get(0);
        farFromGolem(owner);
        fillInventory(owner);
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);

        // The run starts when the golem hides: ten seconds later, the double has given up, and the record waits again
        CourierDouble[] courier = {null};
        long[] hiddenAt = {-1};
        boolean[] checked = {false};
        WorkshopLedgerMoreGameTests.eachTick(helper, 780, tick -> {
            if (courier[0] == null && golem.isCourierHidden()) {
                courier[0] = doubleBeside(level, owner).orElse(null);
                hiddenAt[0] = tick;
            }
            if (hiddenAt[0] >= 0 && !checked[0] && tick >= hiddenAt[0] + Couriers.DOUBLE_LIFE_TICKS + 5) {
                checked[0] = true;
                helper.assertTrue(courier[0] != null, "The double stood by the player");
                Optional<DeliveryRecord> record = recordOf(level, scene.workshop(), owner.getUUID());
                helper.assertTrue(record.isPresent() && record.get().stage() == DeliveryRecord.Stage.WAITING_PICKUP && record.get().courier().isEmpty(),
                        "After the double's life the record waits for pickup with no courier");
                helper.assertTrue(record.isPresent() && record.get().count() == 4, "The record keeps its four torches");
                helper.assertTrue(!golem.isCourierHidden(), "The golem shows again");
                helper.assertTrue(courier[0].isRemoved(), "The double is gone");
                clearFarFloor(level, owner);
                helper.succeed();
            }
        });
    }

    /**
     * The inventory is full when the double first gives, and gets room between the first hand over and the retry. The double stands until the retry,
     * which gives the four torches: its life covers the appear, the wait and the retry.
     */
    public static void courierFarRetryWithinLifeHandsOver(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        GolemEntity golem = scene.golems().get(0);
        farFromGolem(owner);
        fillInventory(owner);
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);

        long[] hiddenAt = {-1};
        boolean[] roomMade = {false};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            if (hiddenAt[0] < 0 && golem.isCourierHidden()) {
                hiddenAt[0] = tick;
            }
            // The room comes after the first hand over, and before the retry, which is twenty ticks of appear and two hundred of wait after the start
            if (hiddenAt[0] >= 0 && !roomMade[0] && tick >= hiddenAt[0] + 100) {
                roomMade[0] = true;
                owner.getInventory().setItem(0, ItemStack.EMPTY);
            }
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(roomMade[0], "The room came while the double still stood");
            helper.assertTrue(heldTorches(owner) == 4, "The retry hands over the four torches: " + heldTorches(owner));
            helper.assertTrue(recordOf(level, scene.workshop(), owner.getUUID()).isEmpty(), "The record leaves with the items");
            clearFarFloor(level, owner);
            helper.succeed();
        });
    }

    /**
     * The inventory is full when the double first gives, and gets room while it waits, so the retry hands over the four torches. The double then stands
     * with empty hands for {@link Couriers#LEAVE_TICKS}, is still there near the end of the stay, and leaves with the run: the golem shows again then.
     */
    public static void courierFarDoubleStaysAfterHandOver(GameTestHelper helper) {
        helper.assertTrue(Couriers.DOUBLE_LIFE_TICKS >= Couriers.APPEAR_TICKS + Couriers.ROOM_WAIT_TICKS + Couriers.LEAVE_TICKS,
                "The double's life covers its appear, its wait for room and its stay");
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        GolemEntity golem = scene.golems().get(0);
        farFromGolem(owner);
        fillInventory(owner);
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);

        long[] hiddenAt = {-1};
        boolean[] roomMade = {false};
        long[] handedAt = {-1};
        CourierDouble[] courier = {null};
        boolean[] checkedEarly = {false};
        boolean[] earlyOk = {false};
        boolean[] checkedLate = {false};
        boolean[] lateOk = {false};
        boolean[] checkedGone = {false};
        boolean[] goneOk = {false};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            if (hiddenAt[0] < 0 && golem.isCourierHidden()) {
                hiddenAt[0] = tick;
                courier[0] = doubleBeside(level, owner).orElse(null);
            }
            // The room comes while the double waits, so the retry, twenty ticks of appear and two hundred of wait after the start, hands over
            if (hiddenAt[0] >= 0 && !roomMade[0] && tick >= hiddenAt[0] + 100) {
                roomMade[0] = true;
                owner.getInventory().setItem(0, ItemStack.EMPTY);
            }
            if (handedAt[0] < 0 && heldTorches(owner) == 4) {
                handedAt[0] = tick;
            }
            if (handedAt[0] < 0 || courier[0] == null) {
                return;
            }

            long since = tick - handedAt[0];
            boolean standing = !courier[0].isRemoved() && courier[0].isAlive();
            if (since >= 10 && !checkedEarly[0]) {
                checkedEarly[0] = true;
                earlyOk[0] = standing && courier[0].getCarried().isEmpty();
            }
            if (since >= Couriers.LEAVE_TICKS - 5 && !checkedLate[0]) {
                checkedLate[0] = true;
                lateOk[0] = standing && courier[0].getCarried().isEmpty();
            }
            if (since >= Couriers.LEAVE_TICKS + 5 && !checkedGone[0]) {
                checkedGone[0] = true;
                goneOk[0] = !standing && !golem.isCourierHidden();
            }
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(handedAt[0] >= 0, "The retry hands over the four torches");
            helper.assertTrue(checkedEarly[0] && earlyOk[0], "Ten ticks after the hand over the double still stands, with empty hands");
            helper.assertTrue(checkedLate[0] && lateOk[0], "Near the end of its stay the double still stands, with empty hands");
            helper.assertTrue(checkedGone[0] && goneOk[0], "After its stay the double is gone and the golem shows again");
            helper.assertTrue(recordOf(level, scene.workshop(), owner.getUUID()).isEmpty(), "The record leaves with the items");
            clearFarFloor(level, owner);
            helper.succeed();
        });
    }

    /**
     * Walls a room of stone around the player, at the given centre: a floor, four walls and a roof. The player is inside, and nothing walks in or out.
     */
    private static void sealRoom(ServerLevel level, BlockPos centre) {
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                level.setBlock(centre.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(centre.offset(dx, 4, dz), Blocks.STONE.defaultBlockState(), 3);
                if (Math.max(Math.abs(dx), Math.abs(dz)) == 5) {
                    for (int dy = 0; dy <= 3; dy++) {
                        level.setBlock(centre.offset(dx, dy, dz), Blocks.STONE.defaultBlockState(), 3);
                    }
                }
            }
        }
    }

    /**
     * The player is twenty blocks from the golem, within the near range, but in a sealed room: no path reaches them. A safe spot inside the room is a
     * place for the double, so the record is still delivered: by the double, not by a golem that walks.
     */
    public static void courierNearWithoutPathUsesDouble(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        owner.teleportTo(level, owner.getX() + 20, owner.getY(), owner.getZ(), Set.of(), 0F, 0F, false);
        sealRoom(level, owner.blockPosition());
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);

        GolemEntity golem = scene.golems().get(0);
        CourierDouble[] courier = {null};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            if (courier[0] == null && golem.isCourierHidden()) {
                courier[0] = doubleBeside(level, owner).orElse(null);
            }
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(courier[0] != null, "With no path to the player, a double stands by them in the room");
            helper.assertTrue(heldTorches(owner) == 4, "The player holds the four torches: " + heldTorches(owner));
            helper.assertTrue(recordOf(level, scene.workshop(), owner.getUUID()).isEmpty(), "The record leaves with the items");
            helper.succeed();
        });
    }

    /**
     * The golem walks to the player, and the way is walled in on the way: the walk makes no progress for ten seconds, then the golem's double takes over,
     * and the four torches are handed over well before the old sixty seconds would have ended the run.
     */
    public static void courierStuckWalkSwitchesToDouble(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        GolemEntity golem = scene.golems().get(0);
        golemAwayFromPlayer(scene, owner);
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);

        int[] onWay = {-1};
        boolean[] walled = {false};
        CourierDouble[] courier = {null};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            Optional<DeliveryRecord> record = recordOf(level, scene.workshop(), owner.getUUID());
            if (onWay[0] < 0 && record.isPresent() && record.get().stage() == DeliveryRecord.Stage.ON_THE_WAY) {
                onWay[0] = tick;
            }
            if (onWay[0] >= 0 && !walled[0] && tick == onWay[0] + 2) {
                walled[0] = true;
                sealRoom(level, owner.blockPosition());
            }
            if (courier[0] == null && golem.isCourierHidden()) {
                courier[0] = doubleBeside(level, owner).orElse(null);
            }
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(onWay[0] >= 0 && walled[0], "The record went on its way, and the way was walled in");
            helper.assertTrue(courier[0] != null, "The golem's double takes over once the walk is stuck");
            helper.assertTrue(heldTorches(owner) == 4, "The player holds the four torches: " + heldTorches(owner));
            helper.assertTrue(recordOf(level, scene.workshop(), owner.getUUID()).isEmpty(), "The record leaves with the items");
            helper.succeed();
        });
    }

    /**
     * The player stands on one block raised above the ground around them, as on a stair: the ground is one block lower. The double finds that ground.
     */
    public static void courierFarOnAStepGetsADouble(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        farFromGolem(owner);
        BlockPos centre = owner.blockPosition();
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                level.setBlock(centre.offset(dx, -1, dz), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(centre.offset(dx, -2, dz), Blocks.STONE.defaultBlockState(), 3);
            }
        }
        level.setBlock(centre.offset(0, -1, 0), Blocks.STONE.defaultBlockState(), 3);
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);

        GolemEntity golem = scene.golems().get(0);
        CourierDouble[] courier = {null};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            if (courier[0] == null && golem.isCourierHidden()) {
                courier[0] = doubleBeside(level, owner).orElse(null);
            }
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(courier[0] != null, "On a stair, the ground one block lower is a safe spot, and the double stands there");
            helper.assertTrue(heldTorches(owner) == 4, "The player holds the four torches: " + heldTorches(owner));
            clearFarFloor(level, owner);
            helper.succeed();
        });
    }

    /**
     * Blocks that hurt, or that are odd to stand on, are never ground for the double: magma, a campfire, a cactus, powder snow, and a pressure plate
     * each fill the floor around the player, and no safe spot is found.
     */
    public static void courierSafeSpotAvoidsHarmfulGround(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = MockPlayers.spawn(helper);
        farFromGolem(owner);
        helper.assertTrue(Couriers.safeSpot(level, owner).isPresent(), "A stone floor has a safe spot");
        for (BlockState harmful : List.of(Blocks.MAGMA_BLOCK.defaultBlockState(), Blocks.CAMPFIRE.defaultBlockState(),
                Blocks.CACTUS.defaultBlockState(), Blocks.POWDER_SNOW.defaultBlockState(), Blocks.STONE_PRESSURE_PLATE.defaultBlockState())) {
            setFarFloor(level, owner, harmful);
            helper.assertTrue(Couriers.safeSpot(level, owner).isEmpty(), "No safe spot on " + harmful.getBlock().getName().getString());
        }
        clearFarFloor(level, owner);
        helper.succeed();
    }

    /**
     * The double stands at the side of the player's view, not in the line of it: the player looks toward the first ring block the old search tried, and
     * the spot found is at least thirty degrees from the view.
     */
    public static void courierSafeSpotIsAtTheSideOfView(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = MockPlayers.spawn(helper);
        farFromGolem(owner);
        owner.setYRot(135F);
        owner.setXRot(0F);
        BlockPos spot = Couriers.safeSpot(level, owner).orElse(null);
        helper.assertTrue(spot != null, "A safe spot exists on the stone floor");
        double dx = spot.getX() + 0.5 - owner.getX();
        double dz = spot.getZ() + 0.5 - owner.getZ();
        double lookX = owner.getLookAngle().x;
        double lookZ = owner.getLookAngle().z;
        double cos = (dx * lookX + dz * lookZ) / (Math.hypot(dx, dz) * Math.hypot(lookX, lookZ));
        double degrees = Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, cos))));
        helper.assertTrue(degrees >= 30.0, "The spot is at the side of the view, " + degrees + " degrees from it");
        clearFarFloor(level, owner);
        helper.succeed();
    }

    /**
     * No block is a safe spot, the player is far and has a complete record: the record is kept for a courier for ten seconds, and only then goes to the
     * pickup chest.
     */
    public static void courierNoSpotKeepsRecordTenSeconds(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        farFromGolem(owner);
        // Pressure plates are no ground for a double, so the far player has no safe spot at all
        setFarFloor(level, owner, Blocks.STONE_PRESSURE_PLATE.defaultBlockState());
        // The ledger's sorted chest is the pickup chest here: it holds torches, so the record goes into it once it leaves the record
        WorkshopPickupGameTests.setPickup(level, scene.workshop(), Optional.of(helper.absolutePos(PICKUP_CHEST)));
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);

        long[] startedAt = {-1};
        boolean[] keptAtFive = {false};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            Optional<DeliveryRecord> record = recordOf(level, scene.workshop(), owner.getUUID());
            if (startedAt[0] < 0 && record.isPresent() && record.get().stage() == DeliveryRecord.Stage.WAITING_PICKUP) {
                startedAt[0] = tick;
            }
            if (startedAt[0] >= 0 && !keptAtFive[0] && tick == startedAt[0] + 150) {
                keptAtFive[0] = true;
                helper.assertTrue(record.isPresent() && record.get().count() == 4,
                        "Within ten seconds the record is kept for a courier, not put in the pickup chest");
            }
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(keptAtFive[0], "The record was checked while it waited for a courier");
            helper.assertTrue(recordOf(level, scene.workshop(), owner.getUUID()).isEmpty(), "After ten seconds the record goes to the pickup chest");
            clearFarFloor(level, owner);
            helper.succeed();
        });
    }

    /**
     * A player who keeps moving, three blocks every half second, gets no double: a far delivery starts only when the player has stood still for a second.
     * When they stop, the double comes and the four torches are handed over.
     */
    public static void courierMovingPlayerGetsNoDouble(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        GolemEntity golem = scene.golems().get(0);
        farFromGolem(owner);
        double x = owner.getX();
        double y = owner.getY();
        double z = owner.getZ();
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);

        // The player moves from the start, through the golem's crafting, until five seconds after the record is complete: the record is complete while
        // they move, so no double may come then. Only when they stop does one come.
        int stillTicks = 100;
        long[] completeAt = {-1};
        boolean[] doubleWhileMoving = {false};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            Optional<DeliveryRecord> record = recordOf(level, scene.workshop(), owner.getUUID());
            if (completeAt[0] < 0 && record.isPresent() && record.get().stage() == DeliveryRecord.Stage.WAITING_PICKUP) {
                completeAt[0] = tick;
            }

            boolean moving = completeAt[0] < 0 || tick < completeAt[0] + stillTicks;
            if (moving && tick % 10 == 0) {
                owner.teleportTo(level, (tick / 10) % 2 == 0 ? x : x + 3, y, z, Set.of(), 0F, 0F, false);
            }
            if (moving && (golem.isCourierHidden() || doubleBeside(level, owner).isPresent())) {
                doubleWhileMoving[0] = true;
            }
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(completeAt[0] >= 0, "The record was seen complete and waiting, so the player moved while it waited");
            helper.assertTrue(!doubleWhileMoving[0], "No double stands by a player who keeps moving");
            helper.assertTrue(heldTorches(owner) == 4, "Once the player stands still, the four torches are handed over: " + heldTorches(owner));
            helper.assertTrue(recordOf(level, scene.workshop(), owner.getUUID()).isEmpty(), "The record leaves with the items");
            clearFarFloor(level, owner);
            helper.succeed();
        });
    }

    /**
     * Each time the far double comes, the player walks twenty blocks off, so the run is released: three releases, and the record is given up. Then no
     * fourth double comes, even though the player stands still.
     */
    public static void courierThreeReleasesGiveUp(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        farFromGolem(owner);
        // The places are in the middle of their chunks: the ring of a double then lies in the player's own loaded chunk, not across an edge
        BlockPos first = chunkCentre(owner.blockPosition());
        // Twenty-four blocks on: a double stands at most four blocks from the first place, so it is always beyond the reach of the second
        BlockPos second = chunkCentre(first.offset(24, 0, 0));
        floorAround(level, first, Blocks.STONE.defaultBlockState());
        floorAround(level, second, Blocks.STONE.defaultBlockState());
        // A mock player holds no chunk ticket: a chunk it stands in for long unloads, and a real player's chunk would not. Both places stay loaded.
        level.setChunkForced(first.getX() >> 4, first.getZ() >> 4, true);
        level.setChunkForced(second.getX() >> 4, second.getZ() >> 4, true);
        // The player visits the second place first: its chunk is then loaded before the scene needs it, see the warm up below
        owner.teleportTo(level, second.getX() + 0.5, second.getY(), second.getZ() + 0.5, Set.of(), 0F, 0F, false);
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);
        helper.runAfterDelay(WARM_UP_TICKS, () -> {
            owner.teleportTo(level, first.getX() + 0.5, first.getY(), first.getZ() + 0.5, Set.of(), 0F, 0F, false);
            WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());
        });

        Set<UUID> doubles = new HashSet<>();
        boolean[] atSecond = {false};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            doubleBeside(level, owner).ifPresent(courier -> {
                if (doubles.add(courier.getUUID()) && doubles.size() <= 3) {
                    // The player walks off from this double: the run is released, and the next double comes only after the player stands still
                    atSecond[0] = !atSecond[0];
                    BlockPos to = atSecond[0] ? second : first;
                    owner.teleportTo(level, to.getX() + 0.5, to.getY(), to.getZ() + 0.5, Set.of(), 0F, 0F, false);
                }
            });
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(doubles.size() == 3, "Three doubles come, one for each of three tries, and no fourth: " + doubles.size());
            Optional<DeliveryRecord> record = recordOf(level, scene.workshop(), owner.getUUID());
            helper.assertTrue(record.isPresent() && record.get().stage() == DeliveryRecord.Stage.WAITING_PICKUP && record.get().courier().isEmpty(),
                    "After three tries the record waits for pickup with no courier");
            helper.assertTrue(record.isPresent() && record.get().count() == 4, "The record keeps its four torches");
            clearFarFloor(level, owner);
            floorAround(level, second, Blocks.AIR.defaultBlockState());
            level.setChunkForced(first.getX() >> 4, first.getZ() >> 4, false);
            level.setChunkForced(second.getX() >> 4, second.getZ() >> 4, false);
            helper.succeed();
        });
    }

    /** The ticks the player visits the far places before a scene uses them: their chunks load in the meantime. */
    private static final int WARM_UP_TICKS = 40;

    /**
     * The floor two to four blocks around the player is gone: no block there is a safe spot for a double, so a far player gets no courier.
     */
    public static void courierFarNoSafeSpotHasNoCourier(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        BlockPos centre = owner.blockPosition();
        // The ground and the blocks around the player are gone, three blocks up and down: the search covers those heights. The scene's own chest
        // stands in that ring, and is ground too, so it goes as well.
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) >= 2) {
                    for (int dy = -3; dy <= 3; dy++) {
                        level.setBlock(centre.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            }
        }
        BlockPos found = Couriers.safeSpot(level, owner).orElse(null);
        helper.assertTrue(found == null, "No block two to four blocks out, within three blocks of the player, is a safe spot: found at offset "
                + (found == null ? "none" : found.subtract(centre)));
        helper.succeed();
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
     * The workshop sleeps, its board not loaded: no courier goes out. Awake again, the golem carries the complete record to the player.
     */
    public static void courierWaitsWhileWorkshopAsleep(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        UUID workshop = scene.workshop();
        Optional<GlobalPos> board = Workshops.of(level).get(workshop).orElseThrow().board();
        Workshops.of(level).update(workshop, current -> current.withBoard(Optional.of(GlobalPos.of(level.dimension(), ASLEEP_POS))));
        WorkshopOrders.placeToPlayer(level, workshop, new ItemStack(Items.TORCH), 4, owner.getUUID());

        boolean[] onWayWhileAsleep = {false};
        boolean[] awake = {false};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            if (tick == ASLEEP_TICKS && !awake[0]) {
                awake[0] = true;
                Workshops.of(level).update(workshop, current -> current.withBoard(board));
            }
            Optional<DeliveryRecord> record = recordOf(level, workshop, owner.getUUID());
            if (!awake[0] && record.isPresent() && record.get().stage() == DeliveryRecord.Stage.ON_THE_WAY) {
                onWayWhileAsleep[0] = true;
            }
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(!onWayWhileAsleep[0], "No courier goes out while the workshop sleeps");
            helper.assertTrue(heldTorches(owner) == 4, "Awake, the golem carries the record: the player holds the four torches");
            helper.assertTrue(recordOf(level, workshop, owner.getUUID()).isEmpty(), "The record leaves with the items");
            helper.succeed();
        });
    }

    /**
     * The courier switch is off: no golem carries the record, and the record waits for pickup with its items.
     */
    public static void courierConfigOffKeepsRecordForPickup(GameTestHelper helper) {
        Config.COURIERS.set(false);
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());

        boolean[] onWay = {false};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            Optional<DeliveryRecord> record = recordOf(level, scene.workshop(), owner.getUUID());
            if (record.isPresent() && record.get().stage() == DeliveryRecord.Stage.ON_THE_WAY) {
                onWay[0] = true;
            }
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            Config.COURIERS.set(true);
            Optional<DeliveryRecord> record = recordOf(level, scene.workshop(), owner.getUUID());
            helper.assertTrue(!onWay[0], "With the switch off no courier goes out");
            helper.assertTrue(record.isPresent() && record.get().stage() == DeliveryRecord.Stage.WAITING_PICKUP && record.get().count() == 4,
                    "The record waits for pickup with its four torches");
            helper.succeed();
        });
    }

    /**
     * The player dies while the far double stands by them: the double is gone, the golem shows again, and the record waits for pickup with its items.
     */
    public static void courierFarDeathGivesUp(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        GolemEntity golem = scene.golems().get(0);
        farFromGolem(owner);
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);

        CourierDouble[] courier = {null};
        boolean[] died = {false};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            if (courier[0] == null && golem.isCourierHidden()) {
                courier[0] = doubleBeside(level, owner).orElse(null);
            }
            if (courier[0] != null && !died[0]) {
                died[0] = true;
                // Health at zero: the player is dead, and is no longer reachable for a courier
                owner.setHealth(0.0F);
            }
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(died[0] && !owner.isAlive(), "The player is dead while the double stood by them");
            Optional<DeliveryRecord> record = recordOf(level, scene.workshop(), owner.getUUID());
            helper.assertTrue(record.isPresent() && record.get().stage() == DeliveryRecord.Stage.WAITING_PICKUP && record.get().courier().isEmpty(),
                    "The record waits for pickup with no courier");
            helper.assertTrue(record.isPresent() && record.get().count() == 4, "The record keeps its four torches");
            helper.assertTrue(heldTorches(owner) == 0, "The dead player is given nothing");
            helper.assertTrue(record.isPresent() && record.get().count() == 4, "The record keeps its four torches");
            helper.assertTrue(!golem.isCourierHidden(), "The golem shows again");
            helper.assertTrue(courier[0] == null || courier[0].isRemoved(), "The double is gone");
            clearFarFloor(level, owner);
            helper.succeed();
        });
    }

    /**
     * The workshops are saved while a record is on its way: the saved record keeps its courier and its four torches, and the loaded one is the same.
     */
    public static void courierSaveAndLoadOnTheWay(GameTestHelper helper) {
        Scene scene = scene(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, owner.getUUID());

        boolean[] saved = {false};
        WorkshopLedgerMoreGameTests.eachTick(helper, WINDOW, tick -> {
            Optional<DeliveryRecord> record = recordOf(level, scene.workshop(), owner.getUUID());
            if (!saved[0] && record.isPresent() && record.get().stage() == DeliveryRecord.Stage.ON_THE_WAY) {
                saved[0] = true;
                Workshops data = Workshops.of(level);
                Tag tag = Workshops.CODEC.encodeStart(NbtOps.INSTANCE, data).result().orElseThrow();
                Workshops loaded = Workshops.CODEC.parse(NbtOps.INSTANCE, tag).result().orElseThrow();
                helper.assertTrue(loaded.records().equals(data.records()), "The loaded records are the saved ones");
                helper.assertTrue(loaded.record(record.get().id()).map(DeliveryRecord::count).orElse(0) == 4,
                        "The save keeps the four torches of the record on its way");
            }
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(saved[0], "The record was on its way and was saved");
            helper.assertTrue(heldTorches(owner) == 4, "The player still gets the four torches");
            helper.succeed();
        });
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
