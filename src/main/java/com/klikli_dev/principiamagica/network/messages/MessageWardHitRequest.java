// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.stylus.world.StylusPacketRateLimit;
import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/**
 * Sent by a client that rendered its own warded block hit flare, so the server can broadcast the same throttled flare
 * to nearby players without echoing it back to the attacker.
 */
public record MessageWardHitRequest(BlockPos pos, Direction face, float localX, float localY, float localZ) implements Message {

    public static final Type<MessageWardHitRequest> TYPE = new Type<>(PrincipiaMagica.loc("ward_hit_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MessageWardHitRequest> STREAM_CODEC = StreamCodec.of(
            (buf, msg) -> {
                BlockPos.STREAM_CODEC.encode(buf, msg.pos);
                Direction.STREAM_CODEC.encode(buf, msg.face);
                buf.writeFloat(msg.localX);
                buf.writeFloat(msg.localY);
                buf.writeFloat(msg.localZ);
            },
            buf -> new MessageWardHitRequest(
                    BlockPos.STREAM_CODEC.decode(buf),
                    Direction.STREAM_CODEC.decode(buf),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat()
            )
    );

    public static MessageWardHitRequest of(BlockPos pos, Direction face, float localX, float localY, float localZ) {
        return new MessageWardHitRequest(pos.immutable(), face, localX, localY, localZ);
    }

    @Override
    public void onServerReceived(MinecraftServer minecraftServer, ServerPlayer player) {
        if (!StylusPacketRateLimit.allowWardHit(player)) {
            return;
        }
        WardedBlocksData.handleHitRequest(player, this.pos, this.face, this.localX, this.localY, this.localZ);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
