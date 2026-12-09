// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.readings.Readings;
import com.klikli_dev.principiamagica.content.readings.Readings.ReadResult;
import com.klikli_dev.principiamagica.content.readings.ReadingsData;
import com.klikli_dev.principiamagica.content.libation.Offerings;
import com.klikli_dev.principiamagica.content.libation.slab.LibationSlabBlockEntity;
import com.klikli_dev.principiamagica.content.libation.slab.QueuedOffering;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Tests of the readings: reading, tag-equivalent reading, profane items, creative players, the saved data, and the owner of a hand-placed
 * offering that dissolves in a slab.
 */
public class ReadingsGameTests {

    private static final BlockPos SLAB = new BlockPos(3, 2, 3);

    public static void readRecordsTagEquivalents(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper);
        helper.assertTrue(!player.isCreative(), "The test player should be in survival");
        helper.assertTrue(Readings.read(player, new ItemStack(Items.OAK_LOG)) == ReadResult.NEW, "Reading an oak log should be a new reading");
        helper.assertTrue(Readings.isRead(player, Items.SPRUCE_LOG), "Reading an oak log should also read the spruce log, which has the same offering");
        helper.assertTrue(Readings.read(player, new ItemStack(Items.OAK_LOG)) == ReadResult.ALREADY_KNOWN, "A second reading should be known already");
        helper.succeed();
    }

    public static void equivalentsNeedTheSameOffering(GameTestHelper helper) {
        Set<Identifier> gravel = Readings.equivalentItemIds(Items.GRAVEL);
        helper.assertTrue(gravel.contains(Readings.itemId(Items.GRAVEL)), "Gravel should be among its own equivalents");
        helper.assertTrue(!gravel.contains(Readings.itemId(Items.SAND)), "Sand has another offering, so it should not be read with gravel");
        helper.assertTrue(Readings.equivalentItemIds(Items.STONE).isEmpty(), "A profane item has no equivalents");
        helper.succeed();
    }

    public static void readRefusesProfane(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper);
        helper.assertTrue(Readings.read(player, new ItemStack(Items.STONE)) == ReadResult.PROFANE, "Stone has no offering, so it should be profane");
        helper.assertTrue(Readings.data(player).readItems().isEmpty(), "A profane reading should record nothing");
        helper.succeed();
    }

    public static void creativeRecordsNothing(GameTestHelper helper) {
        ServerPlayer creative = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(creative.isCreative(), "The mock player should be in creative mode");
        helper.assertTrue(Readings.read(creative, new ItemStack(Items.OAK_LOG)) == ReadResult.ALREADY_KNOWN, "Creative players see everything, so the reading is already known");
        helper.assertTrue(Readings.data(creative).readItems().isEmpty(), "Creative players should record nothing");
        helper.succeed();
    }

    public static void knownChainsFollowReadings(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper);
        helper.assertTrue(Readings.knownChains(player).isEmpty(), "A new player should know no chains");
        Readings.read(player, new ItemStack(Items.OAK_LOG));
        Chain logs = Offerings.get(Items.OAK_LOG).orElseThrow().chain();
        helper.assertTrue(Readings.knownChains(player).contains(logs), "Reading an oak log should make its chain known");
        helper.succeed();
    }

    public static void readingsDataRoundTrips(GameTestHelper helper) {
        Chain sand = Offerings.get(Items.SAND).orElseThrow().chain();
        ReadingsData data = ReadingsData.EMPTY
                .withRead(List.of(Readings.itemId(Items.GRAVEL), Readings.itemId(Items.SAND)))
                .withSpent(List.of(sand));
        JsonElement json = ReadingsData.CODEC.codec().encodeStart(JsonOps.INSTANCE, data).getOrThrow();
        ReadingsData loaded = ReadingsData.CODEC.codec().parse(JsonOps.INSTANCE, json).getOrThrow();
        helper.assertTrue(loaded.equals(data), "The readings should survive a save, it was " + data + " and loaded as " + loaded);
        helper.assertTrue(loaded.isSpent(sand), "A spent chain should survive a save");
        helper.succeed();
    }

    /**
     * Data saved before spent chains existed has no spent field: it loads with none spent, and the read items stay.
     */
    public static void readingsDataWithoutSpentChainsLoads(GameTestHelper helper) {
        JsonElement old = JsonParser.parseString(
                "{\"read_items\":[\"" + Readings.itemId(Items.SAND) + "\"]}");
        ReadingsData loaded = ReadingsData.CODEC.codec().parse(JsonOps.INSTANCE, old).getOrThrow();
        helper.assertTrue(loaded.isRead(Readings.itemId(Items.SAND)), "The read items of old data should load");
        helper.assertTrue(loaded.spentChains().isEmpty(), "Old data should have no spent chains");
        helper.succeed();
    }

    /**
     * An offering the player puts on the slab by hand records the reading for the player once it dissolves.
     */
    public static void handPlacedDissolveReadsForOwner(GameTestHelper helper) {
        helper.setBlock(SLAB, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        ServerPlayer player = survivalPlayer(helper);
        LibationSlabBlockEntity slab = (LibationSlabBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(SLAB));
        fillWater(helper, player, slab);

        ItemStack gravel = new ItemStack(Items.GRAVEL);
        player.setItemInHand(InteractionHand.MAIN_HAND, gravel);
        slab.useItemOn(gravel, player, InteractionHand.MAIN_HAND);
        helper.assertTrue(!slab.getQueue().isEmpty(), "The hand should put the gravel on the slab");
        helper.assertTrue(!Readings.isRead(player, Items.GRAVEL), "Nothing should be read before the gravel dissolves");

        helper.runAfterDelay(LibationSlabBlockEntity.DISSOLVE_TIME + 20, () -> {
            helper.assertTrue(slab.getQueue().isEmpty(), "The gravel should have dissolved");
            helper.assertTrue(Readings.isRead(player, Items.GRAVEL), "A hand-placed offering should be read by its owner once it dissolves");
            helper.succeed();
        });
    }

    /**
     * An offering fed through the item capability, as a hopper does, has no owner and records nothing.
     */
    public static void hopperFedDissolveReadsNothing(GameTestHelper helper) {
        helper.setBlock(SLAB, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        ServerPlayer player = survivalPlayer(helper);
        LibationSlabBlockEntity slab = (LibationSlabBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(SLAB));
        fillWater(helper, player, slab);

        ContainerGameTests.insertItem(helper, SLAB, new ItemStack(Items.GRAVEL));
        helper.runAfterDelay(LibationSlabBlockEntity.DISSOLVE_TIME + 20, () -> {
            helper.assertTrue(slab.getQueue().isEmpty(), "The gravel should have dissolved");
            helper.assertTrue(Readings.data(player).readItems().isEmpty(), "A hopper-fed offering should record no reading");
            helper.succeed();
        });
    }

    /**
     * The queue dissolves in insertion order, across hand-placed and hopper-fed stacks and across owners. The logs share one offering, so
     * every log stays in the queue, and the name of each log shows its place. Merging only joins the last entry when the owner is equal.
     */
    public static void queueKeepsInsertionOrderAcrossOwners(GameTestHelper helper) {
        helper.setBlock(SLAB, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        ServerPlayer alice = survivalPlayer(helper);
        ServerPlayer bob = survivalPlayer(helper);
        LibationSlabBlockEntity slab = (LibationSlabBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(SLAB));
        fillWater(helper, alice, slab);

        handInsert(alice, slab, Items.OAK_LOG);
        handInsert(alice, slab, Items.OAK_LOG);
        ContainerGameTests.insertItem(helper, SLAB, new ItemStack(Items.SPRUCE_LOG));
        handInsert(bob, slab, Items.BIRCH_LOG);
        handInsert(alice, slab, Items.ACACIA_LOG);
        ContainerGameTests.insertItem(helper, SLAB, new ItemStack(Items.DARK_OAK_LOG));
        handInsert(alice, slab, Items.DARK_OAK_LOG);

        List<QueuedOffering> queue = slab.getQueuedOfferings();
        helper.assertTrue(queue.size() == 6, "Two oak logs should merge, the other inserts should take their own entries, queue is " + queue);
        assertEntry(helper, queue, 0, Items.OAK_LOG, 2, alice.getUUID());
        assertEntry(helper, queue, 1, Items.SPRUCE_LOG, 1, null);
        assertEntry(helper, queue, 2, Items.BIRCH_LOG, 1, bob.getUUID());
        assertEntry(helper, queue, 3, Items.ACACIA_LOG, 1, alice.getUUID());
        assertEntry(helper, queue, 4, Items.DARK_OAK_LOG, 1, null);
        assertEntry(helper, queue, 5, Items.DARK_OAK_LOG, 1, alice.getUUID());

        // Record the front item whenever an item leaves the queue: each dissolve takes the front one
        List<Item> dissolved = new ArrayList<>();
        int[] total = {slab.getQueuedItems()};
        Item[] front = {frontItem(slab)};
        helper.onEachTick(() -> {
            int now = slab.getQueuedItems();
            if (now < total[0] && front[0] != null) {
                dissolved.add(front[0]);
            }
            total[0] = now;
            front[0] = frontItem(slab);
        });

        helper.runAfterDelay(7 * (LibationSlabBlockEntity.DISSOLVE_TIME + 10), () -> {
            helper.assertTrue(slab.getQueuedItems() == 0, "All seven logs should have dissolved, queued " + slab.getQueuedItems());
            List<Item> expected = List.of(Items.OAK_LOG, Items.OAK_LOG, Items.SPRUCE_LOG, Items.BIRCH_LOG, Items.ACACIA_LOG, Items.DARK_OAK_LOG, Items.DARK_OAK_LOG);
            helper.assertTrue(dissolved.equals(expected), "The logs should dissolve in insertion order, dissolved " + dissolved);
            helper.succeed();
        });
    }

    /**
     * Puts one item of the kind on the slab from the hand of the player, the way a player right-clicks the slab.
     */
    private static void handInsert(ServerPlayer player, LibationSlabBlockEntity slab, Item item) {
        ItemStack stack = new ItemStack(item);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        slab.useItemOn(stack, player, InteractionHand.MAIN_HAND);
    }

    private static void assertEntry(GameTestHelper helper, List<QueuedOffering> queue, int index, Item item, int count, @Nullable UUID owner) {
        helper.assertTrue(index < queue.size(), "The queue should have an entry " + index + ", queue is " + queue);
        QueuedOffering entry = queue.get(index);
        helper.assertTrue(entry.stack().is(item) && entry.stack().getCount() == count && Objects.equals(entry.owner(), owner),
                "Entry " + index + " should be " + count + " " + item + " of " + owner + ", got " + entry);
    }

    private static @Nullable Item frontItem(LibationSlabBlockEntity slab) {
        QueuedOffering front = slab.getQueuedOfferings().isEmpty() ? null : slab.getQueuedOfferings().getFirst();
        return front == null ? null : front.stack().getItem();
    }

    /**
     * A survival player in the level. The mock player of the helper is always in creative mode, and creative players record nothing. The
     * player is placed in the player list, so that the owner of an offering can be found.
     */
    static ServerPlayer survivalPlayer(GameTestHelper helper) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "readings-test-player"), false);
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), cookie.gameProfile(), cookie.clientInformation()) {
            @Override
            public GameType gameMode() {
                return GameType.SURVIVAL;
            }
        };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        return player;
    }

    private static void fillWater(GameTestHelper helper, ServerPlayer player, LibationSlabBlockEntity slab) {
        ItemStack bucket = new ItemStack(Items.WATER_BUCKET);
        player.setItemInHand(InteractionHand.MAIN_HAND, bucket);
        slab.useItemOn(bucket, player, InteractionHand.MAIN_HAND);
        helper.assertTrue(slab.getWater() == LibationSlabBlockEntity.WATER_CAPACITY, "A water bucket should fill the slab, got " + slab.getWater());
    }
}
