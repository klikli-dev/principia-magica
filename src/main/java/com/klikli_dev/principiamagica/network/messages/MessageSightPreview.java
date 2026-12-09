// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.sight.SightPreview;
import com.klikli_dev.principiamagica.content.sight.SightPreview.Lean;
import com.klikli_dev.principiamagica.content.sight.client.SightPreviews;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * The server's answer to a {@link MessageSightPreviewRequest}: the lean of the suspicious block, or nothing if the request was refused.
 *
 * @param pos  the position of the block that was asked about
 * @param lean the lean of the block, empty if refused
 */
public record MessageSightPreview(BlockPos pos, Optional<Lean> lean) implements Message {

    public static final Type<MessageSightPreview> TYPE = new Type<>(PrincipiaMagica.loc("sight_preview"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MessageSightPreview> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, MessageSightPreview::pos,
            ByteBufCodecs.optional(Lean.STREAM_CODEC), MessageSightPreview::lean,
            MessageSightPreview::new
    );

    @Override
    public void onClientReceived(Minecraft minecraft, Player player) {
        SightPreviews.receive(this.pos, this.lean);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
