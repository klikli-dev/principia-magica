// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.function.Function;

/**
 * What a part without a screen says when it is used: what it does in its workshop, or that it is not linked to one, on the action bar.
 */
public final class WorkshopPartHints {

    private WorkshopPartHints() {
    }

    /**
     * The use of a part block with an empty hand, or with an item that does nothing on it. A block or a stylus in the main hand does its own work and
     * gets no hint; every other item gets the hint and is still used.
     *
     * @param linked the hint of a part that belongs to the workshop
     * @return success for empty hands, so the hand swings, and pass while an item is held
     */
    public static InteractionResult use(Level level, BlockPos pos, Player player, Function<Workshop, Component> linked) {
        ItemStack held = player.getMainHandItem();
        if (held.getItem() instanceof BlockItem || held.getItem() instanceof StylusItem) {
            return InteractionResult.PASS;
        }

        if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.sendOverlayMessage(workshopOf(server, pos).map(linked)
                    .orElseGet(() -> Component.translatable("message.principiamagica.workshop.part.not_linked")));
        }
        return held.isEmpty() && player.getOffhandItem().isEmpty() ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    private static Optional<Workshop> workshopOf(ServerLevel level, BlockPos pos) {
        Workshops data = Workshops.of(level);
        if (!data.isLinkedPart(level.dimension(), pos)) {
            return Optional.empty();
        }
        return data.all().stream()
                .filter(workshop -> Productions.ownedBy(level, Optional.of(workshop))
                        && workshop.parts().stream().anyMatch(part -> part.pos().equals(pos)))
                .findFirst();
    }
}
