// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.scarab;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;

/**
 * Stored state of a Seeking Scarab item: its attuned site category and remaining Gleam charges.
 */
public record ScarabData(ScarabTarget target, int charges) {

    public static final int MAX_CHARGES = 8;
    public static final ScarabData EMPTY = new ScarabData(ScarabTarget.DESERT, 0);
    public static final ScarabData FULL = new ScarabData(ScarabTarget.DESERT, MAX_CHARGES);

    public static final Codec<ScarabData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ScarabTarget.CODEC.optionalFieldOf("target", ScarabTarget.DESERT).forGetter(ScarabData::target),
            Codec.INT.optionalFieldOf("charges", 0).forGetter(ScarabData::charges)
    ).apply(instance, ScarabData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, ScarabData> STREAM_CODEC = StreamCodec.composite(
            ScarabTarget.STREAM_CODEC, ScarabData::target,
            ByteBufCodecs.VAR_INT, ScarabData::charges,
            ScarabData::new
    );

    public ScarabData {
        charges = Mth.clamp(charges, 0, MAX_CHARGES);
    }

    public boolean isEmpty() {
        return this.charges <= 0;
    }

    public boolean isFull() {
        return this.charges >= MAX_CHARGES;
    }

    public ScarabData withTarget(ScarabTarget target) {
        return new ScarabData(target, this.charges);
    }

    public ScarabData withCharges(int charges) {
        return new ScarabData(this.target, charges);
    }

    public ScarabData spendCharge() {
        return new ScarabData(this.target, this.charges - 1);
    }
}
