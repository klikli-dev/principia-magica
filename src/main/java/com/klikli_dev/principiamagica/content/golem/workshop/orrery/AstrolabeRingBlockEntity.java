// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.orrery;

import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The block entity of an astrolabe ring, there for the renderer. It stores nothing that is saved; the orrery scans the ring and counts it. The
 * client keeps a short-lived cache of whether an orrery is in range, so the glow is cheap to know while rendering. Instead of scanning all
 * positions around every ring, it finds the nearest orrery through the block entities of the at most four chunks the ring range touches and
 * shares that orrery's cached scan.
 */
public class AstrolabeRingBlockEntity extends BlockEntity {

    private static final int COUNT_CHECK_INTERVAL = 20;
    private boolean cachedCounts = false;
    private long cachedCountsAt = Long.MIN_VALUE;

    public AstrolabeRingBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.ASTROLABE_RING.get(), pos, state);
    }

    /**
     * @return whether an orrery is in range to count this ring, checked at most once a second on the client
     */
    public boolean countsForOrrery() {
        Level level = this.getLevel();
        if (level == null) {
            return false;
        }
        long now = level.getGameTime();
        if (this.cachedCountsAt == Long.MIN_VALUE || now < this.cachedCountsAt
                || now - this.cachedCountsAt >= COUNT_CHECK_INTERVAL) {
            ScribalOrreryBlockEntity nearest = nearestOrrery(level, this.worldPosition);
            this.cachedCounts = nearest != null && nearest.scan(level).ringPositions().contains(this.worldPosition);
            this.cachedCountsAt = now;
        }
        return this.cachedCounts;
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        if (level.isClientSide()) {
            this.invalidateNearbyOrreryScans(level);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        Level level = this.getLevel();
        if (level != null && level.isClientSide()) {
            this.invalidateNearbyOrreryScans(level);
        }
    }

    private void invalidateNearbyOrreryScans(Level level) {
        for (ScribalOrreryBlockEntity orrery : orreriesInRange(level, this.worldPosition)) {
            orrery.invalidateScanCache();
        }
    }

    /**
     * Finds the orreries whose range contains the ring by reading the block entities of the chunks the ring range touches. Only loaded full
     * chunks are read, so this never loads a chunk.
     */
    private static List<ScribalOrreryBlockEntity> orreriesInRange(Level level, BlockPos ring) {
        List<ScribalOrreryBlockEntity> result = new ArrayList<>();
        int minChunkX = (ring.getX() - OrreryCapacity.HORIZONTAL_RANGE) >> 4;
        int maxChunkX = (ring.getX() + OrreryCapacity.HORIZONTAL_RANGE) >> 4;
        int minChunkZ = (ring.getZ() - OrreryCapacity.HORIZONTAL_RANGE) >> 4;
        int maxChunkZ = (ring.getZ() + OrreryCapacity.HORIZONTAL_RANGE) >> 4;
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                if (!(level.getChunk(chunkX, chunkZ, ChunkStatus.FULL, false) instanceof LevelChunk chunk)) {
                    continue;
                }
                for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                    if (blockEntity instanceof ScribalOrreryBlockEntity orrery
                            && OrreryCapacity.isInRange(orrery.getBlockPos(), ring)) {
                        result.add(orrery);
                    }
                }
            }
        }
        return result;
    }

    private static @Nullable ScribalOrreryBlockEntity nearestOrrery(Level level, BlockPos ring) {
        ScribalOrreryBlockEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (ScribalOrreryBlockEntity orrery : orreriesInRange(level, ring)) {
            BlockPos pos = orrery.getBlockPos();
            double dx = pos.getX() - ring.getX();
            double dy = pos.getY() - ring.getY();
            double dz = pos.getZ() - ring.getZ();
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance < bestDistance || distance == bestDistance && best != null && comparePositions(pos, best.getBlockPos()) < 0) {
                best = orrery;
                bestDistance = distance;
            }
        }
        return best;
    }

    private static int comparePositions(BlockPos first, BlockPos second) {
        if (first.getY() != second.getY()) {
            return Integer.compare(first.getY(), second.getY());
        }
        if (first.getX() != second.getX()) {
            return Integer.compare(first.getX(), second.getX());
        }
        return Integer.compare(first.getZ(), second.getZ());
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (this.level != null && !this.level.isClientSide()) {
            ScribalOrreryBlockEntity.notifyNearby(this.level, pos);
        }
        super.preRemoveSideEffects(pos, state);
    }
}
