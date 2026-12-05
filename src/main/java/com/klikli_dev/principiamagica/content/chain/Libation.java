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
 * A quantity of libation: a {@link Chain} dissolved in water, stored as its Ka (the magical potency).
 * <p>
 * Ka is the stored quantity, all operations move and dissipate Ka. The volume in mB is derived: {@code volume = ka / W}, rounded
 * down, where W is {@link Chain#weight()}. The sub-mB remainder {@code ka − volume × W} (less than W) is kept as Ka.
 * <p>
 * A libation whose volume would be zero (less than one mB of Ka) is empty: it is normalised to {@link #EMPTY}. That Ka is
 * dissipated: any operation that leaves less than one mB behind discards the rest. A libation that has a volume of at least one mB
 * keeps all of its Ka, including the remainder.
 *
 * @param chain the principle structure.
 * @param ka    the Ka of the libation, never negative.
 */
public record Libation(Chain chain, int ka) {

    public static final Libation EMPTY = new Libation(Chain.EMPTY, 0);

    /**
     * The measure of the Sema Table: each cycle takes one measure from each of its vases, and a vase needs at least one measure to run.
     */
    public static final int MEASURE = 100;

    public static final Codec<Libation> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Chain.CODEC.fieldOf("chain").forGetter(Libation::chain),
            Codec.intRange(0, Integer.MAX_VALUE).fieldOf("ka").forGetter(Libation::ka)
    ).apply(instance, Libation::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, Libation> STREAM_CODEC = StreamCodec.composite(
            Chain.STREAM_CODEC, Libation::chain,
            ByteBufCodecs.VAR_INT, Libation::ka,
            Libation::new
    );

    public Libation {
        if (chain == null || chain.isEmpty() || ka < chain.weight()) {
            chain = Chain.EMPTY;
            ka = 0;
        }
    }

    /**
     * @return the libation with the given chain and Ka. Empty if the Ka is less than one mB of the chain.
     */
    public static Libation fromKa(Chain chain, int ka) {
        return new Libation(chain, ka);
    }

    /**
     * @return the libation with the given chain and volume in mB, i.e. {@code volume × W} Ka.
     */
    public static Libation ofVolume(Chain chain, int volume) {
        if (chain == null || chain.isEmpty() || volume <= 0) {
            return EMPTY;
        }
        return new Libation(chain, volume * chain.weight());
    }

    public boolean isEmpty() {
        return this.chain.isEmpty();
    }

    /**
     * @return the volume in mB, {@code floor(ka / W)}. Zero for empty libations.
     */
    public int volume() {
        return this.isEmpty() ? 0 : this.ka / this.chain.weight();
    }

    /**
     * @return the Ka that is not part of a whole mB, {@code ka − volume × W}. Always less than W.
     */
    public int remainderKa() {
        return this.isEmpty() ? 0 : this.ka % this.chain.weight();
    }

    /**
     * The Ka that moves when {@code volume} mB move out of this libation: {@code volume × W} for a partial move, and all of it
     * (including the sub-mB remainder) when the move takes the whole volume or more. Partial moves always leave at least one mB.
     *
     * @return the portion, empty if nothing moves.
     */
    public Libation portion(int volume) {
        if (this.isEmpty() || volume <= 0) {
            return EMPTY;
        }
        if (volume >= this.volume()) {
            return this;
        }
        return ofVolume(this.chain, volume);
    }

    /**
     * The portion of an offered libation that a container takes, given its current contents and its capacity in mB of volume.
     * <p>
     * All of the offer if it fits, then the whole remainder counts (full transfers never lose Ka). Otherwise the largest partial
     * portion that fits, which leaves at least one mB of the offer behind. Only the chain of the contents (or an empty container)
     * is accepted.
     *
     * @param current  the contents of the container.
     * @param offered  the libation offered.
     * @param capacity the capacity in mB of volume.
     * @return the accepted portion, empty if nothing is accepted.
     */
    public static Libation accepted(Libation current, Libation offered, int capacity) {
        if (offered.isEmpty()) {
            return EMPTY;
        }
        if (!current.isEmpty() && !current.chain().equals(offered.chain())) {
            return EMPTY;
        }
        // Summed in long: the combined Ka may exceed the int range, and the partial path must keep the sum representable
        long weight = offered.chain().weight();
        long totalKa = (long) current.ka() + offered.ka();
        if (totalKa <= Integer.MAX_VALUE && totalKa / weight <= capacity) {
            return offered;
        }
        long kaRoom = (Integer.MAX_VALUE - (long) current.ka()) / weight;
        int volume = (int) Math.min(Math.min(offered.volume() - 1, capacity - current.volume()), kaRoom);
        return volume > 0 ? offered.portion(volume) : EMPTY;
    }

    /**
     * @return this libation without the Ka of the portion. The portion must be of the same chain.
     */
    public Libation minus(Libation portion) {
        if (portion.isEmpty()) {
            return this;
        }
        return new Libation(this.chain, this.ka - portion.ka);
    }

    /**
     * @return this libation with the Ka of the other added. The other must be of the same chain or empty.
     */
    public Libation plus(Libation other) {
        if (other.isEmpty()) {
            return this;
        }
        if (this.isEmpty()) {
            return other;
        }
        return new Libation(this.chain, this.ka + other.ka);
    }

    /**
     * Dissipates a percentage of the Ka: {@code Ka' = floor(Ka × (100 − percent) / 100)}, the volume follows from the Ka.
     *
     * @param percent the percentage of Ka that dissipates, e.g. 20.
     */
    public Libation dissipate(int percent) {
        return fromKa(this.chain, (int) ((long) this.ka * (100 - percent) / 100));
    }

    /**
     * Consumes exactly the given Ka, never below zero. The chain stays the same.
     *
     * @param ka the Ka to consume.
     */
    public Libation consumeKa(int ka) {
        if (this.isEmpty() || ka <= 0) {
            return this;
        }
        return fromKa(this.chain, this.ka - ka);
    }

    /**
     * @return the libation with the Ka replaced, same chain.
     */
    public Libation withKa(int ka) {
        return fromKa(this.chain, ka);
    }

    /**
     * The Ka share of a part of a chain: {@code ka × part / whole}, rounded down. Used for annulment (the Ka destroyed on a side is
     * the share of the annulled weight), for splitting byproducts and for the per-link shares of an unsettled offering.
     *
     * @param ka    the Ka the share is taken from.
     * @param part  the weight of the part.
     * @param whole the weight of the whole chain the part belongs to.
     */
    public static int share(int ka, int part, int whole) {
        return (int) ((long) ka * part / whole);
    }
}
