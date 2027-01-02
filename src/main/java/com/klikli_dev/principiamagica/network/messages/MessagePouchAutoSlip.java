// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.stylus.pouch.LensPouchMenu;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/**
 * A validated server action from the Lens Pouch screen header: sets the Auto-Slip flag on the open pouch after
 * validating that the menu still points at a Lens Pouch item.
 */
public record MessagePouchAutoSlip(boolean autoSlip) implements Message {

    public static final Type<MessagePouchAutoSlip> TYPE = new Type<>(PrincipiaMagica.loc("pouch_auto_slip"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MessagePouchAutoSlip> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, MessagePouchAutoSlip::autoSlip,
            MessagePouchAutoSlip::new
    );

    @Override
    public void onServerReceived(MinecraftServer minecraftServer, ServerPlayer player) {
        if (player.containerMenu instanceof LensPouchMenu menu) {
            menu.setAutoSlip(player, this.autoSlip);
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
