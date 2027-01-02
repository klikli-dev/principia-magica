// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorEvents;
import com.klikli_dev.principiamagica.content.stylus.world.StylusPacketRateLimit;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/**
 * Client request to teleport to a Travel Anchor chosen from the Passage anchor chooser screen. Carries only the
 * target position; the server validates registration in the player's dimension, range, light, cooldown, headroom,
 * rate limit, and that the player holds Passage Solar or stands on an anchor with empty hands.
 */
public record MessagePassageAnchorTeleport(BlockPos target) implements Message {

    public static final Type<MessagePassageAnchorTeleport> TYPE = new Type<>(PrincipiaMagica.loc("passage_anchor_teleport"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MessagePassageAnchorTeleport> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, MessagePassageAnchorTeleport::target,
            MessagePassageAnchorTeleport::new
    );

    public MessagePassageAnchorTeleport {
        target = target.immutable();
    }

    @Override
    public void onServerReceived(MinecraftServer minecraftServer, ServerPlayer player) {
        if (!StylusPacketRateLimit.allowAnchorUse(player)) {
            return;
        }
        PassageAnchorEvents.handleTeleportRequest(player, this.target);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
