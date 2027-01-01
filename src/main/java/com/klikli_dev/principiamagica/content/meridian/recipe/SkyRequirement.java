// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.recipe;

import com.klikli_dev.principiamagica.content.meridian.optics.SkyLightKind;
import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * Which celestial light source satisfies a Meridian ritual recipe.
 */
public enum SkyRequirement implements StringRepresentable {
    ANY("any"),
    SOLAR_ONLY("solar_only"),
    LUNAR_ONLY("lunar_only"),
    SOLAR_AND_LUNAR("solar_and_lunar");

    public static final Codec<SkyRequirement> CODEC = StringRepresentable.fromEnum(SkyRequirement::values);
    public static final StreamCodec<ByteBuf, SkyRequirement> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(i -> values()[Math.clamp(i, 0, values().length - 1)], Enum::ordinal);

    private final String id;

    SkyRequirement(String id) {
        this.id = id;
    }

    public boolean allows(SkyLightKind kind) {
        return switch (this) {
            case ANY, SOLAR_AND_LUNAR -> kind == SkyLightKind.SOLAR || kind == SkyLightKind.LUNAR;
            case SOLAR_ONLY -> kind == SkyLightKind.SOLAR;
            case LUNAR_ONLY -> kind == SkyLightKind.LUNAR;
        };
    }

    @Override
    public String getSerializedName() {
        return this.id;
    }

    public Component displayName() {
        return Component.translatable("meridian.principiamagica.sky_req." + this.id);
    }
}
