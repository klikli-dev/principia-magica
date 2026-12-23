// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.storage;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import net.minecraft.world.item.ItemStack;

/**
 * The storage job's view of the golem's carry: every carry slot (hand, back and the extra stacks of Sap) holds one stack of one exact kind.
 * Items merge only into an exactly equal stack, so damage is never lost or mixed.
 */
public final class StorageCarry {

    private StorageCarry() {
    }

    /**
     * @return true if the golem carries nothing
     */
    public static boolean isEmpty(GolemEntity golem) {
        for (int slot = 0; slot < golem.carrySlotCount(); slot++) {
            if (!golem.getCarriedSlot(slot).isEmpty()) {
                return false;
            }
        }

        return true;
    }

    /**
     * @return true if some carry slot can still take an item: an empty slot, or a stack below its maximum
     */
    public static boolean hasFreeSlot(GolemEntity golem) {
        for (int slot = 0; slot < golem.carrySlotCount(); slot++) {
            ItemStack stack = golem.getCarriedSlot(slot);
            if (stack.isEmpty() || stack.getCount() < stack.getMaxStackSize()) {
                return true;
            }
        }

        return false;
    }

    /**
     * @return how many items of the stack's exact kind fit into the carry, merging with equal stacks and into empty slots
     */
    public static int room(GolemEntity golem, ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }

        int room = 0;
        for (int slot = 0; slot < golem.carrySlotCount(); slot++) {
            ItemStack carried = golem.getCarriedSlot(slot);
            if (carried.isEmpty()) {
                room += stack.getMaxStackSize();
            } else if (ItemStack.isSameItemSameComponents(carried, stack)) {
                room += carried.getMaxStackSize() - carried.getCount();
            }
        }

        return room;
    }

    /**
     * Puts the stack into the carry as far as it fits: first into equal stacks, then into empty slots. The stack itself is not changed.
     *
     * @return how many items were put into the carry
     */
    public static int insert(GolemEntity golem, ItemStack stack) {
        int remaining = stack.getCount();
        for (int slot = 0; slot < golem.carrySlotCount() && remaining > 0; slot++) {
            ItemStack carried = golem.getCarriedSlot(slot);
            if (!carried.isEmpty() && ItemStack.isSameItemSameComponents(carried, stack)) {
                int amount = Math.min(remaining, carried.getMaxStackSize() - carried.getCount());
                if (amount > 0) {
                    golem.setCarriedSlot(slot, carried.copyWithCount(carried.getCount() + amount));
                    remaining -= amount;
                }
            }
        }

        for (int slot = 0; slot < golem.carrySlotCount() && remaining > 0; slot++) {
            if (golem.getCarriedSlot(slot).isEmpty()) {
                int amount = Math.min(remaining, stack.getMaxStackSize());
                golem.setCarriedSlot(slot, stack.copyWithCount(amount));
                remaining -= amount;
            }
        }

        return stack.getCount() - remaining;
    }
}
