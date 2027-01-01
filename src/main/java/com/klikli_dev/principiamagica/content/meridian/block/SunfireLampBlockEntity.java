// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.block;

import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Block entity for {@link SunfireLampBlock}: periodically burns undead in range as if in daylight while lit.
 */
public class SunfireLampBlockEntity extends BlockEntity {

    /**
     * Ticks between two scans for undead, see {@link LampSunlight}. The scan is a box search for mobs, so it does not run every tick.
     */
    public static final int BURN_INTERVAL = 10;

    public SunfireLampBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.SUNFIRE_LAMP.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, SunfireLampBlockEntity lamp) {
        if (!level.isClientSide() && state.getValue(BlockStateProperties.LIT)
                && Math.floorMod(level.getGameTime() + pos.asLong(), BURN_INTERVAL) == 0) {
            LampSunlight.burn(level, pos, BURN_INTERVAL);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (this.level instanceof ServerLevel serverLevel && serverLevel.hasChunkAt(this.worldPosition)) {
            CelestialCollectorIndex.notifyLampChanged(serverLevel, this.worldPosition);
        }
    }
}
