// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorColor;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorEvents;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorIcon;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchors;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/**
 * Client request to update a Travel Anchor's custom name, icon and colour from the edit screen.
 * The server validates reach, loaded state, block type, permissions, name length, icon id, colour range and rate limit.
 */
public record MessageUpdatePassageAnchor(BlockPos pos, String name, String icon, int color) implements Message {

    /**
     * Allow slightly more than MAX_NAME_LENGTH on the wire so the server handler explicitly rejects over-long names
     * instead of failing packet decoding silently.
     */
    private static final int WIRE_MAX_NAME_LENGTH = PassageAnchors.MAX_NAME_LENGTH * 2;

    public static final Type<MessageUpdatePassageAnchor> TYPE = new Type<>(PrincipiaMagica.loc("update_passage_anchor"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MessageUpdatePassageAnchor> STREAM_CODEC =
            StreamCodec.composite(
                    BlockPos.STREAM_CODEC, MessageUpdatePassageAnchor::pos,
                    ByteBufCodecs.stringUtf8(WIRE_MAX_NAME_LENGTH), MessageUpdatePassageAnchor::name,
                    ByteBufCodecs.stringUtf8(PassageAnchorIcon.MAX_ID_LENGTH), MessageUpdatePassageAnchor::icon,
                    ByteBufCodecs.INT, MessageUpdatePassageAnchor::color,
                    MessageUpdatePassageAnchor::new
            );

    public MessageUpdatePassageAnchor(BlockPos pos, String name, String icon) {
        this(pos, name, icon, PassageAnchorColor.DEFAULT);
    }

    @Override
    public void onServerReceived(MinecraftServer server, ServerPlayer player) {
        PassageAnchorEvents.handleUpdateRequest(player, this.pos, this.name, this.icon, this.color);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
