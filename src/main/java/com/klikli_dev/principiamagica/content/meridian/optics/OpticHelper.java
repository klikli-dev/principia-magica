// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.optics;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

/**
 * Shared aiming interaction helper for all {@link OpticNode} block entities.
 */
public final class OpticHelper {

    private OpticHelper() {
    }

    public static void handleAimClick(Level level, BlockPos pos, OpticNode node, ServerPlayer player, boolean sneaking) {
        if (!node.isAimable()) {
            return;
        }
        OpticAim current = node.aim();
        if (sneaking) {
            OpticAim toggled = current.withLocked(!current.locked());
            node.setAim(toggled);
            node.setSlipped(false);
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.5F, toggled.locked() ? 0.9F : 1.3F);
            player.sendOverlayMessage(Component.translatable("message.principiamagica.meridian.aim_updated", toggled.describe()));
            return;
        }
        if (current.locked() && !node.isSlipped()) {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.meridian.aim_locked"));
            level.playSound(null, pos, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 0.4F, 1.4F);
            return;
        }
        OpticAim next = OpticAim.fromLookVector(player.getLookAngle(), current.locked());
        node.setAim(next);
        node.setSlipped(false);
        level.playSound(null, pos, SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 0.6F, 1.15F);
        player.sendOverlayMessage(Component.translatable("message.principiamagica.meridian.aim_updated", next.describe()));
    }
}
