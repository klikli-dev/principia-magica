// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorEvents;
import com.klikli_dev.principiamagica.content.stylus.world.StylusPacketRateLimit;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/**
 * Client request for vertical Travel Anchor elevator travel (jump = up, crouch = down). Carries only the direction;
 * the server checks that the player stands on an anchor, verifies eligibility and rate limit, and selects the target.
 */
public record MessagePassageAnchorElevator(boolean up) implements Message {

    public static final Type<MessagePassageAnchorElevator> TYPE =
            new Type<>(PrincipiaMagica.loc("passage_anchor_elevator"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MessagePassageAnchorElevator> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.BOOL, MessagePassageAnchorElevator::up,
                    MessagePassageAnchorElevator::new
            );

    @Override
    public void onServerReceived(MinecraftServer minecraftServer, ServerPlayer player) {
        if (!StylusPacketRateLimit.allowAnchorUse(player)) {
            return;
        }
        PassageAnchorEvents.tryElevatorTeleport(player, this.up);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
