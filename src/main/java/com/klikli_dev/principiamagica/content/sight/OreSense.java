// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

/**
 * The ore sense of the Sight: which blocks count as ores, and where they lie around the player. Shared by the client, which
 * glints them through the cover like the suspicious blocks, see the client sight rendering, and the GameTests, which check the scan. The radius
 * comes from the Silt strength of the kohl perks, see {@link KohlPerks#oreSenseRadius()}.
 */
public final class OreSense {

    /**
     * The blocks the ore sense perceives: the ores of the common {@code c:ores} tag.
     */
    public static final TagKey<Block> ORES = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", "ores"));

    /**
     * The ore sense radius of one unit of Silt.
     */
    public static final int BASE_RADIUS = 4;

    /**
     * The ore sense radius added by each unit of Silt, on top of {@link #BASE_RADIUS}.
     */
    public static final int RADIUS_PER_UNIT = 2;

    /**
     * The furthest the ore sense ever reaches.
     */
    public static final int MAX_RADIUS = 12;

    /**
     * The most ores a scan reports, the nearest ones. Bounds the glints a dense vein can draw. Aligned with the 32 glint
     * frames the client draws at most (see {@code SightGlints.MAX_FRAMES} on the client): reporting more than that could
     * only be discarded by the frame selection, so the scan keeps just the nearest {@code MAX_RESULTS} and stores no more.
     */
    public static final int MAX_RESULTS = 32;

    /**
     * The palette test of a chunk section: {@link #isOre(BlockState)} as a predicate, held once so that asking a section
     * whether it can contain an ore allocates nothing.
     */
    public static final Predicate<BlockState> IS_ORE = OreSense::isOre;

    private OreSense() {
    }

    /**
     * @return true if the block state is an ore the ore sense perceives.
     */
    public static boolean isOre(BlockState state) {
        return state.is(ORES);
    }

    /**
     * Finds the ores within {@code radius} blocks of the centre, nearest first. At most {@link #MAX_RESULTS} are reported.
     * The scan is a {@link Scanner} run to completion in one pass: unloaded chunks, air-only sections, and sections whose
     * palette holds no ore are skipped without reading their blocks, and matching sections are read directly by local
     * coordinates.
     *
     * @return the positions of the ores, nearest first.
     */
    public static List<BlockPos> find(LevelReader level, BlockPos centre, int radius) {
        if (radius <= 0) {
            return List.of();
        }
        Scanner scanner = new Scanner(centre, radius);
        scanner.advance(level, Integer.MAX_VALUE);
        return scanner.results();
    }

    /**
     * An incremental, section-major scan for ores around a snapshot centre. Each {@link #advance} spends its budget on
     * section-palette checks (one per section entered) and on blocks in matching sections only, and can be resumed
     * mid-section on the next tick, so no single tick does the whole volume. The centre is snapshotted at construction:
     * if the player moves further than the radius from it, {@link #movedBeyond} says so and the caller restarts the pass
     * with {@link #reset}, discarding the partial hits. Results are published by the caller when a pass completes, so the
     * previous scan's glints stay drawn, without flicker, while a pass runs. Only the {@link #MAX_RESULTS} nearest ores
     * are kept, inserted with their precomputed squared distances as they are found, so a dense vein costs no unbounded
     * list and no sort.
     */
    public static final class Scanner {

        private final SectionCursor cursor = new SectionCursor();
        private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        private final BlockPos[] hits = new BlockPos[MAX_RESULTS];
        private final int[] hitDistancesSqr = new int[MAX_RESULTS];
        private int hitCount;

        private BlockPos centre = BlockPos.ZERO;
        private int radius;
        private int radiusSqr;

        public Scanner(BlockPos centre, int radius) {
            reset(centre, radius);
        }

        /**
         * Restarts the pass around a new centre and radius, discarding the hits found so far.
         */
        public void reset(BlockPos centre, int radius) {
            this.centre = centre.immutable();
            this.radius = radius;
            this.radiusSqr = radius * radius;
            this.hitCount = 0;
            Arrays.fill(this.hits, null);
            this.cursor.reset(centre, radius);
        }

        /**
         * @return the snapshotted centre of the pass.
         */
        public BlockPos centre() {
            return this.centre;
        }

        /**
         * @return the radius of the pass.
         */
        public int radius() {
            return this.radius;
        }

        /**
         * @return true once the pass has visited or skipped every section of the cube.
         */
        public boolean isFinished() {
            return this.cursor.isFinished();
        }

        /**
         * @return true if the position is further than the radius of the pass from its snapshotted centre.
         */
        public boolean movedBeyond(BlockPos pos) {
            int dx = pos.getX() - this.centre.getX();
            int dy = pos.getY() - this.centre.getY();
            int dz = pos.getZ() - this.centre.getZ();
            return dx * dx + dy * dy + dz * dz > this.radiusSqr;
        }

        /**
         * Checks up to {@code budget} section palettes and matching blocks, recording each ore found.
         *
         * @return true if this call finished the pass.
         */
        public boolean advance(LevelReader level, int budget) {
            int remaining = budget;
            while (remaining > 0 && !this.cursor.isFinished()) {
                LevelChunkSection section = this.cursor.section(level);
                remaining--;
                if (section == null || section.hasOnlyAir() || !section.maybeHas(IS_ORE)) {
                    this.cursor.advanceSection();
                    continue;
                }
                int sectionX = this.cursor.sectionX();
                int sectionY = this.cursor.sectionY();
                int sectionZ = this.cursor.sectionZ();
                while (!this.cursor.isFinished()
                        && this.cursor.sectionX() == sectionX && this.cursor.sectionY() == sectionY
                        && this.cursor.sectionZ() == sectionZ) {
                    // Integer sphere test on the cursor coordinates, before the reusable position is touched or the
                    // section state is read; blocks outside the sphere cost no budget.
                    int dx = this.cursor.worldX() - this.centre.getX();
                    int dy = this.cursor.worldY() - this.centre.getY();
                    int dz = this.cursor.worldZ() - this.centre.getZ();
                    int distSqr = dx * dx + dy * dy + dz * dz;
                    if (distSqr > this.radiusSqr) {
                        this.cursor.moveNext();
                        continue;
                    }
                    if (remaining <= 0) {
                        break;
                    }
                    remaining--;
                    this.pos.set(this.cursor.worldX(), this.cursor.worldY(), this.cursor.worldZ());
                    if (isOre(section.getBlockState(this.cursor.localX(), this.cursor.localY(), this.cursor.localZ()))) {
                        addHit(distSqr);
                    }
                    this.cursor.moveNext();
                }
            }
            return this.cursor.isFinished();
        }

        /**
         * Inserts the ore at the reusable position into the nearest hits, if it is nearer than the farthest kept ore or
         * there is room. The immutable copy is made only for an ore that enters the bounded set, and equal distances keep
         * scan order.
         */
        private void addHit(int distSqr) {
            int index;
            if (this.hitCount < MAX_RESULTS) {
                index = this.hitCount++;
            } else if (distSqr < this.hitDistancesSqr[MAX_RESULTS - 1]) {
                index = MAX_RESULTS - 1;
            } else {
                return;
            }
            BlockPos ore = this.pos.immutable();
            while (index > 0 && this.hitDistancesSqr[index - 1] > distSqr) {
                this.hits[index] = this.hits[index - 1];
                this.hitDistancesSqr[index] = this.hitDistancesSqr[index - 1];
                index--;
            }
            this.hits[index] = ore;
            this.hitDistancesSqr[index] = distSqr;
        }

        /**
         * @return the nearest ores found so far, nearest first, at most {@link #MAX_RESULTS}. Intended once the pass is
         * finished.
         */
        public List<BlockPos> results() {
            List<BlockPos> result = new ArrayList<>(this.hitCount);
            for (int i = 0; i < this.hitCount; i++) {
                result.add(this.hits[i]);
            }
            return List.copyOf(result);
        }
    }
}
