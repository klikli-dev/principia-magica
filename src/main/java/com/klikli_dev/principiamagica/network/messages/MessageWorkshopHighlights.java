// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.workshop.client.WorkshopHighlights;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;

/**
 * Sent to a player whose hand holds a stylus with a workshop selected: the board of the workshop and its linked parts, so the parts can glow. Empty when the
 * selection is cleared, or the workshop is gone. The board carries its dimension: the client shows nothing in another dimension. See WorkshopSelection.
 *
 * @param board the board of the selected workshop with its dimension, empty if there is none
 * @param parts the parts the workshop links, in link order
 */
public record MessageWorkshopHighlights(Optional<GlobalPos> board, List<BlockPos> parts) implements Message {

    public static final Type<MessageWorkshopHighlights> TYPE = new Type<>(PrincipiaMagica.loc("workshop_highlights"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MessageWorkshopHighlights> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(GlobalPos.STREAM_CODEC), MessageWorkshopHighlights::board,
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()), MessageWorkshopHighlights::parts,
            MessageWorkshopHighlights::new
    );

    @Override
    public void onClientReceived(Minecraft minecraft, Player player) {
        WorkshopHighlights.receive(this.board, this.parts);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
