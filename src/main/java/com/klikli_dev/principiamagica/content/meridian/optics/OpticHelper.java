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
        OpticAim next = OpticAim.fromHorizontalLook(player.getLookAngle(), current.yawIndex(), current.locked());
        node.setAim(next);
        node.setSlipped(false);
        level.playSound(null, pos, SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 0.6F, 1.15F);
        player.sendOverlayMessage(Component.translatable("message.principiamagica.meridian.aim_updated", next.describe()));
    }

    /**
     * Steps an optic's pitch by {@code delta} (+1 up, -1 down) through {@link OpticAim#PITCH_DEGREES}.
     */
    public static void handlePitchStep(Level level, BlockPos pos, OpticNode node, ServerPlayer player, int delta) {
        if (!node.isAimable() || delta == 0) {
            return;
        }
        OpticAim current = node.aim();
        if (current.locked() && !node.isSlipped()) {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.meridian.aim_locked"));
            level.playSound(null, pos, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 0.4F, 1.4F);
            return;
        }
        int step = delta > 0 ? 1 : -1;
        OpticAim next = current.withPitchOffset(step);
        if (next.pitchIndex() == current.pitchIndex()) {
            level.playSound(null, pos, SoundEvents.COPPER_BULB_TURN_OFF, SoundSource.BLOCKS, 0.4F, 0.85F);
            player.sendOverlayMessage(Component.translatable("message.principiamagica.meridian.aim_updated", current.describe()));
            return;
        }
        node.setAim(next);
        node.setSlipped(false);
        level.playSound(null, pos, SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 0.55F, step > 0 ? 1.3F : 0.95F);
        player.sendOverlayMessage(Component.translatable("message.principiamagica.meridian.aim_updated", next.describe()));
    }

    /**
     * Auto-aims {@code source} directly toward {@code target}'s optical center, snapping to the nearest quantised aim.
     *
     * @return true if the optic's aim was updated
     */
    public static boolean handleAutoAim(Level level, BlockPos sourcePos, OpticNode source, OpticNode target, ServerPlayer player) {
        if (!source.isAimable()) {
            return false;
        }
        OpticAim current = source.aim();
        if (current.locked() && !source.isSlipped()) {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.meridian.aim_locked"));
            level.playSound(null, sourcePos, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 0.4F, 1.4F);
            return false;
        }
        OpticAim next = OpticAim.aimAt(source.opticalCenter(), target.opticalCenter(), current.locked());
        source.setAim(next);
        source.setSlipped(false);

        OpticalTrace.Alignment alignment = OpticalTrace.checkAlignment(source.opticalCenter(), next.direction(), target.opticalCenter());
        switch (alignment) {
            case ALIGNED -> {
                level.playSound(null, sourcePos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.65F, 1.2F);
                player.sendOverlayMessage(Component.translatable("message.principiamagica.meridian.aim_updated", next.describe()));
            }
            case OUT_OF_RANGE -> {
                level.playSound(null, sourcePos, SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 0.6F, 0.8F);
                player.sendOverlayMessage(Component.translatable("message.principiamagica.meridian.aim_out_of_range", next.describe()));
            }
            case OFF_AXIS -> {
                level.playSound(null, sourcePos, SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 0.6F, 0.85F);
                player.sendOverlayMessage(Component.translatable("message.principiamagica.meridian.aim_off_axis", next.describe()));
            }
        }
        return true;
    }
}
