// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletMenu;
import com.klikli_dev.principiamagica.content.golem.item.MachineTabletAction;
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
 * @param action the edit of the machine form
 */
public record MessageMachineTabletAction(MachineTabletAction action) implements Message {

    public static final Type<MessageMachineTabletAction> TYPE = new Type<>(PrincipiaMagica.loc("machine_tablet_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MessageMachineTabletAction> STREAM_CODEC = MachineTabletAction.STREAM_CODEC.map(MessageMachineTabletAction::new, MessageMachineTabletAction::action);

    @Override
    public void onServerReceived(MinecraftServer minecraftServer, ServerPlayer player) {
        if (player.containerMenu instanceof RecipeTabletMenu menu) {
            menu.applyMachine(player, this.action);
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
