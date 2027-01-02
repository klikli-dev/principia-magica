// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.item;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * Lens Collet tier of a Casting Stylus, controlling light cost, cast range, potency, and blink distance.
 */
public enum StylusCollet implements StringRepresentable {
    BRASS("brass", 1.00F, 1.00F, 1.00F, 12),
    GLAZED("glazed", 0.85F, 1.25F, 1.25F, 15),
    LAPIS("lapis", 0.70F, 1.50F, 1.50F, 18);

    public static final Codec<StylusCollet> CODEC = StringRepresentable.fromEnum(StylusCollet::values);
    public static final StreamCodec<ByteBuf, StylusCollet> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(i -> values()[Math.clamp(i, 0, values().length - 1)], Enum::ordinal);

    private final String id;
    private final float costMultiplier;
    private final float rangeMultiplier;
    private final float potencyMultiplier;
    private final int blinkDistance;

    StylusCollet(String id, float costMultiplier, float rangeMultiplier, float potencyMultiplier, int blinkDistance) {
        this.id = id;
        this.costMultiplier = costMultiplier;
        this.rangeMultiplier = rangeMultiplier;
        this.potencyMultiplier = potencyMultiplier;
        this.blinkDistance = blinkDistance;
    }

    @Override
    public String getSerializedName() {
        return this.id;
    }

    public String id() {
        return this.id;
    }

    public float costMultiplier() {
        return this.costMultiplier;
    }

    public float rangeMultiplier() {
        return this.rangeMultiplier;
    }

    public float potencyMultiplier() {
        return this.potencyMultiplier;
    }


    public int blinkDistance() {
        return this.blinkDistance;
    }

    public int scaleCost(int baseCost) {
        return Math.max(1, Math.round(baseCost * this.costMultiplier));
    }

    public Component displayName() {
        return Component.translatable("stylus.principiamagica.collet." + this.id);
    }
}
