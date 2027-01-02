// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksClientBridge;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/**
 * Broadcasts a warded block hit flare to nearby clients. The hit point is encoded relative to the block (0..1 per
 * axis) and the face selects the plane on which the ripple and ward seal decal are drawn.
 */
public record MessageWardHit(BlockPos pos, Direction face, float localX, float localY, float localZ) implements Message {

    public static final Type<MessageWardHit> TYPE = new Type<>(PrincipiaMagica.loc("ward_hit"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MessageWardHit> STREAM_CODEC = StreamCodec.of(
            (buf, msg) -> {
                BlockPos.STREAM_CODEC.encode(buf, msg.pos);
                Direction.STREAM_CODEC.encode(buf, msg.face);
                buf.writeFloat(msg.localX);
                buf.writeFloat(msg.localY);
                buf.writeFloat(msg.localZ);
            },
            buf -> new MessageWardHit(
                    BlockPos.STREAM_CODEC.decode(buf),
                    Direction.STREAM_CODEC.decode(buf),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat()
            )
    );

    public static MessageWardHit of(BlockPos pos, Direction face, Vec3 hitPoint) {
        return new MessageWardHit(pos.immutable(), face,
                (float) (hitPoint.x - pos.getX()),
                (float) (hitPoint.y - pos.getY()),
                (float) (hitPoint.z - pos.getZ()));
    }

    @Override
    public void onClientReceived(Minecraft minecraft, Player player) {
        WardedBlocksClientBridge.receiveHit(this.pos, this.face, this.localX, this.localY, this.localZ);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
