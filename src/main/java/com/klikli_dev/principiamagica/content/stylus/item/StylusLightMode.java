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
 * The two celestial light tanks and casting modes of a Casting Stylus.
 */
public enum StylusLightMode implements StringRepresentable {
    SOLAR("solar", 0xEEC348, 0xFFF2B2),
    LUNAR("lunar", 0x7CA8E8, 0xE6EEFF);

    public static final Codec<StylusLightMode> CODEC = StringRepresentable.fromEnum(StylusLightMode::values);
    public static final StreamCodec<ByteBuf, StylusLightMode> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(i -> values()[Math.clamp(i, 0, values().length - 1)], Enum::ordinal);

    private final String id;
    private final int color;
    private final int highlightColor;

    StylusLightMode(String id, int color, int highlightColor) {
        this.id = id;
        this.color = color;
        this.highlightColor = highlightColor;
    }

    @Override
    public String getSerializedName() {
        return this.id;
    }

    public String id() {
        return this.id;
    }

    public int color() {
        return this.color;
    }

    public int highlightColor() {
        return this.highlightColor;
    }

    public StylusLightMode opposite() {
        return this == SOLAR ? LUNAR : SOLAR;
    }

    public Component displayName() {
        return Component.translatable("stylus.principiamagica.mode." + this.id);
    }
}
