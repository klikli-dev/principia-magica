// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.stylus.client.ClientPassageAnchors;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorData;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Replaces the Travel Anchors known to a client with the full list of its current dimension. Sent on login, respawn and
 * dimension change in batches so large dimensions never exceed the packet entry limit; later changes arrive as
 * {@link MessagePassageAnchorDelta}.
 */
public record MessageSyncPassageAnchors(List<PassageAnchorData.AnchorEntry> entries, int batch, int batches)
        implements Message {

    public static final int MAX_BATCH_ENTRIES = 512;

    public static final Type<MessageSyncPassageAnchors> TYPE = new Type<>(PrincipiaMagica.loc("sync_passage_anchors"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MessageSyncPassageAnchors> STREAM_CODEC =
            StreamCodec.composite(
                    PassageAnchorData.AnchorEntry.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_BATCH_ENTRIES)),
                    MessageSyncPassageAnchors::entries,
                    ByteBufCodecs.VAR_INT, MessageSyncPassageAnchors::batch,
                    ByteBufCodecs.VAR_INT, MessageSyncPassageAnchors::batches,
                    MessageSyncPassageAnchors::new
            );

    /**
     * Creates a single-message sync for a small list. Larger lists must use {@link #batches(List)}.
     */
    public static MessageSyncPassageAnchors of(List<PassageAnchorData.AnchorEntry> entries) {
        List<PassageAnchorData.AnchorEntry> copy = List.copyOf(entries);
        if (copy.size() > MAX_BATCH_ENTRIES) {
            throw new IllegalArgumentException("Use batches() for more than " + MAX_BATCH_ENTRIES + " anchors");
        }
        return new MessageSyncPassageAnchors(copy, 0, 1);
    }

    /**
     * Splits a full anchor list into network-sized batches. An empty list still sends one empty batch so the client
     * clears its cache.
     */
    public static List<MessageSyncPassageAnchors> batches(List<PassageAnchorData.AnchorEntry> entries) {
        if (entries.isEmpty()) {
            return List.of(new MessageSyncPassageAnchors(List.of(), 0, 1));
        }
        int batchCount = (entries.size() + MAX_BATCH_ENTRIES - 1) / MAX_BATCH_ENTRIES;
        List<MessageSyncPassageAnchors> messages = new ArrayList<>(batchCount);
        for (int batch = 0; batch < batchCount; batch++) {
            int from = batch * MAX_BATCH_ENTRIES;
            int to = Math.min(entries.size(), from + MAX_BATCH_ENTRIES);
            messages.add(new MessageSyncPassageAnchors(List.copyOf(entries.subList(from, to)), batch, batchCount));
        }
        return messages;
    }

    @Override
    public void onClientReceived(Minecraft minecraft, Player player) {
        if (this.entries == null || this.entries.size() > MAX_BATCH_ENTRIES
                || this.batches <= 0 || this.batch < 0 || this.batch >= this.batches) {
            return;
        }
        ClientPassageAnchors.receiveBatch(this.entries, this.batch, this.batches);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
