// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.optics;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * The celestial light carried by an optical beam in the Meridian system.
 */
public enum SkyLightKind implements StringRepresentable {
    NONE("none", 0xAAAAAA, 0x777777),
    SOLAR("solar", 0xFFF2B2, 0xEEC348),
    LUNAR("lunar", 0xE6EEFF, 0x487FB5);

    public static final Codec<SkyLightKind> CODEC = StringRepresentable.fromEnum(SkyLightKind::values);
    public static final StreamCodec<ByteBuf, SkyLightKind> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(i -> values()[Math.clamp(i, 0, values().length - 1)], Enum::ordinal);

    private final String id;
    private final int coreColor;
    private final int haloColor;

    SkyLightKind(String id, int coreColor, int haloColor) {
        this.id = id;
        this.coreColor = coreColor;
        this.haloColor = haloColor;
    }

    @Override
    public String getSerializedName() {
        return this.id;
    }

    public int coreColor() {
        return this.coreColor;
    }

    public int haloColor() {
        return this.haloColor;
    }

    public Component displayName() {
        return Component.translatable("meridian.principiamagica.sky." + this.id);
    }
}
