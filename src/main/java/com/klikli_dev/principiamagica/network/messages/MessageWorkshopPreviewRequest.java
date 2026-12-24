// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardMenu;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * The order board's screen asks the server for the preview of an order: the ingredients of the item's crafts for the amount. The server answers the
 * player who asks with a {@link MessageWorkshopPreview}, unless the player has no board open.
 *
 * @param item   the item of the order
 * @param amount the amount of the order
 */
public record MessageWorkshopPreviewRequest(ItemStack item, int amount) implements Message {

    public static final Type<MessageWorkshopPreviewRequest> TYPE = new Type<>(PrincipiaMagica.loc("workshop_preview_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MessageWorkshopPreviewRequest> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC, MessageWorkshopPreviewRequest::item,
            ByteBufCodecs.VAR_INT, MessageWorkshopPreviewRequest::amount,
            MessageWorkshopPreviewRequest::new);

    @Override
    public void onServerReceived(MinecraftServer minecraftServer, ServerPlayer player) {
        if (player.containerMenu instanceof OrderBoardMenu menu) {
            menu.requestPreview(player, this.item, this.amount);
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
