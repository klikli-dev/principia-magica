// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.registry.FluidRegistry;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.client.fluid.FluidTintSource;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * Tints the libation fluid by the colour of its chain. In the world the fluid state carries no chain, so it shows the empty
 * chain colour. Stacks (buckets, phials, the fluid in the HUD) use the colour of their chain.
 */
public final class LibationTint implements FluidTintSource {

    public static final LibationTint INSTANCE = new LibationTint();

    private LibationTint() {
    }

    @Override
    public int color(FluidState fluidState) {
        return ARGB.opaque(Chain.EMPTY.representativeColor());
    }

    @Override
    public int colorAsStack(FluidStack stack) {
        var chain = FluidRegistry.chainOf(FluidResource.of(stack));
        return ARGB.opaque(chain == null ? Chain.EMPTY.representativeColor() : chain.representativeColor());
    }
}
