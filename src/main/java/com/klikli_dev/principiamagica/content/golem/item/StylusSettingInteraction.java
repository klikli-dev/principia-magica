// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.item;

import com.klikli_dev.principiamagica.content.StylusConfigurable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The sneak-click of the stylus on a {@link StylusConfigurable} block, for a click that is not claimed by the golem on the stylus (see
 * {@link StylusItem#useOn}). The block changes its setting and tells the player what it is now.
 */
final class StylusSettingInteraction {

    private StylusSettingInteraction() {
    }

    /**
     * @return whether the click changed a setting, and was handled
     */
    static boolean interact(ServerLevel level, ServerPlayer player, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof StylusConfigurable configurable)) {
            return false;
        }
        Component message = configurable.cycleStylusSetting(level, pos, state);
        if (message == null) {
            return false;
        }
        level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 1.0F, 1.0F);
        player.sendOverlayMessage(message);
        return true;
    }
}
