// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.silo.SiloContents;
import com.klikli_dev.principiamagica.content.golem.workshop.silo.SiloTier;
import com.mojang.serialization.Codec;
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
 * Gametests of the silo's contents, without a block: the capacity of each tier, the exact counts of inserts and extracts, the kinds with their
 * components, the stacks a break drops, the transaction, the saved form that drops only the entries that do not load, and the fill step and
 * comparator signal.
 */
public final class SiloContentsGameTests {

    private SiloContentsGameTests() {
    }

    /**
     * Clay holds 256 items, pitch-lined 1,024 and glazed 4,096.
     */
    public static void siloTiersHaveTheirCapacity(GameTestHelper helper) {
        helper.assertTrue(SiloTier.CLAY.capacity() == 256, "Clay holds 256, it holds " + SiloTier.CLAY.capacity());
        helper.assertTrue(SiloTier.PITCH_LINED.capacity() == 1024, "Pitch-lined holds 1,024, it holds " + SiloTier.PITCH_LINED.capacity());
        helper.assertTrue(SiloTier.GLAZED.capacity() == 4096, "Glazed holds 4,096, it holds " + SiloTier.GLAZED.capacity());
        helper.succeed();
    }

    /**
     * An insert takes what fits and says how much it took: a clay silo takes 256 dirt of 300, and then nothing more.
     */
    public static void siloInsertIsBoundedByItsCapacity(GameTestHelper helper) {
        SiloContents contents = new SiloContents(256);
        helper.assertTrue(contents.insert(new ItemStack(Items.DIRT), 300) == 256, "The silo takes the 256 that fit");
        helper.assertTrue(contents.used() == 256 && contents.free() == 0, "The silo is full, it holds " + contents.used());
        helper.assertTrue(contents.insert(new ItemStack(Items.DIRT), 1) == 0, "A full silo takes nothing");
        helper.assertTrue(contents.count(new ItemStack(Items.DIRT)) == 256, "The silo counts 256 dirt");
        helper.succeed();
    }

    /**
     * An extract takes exactly what is there, up to the amount asked, and says how much it took. Nothing is lost on the way.
     */
    public static void siloExtractTakesExactlyWhatIsThere(GameTestHelper helper) {
        SiloContents contents = new SiloContents(256);
        contents.insert(new ItemStack(Items.STONE), 10);
        helper.assertTrue(contents.extract(new ItemStack(Items.STONE), 25) == 10, "Ten stone are there, ten come out");
        helper.assertTrue(contents.count(new ItemStack(Items.STONE)) == 0 && contents.used() == 0, "The silo is empty");
        helper.assertTrue(contents.extract(new ItemStack(Items.STONE), 1) == 0, "Nothing comes out of an empty silo");
        helper.succeed();
    }

    /**
     * A kind is its item and its components: a plain iron sword and a named one are two kinds, counted apart, and taking one leaves the other.
     */
    public static void siloKindsKeepTheirComponents(GameTestHelper helper) {
        SiloContents contents = new SiloContents(256);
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

    /**
     * A drop gives the contents in full stacks of each item's stack size, and empties the silo. The stacks add up to what was in it, exactly.
     */
    public static void siloDrainsInFullStacks(GameTestHelper helper) {
        SiloContents contents = new SiloContents(256);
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
        helper.assertTrue(contents.used() == 0, "The silo is empty after the drop");
        helper.succeed();
    }

    /**
     * A transaction that is closed without a commit puts the contents back as they were. A committed one keeps its changes.
     */
    public static void siloTransactionRollsBackUnlessCommitted(GameTestHelper helper) {
        SiloContents contents = new SiloContents(256);
        contents.insert(new ItemStack(Items.DIRT), 5);
        try (SiloContents.Transaction transaction = contents.begin()) {
            contents.insert(new ItemStack(Items.STONE), 7);
            contents.extract(new ItemStack(Items.DIRT), 2);
        }
        helper.assertTrue(contents.count(new ItemStack(Items.STONE)) == 0, "The uncommitted stone is taken back");
        helper.assertTrue(contents.count(new ItemStack(Items.DIRT)) == 5, "The uncommitted extract is put back");

        try (SiloContents.Transaction transaction = contents.begin()) {
            contents.insert(new ItemStack(Items.STONE), 7);
            transaction.commit();
        }
        helper.assertTrue(contents.count(new ItemStack(Items.STONE)) == 7, "The committed stone stays");
        helper.succeed();
    }

    /**
     * The saved form drops only the entries that do not load: an unknown item, an empty count and a valid entry next to them. The valid ones load.
     */
    public static void siloLoadDropsOnlyTheBadEntries(GameTestHelper helper) {
        ListTag saved = new ListTag();
        saved.add(entry(Items.DIRT, 12));
        saved.add(entry("principiamagica:not_an_item", 3));
        saved.add(entry(Items.STONE, 0));
        saved.add(entry(Items.COBBLESTONE, 4));

        Codec<List<SiloContents.Entry>> codec = SiloContents.ENTRIES;
        List<SiloContents.Entry> loaded = codec.parse(NbtOps.INSTANCE, saved).result().orElseThrow();
        helper.assertTrue(loaded.size() == 2, "Two of the four entries load, it loaded " + loaded.size());
        helper.assertTrue(loaded.get(0).count() == 12 && loaded.get(0).item().is(Items.DIRT), "The valid dirt loads");
        helper.assertTrue(loaded.get(1).count() == 4 && loaded.get(1).item().is(Items.COBBLESTONE), "The valid cobble loads");
        helper.succeed();
    }

    /**
     * The fill step shows the silo in steps: empty is step 0, full is step 4, and the steps between are 1 to 3, with one item already visible.
     */
    public static void siloFillStepShowsTheSteps(GameTestHelper helper) {
        helper.assertTrue(SiloContents.fillStep(0, 256) == 0, "An empty silo is step 0");
        helper.assertTrue(SiloContents.fillStep(1, 256) == 1, "One item is already step 1");
        helper.assertTrue(SiloContents.fillStep(85, 256) == 1 && SiloContents.fillStep(86, 256) == 2, "Step 2 starts after a third");
        helper.assertTrue(SiloContents.fillStep(171, 256) == 3 && SiloContents.fillStep(255, 256) == 3, "Step 3 holds up to the last item");
        helper.assertTrue(SiloContents.fillStep(256, 256) == 4, "A full silo is step 4");
        helper.succeed();
    }

    /**
     * The comparator reads the silo the way a container reads: nothing when empty, fifteen when full, and in between by the share of the space.
     */
    public static void siloComparatorReadsTheShare(GameTestHelper helper) {
        helper.assertTrue(SiloContents.comparatorSignal(0, 256) == 0, "An empty silo reads 0");
        helper.assertTrue(SiloContents.comparatorSignal(1, 256) == 1, "One item reads 1");
        helper.assertTrue(SiloContents.comparatorSignal(128, 256) == 8, "Half the silo reads 8, it reads " + SiloContents.comparatorSignal(128, 256));
        helper.assertTrue(SiloContents.comparatorSignal(256, 256) == 15, "A full silo reads 15");
        helper.succeed();
    }

    /**
     * A saved entry: the item as its id and a count of one, and the count of the kind beside it.
     */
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
