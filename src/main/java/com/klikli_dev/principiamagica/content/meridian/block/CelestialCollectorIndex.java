// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * A level-scoped spatial index of {@link CelestialCollectorBlockEntity} instances keyed by chunk column.
 * <p>
 * When a Sunfire or Moonveil Lamp is placed, toggled, or removed, only the collectors within lamp range of that
 * position are notified to refresh their cached lamp state, avoiding per-tick or per-frame area scans.
 */
public final class CelestialCollectorIndex {

    public static final int LAMP_SCAN_RADIUS = 3;
    public static final int LAMP_SCAN_VERTICAL = 2;

    private static final Map<ServerLevel, CelestialCollectorIndex> INDEXES = new WeakHashMap<>();

    private final Map<Long, Set<BlockPos>> collectorsByChunk = new HashMap<>();

    private CelestialCollectorIndex() {
    }

    public static CelestialCollectorIndex get(ServerLevel level) {
        return INDEXES.computeIfAbsent(level, ignored -> new CelestialCollectorIndex());
    }

    public static boolean withinLampRange(BlockPos collectorPos, BlockPos lampPos) {
        return Math.abs(collectorPos.getX() - lampPos.getX()) <= LAMP_SCAN_RADIUS
                && Math.abs(collectorPos.getY() - lampPos.getY()) <= LAMP_SCAN_VERTICAL
                && Math.abs(collectorPos.getZ() - lampPos.getZ()) <= LAMP_SCAN_RADIUS;
    }

    public void register(BlockPos pos) {
        this.collectorsByChunk.computeIfAbsent(chunkKey(pos), ignored -> new HashSet<>()).add(pos.immutable());
    }

    public void unregister(BlockPos pos) {
        long key = chunkKey(pos);
        Set<BlockPos> collectors = this.collectorsByChunk.get(key);
        if (collectors != null) {
            collectors.remove(pos);
            if (collectors.isEmpty()) {
                this.collectorsByChunk.remove(key);
            }
        }
    }

    /**
     * Notifies any loaded collectors within lamp range of {@code lampPos} to refresh their cached lamp light.
     */
    public static void notifyLampChanged(Level level, BlockPos lampPos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        CelestialCollectorIndex index = get(serverLevel);
        int minChunkX = (lampPos.getX() - LAMP_SCAN_RADIUS) >> 4;
        int maxChunkX = (lampPos.getX() + LAMP_SCAN_RADIUS) >> 4;
        int minChunkZ = (lampPos.getZ() - LAMP_SCAN_RADIUS) >> 4;
        int maxChunkZ = (lampPos.getZ() + LAMP_SCAN_RADIUS) >> 4;

        List<BlockPos> stale = new ArrayList<>();
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                Set<BlockPos> collectors = index.collectorsByChunk.get(chunkKey(chunkX, chunkZ));
                if (collectors == null) {
                    continue;
                }
                for (BlockPos collectorPos : collectors) {
                    if (!withinLampRange(collectorPos, lampPos)) {
                        continue;
                    }
                    if (!serverLevel.hasChunkAt(collectorPos)) {
                        continue;
                    }
                    if (serverLevel.getBlockEntity(collectorPos) instanceof CelestialCollectorBlockEntity collector) {
                        collector.refreshLampSky(serverLevel);
                    } else {
                        stale.add(collectorPos);
                    }
                }
            }
        }
        stale.forEach(index::unregister);
    }

    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        invalidateOverlapping(serverLevel, event.getChunk().getPos(), true);
    }

    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        ChunkPos chunk = event.getChunk().getPos();
        get(serverLevel).collectorsByChunk.remove(chunkKey(chunk.x(), chunk.z()));
        invalidateOverlapping(serverLevel, chunk, false);
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        INDEXES.clear();
    }

    private static void invalidateOverlapping(ServerLevel serverLevel, ChunkPos chunk, boolean includeSelf) {
        CelestialCollectorIndex index = get(serverLevel);
        int minX = chunk.getMinBlockX();
        int maxX = chunk.getMaxBlockX();
        int minZ = chunk.getMinBlockZ();
        int maxZ = chunk.getMaxBlockZ();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (!includeSelf && dx == 0 && dz == 0) {
                    continue;
                }
                Set<BlockPos> collectors = index.collectorsByChunk.get(chunkKey(chunk.x() + dx, chunk.z() + dz));
                if (collectors == null) {
                    continue;
                }
                for (BlockPos collectorPos : collectors) {
                    if (collectorPos.getX() + LAMP_SCAN_RADIUS >= minX
                            && collectorPos.getX() - LAMP_SCAN_RADIUS <= maxX
                            && collectorPos.getZ() + LAMP_SCAN_RADIUS >= minZ
                            && collectorPos.getZ() - LAMP_SCAN_RADIUS <= maxZ
                            && serverLevel.hasChunkAt(collectorPos)
                            && serverLevel.getBlockEntity(collectorPos) instanceof CelestialCollectorBlockEntity collector) {
                        collector.invalidateLampCache();
                    }
                }
            }
        }
    }

    private static long chunkKey(BlockPos pos) {
        return chunkKey(pos.getX() >> 4, pos.getZ() >> 4);
    }

    private static long chunkKey(int chunkX, int chunkZ) {
        return ((long) chunkX << 32) ^ (chunkZ & 0xFFFF_FFFFL);
    }
}
