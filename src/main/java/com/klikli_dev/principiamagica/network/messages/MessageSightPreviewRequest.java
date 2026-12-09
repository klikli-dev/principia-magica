// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.sight.SightPreview;
import com.klikli_dev.principiamagica.network.Message;
import com.klikli_dev.principiamagica.network.Networking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/**
 * Sent when the Eye looks at a suspicious block, to ask what its find leans toward. The server answers with a {@link MessageSightPreview}, and
 * checks the request itself, see {@link SightPreview#read}.
 *
 * @param pos the position of the suspicious block
 */
public record MessageSightPreviewRequest(BlockPos pos) implements Message {

    public static final Type<MessageSightPreviewRequest> TYPE = new Type<>(PrincipiaMagica.loc("sight_preview_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MessageSightPreviewRequest> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, MessageSightPreviewRequest::pos,
            MessageSightPreviewRequest::new
    );

    @Override
    public void onServerReceived(MinecraftServer minecraftServer, ServerPlayer player) {
        // Always answer, a refused request answers with no lean, so the client does not ask again at once.
        Networking.sendTo(player, new MessageSightPreview(this.pos, SightPreview.read(player, this.pos)));
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
