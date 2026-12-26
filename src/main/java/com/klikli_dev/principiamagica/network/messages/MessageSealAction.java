// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.seal.SealAction;
import com.klikli_dev.principiamagica.content.seal.SealMenu;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/**
 * An edit the seal screen asks the server for. The server applies it to the open {@link SealMenu}, and validates it there, see
 * {@link SealMenu#apply}.
 *
 * @param action the edit
 */
public record MessageSealAction(SealAction action) implements Message {

    public static final Type<MessageSealAction> TYPE = new Type<>(PrincipiaMagica.loc("seal_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MessageSealAction> STREAM_CODEC = SealAction.STREAM_CODEC.map(MessageSealAction::new, MessageSealAction::action);

    @Override
    public void onServerReceived(MinecraftServer minecraftServer, ServerPlayer player) {
        if (player.containerMenu instanceof SealMenu menu) {
            menu.apply(player, this.action);
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
