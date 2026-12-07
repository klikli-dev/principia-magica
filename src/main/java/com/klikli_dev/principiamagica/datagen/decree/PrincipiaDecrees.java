// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.decree;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.research.decree.Decree;
import com.klikli_dev.principiamagica.datagen.research.PrincipiaResearch;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.Holder;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;

import java.util.List;

/**
 * The decrees of the {@code principiamagica:decree} datapack registry, written to {@code src/generated/resources} by the data run.
 * <p>
 * A decree is added with a {@code context.register} call here, see {@link #bootstrap}.
 */
public final class PrincipiaDecrees {

    public static final ResourceKey<Decree> NATRON = ResourceKey.create(PrincipiaMagicaRegistries.Keys.DECREE, PrincipiaMagica.loc("natron"));

    private PrincipiaDecrees() {
    }

    public static void bootstrap(BootstrapContext<Decree> context) {
        // Natron is the sand of the river (Silt Ash Gleam), joined through the water (Sap) to the river bank (Silt Sap, the dirt).
        // Both gaps are early readings: the sand, the dirt, a clay ball or the wheat seeds, flint and glowstone dust.
        // No gap count: the tier's default hides every eligible position but its anchor.
        context.register(NATRON, Decree.withDefaultGaps(
                PrincipiaMagica.loc("libation/natron"),
                List.of(
                        link(PrincipleRegistry.SILT),
                        link(PrincipleRegistry.ASH),
                        link(PrincipleRegistry.GLEAM),
                        link(PrincipleRegistry.SAP),
                        link(PrincipleRegistry.SILT),
                        link(PrincipleRegistry.SAP)
                ),
                List.of(3),
                Decree.Tier.T1,
                PrincipiaResearch.DECREE_NATRON.id()
        ));
    }

    private static Link link(Holder<Principle> principle) {
        return new Link(principle, 1);
    }
}
