// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.stylus.client.StylusBeamRenderer;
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
 * Renders a brief world-space light beam between two points on tracking clients. Carries the caster and whether the
 * stylus tip is the end of the beam, so the caster's own client can replace the server tip with the first-person lens
 * position while every other viewer keeps the server origin.
 */
public record MessageStylusBeam(double fromX, double fromY, double fromZ,
                                double toX, double toY, double toZ,
                                int rgbColor, int durationTicks,
                                UUID source, boolean stylusAtEnd) implements Message {

    public static final Type<MessageStylusBeam> TYPE = new Type<>(PrincipiaMagica.loc("stylus_beam"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MessageStylusBeam> STREAM_CODEC = StreamCodec.of(
            (buf, msg) -> {
                buf.writeDouble(msg.fromX);
                buf.writeDouble(msg.fromY);
                buf.writeDouble(msg.fromZ);
                buf.writeDouble(msg.toX);
                buf.writeDouble(msg.toY);
                buf.writeDouble(msg.toZ);
                ByteBufCodecs.VAR_INT.encode(buf, msg.rgbColor);
                ByteBufCodecs.VAR_INT.encode(buf, msg.durationTicks);
                buf.writeUUID(msg.source);
                buf.writeBoolean(msg.stylusAtEnd);
            }, buf -> new MessageStylusBeam(
                    buf.readDouble(), buf.readDouble(), buf.readDouble(),
                    buf.readDouble(), buf.readDouble(), buf.readDouble(),
                    ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    buf.readUUID(), buf.readBoolean())
    );

    public MessageStylusBeam(UUID source, Vec3 from, Vec3 to, int rgbColor, int durationTicks, boolean stylusAtEnd) {
        this(from.x, from.y, from.z, to.x, to.y, to.z, rgbColor, durationTicks, source, stylusAtEnd);
    }

    @Override
    public void onClientReceived(Minecraft minecraft, Player player) {
        StylusBeamRenderer.addBeam(
                this.source,
                new Vec3(this.fromX, this.fromY, this.fromZ),
                new Vec3(this.toX, this.toY, this.toZ),
                this.rgbColor,
                this.durationTicks,
                this.stylusAtEnd);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
