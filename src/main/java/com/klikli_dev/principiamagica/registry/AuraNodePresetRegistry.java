// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.registry;

import com.klikli_dev.magicparticleslib.premade.particle.auranode.AuraNodePreset;
import com.klikli_dev.magicparticleslib.premade.particle.auranode.AuraNodePresets;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/**
 * Magic Particles Lib aura node presets of this mod.
 * <p>
 * The Sun-Mote uses the committed 32-frame gold orb core strip and the white strand strip, both in this mod's particle
 * folder ({@code textures/particle/aura_node/}), which the vanilla particle atlas directory source stitches under
 * {@code principiamagica:aura_node/...}. The core and half of the strands blend normally so the mote keeps its golden
 * hue in front of bright blocks such as quartz and snow, while the remaining additive strands still glow in the dark.
 */
public final class AuraNodePresetRegistry {

    public static final Identifier SUN_MOTE_ID = Identifier.fromNamespaceAndPath(PrincipiaMagica.MODID, "sun_mote");

    public static final DeferredRegister<AuraNodePreset> PRESETS = DeferredRegister.create(AuraNodePresets.KEY, PrincipiaMagica.MODID);

    public static final DeferredHolder<AuraNodePreset, AuraNodePreset> SUN_MOTE = PRESETS.register("sun_mote", () -> new AuraNodePreset(
            Identifier.fromNamespaceAndPath(PrincipiaMagica.MODID, "aura_node/sun_mote"),
            Identifier.fromNamespaceAndPath(PrincipiaMagica.MODID, "aura_node/sun_mote_strand"),
            List.of(
                    new AuraNodePreset.StrandColor(0xFFFFD766, false),
                    new AuraNodePreset.StrandColor(0xFFFFA930, true),
                    new AuraNodePreset.StrandColor(0xFFF5BF4E, false),
                    new AuraNodePreset.StrandColor(0xFFFFE29A, true)
            ),
            false,
            1.0F,
            true
    ));

    private AuraNodePresetRegistry() {
    }
}
