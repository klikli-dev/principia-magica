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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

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
     * The most ores a scan reports, the nearest ones. Bounds the glints a dense vein can draw.
     */
    public static final int MAX_RESULTS = 256;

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
     *
     * @return the positions of the ores, nearest first.
     */
    public static List<BlockPos> find(LevelReader level, BlockPos centre, int radius) {
        if (radius <= 0) {
            return List.of();
        }
        double radiusSqr = (double) radius * radius;
        List<BlockPos> found = new ArrayList<>();
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    BlockPos pos = centre.offset(x, y, z);
                    if (pos.distSqr(centre) <= radiusSqr && isOre(level.getBlockState(pos))) {
                        found.add(pos);
                    }
                }
            }
        }
        found.sort(Comparator.comparingDouble(pos -> pos.distSqr(centre)));
        if (found.size() > MAX_RESULTS) {
            return List.copyOf(found.subList(0, MAX_RESULTS));
        }
        return List.copyOf(found);
    }
}
