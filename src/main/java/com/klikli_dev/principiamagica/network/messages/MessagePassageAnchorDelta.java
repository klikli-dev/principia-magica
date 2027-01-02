// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.stylus.client.ClientPassageAnchors;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorData;
import com.klikli_dev.principiamagica.network.Message;
import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

/**
 * A single Travel Anchor add, rename or remove sent after the client received the full dimension list.
 */
public record MessagePassageAnchorDelta(Op op, PassageAnchorData.AnchorEntry entry) implements Message {

    public enum Op {
        ADD,
        REMOVE,
        RENAME;

        public static final StreamCodec<ByteBuf, Op> STREAM_CODEC =
                ByteBufCodecs.VAR_INT.map(i -> values()[Math.clamp(i, 0, values().length - 1)], Enum::ordinal);
    }

    public static final Type<MessagePassageAnchorDelta> TYPE = new Type<>(PrincipiaMagica.loc("passage_anchor_delta"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MessagePassageAnchorDelta> STREAM_CODEC = StreamCodec.composite(
            Op.STREAM_CODEC, MessagePassageAnchorDelta::op,
            PassageAnchorData.AnchorEntry.STREAM_CODEC, MessagePassageAnchorDelta::entry,
            MessagePassageAnchorDelta::new
    );

    public static MessagePassageAnchorDelta of(Op op, PassageAnchorData.AnchorEntry entry) {
        return new MessagePassageAnchorDelta(op, entry);
    }

    @Override
    public void onClientReceived(Minecraft minecraft, Player player) {
        if (this.op == null || this.entry == null || this.entry.pos() == null || !isValidPos(this.entry.pos())) {
            return;
        }
        ClientPassageAnchors.applyDelta(this.op, this.entry);
    }

    private static boolean isValidPos(BlockPos pos) {
        return Math.abs(pos.getX()) <= 30000000 && Math.abs(pos.getZ()) <= 30000000
                && Math.abs(pos.getY()) <= 20000000;
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
