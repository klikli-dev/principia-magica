// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.stylus.client.StylusChannelRenderer;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * One-off start/stop sync of a lamp or libation siphon channel. While active the client draws the siphon stream from
 * the synced use state of the player, so the stream has no per-tick beam packets.
 */
public record MessageStylusSiphon(UUID source, boolean active, double x, double y, double z, int rgbColor) implements Message {

    public static final Type<MessageStylusSiphon> TYPE = new Type<>(PrincipiaMagica.loc("stylus_siphon"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MessageStylusSiphon> STREAM_CODEC = StreamCodec.of(
            (buf, msg) -> {
                buf.writeUUID(msg.source);
                buf.writeBoolean(msg.active);
                buf.writeDouble(msg.x);
                buf.writeDouble(msg.y);
                buf.writeDouble(msg.z);
                ByteBufCodecs.VAR_INT.encode(buf, msg.rgbColor);
            },
            buf -> new MessageStylusSiphon(buf.readUUID(), buf.readBoolean(),
                    buf.readDouble(), buf.readDouble(), buf.readDouble(),
                    ByteBufCodecs.VAR_INT.decode(buf))
    );

    public static MessageStylusSiphon start(UUID source, Vec3 target, int rgbColor) {
        return new MessageStylusSiphon(source, true, target.x, target.y, target.z, rgbColor);
    }

    public static MessageStylusSiphon stop(UUID source) {
        return new MessageStylusSiphon(source, false, 0.0, 0.0, 0.0, 0);
    }

    @Override
    public void onClientReceived(Minecraft minecraft, Player player) {
        if (this.active) {
            StylusChannelRenderer.setSiphonTarget(this.source, new Vec3(this.x, this.y, this.z), this.rgbColor);
        } else {
            StylusChannelRenderer.clearSiphonTarget(this.source);
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
