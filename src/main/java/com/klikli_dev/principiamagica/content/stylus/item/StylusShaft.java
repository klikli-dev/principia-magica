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
 * Shaft tier of a Casting Stylus, controlling the Solar and Lunar light caps and the day and night sky recharge
 * multipliers.
 */
public enum StylusShaft implements StringRepresentable {
    COPPER("copper", 600, 600, 1, 1),
    SUN_BRASS("sun_brass", 3000, 1200, 2, 1),
    MOON_BRASS("moon_brass", 1200, 3000, 1, 2),
    ALABASTER("alabaster", 6000, 6000, 3, 3);

    public static final Codec<StylusShaft> CODEC = StringRepresentable.fromEnum(StylusShaft::values);
    public static final StreamCodec<ByteBuf, StylusShaft> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(i -> values()[Math.clamp(i, 0, values().length - 1)], Enum::ordinal);

    private final String id;
    private final int solarCap;
    private final int lunarCap;
    private final int solarSkyMultiplier;
    private final int lunarSkyMultiplier;

    StylusShaft(String id, int solarCap, int lunarCap, int solarSkyMultiplier, int lunarSkyMultiplier) {
        this.id = id;
        this.solarCap = solarCap;
        this.lunarCap = lunarCap;
        this.solarSkyMultiplier = solarSkyMultiplier;
        this.lunarSkyMultiplier = lunarSkyMultiplier;
    }

    @Override
    public String getSerializedName() {
        return this.id;
    }

    public String id() {
        return this.id;
    }

    public int maxLight(StylusLightMode mode) {
        return mode == StylusLightMode.SOLAR ? this.solarCap : this.lunarCap;
    }

    public int skyRechargeMultiplier(StylusLightMode mode) {
        return mode == StylusLightMode.SOLAR ? this.solarSkyMultiplier : this.lunarSkyMultiplier;
    }

    public Component displayName() {
        return Component.translatable("stylus.principiamagica.shaft." + this.id);
    }
}
