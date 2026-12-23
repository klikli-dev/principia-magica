// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * The golem's crafting pouch: nine slots, separate from the carry. It holds the ingredients the golem gathers, the results it crafts and the
 * remainders of the crafts (e.g. buckets). Nothing in it is ever dropped or duplicated: it goes back to storage, to the container that asked for
 * the results, or with the golem when it dies.
 */
public final class CraftPouch {

    public static final int SIZE = 9;

    private static final Codec<List<ItemStack>> SLOTS_CODEC = ItemStack.OPTIONAL_CODEC.listOf().comapFlatMap(
            stacks -> stacks.size() == SIZE ? DataResult.success(stacks) : DataResult.error(() -> "A crafting pouch holds " + SIZE + " slots"),
            stacks -> stacks);

    /**
     * The pouch as saved. A pouch that does not decode is not an error: callers default to an empty pouch.
     */
    public static final Codec<CraftPouch> CODEC = SLOTS_CODEC.xmap(CraftPouch::new, CraftPouch::stacks);

    public static final StreamCodec<RegistryFriendlyByteBuf, CraftPouch> STREAM_CODEC = ItemStack.OPTIONAL_STREAM_CODEC
            .apply(ByteBufCodecs.list(SIZE)).map(CraftPouch::new, CraftPouch::stacks);

    private final List<ItemStack> slots;

    public CraftPouch() {
        this(List.of());
    }

    private CraftPouch(List<ItemStack> stacks) {
        this.slots = new ArrayList<>(SIZE);
        for (int index = 0; index < SIZE; index++) {
            ItemStack stack = index < stacks.size() ? stacks.get(index) : ItemStack.EMPTY;
            this.slots.add(stack.isEmpty() ? ItemStack.EMPTY : stack.copy());
        }
    }

    /**
     * @return a snapshot of the slots, copied
     */
    public List<ItemStack> stacks() {
        List<ItemStack> copy = new ArrayList<>(SIZE);
        this.slots.forEach(stack -> copy.add(stack.copy()));
        return copy;
    }

    /**
     * @return a copy of the pouch, for snapshots that must not change with the pouch
     */
    public CraftPouch copy() {
        return new CraftPouch(this.stacks());
    }

    /**
     * Replaces every slot with a copy of the other pouch's slots.
     */
    public void replaceWith(CraftPouch other) {
        List<ItemStack> copy = other.stacks();
        for (int index = 0; index < SIZE; index++) {
            this.slots.set(index, copy.get(index));
        }
    }

    /**
     * Empties every slot.
     */
    public void clear() {
        this.slots.replaceAll(stack -> ItemStack.EMPTY);
    }

    public ItemStack get(int index) {
        return this.slots.get(index);
    }

    public void set(int index, ItemStack stack) {
        this.slots.set(index, stack.isEmpty() ? ItemStack.EMPTY : stack.copy());
    }

    public boolean isEmpty() {
        return this.slots.stream().allMatch(ItemStack::isEmpty);
    }

    /**
     * @return true if every slot holds a stack, so nothing new fits unless it merges
     */
    public boolean isFull() {
        return this.slots.stream().noneMatch(ItemStack::isEmpty);
    }

    /**
     * @return how many items of the pouch match the predicate, over all slots
     */
    public int count(Predicate<ItemStack> matches) {
        int count = 0;
        for (ItemStack stack : this.slots) {
            if (!stack.isEmpty() && matches.test(stack)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    /**
     * @return how many of the stack fit into the pouch: room in equal stacks and in empty slots
     */
    public int room(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }

        int room = 0;
        for (ItemStack slot : this.slots) {
            if (slot.isEmpty()) {
                room += stack.getMaxStackSize();
            } else if (ItemStack.isSameItemSameComponents(slot, stack)) {
                room += slot.getMaxStackSize() - slot.getCount();
            }
        }
        return room;
    }

    /**
     * Puts as much of the stack into the pouch as fits, first into equal stacks, then into empty slots. The stack itself is not changed.
     *
     * @return how many items went into the pouch
     */
    public int insert(ItemStack stack) {
        int remaining = stack.getCount();
        for (int index = 0; index < SIZE && remaining > 0; index++) {
            ItemStack slot = this.slots.get(index);
            if (!slot.isEmpty() && ItemStack.isSameItemSameComponents(slot, stack)) {
                int amount = Math.min(remaining, slot.getMaxStackSize() - slot.getCount());
                if (amount > 0) {
                    slot.grow(amount);
                    remaining -= amount;
                }
            }
        }

        for (int index = 0; index < SIZE && remaining > 0; index++) {
            if (this.slots.get(index).isEmpty()) {
                int amount = Math.min(remaining, stack.getMaxStackSize());
                this.slots.set(index, stack.copyWithCount(amount));
                remaining -= amount;
            }
        }

        return stack.getCount() - remaining;
    }

    /**
     * Takes one item out of the first slot whose stack matches, preferring the slot that matches first. The taken item is a copy of one item.
     *
     * @return the item taken, or empty if no slot matches
     */
    public ItemStack takeOne(Predicate<ItemStack> matches) {
        for (int index = 0; index < SIZE; index++) {
            ItemStack slot = this.slots.get(index);
            if (!slot.isEmpty() && matches.test(slot)) {
                ItemStack taken = slot.copyWithCount(1);
                slot.shrink(1);
                if (slot.isEmpty()) {
                    this.slots.set(index, ItemStack.EMPTY);
                }
                return taken;
            }
        }
        return ItemStack.EMPTY;
    }

    /**
     * Removes every slot whose stack matches, and returns the stacks removed. Used to hand a pouch's results to a container.
     *
     * @return copies of the stacks removed, one per slot
     */
    public List<ItemStack> takeAll(Predicate<ItemStack> matches) {
        List<ItemStack> taken = new ArrayList<>();
        for (int index = 0; index < SIZE; index++) {
            ItemStack slot = this.slots.get(index);
            if (!slot.isEmpty() && matches.test(slot)) {
                taken.add(slot.copy());
                this.slots.set(index, ItemStack.EMPTY);
            }
        }
        return taken;
    }

    /**
     * Removes up to amount items of the stack's kind from the pouch and returns the removed count.
     */
    public int removeKind(ItemStack kind, int amount) {
        int removed = 0;
        for (int index = 0; index < SIZE && removed < amount; index++) {
            ItemStack slot = this.slots.get(index);
            if (!slot.isEmpty() && ItemStack.isSameItemSameComponents(slot, kind)) {
                int take = Math.min(amount - removed, slot.getCount());
                slot.shrink(take);
                removed += take;
                if (slot.isEmpty()) {
                    this.slots.set(index, ItemStack.EMPTY);
                }
            }
        }
        return removed;
    }

    /**
     * @return the first non-empty slot's stack, a copy, or empty
     */
    public ItemStack firstStack() {
        for (ItemStack slot : this.slots) {
            if (!slot.isEmpty()) {
                return slot.copy();
            }
        }
        return ItemStack.EMPTY;
    }
}
