// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;

/**
 * An {@link ItemStacksResourceHandler} whose loaded stack list always keeps the slot count it was constructed with.
 * <p>
 * NeoForge's default deserialization replaces the stack list with the saved list, so a short tag left later slots out of bounds and an overlong
 * tag grew the handler. This normalizes the list after loading: saved stacks keep their slots, missing slots are empty, and entries beyond the
 * fixed slot count are dropped.
 */
public class FixedSizeItemStacksResourceHandler extends ItemStacksResourceHandler {

    private final int slotCount;

    public FixedSizeItemStacksResourceHandler(int slots) {
        super(slots);
        this.slotCount = slots;
    }

    @Override
    public void deserialize(ValueInput input) {
        super.deserialize(input);
        this.setStacks(LibationUtils.fitStackList(this.stacks, this.slotCount, ItemStack.EMPTY));
    }
}
