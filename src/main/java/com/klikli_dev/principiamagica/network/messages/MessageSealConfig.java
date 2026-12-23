// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.klikli_dev.principiamagica.content.seal.SealTarget;
import com.klikli_dev.principiamagica.content.seal.client.SealClientSync;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

/**
 * The config of a seal after an edit, sent to the player who has its settings open.
 *
 * @param target the seal, placed or held, see {@link SealTarget}
 * @param config its config after the edit
 */
public record MessageSealConfig(SealTarget target, SealConfig config) implements Message {

    public static final Type<MessageSealConfig> TYPE = new Type<>(PrincipiaMagica.loc("seal_config"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MessageSealConfig> STREAM_CODEC = StreamCodec.composite(
            SealTarget.STREAM_CODEC, MessageSealConfig::target,
            SealConfig.STREAM_CODEC, MessageSealConfig::config,
            MessageSealConfig::new
    );

    @Override
    public void onClientReceived(Minecraft minecraft, Player player) {
        SealClientSync.applyConfig(minecraft, this.target, this.config);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
