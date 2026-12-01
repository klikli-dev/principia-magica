// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.registry.FluidRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.common.SoundAction;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import org.jspecify.annotations.Nullable;

/**
 * {@link FluidType} of libations, with the phial sounds.
 */
public class LibationFluidType extends FluidType {

    public LibationFluidType(Properties properties) {
        super(properties);
    }

    /**
     * The name of a libation names its chain, so tooltips and mod panels show what is in the fluid: "Libation (Gleam · Sap)". Without a chain
     * the name is the plain one.
     */
    @Override
    public Component getDescription(FluidStack stack) {
        Chain chain = FluidRegistry.chainOf(FluidResource.of(stack));
        if (chain == null || chain.length() == 0) {
            return super.getDescription(stack);
        }
        return Component.translatable("fluid.principiamagica.libation.chain", chain.text());
    }

    @Override
    public @Nullable SoundEvent getSound(SoundAction action) {
        if (action == SoundActions.BUCKET_FILL) {
            return SoundRegistry.PHIAL_FILL.get();
        }
        if (action == SoundActions.BUCKET_EMPTY) {
            return SoundRegistry.PHIAL_EMPTY.get();
        }
        return super.getSound(action);
    }
}
