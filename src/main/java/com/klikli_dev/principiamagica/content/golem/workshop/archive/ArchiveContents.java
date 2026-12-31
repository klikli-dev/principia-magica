// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.archive;

import com.klikli_dev.principiamagica.content.golem.LenientLists;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The items of one archive slate: real slots, each holding a stack of one exact kind up to the item's normal maximum stack size. A kind
 * is an item with its components, so a plain iron sword and a named one are two kinds. Within one slate a kind merges into its partial
 * stack first and extracts from its partial stack first, so there is at most one partial stack per kind.
 * <p>
 * The saved form stores one count per kind, not per slot. Loading fills the slots in order; if the saved counts no longer fit the slots
 * (for example because a mod changed an item's maximum stack size), the remainder is kept as overflow so no item is lost. Overflow stays
 * extractable, and while any overflow remains the slate refuses inserts until the items fit into its slots again.
 * <p>
 * The results of the operations are exact: an insert says how many it took, an extract how many it gave, and nothing is lost on the way.
 * A {@link Transaction} puts the contents back unless it is committed.
 * <p>
 * The saved form is a list of {@link Entry} that loads leniently: an entry that does not load is dropped alone, see {@link LenientLists}.
 */
public final class ArchiveContents {

    /**
     * One kind of item in a slate: the item with one item of the kind, and the count of the kind.
     *
     * @param item  the item, with a count of one, and its components
     * @param count how many items of the kind the slate holds, one or more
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
     * The saved entries of a slate, each read on its own: an entry that does not load, or that {@link Entry#refusal} refuses, is dropped alone.
     */
    public static final Codec<List<Entry>> ENTRIES = LenientLists.of(Entry.CODEC, "archive entry", Entry::refusal);

    private final int slots;
    private final List<ItemStack> stacks;
    private final List<Entry> overflow = new ArrayList<>();
    private int used;

    /**
     * @param slots the number of slots the slate has
     */
    public ArchiveContents(int slots) {
        this.slots = slots;
        this.stacks = new ArrayList<>(slots);
        for (int index = 0; index < slots; index++) {
            this.stacks.add(ItemStack.EMPTY);
        }
    }

    /**
     * @return the number of slots the slate has
     */
    public int slots() {
        return this.slots;
    }

    /**
     * @return how many slots hold items
     */
    public int usedSlots() {
        int usedSlots = 0;
        for (ItemStack stack : this.stacks) {
            if (!stack.isEmpty()) {
                usedSlots++;
            }
        }
        return usedSlots;
    }

    /**
     * @return whether the slot at the index holds items
     */
    public boolean slotUsed(int index) {
        return index >= 0 && index < this.stacks.size() && !this.stacks.get(index).isEmpty();
    }

    /**
     * @return how many slots are empty
     */
    public int freeSlots() {
        return this.slots - this.usedSlots();
    }

    /**
     * @return the number of items the slate holds, over all slots and any overflow
     */
    public int used() {
        return this.used;
    }

    /**
     * @return whether saved contents exceed the slots and are kept as extractable overflow
     */
    public boolean hasOverflow() {
        return !this.overflow.isEmpty();
    }

    /**
     * @return the kinds the slate holds, each once, in the order they were first put in
     */
    public List<Entry> entries() {
        List<Entry> entries = new ArrayList<>();
        for (ItemStack stack : this.stacks) {
            if (!stack.isEmpty()) {
                addEntry(entries, stack, stack.getCount());
            }
        }
        for (Entry entry : this.overflow) {
            addEntry(entries, entry.item(), entry.count());
        }
        return List.copyOf(entries);
    }

    private static void addEntry(List<Entry> entries, ItemStack item, int count) {
        for (int index = 0; index < entries.size(); index++) {
            Entry existing = entries.get(index);
            if (ItemStack.isSameItemSameComponents(existing.item(), item)) {
                entries.set(index, new Entry(existing.item(), existing.count() + count));
                return;
            }
        }
        entries.add(new Entry(item.copyWithCount(1), count));
    }

    /**
     * @return how many items of the stack's kind the slate holds: the item and its components, the stack's own count is not looked at
     */
    public int count(ItemStack like) {
        if (like.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (ItemStack stack : this.stacks) {
            if (!stack.isEmpty() && ItemStack.isSameItemSameComponents(stack, like)) {
                count += stack.getCount();
            }
        }
        for (Entry entry : this.overflow) {
            if (ItemStack.isSameItemSameComponents(entry.item(), like)) {
                count += entry.count();
            }
        }
        return count;
    }

    /**
     * @return how many of the stack's kind the slate could still take right now, counting partial stacks of the kind and free slots, and
     * zero while overflow refuses inserts or the stack is empty
     */
    public int room(ItemStack stack) {
        if (stack.isEmpty() || this.hasOverflow()) {
            return 0;
        }
        int max = maxStackSize(stack);
        long room = 0;
        for (ItemStack slot : this.stacks) {
            if (slot.isEmpty()) {
                room += max;
            } else if (ItemStack.isSameItemSameComponents(slot, stack)) {
                room += Math.max(0, max - slot.getCount());
            }
        }
        return (int) Math.min(Integer.MAX_VALUE, room);
    }

    /**
     * @return how many items of the stack's kind lie in partial stacks of this slate, zero for unstackable kinds and while empty
     */
    int partialCount(ItemStack like) {
        if (like.isEmpty()) {
            return 0;
        }
        int max = maxStackSize(like);
        int count = 0;
        for (ItemStack stack : this.stacks) {
            if (!stack.isEmpty() && stack.getCount() < max && ItemStack.isSameItemSameComponents(stack, like)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    /**
     * @return how many items of the stack's kind fit into its partial stacks in this slate
     */
    int partialRoom(ItemStack like) {
        if (like.isEmpty() || this.hasOverflow()) {
            return 0;
        }
        int max = maxStackSize(like);
        int room = 0;
        for (ItemStack stack : this.stacks) {
            if (!stack.isEmpty() && stack.getCount() < max && ItemStack.isSameItemSameComponents(stack, like)) {
                room += max - stack.getCount();
            }
        }
        return room;
    }

    /**
     * @return how many slots are empty
     */
    int emptySlots() {
        int empty = 0;
        for (ItemStack stack : this.stacks) {
            if (stack.isEmpty()) {
                empty++;
            }
        }
        return empty;
    }

    /**
     * Puts items of a kind into the slate, as many as fit, up to the amount. A partial stack of the same kind is filled first, then
     * empty slots receive full stacks. While overflow remains, inserts are refused.
     *
     * @param stack  the items; the kind is their item and components, the count is not used
     * @param amount how many to put in at most
     * @return how many went in: nothing for an empty stack, an amount of zero or less, a slate with overflow, or a full slate
     */
    public int insert(ItemStack stack, int amount) {
        if (stack.isEmpty() || amount <= 0 || this.hasOverflow()) {
            return 0;
        }
        return this.insertIntoSlots(stack, amount);
    }

    private int insertIntoSlots(ItemStack stack, int amount) {
        if (stack.isEmpty() || amount <= 0) {
            return 0;
        }
        int max = maxStackSize(stack);
        int remaining = amount;

        for (int index = 0; index < this.stacks.size() && remaining > 0; index++) {
            ItemStack slot = this.stacks.get(index);
            if (!slot.isEmpty() && ItemStack.isSameItemSameComponents(slot, stack)) {
                int room = max - slot.getCount();
                if (room > 0) {
                    int moved = Math.min(remaining, room);
                    slot.grow(moved);
                    remaining -= moved;
                }
            }
        }
        for (int index = 0; index < this.stacks.size() && remaining > 0; index++) {
            if (this.stacks.get(index).isEmpty()) {
                int moved = Math.min(remaining, max);
                this.stacks.set(index, stack.copyWithCount(moved));
                remaining -= moved;
            }
        }
        int accepted = amount - remaining;
        this.used += accepted;
        return accepted;
    }

    private static int maxStackSize(ItemStack stack) {
        return Math.max(1, stack.getMaxStackSize());
    }

    /**
     * Takes items of a kind out of the slate, as many as there are, up to the amount. The partial stack of the kind is taken first,
     * then full stacks, so at most one partial stack remains. Overflow is extractable too, and after an extract the slots are refilled
     * from the overflow where it fits.
     *
     * @param like   the kind to take; the count of the stack is not used
     * @param amount how many to take at most
     * @return how many were taken: nothing if the slate holds none of the kind, or the amount is zero or less
     */
    public int extract(ItemStack like, int amount) {
        if (like.isEmpty() || amount <= 0) {
            return 0;
        }
        int remaining = amount;
        int taken = 0;
        int max = maxStackSize(like);
        // Take from partial stacks first so an extract never leaves two partial stacks of the same kind
        for (int index = 0; index < this.stacks.size() && remaining > 0; index++) {
            ItemStack slot = this.stacks.get(index);
            if (!slot.isEmpty() && slot.getCount() < max && ItemStack.isSameItemSameComponents(slot, like)) {
                int move = Math.min(remaining, slot.getCount());
                slot.shrink(move);
                if (slot.isEmpty()) {
                    this.stacks.set(index, ItemStack.EMPTY);
                }
                remaining -= move;
                taken += move;
            }
        }
        for (int index = 0; index < this.stacks.size() && remaining > 0; index++) {
            ItemStack slot = this.stacks.get(index);
            if (!slot.isEmpty() && ItemStack.isSameItemSameComponents(slot, like)) {
                int move = Math.min(remaining, slot.getCount());
                slot.shrink(move);
                if (slot.isEmpty()) {
                    this.stacks.set(index, ItemStack.EMPTY);
                }
                remaining -= move;
                taken += move;
            }
        }
        for (int index = 0; index < this.overflow.size() && remaining > 0; index++) {
            Entry entry = this.overflow.get(index);
            if (ItemStack.isSameItemSameComponents(entry.item(), like)) {
                int move = Math.min(remaining, entry.count());
                remaining -= move;
                taken += move;
                if (move == entry.count()) {
                    this.overflow.remove(index);
                    index--;
                } else {
                    this.overflow.set(index, new Entry(entry.item(), entry.count() - move));
                }
            }
        }
        this.used -= taken;
        this.normalize();
        return taken;
    }

    /**
     * Moves overflow items into slots where they fit, merging a kind into its partial stack before opening a new slot.
     */
    private void normalize() {
        if (this.overflow.isEmpty()) {
            return;
        }
        for (int index = 0; index < this.stacks.size() && !this.overflow.isEmpty(); index++) {
            ItemStack slot = this.stacks.get(index);
            if (slot.isEmpty()) {
                continue;
            }
            int room = maxStackSize(slot) - slot.getCount();
            if (room <= 0) {
                continue;
            }
            for (int overflowIndex = 0; overflowIndex < this.overflow.size() && room > 0; overflowIndex++) {
                Entry entry = this.overflow.get(overflowIndex);
                if (!ItemStack.isSameItemSameComponents(entry.item(), slot)) {
                    continue;
                }
                int move = Math.min(room, entry.count());
                slot.grow(move);
                room -= move;
                if (move == entry.count()) {
                    this.overflow.remove(overflowIndex);
                    overflowIndex--;
                } else {
                    this.overflow.set(overflowIndex, new Entry(entry.item(), entry.count() - move));
                }
            }
        }
        for (int index = 0; index < this.stacks.size() && !this.overflow.isEmpty(); index++) {
            if (!this.stacks.get(index).isEmpty()) {
                continue;
            }
            Entry entry = this.overflow.getFirst();
            int move = Math.min(maxStackSize(entry.item()), entry.count());
            this.stacks.set(index, entry.item().copyWithCount(move));
            if (move == entry.count()) {
                this.overflow.removeFirst();
            } else {
                this.overflow.set(0, new Entry(entry.item(), entry.count() - move));
            }
        }
    }

    /**
     * Empties the slate and gives its items as stacks: each kind in full stacks of its stack size, the last one partly filled. The stacks
     * hold every item of the slate, once, including any overflow.
     *
     * @return the stacks, in the order of the kinds
     */
    public List<ItemStack> drain() {
        List<ItemStack> stacks = new ArrayList<>();
        for (Entry entry : this.entries()) {
            int remaining = entry.count();
            int max = maxStackSize(entry.item());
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
     * Empties the slate, without giving the items anywhere.
     */
    public void clear() {
        for (int index = 0; index < this.stacks.size(); index++) {
            this.stacks.set(index, ItemStack.EMPTY);
        }
        this.overflow.clear();
        this.used = 0;
    }

    /**
     * Puts the saved entries into the slate, in order. All items are kept: what does not fit into its slots becomes overflow, extractable
     * and refusing inserts until it fits.
     *
     * @return how many items of the entries lie in overflow after loading; they are kept, not dropped
     */
    public int load(List<Entry> saved) {
        this.clear();
        for (Entry entry : saved) {
            int accepted = this.insertIntoSlots(entry.item(), entry.count());
            int rest = entry.count() - accepted;
            if (rest > 0) {
                this.addOverflow(entry.item(), rest);
            }
        }
        int overflowCount = 0;
        for (Entry entry : this.overflow) {
            overflowCount += entry.count();
        }
        return overflowCount;
    }

    private void addOverflow(ItemStack item, int count) {
        for (int index = 0; index < this.overflow.size(); index++) {
            Entry existing = this.overflow.get(index);
            if (ItemStack.isSameItemSameComponents(existing.item(), item)) {
                this.overflow.set(index, new Entry(existing.item(), existing.count() + count));
                this.used += count;
                return;
            }
        }
        this.overflow.add(new Entry(item.copyWithCount(1), count));
        this.used += count;
    }

    /**
     * Starts a transaction over the contents. The changes made through the contents are kept if the transaction is committed, and taken
     * back when it is closed without a commit.
     */
    public Transaction begin() {
        return new Transaction(this);
    }

    /**
     * The redstone signal of a wall's index, read by its slot usage: 0 when empty, 15 when every slot is used, and in between by its
     * share of the slots.
     *
     * @param usedSlots the slots the slates hold items in
     * @param slots     the slots the slates have together
     * @return the signal, from 0 to 15
     */
    public static int comparatorSignal(int usedSlots, int slots) {
        if (usedSlots <= 0 || slots <= 0) {
            return 0;
        }
        return 1 + Math.min(14, usedSlots * 14 / slots);
    }

    /**
     * A transaction over the contents of a slate, see {@link #begin()}. Committing keeps the changes. Closing without a commit puts back
     * the contents as they were when the transaction began, so nothing changed inside it stays.
     */
    public static final class Transaction implements AutoCloseable {

        private final ArchiveContents contents;
        private final List<ItemStack> beforeStacks;
        private final List<Entry> beforeOverflow;
        private final int beforeUsed;
        private boolean committed;

        private Transaction(ArchiveContents contents) {
            this.contents = contents;
            this.beforeStacks = new ArrayList<>(contents.stacks.size());
            for (ItemStack stack : contents.stacks) {
                this.beforeStacks.add(stack.copy());
            }
            this.beforeOverflow = new ArrayList<>(contents.overflow);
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
                this.contents.stacks.clear();
                for (ItemStack stack : this.beforeStacks) {
                    this.contents.stacks.add(stack.copy());
                }
                this.contents.overflow.clear();
                this.contents.overflow.addAll(this.beforeOverflow);
                this.contents.used = this.beforeUsed;
            }
        }
    }
}
