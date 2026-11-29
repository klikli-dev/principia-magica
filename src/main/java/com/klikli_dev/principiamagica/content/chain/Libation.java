// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.chain;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;

/**
 * A quantity of libation: a {@link Chain} dissolved in {@code volume} mB of water.
 * <p>
 * All links of a libation share the same volume, so the Ka (the magical potency) is {@code ka = volume × W}, where W is
 * {@link Chain#weight()}. Empty libations (no chain or no volume) are normalised to {@link #EMPTY}.
 *
 * @param chain  the principle structure.
 * @param volume the volume in mB.
 */
public record Libation(Chain chain, int volume) {

    public static final Libation EMPTY = new Libation(Chain.EMPTY, 0);

    public static final Codec<Libation> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Chain.CODEC.fieldOf("chain").forGetter(Libation::chain),
            Codec.intRange(0, Integer.MAX_VALUE).fieldOf("volume").forGetter(Libation::volume)
    ).apply(instance, Libation::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, Libation> STREAM_CODEC = StreamCodec.composite(
            Chain.STREAM_CODEC, Libation::chain,
            ByteBufCodecs.VAR_INT, Libation::volume,
            Libation::new
    );

    public Libation {
        if (chain == null) {
            chain = Chain.EMPTY;
        }
        if (chain.isEmpty() || volume <= 0) {
            chain = Chain.EMPTY;
            volume = 0;
        }
    }

    /**
     * @return the libation with the given chain and Ka, the volume is {@code floor(ka / W)}. Empty if the chain has no weight.
     */
    public static Libation fromKa(Chain chain, int ka) {
        int weight = chain.weight();
        if (weight <= 0 || ka <= 0) {
            return EMPTY;
        }
        return new Libation(chain, ka / weight);
    }

    public boolean isEmpty() {
        return this.volume <= 0 || this.chain.isEmpty();
    }

    /**
     * @return the magical potency: {@code volume × W}.
     */
    public int ka() {
        return this.volume * this.chain.weight();
    }

    /**
     * Dissipates a percentage of the Ka, the volume is recomputed from the remaining Ka: {@code Ka' = floor(Ka × (100 − percent) / 100)},
     * {@code V' = Ka' / W}.
     *
     * @param percent the percentage of Ka that dissipates, e.g. 20.
     */
    public Libation dissipate(int percent) {
        return fromKa(this.chain, this.ka() * (100 - percent) / 100);
    }

    /**
     * Consumes Ka from the libation, the volume reduced by {@code ceil(ka / W)}, never below zero. The chain stays the same.
     *
     * @param ka the Ka to consume.
     */
    public Libation consumeKa(int ka) {
        int weight = this.chain.weight();
        if (this.isEmpty() || weight <= 0 || ka <= 0) {
            return this;
        }
        int consumedVolume = (ka + weight - 1) / weight;
        return new Libation(this.chain, Math.max(0, this.volume - consumedVolume));
    }

    /**
     * @return the libation with the volume changed to the given amount, same chain.
     */
    public Libation withVolume(int volume) {
        return new Libation(this.chain, volume);
    }
}
