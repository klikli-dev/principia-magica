// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineSide;
import com.klikli_dev.principiamagica.content.golem.workshop.client.WorkshopHighlights;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
 * Sent to a player whose hand holds a stylus with a workshop selected: the board of the workshop and its linked parts, so the parts can glow, and the
 * role of each face of its marked machines, so the faces show their roles. Empty when the selection is cleared, or the workshop is gone. The board
 * carries its dimension: the client shows nothing in another dimension. See WorkshopSelection.
 *
 * @param board the board of the selected workshop with its dimension, empty if there is none
 * @param parts the parts the workshop links, in link order
 * @param faces the role of every face of every marked machine among the parts
 */
public record MessageWorkshopHighlights(Optional<GlobalPos> board, List<BlockPos> parts, List<Face> faces) implements Message {

    /**
     * The role of one face of a marked machine.
     *
     * @param machine the machine's position
     * @param side    the face of the machine's block
     * @param role    the face's role
     */
    public record Face(BlockPos machine, Direction side, MachineSide role) {

        public static final StreamCodec<RegistryFriendlyByteBuf, Face> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Face::machine,
                Direction.STREAM_CODEC, Face::side,
                MachineSide.STREAM_CODEC, Face::role,
                Face::new
        );
    }

    public static final Type<MessageWorkshopHighlights> TYPE = new Type<>(PrincipiaMagica.loc("workshop_highlights"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MessageWorkshopHighlights> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(GlobalPos.STREAM_CODEC), MessageWorkshopHighlights::board,
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()), MessageWorkshopHighlights::parts,
            Face.STREAM_CODEC.apply(ByteBufCodecs.list()), MessageWorkshopHighlights::faces,
            MessageWorkshopHighlights::new
    );

    @Override
    public void onClientReceived(Minecraft minecraft, Player player) {
        WorkshopHighlights.receive(this.board, this.parts, this.faces);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
