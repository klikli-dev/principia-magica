// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.libation.gauge.PrincipleGaugeMenu;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/**
 * Sets or clears the chain filter on the currently open {@link PrincipleGaugeMenu}.
 *
 * @param filter the chain filter to apply, or {@link Chain#EMPTY} to read the vessel's fill level
 */
public record MessageSetGaugeFilter(Chain filter) implements Message {

    public static final Type<MessageSetGaugeFilter> TYPE = new Type<>(PrincipiaMagica.loc("set_gauge_filter"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MessageSetGaugeFilter> STREAM_CODEC =
            Chain.STREAM_CODEC.map(MessageSetGaugeFilter::new, MessageSetGaugeFilter::filter);

    @Override
    public void onServerReceived(MinecraftServer minecraftServer, ServerPlayer player) {
        if (player.containerMenu instanceof PrincipleGaugeMenu menu) {
            menu.applyFilter(player, this.filter);
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
