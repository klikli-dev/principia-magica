// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletMenu;
import com.klikli_dev.principiamagica.content.golem.item.TabletAction;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/**
 * An edit the Recipe Tablet screen asks the server for. The server applies it to the open {@link RecipeTabletMenu}, see
 * {@link RecipeTabletMenu#apply}.
 *
 * @param action the edit
 */
public record MessageTabletAction(TabletAction action) implements Message {

    public static final Type<MessageTabletAction> TYPE = new Type<>(PrincipiaMagica.loc("tablet_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MessageTabletAction> STREAM_CODEC = TabletAction.STREAM_CODEC.map(MessageTabletAction::new, MessageTabletAction::action);

    @Override
    public void onServerReceived(MinecraftServer minecraftServer, ServerPlayer player) {
        if (player.containerMenu instanceof RecipeTabletMenu menu) {
            menu.apply(player, this.action);
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
