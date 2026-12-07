// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.registry;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.sight.SightEffect;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class MobEffectRegistry {
    public static final DeferredRegister<MobEffect> MOB_EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, PrincipiaMagica.MODID);

    /**
     * The Sight, from crude kohl and kohl makeup. Used by the item registry through a lazy holder, see {@link ItemRegistry}.
     */
    public static final DeferredHolder<MobEffect, MobEffect> SIGHT = MOB_EFFECTS.register("sight", SightEffect::new);
}
