// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.stylus.client.StylusPulseRenderer;
import com.klikli_dev.principiamagica.content.stylus.item.StylusVfxKind;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/**
 * Renders a transient world-space Casting Stylus effect (an expanding ring wave or a seal mark) on nearby clients.
 */
public record MessageStylusPulse(double x, double y, double z, float radius, int rgbColor, int durationTicks,
                                  int kindOrdinal) implements Message {

    public static final Type<MessageStylusPulse> TYPE = new Type<>(PrincipiaMagica.loc("stylus_pulse"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MessageStylusPulse> STREAM_CODEC = StreamCodec.of(
            (buf, msg) -> {
                buf.writeDouble(msg.x);
                buf.writeDouble(msg.y);
                buf.writeDouble(msg.z);
                buf.writeFloat(msg.radius);
                ByteBufCodecs.VAR_INT.encode(buf, msg.rgbColor);
                ByteBufCodecs.VAR_INT.encode(buf, msg.durationTicks);
                ByteBufCodecs.VAR_INT.encode(buf, msg.kindOrdinal);
            },
            buf -> {
                double x = buf.readDouble();
                double y = buf.readDouble();
                double z = buf.readDouble();
                float radius = buf.readFloat();
                int rgb = ByteBufCodecs.VAR_INT.decode(buf);
                int duration = ByteBufCodecs.VAR_INT.decode(buf);
                int kind = ByteBufCodecs.VAR_INT.decode(buf);
                return new MessageStylusPulse(x, y, z, radius, rgb, duration, kind);
            }
    );

    public static MessageStylusPulse of(Vec3 center, float radius, int rgbColor, int durationTicks, StylusVfxKind kind) {
        return new MessageStylusPulse(center.x, center.y, center.z, radius, rgbColor, durationTicks, kind.ordinal());
    }

    @Override
    public void onClientReceived(Minecraft minecraft, Player player) {
        StylusVfxKind[] kinds = StylusVfxKind.values();
        StylusVfxKind kind = kinds[Math.clamp(this.kindOrdinal, 0, kinds.length - 1)];
        StylusPulseRenderer.addPulse(new Vec3(this.x, this.y, this.z), this.radius, this.rgbColor, this.durationTicks, kind);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
