// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardAccess;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardMenu;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/**
 * Asks the server to reopen an order board after world pick mode ends, using the same access check as opening it directly:
 * within normal reach of the board, or carrying the bound portable board in the board's dimension.
 *
 * @param access how the player reaches the board
 */
public record MessageOpenOrderBoard(BoardAccess access) implements Message {

    public static final Type<MessageOpenOrderBoard> TYPE = new Type<>(PrincipiaMagica.loc("open_order_board"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MessageOpenOrderBoard> STREAM_CODEC =
            BoardAccess.STREAM_CODEC.map(MessageOpenOrderBoard::new, MessageOpenOrderBoard::access);

    @Override
    public void onServerReceived(MinecraftServer minecraftServer, ServerPlayer player) {
        if (this.access.refusal(player).isPresent()) {
            return;
        }
        if (this.access.source() == BoardAccess.Source.CARRIED) {
            this.access.binding().ifPresent(binding -> OrderBoardMenu.openCarried(player, binding));
        } else {
            OrderBoardMenu.open(player, this.access.board());
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
