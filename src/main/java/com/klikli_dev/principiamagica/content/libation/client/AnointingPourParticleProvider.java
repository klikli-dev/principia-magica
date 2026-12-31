// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.content.libation.AnointingPourOptions;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;

import java.util.HashMap;
import java.util.Map;

/**
 * Keeps at most one live {@link AnointingPourParticle} per basin position, extending and smoothly recolouring it on
 * subsequent spawns while processing continues.
 */
public final class AnointingPourParticleProvider implements ParticleProvider<AnointingPourOptions> {

    private static final Map<BlockPos, AnointingPourParticle> LIVE = new HashMap<>();

    public static void clear() {
        LIVE.clear();
    }

    @Override
    public Particle createParticle(AnointingPourOptions options, ClientLevel level,
                                   double x, double y, double z,
                                   double xSpeed, double ySpeed, double zSpeed, RandomSource random) {
        BlockPos key = BlockPos.containing(x, y, z);
        AnointingPourParticle existing = LIVE.get(key);
        if (existing != null && existing.isAlive()) {
            existing.refresh(options);
            return null;
        }
        LIVE.entrySet().removeIf(entry -> !entry.getValue().isAlive());
        AnointingPourParticle particle = new AnointingPourParticle(level, x, y, z, options);
        LIVE.put(key.immutable(), particle);
        return particle;
    }
}
