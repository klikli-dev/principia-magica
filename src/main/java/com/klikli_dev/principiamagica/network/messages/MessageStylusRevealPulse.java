// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.sight.SightPulse;
import com.klikli_dev.principiamagica.content.sight.client.SightGlints;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Hands the hits of a Revealing Pulse to the caster's client, where they glint for a timed duration independently of
 * the Sight effect.
 */
public record MessageStylusRevealPulse(List<Entry> entries, int durationTicks) implements Message {

    public record Entry(BlockPos pos, int categoryOrdinal) {

        public static final StreamCodec<RegistryFriendlyByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Entry::pos,
                ByteBufCodecs.VAR_INT, Entry::categoryOrdinal,
                Entry::new
        );
    }

    public static final Type<MessageStylusRevealPulse> TYPE = new Type<>(PrincipiaMagica.loc("stylus_reveal_pulse"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MessageStylusRevealPulse> STREAM_CODEC = StreamCodec.composite(
            Entry.STREAM_CODEC.apply(ByteBufCodecs.list()), MessageStylusRevealPulse::entries,
            ByteBufCodecs.VAR_INT, MessageStylusRevealPulse::durationTicks,
            MessageStylusRevealPulse::new
    );

    public static MessageStylusRevealPulse of(List<SightPulse.Hit> hits, int durationTicks) {
        List<Entry> entries = new ArrayList<>(hits.size());
        for (SightPulse.Hit hit : hits) {
            entries.add(new Entry(hit.pos(), hit.category().ordinal()));
        }
        return new MessageStylusRevealPulse(entries, durationTicks);
    }

    @Override
    public void onClientReceived(Minecraft minecraft, Player player) {
        List<SightPulse.Hit> hits = new ArrayList<>(this.entries.size());
        SightPulse.Category[] categories = SightPulse.Category.values();
        for (Entry entry : this.entries) {
            int index = Math.clamp(entry.categoryOrdinal(), 0, categories.length - 1);
            hits.add(new SightPulse.Hit(entry.pos(), categories[index]));
        }
        SightGlints.setPulseGlints(hits, this.durationTicks);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
