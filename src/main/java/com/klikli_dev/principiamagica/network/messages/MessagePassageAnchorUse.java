// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorEvents;
import com.klikli_dev.principiamagica.content.stylus.world.StylusPacketRateLimit;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/**
 * Client request for standalone Travel Anchor travel with an empty hand. The client sends this because vanilla does not
 * send a use packet for an empty hand on air or on a distant target; the server re-validates everything, including
 * standing on an anchor, range and the shared aim function.
 */
public record MessagePassageAnchorUse() implements Message {

    public static final Type<MessagePassageAnchorUse> TYPE = new Type<>(PrincipiaMagica.loc("passage_anchor_use"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MessagePassageAnchorUse> STREAM_CODEC =
            StreamCodec.unit(new MessagePassageAnchorUse());

    @Override
    public void onServerReceived(MinecraftServer minecraftServer, ServerPlayer player) {
        if (!StylusPacketRateLimit.allowAnchorUse(player)) {
            return;
        }
        PassageAnchorEvents.tryStandaloneTeleport(player);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
