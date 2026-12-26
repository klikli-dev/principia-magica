// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.silo;

import com.klikli_dev.principiamagica.content.golem.LenientLists;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The items of a silo: kinds of item, each with its components, and how many of each. A kind is an item with its components, so a plain iron sword
 * and a named one are two kinds. The items of all kinds together never exceed the capacity, and every kind holds at least one item, so the number
 * of kinds is bounded by the capacity too.
 * <p>
 * The results of the operations are exact: an insert says how many it took, an extract how many it gave, and nothing is lost on the way. A
 * {@link Transaction} puts the contents back unless it is committed, so golem storage code that works in transactions can never lose items.
 * <p>
 * The saved form is a list of {@link Entry} that loads leniently: an entry that does not load is dropped alone, see {@link LenientLists}.
 */
public final class SiloContents {

    /**
     * One kind of item in a silo: the item with one item of the kind, and the count of the kind.
     *
     * @param item  the item, with a count of one, and its components
     * @param count how many items of the kind the silo holds, one or more
     */
    public record Entry(ItemStack item, int count) {

        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ItemStack.CODEC.fieldOf("item").forGetter(Entry::item),
                Codec.INT.fieldOf("count").forGetter(Entry::count)
        ).apply(instance, Entry::new));

        /**
         * @return why the entry is refused when it loads, or empty if it is kept: an empty item, or a count below one, is refused
         */
        public static Optional<String> refusal(Entry entry) {
            if (entry.item().isEmpty()) {
                return Optional.of("the entry has no item");
            }
            if (entry.count() < 1) {
                return Optional.of("the entry holds " + entry.count() + " items");
            }
            return Optional.empty();
        }
    }

    /**
     * The saved entries of a silo, each read on its own: an entry that does not load, or that {@link Entry#refusal} refuses, is dropped alone.
     */
    public static final Codec<List<Entry>> ENTRIES = LenientLists.of(Entry.CODEC, "silo entry", Entry::refusal);

    private final int capacity;
    private final List<Entry> entries = new ArrayList<>();
    private int used;

    /**
     * @param capacity the number of items the silo holds, see {@link SiloTier#capacity()}
     */
    public SiloContents(int capacity) {
        this.capacity = capacity;
    }

    /**
     * @return the number of items the silo holds in all
     */
    public int capacity() {
        return this.capacity;
    }

    /**
     * @return the number of items the silo holds, over all kinds
     */
    public int used() {
        return this.used;
    }

    /**
     * @return the number of items that still fit
     */
    public int free() {
        return this.capacity - this.used;
    }

    /**
     * @return the kinds the silo holds, each once, in the order they were first put in
     */
    public List<Entry> entries() {
        return List.copyOf(this.entries);
    }

    /**
     * @return how many items of the stack's kind the silo holds: the item and its components, the stack's own count is not looked at
     */
    public int count(ItemStack like) {
        int index = indexOf(like);
        return index < 0 ? 0 : this.entries.get(index).count();
    }

    /**
     * Puts items of a kind into the silo, as many as fit, up to the amount.
     *
     * @param stack  the items; the kind is their item and components, the count is not used
     * @param amount how many to put in at most
     * @return how many went in: nothing for an empty stack, an amount of zero or less, or a full silo
     */
    public int insert(ItemStack stack, int amount) {
        if (stack.isEmpty() || amount <= 0) {
            return 0;
        }

        int accepted = Math.min(amount, this.free());
        if (accepted == 0) {
            return 0;
        }

        int index = indexOf(stack);
        if (index < 0) {
            this.entries.add(new Entry(stack.copyWithCount(1), accepted));
        } else {
            Entry entry = this.entries.get(index);
            this.entries.set(index, new Entry(entry.item(), entry.count() + accepted));
        }
        this.used += accepted;
        return accepted;
    }

    /**
     * Takes items of a kind out of the silo, as many as there are, up to the amount.
     *
     * @param like   the kind to take; the count of the stack is not used
     * @param amount how many to take at most
     * @return how many were taken: nothing if the silo holds none of the kind, or the amount is zero or less
     */
    public int extract(ItemStack like, int amount) {
        int index = indexOf(like);
        if (index < 0 || amount <= 0) {
            return 0;
        }

        Entry entry = this.entries.get(index);
        int taken = Math.min(amount, entry.count());
        if (taken == entry.count()) {
            this.entries.remove(index);
        } else {
            this.entries.set(index, new Entry(entry.item(), entry.count() - taken));
        }
        this.used -= taken;
        return taken;
    }

    /**
     * Empties the silo and gives its items as stacks: each kind in full stacks of its stack size, the last one partly filled. The stacks hold every
     * item of the silo, once.
     *
     * @return the stacks, in the order of the kinds
     */
    public List<ItemStack> drain() {
        List<ItemStack> stacks = new ArrayList<>();
        for (Entry entry : this.entries) {
            int remaining = entry.count();
            int max = Math.max(1, entry.item().getMaxStackSize());
            while (remaining > 0) {
                int size = Math.min(max, remaining);
                stacks.add(entry.item().copyWithCount(size));
                remaining -= size;
            }
        }
        this.clear();
        return stacks;
    }

    /**
     * Empties the silo, without giving the items anywhere.
     */
    public void clear() {
        this.entries.clear();
        this.used = 0;
    }

    /**
     * Puts the saved entries into the silo, in order. An entry that does not fit is cut to what fits, and the number of items that did not fit is
     * returned, so a loaded silo never holds more than its capacity.
     *
     * @return the number of items of the entries that did not fit
     */
    public int load(List<Entry> saved) {
        int overflow = 0;
        for (Entry entry : saved) {
            int accepted = this.insert(entry.item(), entry.count());
            overflow += entry.count() - accepted;
        }
        return overflow;
    }

    /**
     * Starts a transaction over the contents. The changes made through the contents are kept if the transaction is committed, and taken back when
     * it is closed without a commit.
     *
     * @return the transaction, to be closed, see {@link Transaction}
     */
    public Transaction begin() {
        return new Transaction(this);
    }

    /**
     * @return the index of the kind of the stack in {@link #entries}, or -1 if the silo holds none of it
     */
    private int indexOf(ItemStack like) {
        if (like.isEmpty()) {
            return -1;
        }
        for (int index = 0; index < this.entries.size(); index++) {
            if (ItemStack.isSameItemSameComponents(this.entries.get(index).item(), like)) {
                return index;
            }
        }
        return -1;
    }

    /**
     * The fill step of a silo for its model: 0 when empty, 4 when full, and 1 to 3 in between, so that a single item is already visible. The steps
     * split the space in thirds.
     *
     * @param used     the items the silo holds
     * @param capacity the items the silo holds when full
     * @return the step, from 0 to 4
     */
    public static int fillStep(int used, int capacity) {
        if (used <= 0) {
            return 0;
        }
        if (used >= capacity) {
            return 4;
        }
        return 1 + Math.min(2, used * 3 / capacity);
    }

    /**
     * The redstone signal of a silo, read as a container reads: 0 when empty, 15 when full, and in between by its share of the space.
     *
     * @param used     the items the silo holds
     * @param capacity the items the silo holds when full
     * @return the signal, from 0 to 15
     */
    public static int comparatorSignal(int used, int capacity) {
        if (used <= 0) {
            return 0;
        }
        return 1 + Math.min(14, used * 14 / capacity);
    }

    /**
     * A transaction over the contents of a silo, see {@link #begin()}. Committing keeps the changes. Closing without a commit puts back the contents
     * as they were when the transaction began, so nothing changed inside it stays.
     */
    public static final class Transaction implements AutoCloseable {

        private final SiloContents contents;
        private final List<Entry> before;
        private final int beforeUsed;
        private boolean committed;

        private Transaction(SiloContents contents) {
            this.contents = contents;
            this.before = List.copyOf(contents.entries);
            this.beforeUsed = contents.used;
        }

        /**
         * Keeps the changes made since the transaction began.
         */
        public void commit() {
            this.committed = true;
        }

        @Override
        public void close() {
            if (!this.committed) {
                this.contents.entries.clear();
                this.contents.entries.addAll(this.before);
                this.contents.used = this.beforeUsed;
            }
        }
    }
}
