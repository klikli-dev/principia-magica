// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.chain;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * What an item dissolves into in a Libation Slab, the data of the {@code principiamagica:offerings} data map.
 * <p>
 * Datapack form: {@code {"chain": ["principiamagica:silt", ...], "tier": "basic"}}. The chain may be unsettled, see {@link Settling}.
 *
 * @param chain the principle structure of the offering.
 * @param tier  how much Ka the offering is worth.
 */
public record Offering(Chain chain, ValueTier tier) {

    /**
     * Water yield of plain water. Dissolving puts {@code tier.ka × waterYield} Ka into the libation, T1 uses 1.0.
     */
    public static final double WATER_YIELD = 1.0;

    public static final Codec<Offering> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Chain.CODEC.fieldOf("chain").forGetter(Offering::chain),
            ValueTier.CODEC.fieldOf("tier").forGetter(Offering::tier)
    ).apply(instance, Offering::new));

    /**
     * The libation the offering dissolves into: {@code V = tier.ka × waterYield / W}, so the Ka is the tier Ka. An unsettled chain
     * is settled on its own first, then joined, see {@link Settling#offer}.
     */
    public Libation dissolve() {
        return Libation.fromKa(this.chain, (int) Math.round(this.tier.ka() * WATER_YIELD));
    }
}
