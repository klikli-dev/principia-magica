// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions;
import com.klikli_dev.principiamagica.content.golem.workshop.board.client.ClientOrderBoard;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Why an action of the order board was refused, sent by the server to the player who made it, so the screen can say so.
 *
 * @param outcome the outcome of the action; the server does not send a done or a none outcome
 */
public record MessageWorkshopOutcome(WorkshopBoardActions.Outcome outcome) implements Message {

    public static final Type<MessageWorkshopOutcome> TYPE = new Type<>(PrincipiaMagica.loc("workshop_outcome"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MessageWorkshopOutcome> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(i -> WorkshopBoardActions.Outcome.values()[Math.floorMod(i, WorkshopBoardActions.Outcome.values().length)],
                    WorkshopBoardActions.Outcome::ordinal), MessageWorkshopOutcome::outcome,
            MessageWorkshopOutcome::new);

    @Override
    public void onClientReceived(Minecraft minecraft, Player player) {
        ClientOrderBoard.refused(this.outcome);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
