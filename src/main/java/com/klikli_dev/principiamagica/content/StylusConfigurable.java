// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * A block with a setting that the copper stylus changes with a sneak-click. A block is only configurable while it has something to change:
 * where the setting has no effect, the block returns no message, so the click keeps its other meaning. The stylus panel shows the hints of
 * the setting while the block is under the crosshair.
 */
public interface StylusConfigurable {

    /**
     * Changes the setting on the server.
     *
     * @return the message for the player, or null if there is nothing to change here, so that the click keeps its other meaning.
     */
    @Nullable Component cycleStylusSetting(ServerLevel level, BlockPos pos, BlockState state);

    /**
     * @return the lines of the stylus panel that describe the setting and the click, empty if there is nothing to change here. Client side.
     */
    List<Component> stylusSettingHints(Level level, BlockPos pos, BlockState state);
}
