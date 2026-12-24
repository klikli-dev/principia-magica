// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import com.klikli_dev.principiamagica.content.golem.workshop.board.client.ClientOrderBoard;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * The order board's snapshot, sent by the server to a player with the board open. Empty if the board has no workshop any more. The owner flag
 * says whether the player owns the workshop, which decides what the screen lets the player change. The client keeps the last one, see
 * {@link ClientOrderBoard}.
 *
 * @param snapshot the workshop as it is now, or empty
 * @param owner    whether the player owns the workshop
 */
public record MessageWorkshopSnapshot(Optional<WorkshopSnapshot> snapshot, boolean owner) implements Message {

    public static final Type<MessageWorkshopSnapshot> TYPE = new Type<>(PrincipiaMagica.loc("workshop_snapshot"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MessageWorkshopSnapshot> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(WorkshopSnapshot.STREAM_CODEC), MessageWorkshopSnapshot::snapshot,
            ByteBufCodecs.BOOL, MessageWorkshopSnapshot::owner,
            MessageWorkshopSnapshot::new);

    @Override
    public void onClientReceived(Minecraft minecraft, Player player) {
        ClientOrderBoard.receive(this.snapshot, this.owner);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
