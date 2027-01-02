// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.block;

import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/**
 * Block entity for {@link SunfireLampBlock}: periodically burns undead in range as if in daylight while lit,
 * and converts stored libation Ka into a Solar Light buffer for recharging Casting Styluses.
 */
public class SunfireLampBlockEntity extends CelestialLampBlockEntity {

    /**
     * Ticks between two scans for undead, see {@link LampSunlight}. The scan is a box search for mobs, so it does not run every tick.
     */
    public static final int BURN_INTERVAL = 10;

    public SunfireLampBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.SUNFIRE_LAMP.get(), pos, state);
    }

    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, BlockEntityTypeRegistry.SUNFIRE_LAMP.get(), (be, side) -> be.tank);
    }

    @Override
    public StylusLightMode lightMode() {
        return StylusLightMode.SOLAR;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, SunfireLampBlockEntity lamp) {
        if (level instanceof ServerLevel serverLevel) {
            lamp.tickConversion(serverLevel, pos, state);
            if (state.getValue(BlockStateProperties.LIT)
                    && Math.floorMod(level.getGameTime() + pos.asLong(), BURN_INTERVAL) == 0) {
                LampSunlight.burn(level, pos, BURN_INTERVAL);
            }
        }
    }
}
