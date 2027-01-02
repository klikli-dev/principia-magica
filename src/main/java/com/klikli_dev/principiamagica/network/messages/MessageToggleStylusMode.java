// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusData;
import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import com.klikli_dev.principiamagica.content.stylus.world.StylusPacketRateLimit;
import com.klikli_dev.principiamagica.network.Message;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * Toggles between Solar and Lunar mode on a held Casting Stylus.
 */
public record MessageToggleStylusMode() implements Message {

    public static final Type<MessageToggleStylusMode> TYPE = new Type<>(PrincipiaMagica.loc("toggle_stylus_mode"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MessageToggleStylusMode> STREAM_CODEC =
            StreamCodec.unit(new MessageToggleStylusMode());

    @Override
    public void onServerReceived(MinecraftServer minecraftServer, ServerPlayer player) {
        if (!StylusPacketRateLimit.allowToggleMode(player)) {
            return;
        }
        ItemStack stylus = CastingStylusData.heldStylus(player);
        if (stylus == null) {
            return;
        }
        CastingStylusData.toggleMode(stylus);
        StylusLightMode mode = CastingStylusData.activeMode(stylus);
        player.level().playSound(null, player.blockPosition(), SoundRegistry.STYLUS_SELECT.get(),
                SoundSource.PLAYERS, 0.55F, mode == StylusLightMode.SOLAR ? 1.3F : 0.85F);
        player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.mode_switched", mode.displayName()));
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
