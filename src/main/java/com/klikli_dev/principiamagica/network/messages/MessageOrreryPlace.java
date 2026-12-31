// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.OrreryPlacementServer;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/**
 * Asks the server to place the held water clock or astrolabe ring at the ghost target. Carries only the target position; the
 * server checks the item in hand, reach, loaded chunk, replaceable block, build height, entity collision, spawn protection, adventure mode and
 * claims before going through the normal block item placement path.
 */
public record MessageOrreryPlace(BlockPos pos) implements Message {

    public static final Type<MessageOrreryPlace> TYPE = new Type<>(PrincipiaMagica.loc("orrery_place"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MessageOrreryPlace> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, MessageOrreryPlace::pos,
            MessageOrreryPlace::new
    );

    @Override
    public void onServerReceived(MinecraftServer minecraftServer, ServerPlayer player) {
        OrreryPlacementServer.placeAt(player, this.pos);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
