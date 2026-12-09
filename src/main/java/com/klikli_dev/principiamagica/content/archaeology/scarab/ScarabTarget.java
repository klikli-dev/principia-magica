// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.scarab;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * The archaeological site categories that the Seeking Scarab can attune to.
 */
public enum ScarabTarget implements StringRepresentable {
    DESERT("desert", 0xF2C14E),
    OCEAN("ocean", 0x3CC7B2),
    TRAIL("trail", 0xD47E3A);

    public static final Codec<ScarabTarget> CODEC = StringRepresentable.fromEnum(ScarabTarget::values);
    public static final StreamCodec<ByteBuf, ScarabTarget> STREAM_CODEC =
            ByteBufCodecs.idMapper(ScarabTarget::byOrdinal, ScarabTarget::ordinal);

    private final String id;
    private final int tintColor;
    private final TagKey<Structure> tag;

    ScarabTarget(String id, int tintColor) {
        this.id = id;
        this.tintColor = tintColor;
        this.tag = TagKey.create(Registries.STRUCTURE, PrincipiaMagica.loc("scarab_targets/" + id));
    }

    public String id() {
        return this.id;
    }

    public int tintColor() {
        return this.tintColor;
    }

    public TagKey<Structure> tag() {
        return this.tag;
    }

    public String translationKey() {
        return "scarab_target." + PrincipiaMagica.MODID + "." + this.id;
    }

    public Component displayName() {
        return Component.translatable(this.translationKey());
    }

    public ScarabTarget cycle(int delta) {
        ScarabTarget[] values = values();
        int next = Math.floorMod(this.ordinal() + delta, values.length);
        return values[next];
    }

    public static ScarabTarget byOrdinal(int ordinal) {
        ScarabTarget[] values = values();
        if (ordinal < 0 || ordinal >= values.length) {
            return DESERT;
        }
        return values[ordinal];
    }

    @Override
    public String getSerializedName() {
        return this.id;
    }
}
