// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.workshop.client.WorkshopInfoCache;
import com.klikli_dev.principiamagica.content.golem.workshop.info.WorkshopInfo;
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
 * The server's answer to a {@link MessageWorkshopInfoRequest}: the snapshot of the block, or empty when there is nothing to say about
 * it. The client keeps only the snapshot of its current crosshair target, see {@link WorkshopInfoCache}.
 *
 * @param pos  the position the request asked about
 * @param info the snapshot, or empty
 */
public record MessageWorkshopInfo(BlockPos pos, Optional<WorkshopInfo> info) implements Message {

    public static final Type<MessageWorkshopInfo> TYPE = new Type<>(PrincipiaMagica.loc("workshop_info"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MessageWorkshopInfo> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, MessageWorkshopInfo::pos,
            ByteBufCodecs.optional(WorkshopInfo.STREAM_CODEC), MessageWorkshopInfo::info,
            MessageWorkshopInfo::new);

    @Override
    public void onClientReceived(Minecraft minecraft, Player player) {
        WorkshopInfoCache.answer(this.pos, this.info);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
