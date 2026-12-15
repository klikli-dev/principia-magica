// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.seep;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * A level-scoped spatial index of the seep jars of one server level, keyed by chunk column.
 * <p>
 * A seep jar supplies water receivers within {@link SeepJarBlockEntity#RANGE} blocks. Scanning that sphere on every
 * tick would be far too much work, so each jar caches its targets instead, see
 * {@link SeepJarBlockEntity}. This index exists to notice <em>new</em> candidate blocks cheaply: when a block is placed
 * or broken, only the jars within range of that one position are told to check that single position on their next tick.
 * Jars register when their block entity loads and unregister when it is removed or its chunk unloads, so the index
 * holds no strong reference to a level and entries for gone jars are pruned when a notification finds no jar there.
 * <p>
 * Events only queue a check; the jar re-reads the level on its own tick, when a placement or a break has settled.
 * Placements that fire no event (for example a block set by a command or a structure) are still found by the jars'
 * rare staggered rescans. All access is on the server thread.
 */
public final class SeepJarIndex {

    private static final Map<ServerLevel, SeepJarIndex> INDEXES = new WeakHashMap<>();

    private final Map<Long, Set<BlockPos>> jarsByChunk = new HashMap<>();

    private SeepJarIndex() {
    }

    /**
     * @return the index of the level, creating it on first use.
     */
    public static SeepJarIndex get(ServerLevel level) {
        return INDEXES.computeIfAbsent(level, ignored -> new SeepJarIndex());
    }

    /**
     * A block was placed by an entity: jars in range check that position on their next tick.
     */
    public static void onEntityPlace(BlockEvent.EntityPlaceEvent event) {
        notifyChanged(event.getLevel(), event.getPos());
    }

    /**
     * A block is being broken by a player: jars in range re-check that position on their next tick, when the break
     * has settled and the position is empty or holds something else.
     */
    public static void onBreakBlock(BreakBlockEvent event) {
        notifyChanged(event.getLevel(), event.getPos());
    }

    /**
     * The jars of an unloading chunk leave the index. Their block entities are rebuilt and re-register on reload;
     * no level access happens here, the chunk is already going away.
     */
    public static void onChunkUnload(ChunkEvent.Unload event) {
        ServerLevel level = serverLevel(event.getLevel());
        if (level != null) {
            ChunkPos chunk = event.getChunk().getPos();
            get(level).jarsByChunk.remove(chunkKey(chunk.x(), chunk.z()));
        }
    }

    private static void notifyChanged(LevelAccessor accessor, BlockPos changed) {
        ServerLevel level = serverLevel(accessor);
        if (level == null) {
            return;
        }
        get(level).notifyChanged(level, changed.immutable());
    }

    private static @Nullable ServerLevel serverLevel(@Nullable LevelAccessor accessor) {
        return accessor instanceof ServerLevel level ? level : null;
    }

    /**
     * Registers a jar at its position. Idempotent.
     */
    public void register(BlockPos pos) {
        this.jarsByChunk.computeIfAbsent(chunkKey(pos), ignored -> new HashSet<>()).add(pos.immutable());
    }

    /**
     * Unregisters the jar at its position, if present.
     */
    public void unregister(BlockPos pos) {
        long key = chunkKey(pos);
        Set<BlockPos> jars = this.jarsByChunk.get(key);
        if (jars != null) {
            jars.remove(pos);
            if (jars.isEmpty()) {
                this.jarsByChunk.remove(key);
            }
        }
    }

    /**
     * Queues a check of the changed position on every jar within range of it. Jars whose block entity is gone are
     * pruned from the index on the way.
     *
     * @param changed the position that was placed or broken.
     */
    public void notifyChanged(ServerLevel level, BlockPos changed) {
        int range = SeepJarBlockEntity.RANGE;
        int minChunkX = (changed.getX() - range) >> 4;
        int maxChunkX = (changed.getX() + range) >> 4;
        int minChunkZ = (changed.getZ() - range) >> 4;
        int maxChunkZ = (changed.getZ() + range) >> 4;

        List<BlockPos> stale = new ArrayList<>();
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                Set<BlockPos> jars = this.jarsByChunk.get(chunkKey(chunkX, chunkZ));
                if (jars == null) {
                    continue;
                }
                for (BlockPos jarPos : jars) {
                    if (jarPos.equals(changed) || !SeepJarBlockEntity.withinRange(jarPos, changed)) {
                        continue;
                    }
                    if (level.getBlockEntity(jarPos) instanceof SeepJarBlockEntity jar) {
                        jar.queueTargetCheck(changed);
                    } else {
                        stale.add(jarPos);
                    }
                }
            }
        }
        stale.forEach(this::unregister);
    }

    private static long chunkKey(BlockPos pos) {
        return chunkKey(pos.getX() >> 4, pos.getZ() >> 4);
    }

    private static long chunkKey(int chunkX, int chunkZ) {
        return ((long) chunkX << 32) ^ (chunkZ & 0xFFFF_FFFFL);
    }
}
