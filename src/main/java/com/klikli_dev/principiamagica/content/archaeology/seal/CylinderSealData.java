// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.seal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;

/**
 * Stored state of a cylinder seal: its attunement and its remaining charges. Immutable, the with-methods return a copy.
 *
 * @param attunement the family or polarity the seal probes with, see {@link Attunement}.
 * @param charges    the probes left, from 0 to {@link #MAX_CHARGES}.
 */
public record CylinderSealData(Attunement attunement, int charges) {

    public static final int MAX_CHARGES = 3;

    public static final Codec<CylinderSealData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Attunement.CODEC.fieldOf("attunement").forGetter(CylinderSealData::attunement),
            Codec.INT.optionalFieldOf("charges", 0).forGetter(CylinderSealData::charges)
    ).apply(instance, CylinderSealData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, CylinderSealData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT.map(index -> Attunement.values()[index], Attunement::ordinal), CylinderSealData::attunement,
            ByteBufCodecs.VAR_INT, CylinderSealData::charges,
            CylinderSealData::new
    );

    public CylinderSealData {
        charges = Mth.clamp(charges, 0, MAX_CHARGES);
    }

    /**
     * @return a seal with all its charges.
     */
    public static CylinderSealData full(Attunement attunement) {
        return new CylinderSealData(attunement, MAX_CHARGES);
    }

    public boolean isSpent() {
        return this.charges <= 0;
    }

    public CylinderSealData withCharges(int charges) {
        return new CylinderSealData(this.attunement, charges);
    }

    public CylinderSealData spendCharge() {
        return this.withCharges(this.charges - 1);
    }
}
