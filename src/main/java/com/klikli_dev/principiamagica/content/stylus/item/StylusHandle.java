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
 * Handle tier of a Casting Stylus, controlling cast cooldown/rate, phial recharge bonus, and remote lamp siphoning.
 */
public enum StylusHandle implements StringRepresentable {
    PITCH("pitch", 1.00F, 1.00F, false),
    QUICKENED("quickened", 0.75F, 1.25F, false),
    GILDED("gilded", 0.75F, 1.00F, true);

    public static final Codec<StylusHandle> CODEC = StringRepresentable.fromEnum(StylusHandle::values);
    public static final StreamCodec<ByteBuf, StylusHandle> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(i -> values()[Math.clamp(i, 0, values().length - 1)], Enum::ordinal);

    private final String id;
    private final float castCooldownMultiplier;
    private final float phialBonus;
    private final boolean remoteCharge;

    StylusHandle(String id, float castCooldownMultiplier, float phialBonus, boolean remoteCharge) {
        this.id = id;
        this.castCooldownMultiplier = castCooldownMultiplier;
        this.phialBonus = phialBonus;
        this.remoteCharge = remoteCharge;
    }

    @Override
    public String getSerializedName() {
        return this.id;
    }

    public String id() {
        return this.id;
    }

    public float castCooldownMultiplier() {
        return this.castCooldownMultiplier;
    }

    public float phialBonus() {
        return this.phialBonus;
    }

    public boolean remoteCharge() {
        return this.remoteCharge;
    }

    public int scaleCooldown(int baseCooldown) {
        return Math.max(1, Math.round(baseCooldown * this.castCooldownMultiplier));
    }

    public Component displayName() {
        return Component.translatable("stylus.principiamagica.handle." + this.id);
    }
}
