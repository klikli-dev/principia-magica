// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.PriorityQueue;
import java.util.function.Predicate;

/**
 * The bounded block scan of the Lens of Illumination's Revealing Pulse. It reuses the section-palette prefilter of the
 * Sight scans to find ores, containers and suspicious blocks within a radius with a hard budget and result cap.
 */
public final class SightPulse {

    public enum Category {
        ORE,
        CONTAINER,
        SUSPICIOUS
    }

    public record Hit(BlockPos pos, Category category) {
    }

    public record Result(List<Hit> hits, int visited, boolean truncated) {
    }

    /**
     * A palette prefilter for sections that can possibly hold a revealed block.
     */
    private static final Predicate<BlockState> MAY_REVEAL = state -> state.is(OreSense.ORES)
            || SightGlintRule.isSuspicious(state)
            || state.hasBlockEntity();

    private SightPulse() {
    }

    /**
     * @return the reveal category of the block at the position, or null if the pulse does not highlight it.
     */
    public static @Nullable Category categoryOf(LevelReader level, BlockPos pos, BlockState state) {
        if (state.is(OreSense.ORES)) {
            return Category.ORE;
        }
        if (SightGlintRule.isSuspicious(state)) {
            return Category.SUSPICIOUS;
        }
        if (state.hasBlockEntity() && level.getBlockEntity(pos) instanceof Container) {
            return Category.CONTAINER;
        }
        return null;
    }

    /**
     * Finds revealable blocks within {@code radius} of the centre using at most {@code budget} section/block reads and
     * reporting at most {@code maxResults} hits.
     */
    public static Result find(LevelReader level, BlockPos centre, int radius, int budget, int maxResults) {
        if (radius <= 0 || maxResults <= 0) {
            return new Result(List.of(), 0, false);
        }
        if (budget <= 0) {
            return new Result(List.of(), 0, true);
        }
        SectionCursor cursor = new SectionCursor();
        cursor.reset(centre, radius);
        int radiusSqr = radius * radius;
        int visited = 0;
        boolean truncated = false;
        // Keep the nearest maxResults hits while scanning the bounded area: a max-heap by squared distance replaces the
        // farthest kept hit whenever a closer revealable block is found, so section order cannot bias the result.
        PriorityQueue<ScoredHit> nearest = new PriorityQueue<>((a, b) -> {
            int byDistance = Double.compare(b.distance, a.distance);
            if (byDistance != 0) {
                return byDistance;
            }
            return Long.compare(b.order, a.order);
        });
        long order = 0L;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        while (!cursor.isFinished()) {
            if (visited >= budget) {
                truncated = true;
                break;
            }
            LevelChunkSection section = cursor.section(level);
            visited++;
            if (section == null || section.hasOnlyAir() || !section.maybeHas(MAY_REVEAL)) {
                cursor.advanceSection();
                continue;
            }
            int sectionX = cursor.sectionX();
            int sectionY = cursor.sectionY();
            int sectionZ = cursor.sectionZ();
            while (!cursor.isFinished()
                    && cursor.sectionX() == sectionX && cursor.sectionY() == sectionY
                    && cursor.sectionZ() == sectionZ) {
                if (visited >= budget) {
                    truncated = true;
                    break;
                }
                int dx = cursor.worldX() - centre.getX();
                int dy = cursor.worldY() - centre.getY();
                int dz = cursor.worldZ() - centre.getZ();
                int distanceSqr = dx * dx + dy * dy + dz * dz;
                if (distanceSqr > radiusSqr) {
                    cursor.moveNext();
                    continue;
                }
                visited++;
                pos.set(cursor.worldX(), cursor.worldY(), cursor.worldZ());
                BlockState state = section.getBlockState(cursor.localX(), cursor.localY(), cursor.localZ());
                Category category = categoryOf(level, pos, state);
                if (category != null) {
                    double distance = Math.sqrt(distanceSqr);
                    if (nearest.size() < maxResults) {
                        nearest.add(new ScoredHit(new Hit(pos.immutable(), category), distance, order++));
                    } else if (distance < nearest.peek().distance) {
                        nearest.poll();
                        nearest.add(new ScoredHit(new Hit(pos.immutable(), category), distance, order++));
                    }
                }
                cursor.moveNext();
            }
            if (truncated) {
                break;
            }
        }
        List<ScoredHit> ordered = new ArrayList<>(nearest);
        ordered.sort((a, b) -> {
            int byDistance = Double.compare(a.distance, b.distance);
            return byDistance != 0 ? byDistance : Long.compare(a.order, b.order);
        });
        List<Hit> hits = new ArrayList<>(ordered.size());
        for (ScoredHit scored : ordered) {
            hits.add(scored.hit);
        }
        boolean cut = truncated || !cursor.isFinished();
        return new Result(List.copyOf(hits), visited, cut);
    }

    private record ScoredHit(Hit hit, double distance, long order) {
    }
}
