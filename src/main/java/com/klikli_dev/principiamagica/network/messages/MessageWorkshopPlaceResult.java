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
 * The server's answer to a {@link MessageWorkshopPlace} request, sent for both acceptance and refusal so the client only plays feedback or shows
 * refusals once the server has decided. Does not alter how ordinary board actions report via {@link MessageWorkshopOutcome}.
 *
 * @param outcome the outcome of the world pick request
 */
public record MessageWorkshopPlaceResult(WorkshopBoardActions.Outcome outcome) implements Message {

    public static final Type<MessageWorkshopPlaceResult> TYPE = new Type<>(PrincipiaMagica.loc("workshop_place_result"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MessageWorkshopPlaceResult> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(i -> WorkshopBoardActions.Outcome.values()[Math.floorMod(i, WorkshopBoardActions.Outcome.values().length)],
                    WorkshopBoardActions.Outcome::ordinal), MessageWorkshopPlaceResult::outcome,
            MessageWorkshopPlaceResult::new);

    @Override
    public void onClientReceived(Minecraft minecraft, Player player) {
        ClientOrderBoard.pickResult(this.outcome);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
