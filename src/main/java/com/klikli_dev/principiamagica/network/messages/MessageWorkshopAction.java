// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardMenu;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.codec.StreamCodec;
import org.jetbrains.annotations.NotNull;

/**
 * One action from the order board's screen, sent to the server. The server applies it to the board the player has open, and validates all of it:
 * see {@link OrderBoardMenu#apply}.
 *
 * @param action the action
 */
public record MessageWorkshopAction(WorkshopAction action) implements Message {

    public static final Type<MessageWorkshopAction> TYPE = new Type<>(PrincipiaMagica.loc("workshop_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MessageWorkshopAction> STREAM_CODEC =
            WorkshopAction.STREAM_CODEC.map(MessageWorkshopAction::new, MessageWorkshopAction::action);

    @Override
    public void onServerReceived(MinecraftServer minecraftServer, ServerPlayer player) {
        if (player.containerMenu instanceof OrderBoardMenu menu) {
            menu.apply(player, this.action);
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
