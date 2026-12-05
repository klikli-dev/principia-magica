// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.magicparticleslib.premade.particle.glow.GlowParticleOptions;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.libation.LiquidArea;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Client-only particles of the Wabet Basin and the Steeping Jar.
 */
public final class VesselEffects {

    private static final int GOLD = 0xFFD36B;
    private static final float GLINT_CHANCE = 0.12F;
    private static final float GLINT_SIZE = 0.04F;
    private static final int GLINT_AGE = 30;

    private VesselEffects() {
    }

    public static void tick(Level level, BlockPos pos, BlockState state, VesselBlockEntity vessel) {
        if (!(level instanceof ClientLevel clientLevel)) {
            return;
        }

        Libation libation = vessel.getLibation();
        if (libation.isEmpty()) {
            return;
        }

        RandomSource random = level.getRandom();
        if (random.nextFloat() < GLINT_CHANCE) {
            spawnGlint(clientLevel, random, pos, vessel.properties().liquid(), libation.volume(), ChainColors.colorAt(libation.chain(), ChainColors.currentTime()));
        }
    }

    /**
     * Golden glint rising from the surface of the Wabet Basin while curing in sunlight.
     */
    private static void spawnGlint(ClientLevel level, RandomSource random, BlockPos pos, LiquidArea liquid, int total, int blend) {
        double x = pos.getX() + Mth.lerp(random.nextFloat(), liquid.minX(), liquid.maxX()) * LibationGeometry.PIXEL;
        double z = pos.getZ() + Mth.lerp(random.nextFloat(), liquid.minZ(), liquid.maxZ()) * LibationGeometry.PIXEL;
        double y = pos.getY() + liquid.surfaceY(total);
        int color = LibationEffects.mix(GOLD, blend, 0.35F);
        level.addParticle(GlowParticleOptions.of(0xFF000000 | color).size(GLINT_SIZE).age(GLINT_AGE),
                x, y, z, 0.0, 0.02 + random.nextDouble() * 0.02, 0.0);
    }

}
