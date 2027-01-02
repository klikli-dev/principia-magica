// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.block;

import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Spatial chunk-column index of loaded {@link CelestialLampBlockEntity} instances (Sunfire and Moonveil Lamps),
 * used for Gilded Grip remote light siphoning without area-scanning block states every tick.
 */
public final class CelestialLampIndex {

    private static final Map<ServerLevel, CelestialLampIndex> INDEXES = new WeakHashMap<>();

    private final Map<Long, Set<BlockPos>> lampsByChunk = new HashMap<>();

    private CelestialLampIndex() {
    }

    public static CelestialLampIndex get(ServerLevel level) {
        return INDEXES.computeIfAbsent(level, ignored -> new CelestialLampIndex());
    }

    public void register(BlockPos pos) {
        this.lampsByChunk.computeIfAbsent(chunkKey(pos), ignored -> new HashSet<>()).add(pos.immutable());
    }

    public void unregister(BlockPos pos) {
        long key = chunkKey(pos);
        Set<BlockPos> set = this.lampsByChunk.get(key);
        if (set != null) {
            set.remove(pos);
            if (set.isEmpty()) {
                this.lampsByChunk.remove(key);
            }
        }
    }

    /**
     * Finds the nearest loaded charged lamp matching {@code mode} within {@code radius} blocks of {@code origin}.
     */
    public static @Nullable CelestialLampBlockEntity findNearestChargedLamp(ServerLevel level, BlockPos origin,
                                                                            int radius, StylusLightMode mode) {
        CelestialLampIndex index = get(level);
        if (index.lampsByChunk.isEmpty()) {
            return null;
        }
        int minChunkX = (origin.getX() - radius) >> 4;
        int maxChunkX = (origin.getX() + radius) >> 4;
        int minChunkZ = (origin.getZ() - radius) >> 4;
        int maxChunkZ = (origin.getZ() + radius) >> 4;
        double maxDistSqr = (double) radius * radius;

        CelestialLampBlockEntity best = null;
        double bestDistSqr = Double.MAX_VALUE;
        List<BlockPos> stale = new ArrayList<>();

        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                Set<BlockPos> set = index.lampsByChunk.get(chunkKey(cx, cz));
                if (set == null) {
                    continue;
                }
                for (BlockPos pos : set) {
                    double distSqr = pos.distSqr(origin);
                    if (distSqr > maxDistSqr || distSqr >= bestDistSqr) {
                        continue;
                    }
                    if (!level.hasChunkAt(pos)) {
                        continue;
                    }
                    if (level.getBlockEntity(pos) instanceof CelestialLampBlockEntity lamp) {
                        if (lamp.lightMode() == mode && lamp.lightBuffer() > 0) {
                            best = lamp;
                            bestDistSqr = distSqr;
                        }
                    } else {
                        stale.add(pos);
                    }
                }
            }
        }
        stale.forEach(index::unregister);
        return best;
    }

    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        ChunkPos chunk = event.getChunk().getPos();
        get(serverLevel).lampsByChunk.remove(chunkKey(chunk.x(), chunk.z()));
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        INDEXES.clear();
    }

    private static long chunkKey(BlockPos pos) {
        return chunkKey(pos.getX() >> 4, pos.getZ() >> 4);
    }

    private static long chunkKey(int chunkX, int chunkZ) {
        return ChunkPos.pack(chunkX, chunkZ);
    }
}
