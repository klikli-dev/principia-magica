// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopTablets;
import com.klikli_dev.principiamagica.content.golem.workshop.board.client.ClientOrderBoard;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

/**
 * The result of moving recipe tablets from crafting golems to tablet shelves on the order board, sent to the player who triggered the action.
 *
 * @param result the counts and flags describing what happened
 */
public record MessageWorkshopMoveResult(WorkshopTablets.MoveResult result) implements Message {

    public static final Type<MessageWorkshopMoveResult> TYPE = new Type<>(PrincipiaMagica.loc("workshop_move_result"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MessageWorkshopMoveResult> STREAM_CODEC = StreamCodec.composite(
            WorkshopTablets.MoveResult.STREAM_CODEC, MessageWorkshopMoveResult::result,
            MessageWorkshopMoveResult::new);

    @Override
    public void onClientReceived(Minecraft minecraft, Player player) {
        ClientOrderBoard.moveResult(this.result);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
