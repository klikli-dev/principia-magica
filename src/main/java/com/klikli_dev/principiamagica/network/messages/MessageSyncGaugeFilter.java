// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.libation.gauge.PrincipleGaugeMenu;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Syncs the accepted chain filter back to the player with an open {@link PrincipleGaugeMenu}.
 *
 * @param filter the active chain filter, or {@link Chain#EMPTY} for fill level
 */
public record MessageSyncGaugeFilter(Chain filter) implements Message {

    public static final Type<MessageSyncGaugeFilter> TYPE = new Type<>(PrincipiaMagica.loc("sync_gauge_filter"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MessageSyncGaugeFilter> STREAM_CODEC =
            Chain.STREAM_CODEC.map(MessageSyncGaugeFilter::new, MessageSyncGaugeFilter::filter);

    @Override
    public void onClientReceived(Minecraft minecraft, Player player) {
        if (player != null && player.containerMenu instanceof PrincipleGaugeMenu menu) {
            menu.setClientFilter(this.filter);
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
