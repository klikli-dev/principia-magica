// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardAccess;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions;
import com.klikli_dev.principiamagica.network.Message;
import com.klikli_dev.principiamagica.network.Networking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * Sent from the client's world pick mode to set a workshop's delivery or pickup chest (or clear it to automatic when empty).
 * The server checks owner, board distance (up to 64 blocks or carried portable board), container loaded, reach and validity.
 *
 * @param access    how the player reaches the board
 * @param kind      delivery or pickup
 * @param container the chosen chest position, or empty for automatic / same chest as delivery
 */
public record MessageWorkshopPlace(BoardAccess access, WorkshopBoardActions.PlaceKind kind, Optional<BlockPos> container) implements Message {

    public static final Type<MessageWorkshopPlace> TYPE = new Type<>(PrincipiaMagica.loc("workshop_place"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MessageWorkshopPlace> STREAM_CODEC = StreamCodec.composite(
            BoardAccess.STREAM_CODEC, MessageWorkshopPlace::access,
            WorkshopBoardActions.PlaceKind.STREAM_CODEC, MessageWorkshopPlace::kind,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), MessageWorkshopPlace::container,
            MessageWorkshopPlace::new
    );

    @Override
    public void onServerReceived(MinecraftServer minecraftServer, ServerPlayer player) {
        WorkshopBoardActions.Outcome outcome = WorkshopBoardActions.setPlaceFromWorld(player, this.access, this.kind, this.container);
        Networking.sendTo(player, new MessageWorkshopPlaceResult(outcome));
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
