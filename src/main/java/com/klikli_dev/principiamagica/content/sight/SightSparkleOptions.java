// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight;

import com.klikli_dev.principiamagica.registry.ParticleTypeRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * The sparkle of the Sight glint: a soft gleam on the faces of a suspicious block. It has no settings, so there is a single instance.
 */
public final class SightSparkleOptions implements ParticleOptions {

    public static final SightSparkleOptions INSTANCE = new SightSparkleOptions();

    public static final MapCodec<SightSparkleOptions> CODEC = MapCodec.unit(INSTANCE);

    public static final StreamCodec<RegistryFriendlyByteBuf, SightSparkleOptions> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    private SightSparkleOptions() {
    }

    @Override
    public ParticleType<SightSparkleOptions> getType() {
        return ParticleTypeRegistry.SIGHT_SPARKLE.get();
    }

    public static final class Type extends ParticleType<SightSparkleOptions> {
        public Type() {
            super(false);
        }

        @Override
        public MapCodec<SightSparkleOptions> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<? super RegistryFriendlyByteBuf, SightSparkleOptions> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
