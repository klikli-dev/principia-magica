// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.item;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.Holder;

import java.util.Optional;

/**
 * Maps pure (single-link) libation principles to their celestial light alignment (Solar or Lunar).
 */
public final class StylusPrincipleAlignment {

    private StylusPrincipleAlignment() {
    }

    /**
     * Returns the light mode aligned with a single-principle chain, or empty if the chain has 0 or 2+ links.
     */
    public static Optional<StylusLightMode> alignmentOf(Chain chain) {
        if (chain.links().size() != 1) {
            return Optional.empty();
        }
        return alignmentOf(chain.links().getFirst().principle());
    }

    /**
     * Returns the light mode aligned with the given principle holder.
     */
    public static Optional<StylusLightMode> alignmentOf(Holder<Principle> holder) {
        if (holder.is(PrincipleRegistry.GLEAM)
                || holder.is(PrincipleRegistry.SAP)
                || holder.is(PrincipleRegistry.LOAM)
                || holder.is(PrincipleRegistry.SHARD)
                || holder.is(PrincipleRegistry.MYRRH)
                || holder.is(PrincipleRegistry.GLAZE)
                || holder.is(PrincipleRegistry.ALABASTER)
                || holder.is(PrincipleRegistry.FAIENCE)
                || holder.is(PrincipleRegistry.KYPHI)
                || holder.is(PrincipleRegistry.STELE)) {
            return Optional.of(StylusLightMode.SOLAR);
        }
        if (holder.is(PrincipleRegistry.SILT)
                || holder.is(PrincipleRegistry.ASH)
                || holder.is(PrincipleRegistry.MIRE)
                || holder.is(PrincipleRegistry.BITUMEN)
                || holder.is(PrincipleRegistry.UNGUENT)
                || holder.is(PrincipleRegistry.KOHL)
                || holder.is(PrincipleRegistry.MARROW)
                || holder.is(PrincipleRegistry.SINEW)
                || holder.is(PrincipleRegistry.BRINE)
                || holder.is(PrincipleRegistry.VEIL)) {
            return Optional.of(StylusLightMode.LUNAR);
        }
        return Optional.empty();
    }
}
