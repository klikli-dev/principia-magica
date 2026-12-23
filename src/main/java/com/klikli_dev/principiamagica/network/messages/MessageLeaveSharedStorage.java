// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.menu.GolemCommands;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/**
 * Sent by the job tab's leave button to disconnect a golem from its shared storage.
 */
public record MessageLeaveSharedStorage(int entityId) implements Message {

    public static final Type<MessageLeaveSharedStorage> TYPE = new Type<>(PrincipiaMagica.loc("leave_shared_storage"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MessageLeaveSharedStorage> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MessageLeaveSharedStorage::entityId,
            MessageLeaveSharedStorage::new
    );

    @Override
    public void onServerReceived(MinecraftServer minecraftServer, ServerPlayer player) {
        GolemCommands.findOwnedGolem(player, this.entityId).ifPresent(golem -> GolemCommands.leaveSharedStorage(player, golem));
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
