// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BrushableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Which suspicious blocks the Sight glints through cover, and where the glint is drawn. Shared by the client, which scans with it, and the
 * server and the GameTests, which check it.
 * <p>
 * A suspicious block is a vanilla {@link BrushableBlock}, or any block of the tag {@link #GLINTS}. It glints when at most {@link #MAX_COVER}
 * non-air blocks lie between it and the surface, counted straight up. The glint is drawn at the surface, the first air block above the cover,
 * because a particle is depth-tested: drawn inside the cover it would be hidden by the cover. So the glint shows through the cover by
 * sitting on the ground above it.
 */
public final class SightGlintRule {

    /**
     * The suspicious blocks the Sight glints through. Suspicious sand and gravel; more blocks can be added by datapack.
     */
    public static final TagKey<Block> GLINTS = TagKey.create(Registries.BLOCK, PrincipiaMagica.loc("sight_glints"));

    /**
     * How many non-air blocks may lie between a suspicious block and the surface, for the glint to show.
     */
    public static final int MAX_COVER = 2;

    /**
     * The palette test of a chunk section: {@link #isSuspicious(BlockState)} as a predicate, held once so that asking a
     * section whether it can contain a suspicious block allocates nothing.
     */
    public static final Predicate<BlockState> IS_SUSPICIOUS = SightGlintRule::isSuspicious;

    private SightGlintRule() {
    }

    /**
     * @return true if the block state is a suspicious block the Sight glints through.
     */
    public static boolean isSuspicious(BlockState state) {
        return state.is(GLINTS) || state.getBlock() instanceof BrushableBlock;
    }

    /**
     * @return the air block above the cover of the suspicious block at the position, where its glint is drawn. Empty if the block at the position
     * is not suspicious, or if more than {@link #MAX_COVER} non-air blocks lie above it before the air.
     */
    public static Optional<BlockPos> anchor(LevelReader level, BlockPos pos) {
        if (!isSuspicious(level.getBlockState(pos))) {
            return Optional.empty();
        }
        BlockPos.MutableBlockPos above = new BlockPos.MutableBlockPos();
        for (int cover = 0; cover <= MAX_COVER; cover++) {
            int y = pos.getY() + 1 + cover;
            above.set(pos.getX(), y, pos.getZ());
            if (level.getBlockState(above).isAir()) {
                return Optional.of(new BlockPos(pos.getX(), y, pos.getZ()));
            }
        }
        return Optional.empty();
    }

    /**
     * The hot-path cover test, with no {@link Optional} and no allocated positions: true if the air is within
     * {@link #MAX_COVER} blocks above the suspicious block at the coordinates, counted straight up. The caller passes its
     * own reusable {@code scratch} position; the block state at the suspicious block itself is the caller's to have read,
     * see {@link #isSuspicious(BlockState)}.
     *
     * @return true if at most {@link #MAX_COVER} non-air blocks lie above the block before the air.
     */
    public static boolean coverReachesAir(LevelReader level, int x, int y, int z, BlockPos.MutableBlockPos scratch) {
        for (int cover = 0; cover <= MAX_COVER; cover++) {
            scratch.set(x, y + 1 + cover, z);
            if (level.getBlockState(scratch).isAir()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Finds the suspicious blocks that glint within {@code radius} blocks of the centre, in section-major order. The scan
     * is the section-palette prefilter of {@link Scanner} run to completion in one pass: sections whose palette holds no
     * suspicious block, air-only sections, and unloaded chunks are skipped without reading their blocks.
     *
     * @return the positions of the glinting suspicious blocks.
     */
    public static List<BlockPos> find(LevelReader level, BlockPos centre, int radius) {
        if (radius < 0) {
            return List.of();
        }
        List<BlockPos> found = new ArrayList<>();
        Scanner scanner = new Scanner(centre, radius);
        scanner.advance(level, Integer.MAX_VALUE, (pos, glints) -> {
            if (glints) {
                found.add(pos.immutable());
            }
        });
        return List.copyOf(found);
    }

    /**
     * Reports each visited block of a {@link Scanner} pass, and each section the pass skipped. The position handed to
     * {@link #visit} is a reusable mutable position: copy it with {@code immutable()} before storing it.
     */
    public interface Visitor {

        /**
         * @param pos    the visited block, in the cube of the pass.
         * @param glints true if the block is suspicious and its cover reaches the air, see {@link SightGlintRule}.
         */
        void visit(BlockPos.MutableBlockPos pos, boolean glints);

        /**
         * Called when the section at the coordinates was skipped: its chunk is not loaded, it holds only air, or its
         * palette holds no suspicious block, so none of its blocks were visited. A caller holding glints from that
         * section must retire them here, or they would linger stale.
         */
        default void skipped(int sectionX, int sectionY, int sectionZ) {
        }
    }

    /**
     * An incremental, section-major scan for glinting suspicious blocks around a snapshot centre. Each {@link #advance}
     * spends its budget on section-palette checks (one per section entered) and on block checks in matching sections
     * only, and can be resumed mid-section on the next tick, so no tick does the whole cube. Skipped sections are
     * reported to the {@link Visitor} instead of being visited block by block.
     */
    public static final class Scanner {

        private final SectionCursor cursor = new SectionCursor();
        private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        private final BlockPos.MutableBlockPos cover = new BlockPos.MutableBlockPos();

        public Scanner(BlockPos centre, int radius) {
            reset(centre, radius);
        }

        /**
         * Restarts the pass around a new centre and radius.
         */
        public void reset(BlockPos centre, int radius) {
            this.cursor.reset(centre, radius);
        }

        /**
         * @return true once the pass has visited or skipped every section of the cube.
         */
        public boolean isFinished() {
            return this.cursor.isFinished();
        }

        /**
         * Checks up to {@code budget} section palettes and matching blocks, reporting each visited block to the visitor.
         *
         * @return true if this call finished the pass.
         */
        public boolean advance(LevelReader level, int budget, Visitor visitor) {
            int remaining = budget;
            while (remaining > 0 && !this.cursor.isFinished()) {
                LevelChunkSection section = this.cursor.section(level);
                remaining--;
                if (section == null || section.hasOnlyAir() || !section.maybeHas(IS_SUSPICIOUS)) {
                    visitor.skipped(this.cursor.sectionX(), this.cursor.sectionY(), this.cursor.sectionZ());
                    this.cursor.advanceSection();
                    continue;
                }
                int sectionX = this.cursor.sectionX();
                int sectionY = this.cursor.sectionY();
                int sectionZ = this.cursor.sectionZ();
                while (remaining > 0 && !this.cursor.isFinished()
                        && this.cursor.sectionX() == sectionX && this.cursor.sectionY() == sectionY
                        && this.cursor.sectionZ() == sectionZ) {
                    remaining--;
                    this.pos.set(this.cursor.worldX(), this.cursor.worldY(), this.cursor.worldZ());
                    BlockState state = section.getBlockState(this.cursor.localX(), this.cursor.localY(), this.cursor.localZ());
                    boolean glints = isSuspicious(state)
                            && coverReachesAir(level, this.pos.getX(), this.pos.getY(), this.pos.getZ(), this.cover);
                    visitor.visit(this.pos, glints);
                    this.cursor.moveNext();
                }
            }
            return this.cursor.isFinished();
        }
    }
}
