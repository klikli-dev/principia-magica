// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.readings.client.ClientReadings;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Sends the items a player has read, and the reading chains the player has spent, to the client, see {@link ClientReadings}.
 *
 * @param replace      true for a full sync, which replaces the client's items and spent chains. False for a delta, which adds the items
 *                     and spent chains to the ones the client knows.
 * @param items        the item ids.
 * @param spentChains  the chains of the spent readings.
 */
public record MessageSyncReadings(boolean replace, List<Identifier> items, List<Chain> spentChains) implements Message {

    public static final Type<MessageSyncReadings> TYPE = new Type<>(PrincipiaMagica.loc("sync_readings"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MessageSyncReadings> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL,
            MessageSyncReadings::replace,
            Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()),
            MessageSyncReadings::items,
            Chain.STREAM_CODEC.apply(ByteBufCodecs.list()),
            MessageSyncReadings::spentChains,
            MessageSyncReadings::new
    );

    public MessageSyncReadings {
        items = List.copyOf(items);
        spentChains = List.copyOf(spentChains);
    }

    @Override
    public void onClientReceived(Minecraft minecraft, Player player) {
        ClientReadings.accept(this);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
