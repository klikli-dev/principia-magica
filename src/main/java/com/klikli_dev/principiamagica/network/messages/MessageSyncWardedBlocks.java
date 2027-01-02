// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.network.messages;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksClientBridge;
import com.klikli_dev.principiamagica.network.Message;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Ward data for one chunk. A snapshot replaces every ward in the chunk (sent when a player starts watching the chunk);
 * a delta adds and removes individual positions (sent to players tracking the chunk whenever a ward changes). Only
 * the positions are sent, compactly encoded relative to the chunk, because the client only needs to know which blocks
 * are warded.
 */
public record MessageSyncWardedBlocks(ChunkPos chunk, boolean snapshot, List<BlockPos> added, List<BlockPos> removed)
        implements Message {

    private static final int MAX_ENTRIES_PER_MESSAGE = 16384;

    public static final Type<MessageSyncWardedBlocks> TYPE = new Type<>(PrincipiaMagica.loc("sync_warded_blocks"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MessageSyncWardedBlocks> STREAM_CODEC = StreamCodec.of(
            (buf, msg) -> {
                ChunkPos.STREAM_CODEC.encode(buf, msg.chunk());
                buf.writeBoolean(msg.snapshot());
                writePositions(buf, msg.added());
                writePositions(buf, msg.removed());
            },
            buf -> {
                ChunkPos chunk = ChunkPos.STREAM_CODEC.decode(buf);
                boolean snapshot = buf.readBoolean();
                List<BlockPos> added = readPositions(buf, chunk);
                List<BlockPos> removed = readPositions(buf, chunk);
                return new MessageSyncWardedBlocks(chunk, snapshot, added, removed);
            }
    );

    public static MessageSyncWardedBlocks snapshot(ChunkPos chunk, List<BlockPos> entries) {
        return new MessageSyncWardedBlocks(chunk, true, List.copyOf(entries), List.of());
    }

    public static MessageSyncWardedBlocks delta(ChunkPos chunk, List<BlockPos> added, List<BlockPos> removed) {
        return new MessageSyncWardedBlocks(chunk, false, List.copyOf(added), List.copyOf(removed));
    }

    private static void writePositions(FriendlyByteBuf buf, List<BlockPos> positions) {
        int size = Math.min(positions.size(), MAX_ENTRIES_PER_MESSAGE);
        buf.writeVarInt(size);
        for (int i = 0; i < size; i++) {
            BlockPos pos = positions.get(i);
            int localX = Math.floorMod(pos.getX(), 16);
            int localZ = Math.floorMod(pos.getZ(), 16);
            buf.writeByte(localX | localZ << 4);
            buf.writeVarInt(pos.getY());
        }
    }

    private static List<BlockPos> readPositions(FriendlyByteBuf buf, ChunkPos chunk) {
        int size = buf.readVarInt();
        if (size < 0 || size > MAX_ENTRIES_PER_MESSAGE) {
            throw new IllegalArgumentException("Invalid warded block entry count: " + size);
        }
        List<BlockPos> positions = new ArrayList<>(size);
        int baseX = chunk.getMinBlockX();
        int baseZ = chunk.getMinBlockZ();
        for (int i = 0; i < size; i++) {
            int packed = buf.readUnsignedByte();
            int y = buf.readVarInt();
            positions.add(new BlockPos(baseX + (packed & 15), y, baseZ + (packed >> 4 & 15)));
        }
        return List.copyOf(positions);
    }

    @Override
    public void onClientReceived(Minecraft minecraft, Player player) {
        WardedBlocksClientBridge.receiveSync(this.chunk, this.snapshot, this.added, this.removed);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
