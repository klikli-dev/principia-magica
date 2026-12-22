// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.lamp;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The kiln boost of the timed alchemy: a lit Glazed Lamp with Ash speeds up the machines within {@link #RANGE} blocks, by 25% per Ash
 * and at most twice the speed. It applies to every timed machine: the drying slab, libation slab, wabet basin, steeping jar, natron
 * bed, alembic and imbuing trough.
 * <p>
 * The boost is a multiplier of the rate of a machine, applied after its light check, so it never replaces missing light.
 * <p>
 * Each lit lamp adds its Ash strength, and the strengths of all lamps in range add up: two lamps with one Ash each boost 25% per Ash
 * as one lamp with two would, and the sum is capped at {@link #MAX_ASH} before the multiplier. The range is a cube around the machine,
 * {@code |dx|, |dy|, |dz| <= RANGE}.
 * <p>
 * The lamps are found through a per-level registry of the glazed lamps, indexed by chunk. A machine looks only at the chunks its cube
 * touches, which is at most four, and only at the chunks that are loaded: a lookup never loads a chunk. A machine samples the registry every
 * {@link #SCAN_INTERVAL} ticks, and only while it is advancing, so a lamp that is switched off or removed stops the boost within that time.
 */
public final class KilnBoost {

    /**
     * The radius in blocks of the kiln light, a cube around the machine.
     */
    public static final int RANGE = 4;
    /**
     * The Ash strength at which the boost stops growing: 4 Ash, twice the speed.
     */
    public static final int MAX_ASH = 4;
    /**
     * Ticks between two samples of the registry by one machine.
     */
    public static final int SCAN_INTERVAL = 5;
    /**
     * The speed added per Ash, as a fraction of the base rate.
     */
    private static final float PER_ASH = 0.25F;

    /**
     * The glazed lamps of each level, by chunk and then by position. Lamps join on load and leave when removed or unloaded. Only the server
     * uses it. The level is a weak key, and the values hold positions only, so a level that is no longer used can be freed. The registry is
     * also cleared when the server stops, see {@link #clear}.
     */
    private static final Map<Level, Map<Long, Set<BlockPos>>> LAMPS = new WeakHashMap<>();

    /**
     * The Ash strength of the lit lamps in range, found by the last sample. Not saved: the first tick after loading samples again.
     */
    private int ash;
    private long nextScan;

    /**
     * Samples the lamps in range at most every {@link #SCAN_INTERVAL} ticks. Only a machine that is advancing calls this, so an idle or
     * paused machine samples nothing.
     *
     * @return the multiplier of the rate of the machine at the position: 1 without lamps, up to 2.
     */
    public float multiplier(Level level, BlockPos pos) {
        long gameTime = level.getGameTime();
        if (gameTime >= this.nextScan) {
            this.nextScan = gameTime + SCAN_INTERVAL;
            this.ash = ashAround(level, pos);
        }
        return multiplier(this.ash);
    }

    /**
     * @return the multiplier of the rate for a summed Ash strength: 1 plus 25% per Ash, the Ash capped at {@link #MAX_ASH}.
     */
    public static float multiplier(int ash) {
        return 1.0F + Math.min(ash, MAX_ASH) * PER_ASH;
    }

    /**
     * @return the summed Ash strength of the lit glazed lamps within {@link #RANGE} of the machine, not capped.
     */
    public static int ashAround(Level level, BlockPos machine) {
        Map<Long, Set<BlockPos>> chunks = LAMPS.get(level);
        if (chunks == null || chunks.isEmpty() || !(level instanceof ServerLevel server)) {
            return 0;
        }
        int ash = 0;
        int minChunkX = (machine.getX() - RANGE) >> 4;
        int maxChunkX = (machine.getX() + RANGE) >> 4;
        int minChunkZ = (machine.getZ() - RANGE) >> 4;
        int maxChunkZ = (machine.getZ() + RANGE) >> 4;
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                Set<BlockPos> lamps = chunks.get(chunkKey(chunkX, chunkZ));
                if (lamps == null) {
                    continue;
                }
                // getChunkNow returns only a chunk that is already loaded, it never loads one
                LevelChunk chunk = server.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null) {
                    continue;
                }
                ash += ashInChunk(chunk, lamps, machine);
            }
        }
        return ash;
    }

    /**
     * @return the summed Ash of the lit lamps of one loaded chunk that are in the cube of the machine. A registered lamp that is gone
     * is removed from the registry.
     */
    private static int ashInChunk(LevelChunk chunk, Set<BlockPos> lamps, BlockPos machine) {
        int ash = 0;
        Iterator<BlockPos> iterator = lamps.iterator();
        while (iterator.hasNext()) {
            BlockPos lampPos = iterator.next();
            if (Math.abs(lampPos.getX() - machine.getX()) > RANGE
                    || Math.abs(lampPos.getY() - machine.getY()) > RANGE
                    || Math.abs(lampPos.getZ() - machine.getZ()) > RANGE) {
                continue;
            }
            BlockEntity blockEntity = chunk.getBlockEntity(lampPos);
            if (!(blockEntity instanceof GlazedLampBlockEntity lamp)) {
                // A lamp that is gone has no entry left: it registers again on load
                iterator.remove();
                continue;
            }
            BlockState state = chunk.getBlockState(lampPos);
            if (state.getValue(BlockStateProperties.LIT)) {
                ash += lamp.ashStrength();
            }
        }
        return ash;
    }

    /**
     * @return the number of chunks the cube of the machine touches, at most 4.
     */
    public static int chunkCount(BlockPos machine) {
        int chunksX = ((machine.getX() + RANGE) >> 4) - ((machine.getX() - RANGE) >> 4) + 1;
        int chunksZ = ((machine.getZ() + RANGE) >> 4) - ((machine.getZ() - RANGE) >> 4) + 1;
        return chunksX * chunksZ;
    }

    /**
     * Registers a glazed lamp of the level, see {@link GlazedLampBlockEntity#onLoad}.
     */
    static void register(Level level, BlockPos pos) {
        LAMPS.computeIfAbsent(level, key -> new HashMap<>())
                .computeIfAbsent(chunkKey(pos.getX() >> 4, pos.getZ() >> 4), key -> new HashSet<>())
                .add(pos.immutable());
    }

    /**
     * Removes a glazed lamp of the level, see {@link GlazedLampBlockEntity#setRemoved} and {@link GlazedLampBlockEntity#onChunkUnloaded}.
     */
    static void unregister(Level level, BlockPos pos) {
        Map<Long, Set<BlockPos>> chunks = LAMPS.get(level);
        if (chunks == null) {
            return;
        }
        long key = chunkKey(pos.getX() >> 4, pos.getZ() >> 4);
        Set<BlockPos> lamps = chunks.get(key);
        if (lamps == null) {
            return;
        }
        lamps.remove(pos);
        if (lamps.isEmpty()) {
            chunks.remove(key);
        }
        if (chunks.isEmpty()) {
            LAMPS.remove(level);
        }
    }

    /**
     * Forgets the lamps of every level. Called when the server stops, so no level is kept after it.
     */
    public static void clear() {
        LAMPS.clear();
    }

    /**
     * Clears the registry when the server stops, see {@link #clear}.
     */
    public static void onServerStopped(ServerStoppedEvent event) {
        clear();
    }

    private static long chunkKey(int chunkX, int chunkZ) {
        return ((long) chunkX << 32) | (chunkZ & 0xFFFFFFFFL);
    }
}
