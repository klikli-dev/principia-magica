// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation;

import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.common.SoundAction;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.FluidType;
import org.jspecify.annotations.Nullable;

/**
 * {@link FluidType} of libations, with the phial sounds.
 */
public class LibationFluidType extends FluidType {

    public LibationFluidType(Properties properties) {
        super(properties);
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
