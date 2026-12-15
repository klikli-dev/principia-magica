// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.jspecify.annotations.Nullable;

/**
 * A section-major cursor over the cube of {@code radius} around a snapshot centre, shared by the {@link OreSense} and
 * {@link SightGlintRule} scans. The cursor walks {@link LevelChunkSection}s, and within a section only the local
 * coordinates that lie in the cube, so a scanner can resolve a section, ask its palette whether it can contain a match
 * at all, and then read the matching sections directly by local coordinates instead of asking the level for every block.
 * Unloaded chunks (and sections outside the build height) resolve to {@code null} and are skipped by the caller.
 * <p>
 * All state is plain ints, snapshotted from the centre in {@link #reset}, so advancing the cursor allocates nothing.
 */
final class SectionCursor {

    int centreX;
    int centreY;
    int centreZ;
    int radius;

    private int minX;
    private int minY;
    private int minZ;
    private int maxX;
    private int maxY;
    private int maxZ;

    private int minSectionX;
    private int minSectionY;
    private int minSectionZ;
    private int maxSectionX;
    private int maxSectionY;
    private int maxSectionZ;

    private int sectionX;
    private int sectionY;
    private int sectionZ;

    private int localX;
    private int localY;
    private int localZ;
    private int minLocalX;
    private int minLocalY;
    private int minLocalZ;
    private int maxLocalX;
    private int maxLocalY;
    private int maxLocalZ;

    private boolean finished;

    /**
     * Snapshots the centre and radius and puts the cursor at the first block of the first section of the cube.
     */
    void reset(BlockPos centre, int radius) {
        this.centreX = centre.getX();
        this.centreY = centre.getY();
        this.centreZ = centre.getZ();
        this.radius = radius;
        this.minX = this.centreX - radius;
        this.minY = this.centreY - radius;
        this.minZ = this.centreZ - radius;
        this.maxX = this.centreX + radius;
        this.maxY = this.centreY + radius;
        this.maxZ = this.centreZ + radius;
        this.minSectionX = this.minX >> 4;
        this.minSectionY = this.minY >> 4;
        this.minSectionZ = this.minZ >> 4;
        this.maxSectionX = this.maxX >> 4;
        this.maxSectionY = this.maxY >> 4;
        this.maxSectionZ = this.maxZ >> 4;
        this.sectionX = this.minSectionX;
        this.sectionY = this.minSectionY;
        this.sectionZ = this.minSectionZ;
        this.finished = radius < 0;
        resetLocal();
    }

    /**
     * @return true once every section of the cube has been passed.
     */
    boolean isFinished() {
        return this.finished;
    }

    int sectionX() {
        return this.sectionX;
    }

    int sectionY() {
        return this.sectionY;
    }

    int sectionZ() {
        return this.sectionZ;
    }

    int localX() {
        return this.localX;
    }

    int localY() {
        return this.localY;
    }

    int localZ() {
        return this.localZ;
    }

    int worldX() {
        return (this.sectionX << 4) + this.localX;
    }

    int worldY() {
        return (this.sectionY << 4) + this.localY;
    }

    int worldZ() {
        return (this.sectionZ << 4) + this.localZ;
    }

    /**
     * @return the section at the cursor, or {@code null} if its chunk is not loaded to full status, or the section is
     * outside the build height. Never generates a chunk.
     */
    @Nullable LevelChunkSection section(LevelReader level) {
        if (this.finished) {
            return null;
        }
        ChunkAccess chunk = level.getChunk(this.sectionX, this.sectionZ, ChunkStatus.FULL, false);
        if (chunk == null) {
            return null;
        }
        int index = chunk.getSectionIndexFromSectionY(this.sectionY);
        if (index < 0 || index >= chunk.getSectionsCount()) {
            return null;
        }
        return chunk.getSection(index);
    }

    /**
     * Moves to the next block of the cube in the current section, or to the first block of the next section when the
     * current one is done.
     */
    void moveNext() {
        if (this.finished) {
            return;
        }
        if (this.localZ < this.maxLocalZ) {
            this.localZ++;
            return;
        }
        this.localZ = this.minLocalZ;
        if (this.localY < this.maxLocalY) {
            this.localY++;
            return;
        }
        this.localY = this.minLocalY;
        if (this.localX < this.maxLocalX) {
            this.localX++;
            return;
        }
        advanceSection();
    }

    /**
     * Moves to the first block of the next section, or finishes the pass after the last one.
     */
    void advanceSection() {
        if (this.finished) {
            return;
        }
        if (this.sectionZ < this.maxSectionZ) {
            this.sectionZ++;
            resetLocal();
            return;
        }
        this.sectionZ = this.minSectionZ;
        if (this.sectionY < this.maxSectionY) {
            this.sectionY++;
            resetLocal();
            return;
        }
        this.sectionY = this.minSectionY;
        if (this.sectionX < this.maxSectionX) {
            this.sectionX++;
            resetLocal();
            return;
        }
        this.finished = true;
    }

    private void resetLocal() {
        this.minLocalX = Math.max(0, this.minX - (this.sectionX << 4));
        this.maxLocalX = Math.min(15, this.maxX - (this.sectionX << 4));
        this.minLocalY = Math.max(0, this.minY - (this.sectionY << 4));
        this.maxLocalY = Math.min(15, this.maxY - (this.sectionY << 4));
        this.minLocalZ = Math.max(0, this.minZ - (this.sectionZ << 4));
        this.maxLocalZ = Math.min(15, this.maxZ - (this.sectionZ << 4));
        this.localX = this.minLocalX;
        this.localY = this.minLocalY;
        this.localZ = this.minLocalZ;
    }
}
