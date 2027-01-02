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
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/**
 * Block entity for {@link MoonveilLampBlock}: converts stored libation Ka into a Lunar Light buffer
 * for recharging Casting Styluses.
 */
public class MoonveilLampBlockEntity extends CelestialLampBlockEntity {

    public MoonveilLampBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.MOONVEIL_LAMP.get(), pos, state);
    }

    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, BlockEntityTypeRegistry.MOONVEIL_LAMP.get(), (be, side) -> be.tank);
    }

    @Override
    public StylusLightMode lightMode() {
        return StylusLightMode.LUNAR;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, MoonveilLampBlockEntity lamp) {
        if (level instanceof ServerLevel serverLevel) {
            lamp.tickConversion(serverLevel, pos, state);
        }
    }
}
