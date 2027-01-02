// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.stylus.client.StylusChannelRenderer;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * One-off Cleaving cut-progress sync for the glowing cut lines at the mined block. Stage -1 clears the overlay.
 */
public record MessageStylusCut(UUID source, BlockPos pos, int stage) implements Message {

    public static final Type<MessageStylusCut> TYPE = new Type<>(PrincipiaMagica.loc("stylus_cut"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MessageStylusCut> STREAM_CODEC = StreamCodec.of(
            (buf, msg) -> {
                buf.writeUUID(msg.source);
                BlockPos.STREAM_CODEC.encode(buf, msg.pos);
                ByteBufCodecs.VAR_INT.encode(buf, msg.stage);
            },
            buf -> new MessageStylusCut(buf.readUUID(), BlockPos.STREAM_CODEC.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf))
    );

    @Override
    public void onClientReceived(Minecraft minecraft, Player player) {
        if (this.stage < 0) {
            StylusChannelRenderer.clearCut(this.source, this.pos);
        } else {
            StylusChannelRenderer.setCut(this.source, this.pos, this.stage);
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
