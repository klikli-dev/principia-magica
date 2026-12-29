// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopPreview;
import com.klikli_dev.principiamagica.content.golem.workshop.board.client.ClientOrderBoard;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * The server's answer to a preview request of the order board. It repeats the item and the amount asked for, so the screen drops an answer to a
 * request it no longer shows, see {@link ClientOrderBoard#preview}.
 *
 * @param item      the item the request asked for
 * @param requested the amount the request asked for
 * @param preview   the answer
 */
public record MessageWorkshopPreview(ItemStack item, int requested, WorkshopPreview preview) implements Message {

    public static final Type<MessageWorkshopPreview> TYPE = new Type<>(PrincipiaMagica.loc("workshop_preview"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MessageWorkshopPreview> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC, MessageWorkshopPreview::item,
            ByteBufCodecs.VAR_INT, MessageWorkshopPreview::requested,
            WorkshopPreview.STREAM_CODEC, MessageWorkshopPreview::preview,
            MessageWorkshopPreview::new);

    @Override
    public void onClientReceived(Minecraft minecraft, Player player) {
        ClientOrderBoard.preview(this.item, this.requested, this.preview);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
