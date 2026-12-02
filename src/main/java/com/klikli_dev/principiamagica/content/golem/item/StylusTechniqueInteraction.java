// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.item;

import com.klikli_dev.principiamagica.content.chain.Technique;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Stylus gestures on machines, for a sneaking click that is not claimed by the golem on the stylus (see {@link StylusItem#useOn}).
 * A vessel with more than one technique cycles its technique. Machines without techniques are not handled, so the click keeps its
 * golem meaning.
 */
final class StylusTechniqueInteraction {

    private StylusTechniqueInteraction() {
    }

    /**
     * @return whether the click was a technique gesture on a machine, and was handled
     */
    static boolean interact(ServerLevel level, ServerPlayer player, BlockPos pos) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof VesselBlockEntity vessel && vessel.properties().hasTechniques()) {
            boolean progressed = vessel.hasPassProgress();
            Technique technique = vessel.cycleTechnique();
            // The technique change resets the pass progress, the message says so when there was progress to lose
            return cycle(level, player, pos, technique, progressed);
        }
        return false;
    }

    private static boolean cycle(ServerLevel level, ServerPlayer player, BlockPos pos, Technique technique, boolean progressed) {
        level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 1.0F, 1.0F);
        Component name = Component.translatable("technique.principiamagica." + technique.key());
        player.sendOverlayMessage(Component.translatable(progressed
                ? "message.principiamagica.stylus.technique_set_reset"
                : "message.principiamagica.stylus.technique_set", name));
        return true;
    }
}
