// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.client;

import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksClientBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The warded blocks of every chunk the client currently tracks, keyed by packed chunk position. Used for ward
 * prediction on the client (break speed, break event and right-click protection) and for the Warding outline overlay
 * and hit flares. Cleared on chunk unload, login, logout and level change.
 */
public final class ClientWardedBlocks {

    public static final double FADE_START = 14.0;
    public static final double FADE_END = 40.0;

    private static final Map<Long, Set<BlockPos>> WARDED = new HashMap<>();

    private ClientWardedBlocks() {
    }

    public static void install() {
        WardedBlocksClientBridge.install(ClientWardedBlocks::isWarded, ClientWardedBlocks::receive, ClientWardHits::receiveRemote);
    }

    public static void receive(ChunkPos chunk, boolean snapshot, List<BlockPos> added, List<BlockPos> removed) {
        long key = ChunkPos.pack(chunk.x(), chunk.z());
        if (snapshot) {
            if (added.isEmpty()) {
                WARDED.remove(key);
                return;
            }
            Set<BlockPos> positions = new HashSet<>(added.size());
            for (BlockPos pos : added) {
                positions.add(pos.immutable());
            }
            WARDED.put(key, positions);
            return;
        }
        Set<BlockPos> positions = WARDED.get(key);
        if (positions == null) {
            if (added.isEmpty()) {
                return;
            }
            positions = new HashSet<>();
            WARDED.put(key, positions);
        }
        for (BlockPos pos : removed) {
            positions.remove(pos);
        }
        for (BlockPos pos : added) {
            positions.add(pos.immutable());
        }
        if (positions.isEmpty()) {
            WARDED.remove(key);
        }
    }

    public static void reset() {
        WARDED.clear();
    }

    public static void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        reset();
    }

    public static void onClone(ClientPlayerNetworkEvent.Clone event) {
        reset();
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        reset();
    }

    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            reset();
        }
    }

    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            ChunkPos pos = event.getChunk().getPos();
            WARDED.remove(ChunkPos.pack(pos.x(), pos.z()));
        }
    }

    public static boolean isWarded(BlockPos pos) {
        Set<BlockPos> positions = WARDED.get(ChunkPos.pack(pos));
        return positions != null && positions.contains(pos);
    }

    public static boolean hasAny() {
        return !WARDED.isEmpty();
    }

    public static int size() {
        int size = 0;
        for (Set<BlockPos> positions : WARDED.values()) {
            size += positions.size();
        }
        return size;
    }

    /**
     * Visits warded positions within {@code radius} of {@code center}, touching only the chunks in that range rather
     * than scanning every tracked ward.
     */
    public static void forEachInRange(Vec3 center, double radius, Consumer<BlockPos> consumer) {
        if (WARDED.isEmpty()) {
            return;
        }
        double radiusSqr = radius * radius;
        int minChunkX = SectionPos.blockToSectionCoord(Mth.floor(center.x - radius));
        int maxChunkX = SectionPos.blockToSectionCoord(Mth.floor(center.x + radius));
        int minChunkZ = SectionPos.blockToSectionCoord(Mth.floor(center.z - radius));
        int maxChunkZ = SectionPos.blockToSectionCoord(Mth.floor(center.z + radius));
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                Set<BlockPos> positions = WARDED.get(ChunkPos.pack(chunkX, chunkZ));
                if (positions == null) {
                    continue;
                }
                for (BlockPos pos : positions) {
                    if (Vec3.atCenterOf(pos).distanceToSqr(center) <= radiusSqr) {
                        consumer.accept(pos);
                    }
                }
            }
        }
    }

    /**
     * Distance fade of the Warding overlay: full within {@link #FADE_START}, gone at {@link #FADE_END}.
     */
    public static float distanceFade(BlockPos pos, Vec3 camera) {
        double distance = Math.sqrt(Vec3.atCenterOf(pos).distanceToSqr(camera));
        double t = Math.clamp((distance - FADE_START) / (FADE_END - FADE_START), 0.0, 1.0);
        return (float) (1.0 - t);
    }
}
