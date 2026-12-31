// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveContents;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveSlateBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveVessel;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/**
 * Gametests of the archive slate's contents and the merged wall vessel: nine slots, exact inserts and extracts, component-exact kinds, one partial
 * stack per kind within a vessel and across the slates of one wall, overflow, drains, transactions, lenient loading, comparator and the merge.
 */
public final class ArchiveContentsGameTests {

    private ArchiveContentsGameTests() {
    }

    public static void slateHasNineSlots(GameTestHelper helper) {
        ArchiveContents contents = new ArchiveContents(ArchiveSlateBlockEntity.SLOTS);
        helper.assertTrue(contents.slots() == 9, "A slate has nine slots, it has " + contents.slots());
        helper.assertTrue(contents.insert(new ItemStack(Items.DIRT), 600) == 576, "A slate takes the 576 dirt that fit");
        helper.assertTrue(contents.used() == 576 && contents.freeSlots() == 0 && contents.usedSlots() == 9,
                "The slate is full, it holds " + contents.used() + " in " + contents.usedSlots() + " slots");
        helper.assertTrue(contents.insert(new ItemStack(Items.DIRT), 1) == 0, "A full slate takes nothing");
        helper.succeed();
    }

    public static void extractTakesExactlyWhatIsThere(GameTestHelper helper) {
        ArchiveContents contents = new ArchiveContents(9);
        contents.insert(new ItemStack(Items.STONE), 10);
        helper.assertTrue(contents.extract(new ItemStack(Items.STONE), 25) == 10, "Ten stone are there, ten come out");
        helper.assertTrue(contents.count(new ItemStack(Items.STONE)) == 0 && contents.used() == 0 && contents.usedSlots() == 0, "The slate is empty");
        helper.assertTrue(contents.extract(new ItemStack(Items.STONE), 1) == 0, "Nothing comes out of an empty slate");
        helper.succeed();
    }

    public static void kindsKeepTheirComponents(GameTestHelper helper) {
        ArchiveContents contents = new ArchiveContents(9);
        ItemStack named = new ItemStack(Items.IRON_SWORD);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Gate"));
        contents.insert(new ItemStack(Items.IRON_SWORD), 3);
        contents.insert(named, 2);
        helper.assertTrue(contents.count(new ItemStack(Items.IRON_SWORD)) == 3, "Three plain swords are counted apart");
        helper.assertTrue(contents.count(named) == 2, "Two named swords are counted apart");
        helper.assertTrue(contents.extract(new ItemStack(Items.IRON_SWORD), 5) == 3, "Taking plain swords leaves the named ones");
        helper.assertTrue(contents.count(named) == 2, "The named swords stay");
        helper.succeed();
    }

    public static void slotsUseStackSizesAndMergeWithinTheSlate(GameTestHelper helper) {
        ArchiveContents contents = new ArchiveContents(9);
        contents.insert(new ItemStack(Items.DIRT), 10);
        contents.insert(new ItemStack(Items.DIRT), 70);
        helper.assertTrue(contents.usedSlots() == 2 && contents.count(new ItemStack(Items.DIRT)) == 80,
                "A partial stack is filled before a new slot: used " + contents.usedSlots());
        contents.clear();
        helper.assertTrue(contents.insert(new ItemStack(Items.IRON_SWORD), 20) == 9, "Unstackable swords take one slot each, so 9 fit");
        contents.clear();
        contents.insert(new ItemStack(Items.DIRT), 64);
        contents.insert(new ItemStack(Items.DIRT), 64);
        contents.insert(new ItemStack(Items.DIRT), 1);
        helper.assertTrue(contents.usedSlots() == 3, "Two full stacks and one partial use three slots");
        contents.extract(new ItemStack(Items.DIRT), 10);
        helper.assertTrue(contents.usedSlots() == 2 && contents.count(new ItemStack(Items.DIRT)) == 119,
                "Extracting takes from the partial stack first, so no second partial opens: used " + contents.usedSlots());
        contents.insert(new ItemStack(Items.DIRT), 5);
        helper.assertTrue(contents.usedSlots() == 2, "A partial stack is filled instead of opening a new slot");
        helper.succeed();
    }

    public static void overfullSavedContentsAreKeptExtractableAndBlockInserts(GameTestHelper helper) {
        ArchiveContents contents = new ArchiveContents(2);
        List<ArchiveContents.Entry> saved = List.of(new ArchiveContents.Entry(new ItemStack(Items.IRON_SWORD), 5));
        int overflow = contents.load(saved);
        helper.assertTrue(overflow == 3, "Three swords overflow the two slots, got " + overflow);
        helper.assertTrue(contents.used() == 5 && contents.count(new ItemStack(Items.IRON_SWORD)) == 5, "No sword is lost on load");
        helper.assertTrue(contents.hasOverflow(), "The slate reports its overflow");
        helper.assertTrue(contents.insert(new ItemStack(Items.DIRT), 1) == 0, "A slate with overflow refuses inserts");
        helper.assertTrue(contents.extract(new ItemStack(Items.IRON_SWORD), 2) == 2, "Overflow stays extractable");
        helper.assertTrue(contents.extract(new ItemStack(Items.IRON_SWORD), 3) == 3 && !contents.hasOverflow(), "The rest fits into the slots");
        helper.succeed();
    }

    public static void drainsInFullStacks(GameTestHelper helper) {
        ArchiveContents contents = new ArchiveContents(9);
        contents.insert(new ItemStack(Items.DIRT), 100);
        contents.insert(new ItemStack(Items.COBBLESTONE), 10);
        List<ItemStack> drained = contents.drain();
        int dirt = 0;
        int cobble = 0;
        int dirtStacks = 0;
        for (ItemStack stack : drained) {
            helper.assertTrue(stack.getCount() <= stack.getMaxStackSize(), "A stack is at most its stack size: " + stack);
            if (stack.is(Items.DIRT)) {
                dirt += stack.getCount();
                dirtStacks++;
            } else if (stack.is(Items.COBBLESTONE)) {
                cobble += stack.getCount();
            }
        }
        helper.assertTrue(dirt == 100 && cobble == 10, "The drop holds every item once, dirt " + dirt + ", cobble " + cobble);
        helper.assertTrue(dirtStacks == 2, "Dirt drops in two stacks, a full one and a part, it drops " + dirtStacks);
        helper.assertTrue(contents.used() == 0 && contents.usedSlots() == 0, "The slate is empty after the drop");
        helper.succeed();
    }

    public static void transactionRollsBackUnlessCommitted(GameTestHelper helper) {
        ArchiveContents contents = new ArchiveContents(9);
        contents.insert(new ItemStack(Items.DIRT), 5);
        try (ArchiveContents.Transaction transaction = contents.begin()) {
            contents.insert(new ItemStack(Items.STONE), 7);
            contents.extract(new ItemStack(Items.DIRT), 2);
        }
        helper.assertTrue(contents.count(new ItemStack(Items.STONE)) == 0, "The uncommitted stone is taken back");
        helper.assertTrue(contents.count(new ItemStack(Items.DIRT)) == 5, "The uncommitted extract is put back");
        try (ArchiveContents.Transaction transaction = contents.begin()) {
            contents.insert(new ItemStack(Items.STONE), 7);
            transaction.commit();
        }
        helper.assertTrue(contents.count(new ItemStack(Items.STONE)) == 7, "The committed stone stays");
        helper.succeed();
    }

    public static void loadDropsOnlyTheBadEntries(GameTestHelper helper) {
        ListTag saved = new ListTag();
        saved.add(entry(Items.DIRT, 12));
        saved.add(entry("principiamagica:not_an_item", 3));
        saved.add(entry(Items.STONE, 0));
        saved.add(entry(Items.COBBLESTONE, 4));
        Codec<List<ArchiveContents.Entry>> codec = ArchiveContents.ENTRIES;
        List<ArchiveContents.Entry> loaded = codec.parse(NbtOps.INSTANCE, saved).result().orElseThrow();
        helper.assertTrue(loaded.size() == 2, "Two of the four entries load, it loaded " + loaded.size());
        helper.assertTrue(loaded.getFirst().count() == 12 && loaded.getFirst().item().is(Items.DIRT), "The valid dirt loads");
        helper.assertTrue(loaded.get(1).count() == 4 && loaded.get(1).item().is(Items.COBBLESTONE), "The valid cobble loads");
        helper.succeed();
    }

    public static void comparatorReadsTheShare(GameTestHelper helper) {
        helper.assertTrue(ArchiveContents.comparatorSignal(0, 9) == 0, "An empty wall reads 0");
        helper.assertTrue(ArchiveContents.comparatorSignal(1, 9) == 2, "One used slot reads 2");
        helper.assertTrue(ArchiveContents.comparatorSignal(5, 9) == 8, "Five of nine slots read 8");
        helper.assertTrue(ArchiveContents.comparatorSignal(9, 9) == 15, "A full wall reads 15");
        helper.succeed();
    }

    public static void vesselMergesPartialStacksAcrossSlates(GameTestHelper helper) {
        ArchiveSlateBlockEntity first = new ArchiveSlateBlockEntity(BlockPos.ZERO,
                BlockRegistry.ARCHIVE_SLATE.get().defaultBlockState());
        ArchiveSlateBlockEntity second = new ArchiveSlateBlockEntity(BlockPos.ZERO.east(),
                BlockRegistry.ARCHIVE_SLATE.get().defaultBlockState());
        ArchiveVessel vessel = new ArchiveVessel(List.of(first, second));
        // Fill eight slots of the first slate with cobble, leaving one empty slot there
        helper.assertTrue(vessel.insert(new ItemStack(Items.COBBLESTONE), 8 * 64) == 8 * 64, "The vessel takes eight stacks");
        helper.assertTrue(vessel.insert(new ItemStack(Items.DIRT), 100) == 100, "The vessel takes 100 dirt");
        helper.assertTrue(first.count(new ItemStack(Items.DIRT)) == 64 && second.count(new ItemStack(Items.DIRT)) == 36,
                "Dirt fills the last slot of the first slate and spills one partial stack into the second, got "
                        + first.count(new ItemStack(Items.DIRT)) + " and " + second.count(new ItemStack(Items.DIRT)));
        helper.assertTrue(vessel.usedSlots() == 10, "The vessel uses ten slots: nine in the first slate and one in the second");
        helper.assertTrue(first.partialCount(new ItemStack(Items.DIRT)) == 0
                        && second.partialCount(new ItemStack(Items.DIRT)) == 36,
                "There is only one partial dirt stack in the whole vessel");
        helper.assertTrue(vessel.extract(new ItemStack(Items.DIRT), 10) == 10 && vessel.count(new ItemStack(Items.DIRT)) == 90,
                "An extract takes from the partial stack first");
        helper.assertTrue(second.count(new ItemStack(Items.DIRT)) == 26 && first.count(new ItemStack(Items.DIRT)) == 64,
                "The partial stack in the second slate shrinks");
        helper.assertTrue(vessel.extract(new ItemStack(Items.DIRT), 40) == 40 && vessel.count(new ItemStack(Items.DIRT)) == 50,
                "A larger extract crosses the slates");
        helper.assertTrue(first.partialCount(new ItemStack(Items.DIRT)) == 50
                        && second.count(new ItemStack(Items.DIRT)) == 0,
                "After extracting across the slates one partial stack remains");
        helper.succeed();
    }

    private static CompoundTag entry(Item item, int count) {
        return entry(BuiltInRegistries.ITEM.getKey(item).toString(), count);
    }

    private static CompoundTag entry(String id, int count) {
        CompoundTag stack = new CompoundTag();
        stack.putString("id", id);
        stack.putInt("count", 1);
        CompoundTag tag = new CompoundTag();
        tag.put("item", stack);
        tag.putInt("count", count);
        return tag;
    }
}
