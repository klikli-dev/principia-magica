// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.DeliveryRecord;
import com.klikli_dev.principiamagica.content.golem.workshop.DeliveryRecords;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderMessages;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.mojang.serialization.Codec;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of the delivery records: what goes into a player's record, what the player takes out of it, who may take it, the bounds of a record and of
 * the save, and the saved form. Every item is counted on both sides of a step: in the record, in the player's inventory, or handed back as not fitting.
 */
public class WorkshopRecordGameTests {

    /**
     * A give-up whose courier found the inventory full says so first, and one without that flag does not.
     */
    public static void giveUpSaysFullInventory(GameTestHelper helper) {
        OrderMessages.Event full = new OrderMessages.Event(OrderMessages.Kind.GAVE_UP, UUID.randomUUID(), UUID.randomUUID(),
                new ItemStack(Items.TORCH), 3, OrderAccounting.State.FINISHED, ItemStack.EMPTY, 0, true, Optional.empty(), 3, 0, true);
        OrderMessages.Event plain = new OrderMessages.Event(OrderMessages.Kind.GAVE_UP, full.placer(), full.order(), full.result(), 3,
                OrderAccounting.State.FINISHED, ItemStack.EMPTY, 0, true, Optional.empty(), 3, 0, false);
        String fullKey = key(OrderMessages.text(full));
        helper.assertTrue(fullKey.equals("message.principiamagica.workshop.notice.inventory_full"),
                "A give-up with a full inventory says so first, it is " + fullKey);
        String plainKey = key(OrderMessages.text(plain));
        helper.assertTrue(!plainKey.equals("message.principiamagica.workshop.notice.inventory_full"), "A give-up without it does not say so");
        helper.succeed();
    }

    private static String key(Component text) {
        return text.getContents() instanceof TranslatableContents translatable ? translatable.getKey() : "";
    }

    /** The items of the player's inventory, the offhand included, of one item. */
    static int held(Player player, Item item) {
        int count = 0;
        for (ItemStack stack : player.getInventory()) {
            if (stack.is(item)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    /** Fills the main inventory and the offhand with stone: no room for another item but what the caller leaves free. */
    static void fillWithStone(Player player) {
        for (int slot = 0; slot < 36; slot++) {
            player.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
        }
        player.getInventory().setItem(40, new ItemStack(Items.STONE, 64));
    }

    /** The records of the workshop. The save is shared by the gametests, so a test counts its own workshop's records only. */
    static List<DeliveryRecord> recordsOf(ServerLevel level, UUID workshop) {
        return Workshops.of(level).records().stream().filter(record -> record.workshop().equals(workshop)).toList();
    }

    static int recordCount(ServerLevel level, UUID record) {
        return Workshops.of(level).record(record).map(DeliveryRecord::count).orElse(0);
    }

    /** A deposit for a new order of the player, see {@link DeliveryRecords#deposit}. */
    static int deposit(ServerLevel level, UUID workshop, UUID player, ItemStack stack) {
        return DeliveryRecords.deposit(level, workshop, player, UUID.randomUUID(), stack);
    }

    /** The record of the player in the workshop; the test fails, as a gametest should, if there is none. */
    static UUID recordOf(GameTestHelper helper, ServerLevel level, UUID workshop, UUID player) {
        Optional<DeliveryRecord> found = Workshops.of(level).recordOf(workshop, player);
        helper.assertTrue(found.isPresent(), "The player has a record");
        return found.map(DeliveryRecord::id).orElse(new UUID(0, 0));
    }

    /**
     * The items of one order go into one record, which collects for that order: a second deposit of the same order joins the first, while another
     * order of the same player and another player's items each get a record of their own.
     */
    public static void depositKeepsOneRecordPerOrder(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID workshop = scene.workshop().id();
        UUID owner = scene.owner().getUUID();
        UUID order = UUID.randomUUID();

        helper.assertTrue(DeliveryRecords.deposit(level, workshop, owner, order, new ItemStack(Items.TORCH, 20)) == 0,
                "A deposit that fits leaves nothing");
        helper.assertTrue(DeliveryRecords.deposit(level, workshop, owner, order, new ItemStack(Items.TORCH, 4)) == 0,
                "A second deposit of the order leaves nothing");
        helper.assertTrue(recordsOf(level, workshop).size() == 1, "One record for one order");
        helper.assertTrue(recordsOf(level, workshop).get(0).count() == 24, "Both deposits are in the one record");

        helper.assertTrue(DeliveryRecords.deposit(level, workshop, owner, UUID.randomUUID(), new ItemStack(Items.TORCH, 3)) == 0,
                "Another order of the player leaves nothing");
        helper.assertTrue(recordsOf(level, workshop).size() == 2, "Another order gets a record of its own");

        Player stranger = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(deposit(level, workshop, stranger.getUUID(), new ItemStack(Items.TORCH, 3)) == 0,
                "A deposit for another player leaves nothing");
        helper.assertTrue(recordsOf(level, workshop).size() == 3, "Another player gets a record of their own");
        helper.succeed();
    }

    /**
     * The player takes what fits: the record keeps the rest, and the items are neither lost nor doubled.
     */
    public static void handOverGivesWhatFitsAndKeepsTheRest(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        Player owner = scene.owner();
        UUID workshop = scene.workshop().id();

        // Only the empty main slot 35 is free: one stack of torches fits, the rest does not
        fillWithStone(owner);
        owner.getInventory().setItem(35, ItemStack.EMPTY);
        helper.assertTrue(deposit(level, workshop, owner.getUUID(), new ItemStack(Items.TORCH, 100)) == 0,
                "The torches go into the record");
        UUID record = recordOf(helper, level, workshop, owner.getUUID());

        DeliveryRecords.Result result = DeliveryRecords.handOver(level, owner, record);
        helper.assertTrue(result == DeliveryRecords.Result.GIVEN_PART, "Part of the record is handed over");
        helper.assertTrue(held(owner, Items.TORCH) == 64, "One full stack goes into the inventory");
        helper.assertTrue(recordCount(level, record) == 36, "The rest stays in the record");
        helper.assertTrue(held(owner, Items.TORCH) + recordCount(level, record) == 100, "No torch is lost or doubled");
        helper.succeed();
    }

    /**
     * With room for all of it, the player gets every item, and the record leaves.
     */
    public static void handOverGivesAllAndRemovesTheRecord(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        Player owner = scene.owner();
        UUID workshop = scene.workshop().id();

        deposit(level, workshop, owner.getUUID(), new ItemStack(Items.TORCH, 10));
        UUID record = recordOf(helper, level, workshop, owner.getUUID());
        helper.assertTrue(DeliveryRecords.handOver(level, owner, record) == DeliveryRecords.Result.GIVEN_ALL,
                "Everything is handed over");
        helper.assertTrue(held(owner, Items.TORCH) == 10, "The player has all ten torches");
        helper.assertTrue(Workshops.of(level).record(record).isEmpty(), "An empty record leaves");
        helper.assertTrue(DeliveryRecords.handOver(level, owner, record) == DeliveryRecords.Result.GONE, "A gone record is not handed over twice");
        helper.assertTrue(held(owner, Items.TORCH) == 10, "A second hand over gives nothing");
        helper.succeed();
    }

    /**
     * A stranger cannot take another player's record, and nothing moves.
     */
    public static void strangerCannotTakeTheRecord(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID workshop = scene.workshop().id();
        deposit(level, workshop, scene.owner().getUUID(), new ItemStack(Items.TORCH, 5));
        UUID record = recordOf(helper, level, workshop, scene.owner().getUUID());

        Player stranger = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(DeliveryRecords.handOver(level, stranger, record) == DeliveryRecords.Result.NOT_YOURS,
                "A stranger is refused");
        helper.assertTrue(held(stranger, Items.TORCH) == 0 && recordCount(level, record) == 5, "The refusal moves nothing");
        helper.succeed();
    }

    /**
     * The owner of the workshop may take a record of another player, and the items go to the owner.
     */
    public static void workshopOwnerMayTakeAnothersRecord(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID workshop = scene.workshop().id();
        Player stranger = helper.makeMockPlayer(GameType.SURVIVAL);
        deposit(level, workshop, stranger.getUUID(), new ItemStack(Items.TORCH, 3));
        UUID record = recordOf(helper, level, workshop, stranger.getUUID());

        helper.assertTrue(DeliveryRecords.handOver(level, scene.owner(), record) == DeliveryRecords.Result.GIVEN_ALL,
                "The workshop's owner takes the record");
        helper.assertTrue(held(scene.owner(), Items.TORCH) == 3, "The owner has the torches");
        helper.succeed();
    }

    /**
     * A creative player with no room gets nothing, and the items stay in the record: the inventory's add would swallow them, so nothing is added.
     */
    public static void creativeHandOverNeverLoses(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID workshop = scene.workshop().id();
        Player creative = helper.makeMockPlayer(GameType.CREATIVE);
        fillWithStone(creative);
        deposit(level, workshop, creative.getUUID(), new ItemStack(Items.TORCH, 10));
        UUID record = recordOf(helper, level, workshop, creative.getUUID());

        helper.assertTrue(DeliveryRecords.handOver(level, creative, record) == DeliveryRecords.Result.NOTHING_FITS,
                "A full creative inventory takes nothing");
        helper.assertTrue(recordCount(level, record) == 10, "The items stay in the record");
        // 36 main slots and the offhand, each a full stack of stone
        helper.assertTrue(held(creative, Items.STONE) == 64 * 37, "The creative inventory is unchanged");
        helper.succeed();
    }

    /**
     * A creative player with a full main inventory and an empty offhand gets nothing, and no torch is lost. The offhand is no room for the inventory's
     * add, which fills only an offhand that already holds the item, and a creative add gives away what does not fit: a count that took the empty offhand
     * as room would hand the items over and lose them.
     */
    public static void creativeHandOverWithEmptyOffhandNeverLoses(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID workshop = scene.workshop().id();
        Player creative = helper.makeMockPlayer(GameType.CREATIVE);
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            creative.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
        }
        helper.assertTrue(creative.getInventory().getItem(Inventory.SLOT_OFFHAND).isEmpty(), "The offhand starts empty");
        deposit(level, workshop, creative.getUUID(), new ItemStack(Items.TORCH, 10));
        UUID record = recordOf(helper, level, workshop, creative.getUUID());

        helper.assertTrue(DeliveryRecords.handOver(level, creative, record) == DeliveryRecords.Result.NOTHING_FITS,
                "A full main inventory takes nothing, whatever the offhand");
        helper.assertTrue(recordCount(level, record) == 10, "The items stay in the record");
        helper.assertTrue(held(creative, Items.TORCH) == 0, "No torch is given, and none is swallowed");
        helper.assertTrue(held(creative, Items.STONE) == 64 * Inventory.INVENTORY_SIZE, "The creative inventory is unchanged");
        helper.succeed();
    }

    /**
     * A spectator is not given items: the record keeps them.
     */
    public static void spectatorIsUnavailable(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID workshop = scene.workshop().id();
        Player spectator = helper.makeMockPlayer(GameType.SPECTATOR);
        deposit(level, workshop, spectator.getUUID(), new ItemStack(Items.TORCH, 5));
        UUID record = recordOf(helper, level, workshop, spectator.getUUID());

        helper.assertTrue(DeliveryRecords.handOver(level, spectator, record) == DeliveryRecords.Result.UNAVAILABLE,
                "A spectator is not given items");
        helper.assertTrue(held(spectator, Items.TORCH) == 0 && recordCount(level, record) == 5, "The record keeps the items");
        helper.succeed();
    }

    /**
     * A record holds at most its stacks: the items beyond them are not taken, and are handed back to the caller.
     */
    public static void recordStacksAreBounded(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID workshop = scene.workshop().id();
        // A sword does not stack, so every item takes a stack of its own
        int left = deposit(level, workshop, scene.owner().getUUID(), new ItemStack(Items.DIAMOND_SWORD, 100));
        helper.assertTrue(left == 100 - DeliveryRecord.MAX_STACKS, "The items beyond the record's stacks are not taken");
        helper.assertTrue(recordCount(level, recordOf(helper, level, workshop, scene.owner().getUUID())) == DeliveryRecord.MAX_STACKS,
                "The record holds one sword per stack, up to its limit");
        helper.succeed();
    }

    /**
     * The save holds at most {@link Workshops#MAX_RECORDS} records: a new player gets none while the save is full, and their items stay where they are.
     */
    public static void recordsAreBoundedPerServer(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID workshop = scene.workshop().id();
        // The save is shared by the gametests: fill it up from whatever the others left, and take this test's records out again afterwards, so
        // the others find room
        List<UUID> players = new ArrayList<>();
        try {
            int room = Workshops.MAX_RECORDS - Workshops.of(level).records().size();
            for (int i = 0; i < room; i++) {
                UUID player = UUID.randomUUID();
                players.add(player);
                helper.assertTrue(deposit(level, workshop, player, new ItemStack(Items.TORCH, 1)) == 0,
                        "A record fits while the save has room");
            }
            helper.assertTrue(Workshops.of(level).records().size() == Workshops.MAX_RECORDS, "The save holds its records");
            helper.assertTrue(deposit(level, workshop, UUID.randomUUID(), new ItemStack(Items.TORCH, 1)) == 1,
                    "A new player gets no record while the save is full");
            helper.assertTrue(Workshops.of(level).records().size() == Workshops.MAX_RECORDS, "The save stays at its limit");
        } finally {
            for (UUID player : players) {
                Workshops.of(level).recordOf(workshop, player).ifPresent(record -> Workshops.of(level).removeRecord(record.id()));
            }
        }
        helper.succeed();
    }

    /**
     * A record is saved with its stacks, stage and player, and loads as it was.
     */
    public static void recordSavesAndLoads(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID workshop = scene.workshop().id();
        UUID order = UUID.randomUUID();
        DeliveryRecords.deposit(level, workshop, scene.owner().getUUID(), order, new ItemStack(Items.TORCH, 5));
        DeliveryRecords.deposit(level, workshop, scene.owner().getUUID(), order, new ItemStack(Items.DIAMOND_SWORD, 1));
        Codec<Workshops> codec = Workshops.CODEC;
        Workshops loaded = codec.parse(NbtOps.INSTANCE, codec.encodeStart(NbtOps.INSTANCE, Workshops.of(level)).getOrThrow()).getOrThrow();

        UUID owner = scene.owner().getUUID();
        DeliveryRecord saved = Workshops.of(level).recordOf(workshop, owner).orElseThrow();
        DeliveryRecord back = loaded.recordOf(workshop, owner).orElseThrow();
        helper.assertTrue(back.stage() == saved.stage(), "The stage loads: " + back.stage() + " vs " + saved.stage());
        helper.assertTrue(back.created() == saved.created(), "The time loads: " + back.created() + " vs " + saved.created());
        helper.assertTrue(back.courier().equals(saved.courier()), "The courier loads: " + back.courier() + " vs " + saved.courier());
        helper.assertTrue(back.equals(saved), "The record loads as it was saved");
        helper.assertTrue(back.count() == 6, "Its items are all there");
        helper.succeed();
    }
}
