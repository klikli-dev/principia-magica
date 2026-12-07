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

import java.util.Optional;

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
        BlockPos above = pos.above();
        for (int cover = 0; cover <= MAX_COVER; cover++) {
            if (level.getBlockState(above).isAir()) {
                return Optional.of(above);
            }
            above = above.above();
        }
        return Optional.empty();
    }
}
