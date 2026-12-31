// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation;

import com.klikli_dev.principiamagica.registry.ParticleTypeRegistry;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;

/**
 * Custom extruded laminar pouring veil for the 1×2 Anointing Basin (Imbuing Trough).
 *
 * @param color     the RGB colour sampled from the active Libation chain.
 * @param height    the vertical drop in blocks from the upper crane mouth to the catch-basin liquid surface.
 * @param draping   true while an item sits on the cradle so the veil flares out and drapes over it.
 */
public record AnointingPourOptions(int color, float height, boolean draping) implements ParticleOptions {

    public static final MapCodec<AnointingPourOptions> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ExtraCodecs.RGB_COLOR_CODEC.fieldOf("color").forGetter(AnointingPourOptions::color),
            Codec.FLOAT.fieldOf("height").forGetter(AnointingPourOptions::height),
            Codec.BOOL.optionalFieldOf("draping", true).forGetter(AnointingPourOptions::draping)
    ).apply(instance, AnointingPourOptions::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, AnointingPourOptions> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, AnointingPourOptions::color,
            ByteBufCodecs.FLOAT, AnointingPourOptions::height,
            ByteBufCodecs.BOOL, AnointingPourOptions::draping,
            AnointingPourOptions::new
    );

    @Override
    public ParticleType<AnointingPourOptions> getType() {
        return ParticleTypeRegistry.ANOINTING_POUR.get();
    }

    public static final class Type extends ParticleType<AnointingPourOptions> {
        public Type() {
            super(false);
        }

        @Override
        public MapCodec<AnointingPourOptions> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<? super RegistryFriendlyByteBuf, AnointingPourOptions> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
