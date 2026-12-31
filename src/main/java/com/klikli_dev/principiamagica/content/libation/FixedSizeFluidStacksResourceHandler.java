// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation;

import net.minecraft.world.level.storage.ValueInput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;

/**
 * A {@link FluidStacksResourceHandler} whose loaded stack list always keeps the slot count it was constructed with.
 * <p>
 * See {@link FixedSizeItemStacksResourceHandler} for why the stack list is normalized after loading.
 */
public class FixedSizeFluidStacksResourceHandler extends FluidStacksResourceHandler {

    private final int slotCount;

    public FixedSizeFluidStacksResourceHandler(int slots, int capacity) {
        super(slots, capacity);
        this.slotCount = slots;
    }

    @Override
    public void deserialize(ValueInput input) {
        super.deserialize(input);
        this.setStacks(LibationUtils.fitStackList(this.stacks, this.slotCount, FluidStack.EMPTY));
    }
}
