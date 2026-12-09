// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.scarab;

import it.unimi.dsi.fastutil.objects.Object2ObjectArrayMap;
import it.unimi.dsi.fastutil.objects.ObjectArraySet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheckResult;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Incrementally locates the nearest unvisited archaeological structure matching a {@link ScarabTarget},
 * caching per-level structure presence checks so repeated searches avoid redundant disk and worldgen work.
 */
public final class ScarabLocator {

    public static final int MAX_SEARCH_BLOCKS = 2500;
    public static final double CLOSE_DISTANCE = 60.0;

    private static final int MAX_CACHE_ENTRIES_PER_LEVEL = 8192;
    private static final BlockPos NO_STRUCTURE = new BlockPos(Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE);
    private static final Map<ServerLevel, Map<CellKey, BlockPos>> LEVEL_CACHE =
            Collections.synchronizedMap(new WeakHashMap<>());

    public record LocateResult(BlockPos targetPos, Identifier structureId, ChunkPos startChunk, boolean close) {
    }

    private record CellKey(Identifier structureId, long chunkPos) {
    }

    private record Candidate(BlockPos pos, Identifier structureId, ChunkPos startChunk, double distSqr) {
    }

    private record CellTarget(
            StructurePlacement placement,
            Set<Holder<Structure>> structures,
            ChunkPos chunkPos,
            double distSqr
    ) {
    }

    private ScarabLocator() {
    }

    public static void clearCache(ServerLevel level) {
        synchronized (LEVEL_CACHE) {
            LEVEL_CACHE.remove(level);
        }
    }

    private static Map<CellKey, BlockPos> getLevelCache(ServerLevel level) {
        synchronized (LEVEL_CACHE) {
            return LEVEL_CACHE.computeIfAbsent(level, ignored -> Collections.synchronizedMap(
                    new LinkedHashMap<>(512, 0.75F, true) {
                        @Override
                        protected boolean removeEldestEntry(Map.Entry<CellKey, BlockPos> eldest) {
                            return this.size() > MAX_CACHE_ENTRIES_PER_LEVEL;
                        }
                    }
            ));
        }
    }

    public static Optional<LocateResult> findNearestUnvisited(ServerLevel level, BlockPos origin, ScarabTarget target, ScarabVisitedSites visited) {
        SearchSession session = createSearch(level, origin, target, visited);
        while (!session.isDone()) {
            session.step(level, Long.MAX_VALUE, Integer.MAX_VALUE);
        }
        return session.result();
    }

    public static SearchSession createSearch(ServerLevel level, BlockPos origin, ScarabTarget target, ScarabVisitedSites visited) {
        Registry<Structure> structureRegistry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        Optional<HolderSet.Named<Structure>> tagSet = structureRegistry.get(target.tag());
        if (tagSet.isEmpty() || tagSet.get().size() == 0) {
            return SearchSession.empty();
        }

        ChunkGeneratorStructureState generatorState = level.getChunkSource().getGeneratorState();
        Map<StructurePlacement, Set<Holder<Structure>>> placementScans = new Object2ObjectArrayMap<>();
        for (Holder<Structure> holder : tagSet.get()) {
            for (StructurePlacement placement : generatorState.getPlacementsForStructure(holder)) {
                placementScans.computeIfAbsent(placement, p -> new ObjectArraySet<>()).add(holder);
            }
        }
        if (placementScans.isEmpty()) {
            return SearchSession.empty();
        }

        double maxDistSqr = (double) MAX_SEARCH_BLOCKS * MAX_SEARCH_BLOCKS;
        List<CellTarget> ringTargets = new ArrayList<>();
        List<Map.Entry<StructurePlacement, Set<Holder<Structure>>>> randomSpreadEntries = new ArrayList<>();

        for (Map.Entry<StructurePlacement, Set<Holder<Structure>>> entry : placementScans.entrySet()) {
            if (entry.getKey() instanceof ConcentricRingsStructurePlacement rings) {
                List<ChunkPos> positions = generatorState.getRingPositionsFor(rings);
                if (positions != null) {
                    for (ChunkPos chunkPos : positions) {
                        double distSqr = horizontalDistSqr(origin, rings.getLocatePos(chunkPos));
                        if (distSqr <= maxDistSqr) {
                            ringTargets.add(new CellTarget(rings, entry.getValue(), chunkPos, distSqr));
                        }
                    }
                }
            } else if (entry.getKey() instanceof RandomSpreadStructurePlacement) {
                randomSpreadEntries.add(entry);
            }
        }

        ringTargets.sort(Comparator.comparingDouble(CellTarget::distSqr));

        int maxCellRadius = -1;
        if (!randomSpreadEntries.isEmpty()) {
            maxCellRadius = 1;
            for (Map.Entry<StructurePlacement, Set<Holder<Structure>>> entry : randomSpreadEntries) {
                RandomSpreadStructurePlacement rp = (RandomSpreadStructurePlacement) entry.getKey();
                int cells = Math.max(2, (MAX_SEARCH_BLOCKS / (Math.max(1, rp.spacing()) * 16)) + 1);
                if (cells > maxCellRadius) {
                    maxCellRadius = cells;
                }
            }
        }

        if (ringTargets.isEmpty() && randomSpreadEntries.isEmpty()) {
            return SearchSession.empty();
        }

        return new SearchSession(
                origin,
                visited,
                structureRegistry,
                generatorState.getLevelSeed(),
                maxDistSqr,
                ringTargets,
                randomSpreadEntries,
                maxCellRadius
        );
    }

    /**
     * Stateful incremental search session that evaluates candidate placement cells across multiple ticks
     * within a per-tick time and uncached-probe budget.
     */
    public static final class SearchSession {

        private final BlockPos origin;
        private final ScarabVisitedSites visited;
        private final @Nullable Registry<Structure> structureRegistry;
        private final long seed;
        private final double maxDistSqr;
        private final List<CellTarget> concentricTargets;
        private final List<Map.Entry<StructurePlacement, Set<Holder<Structure>>>> randomSpreadEntries;
        private final int maxCellRadius;

        private int concentricIndex;
        private int currentRadius;
        private List<CellTarget> currentRingTargets = List.of();
        private int currentRingIndex;
        private boolean ringInitialized;
        private boolean foundInCurrentRing;

        private @Nullable Candidate best;
        private boolean done;
        private Optional<LocateResult> result = Optional.empty();

        private SearchSession(
                BlockPos origin,
                ScarabVisitedSites visited,
                @Nullable Registry<Structure> structureRegistry,
                long seed,
                double maxDistSqr,
                List<CellTarget> concentricTargets,
                List<Map.Entry<StructurePlacement, Set<Holder<Structure>>>> randomSpreadEntries,
                int maxCellRadius
        ) {
            this.origin = origin;
            this.visited = visited;
            this.structureRegistry = structureRegistry;
            this.seed = seed;
            this.maxDistSqr = maxDistSqr;
            this.concentricTargets = concentricTargets;
            this.randomSpreadEntries = randomSpreadEntries;
            this.maxCellRadius = maxCellRadius;
        }

        public static SearchSession empty() {
            SearchSession session = new SearchSession(
                    BlockPos.ZERO,
                    ScarabVisitedSites.EMPTY,
                    null,
                    0L,
                    0.0,
                    List.of(),
                    List.of(),
                    -1
            );
            session.done = true;
            session.result = Optional.empty();
            return session;
        }

        public boolean isDone() {
            return this.done;
        }

        public Optional<LocateResult> result() {
            return this.result;
        }

        /**
         * Advances the search by at least one candidate cell (if not yet complete), stopping once
         * {@code maxUncachedChecks} or {@code timeBudgetNanos} is reached.
         *
         * @return {@code true} when the search has finished.
         */
        public boolean step(ServerLevel level, long timeBudgetNanos, int maxUncachedChecks) {
            if (this.done) {
                return true;
            }
            if (this.structureRegistry == null) {
                this.done = true;
                this.result = Optional.empty();
                return true;
            }

            long startNanos = System.nanoTime();
            int uncachedChecks = 0;
            boolean evaluatedAny = false;

            StructureManager structureManager = level.structureManager();
            Map<CellKey, BlockPos> cache = getLevelCache(level);

            while (!this.done) {
                if (evaluatedAny && (uncachedChecks >= maxUncachedChecks || (System.nanoTime() - startNanos) >= timeBudgetNanos)) {
                    break;
                }

                if (this.concentricIndex < this.concentricTargets.size()) {
                    CellTarget cell = this.concentricTargets.get(this.concentricIndex);
                    if (this.best != null && cell.distSqr() >= this.best.distSqr()) {
                        this.concentricIndex = this.concentricTargets.size();
                        continue;
                    }
                    this.concentricIndex++;
                    evaluatedAny = true;
                    uncachedChecks += this.evaluateCell(cell, level, structureManager, cache, false);
                    continue;
                }

                if (this.randomSpreadEntries.isEmpty() || this.currentRadius > this.maxCellRadius) {
                    this.finalizeResult(level);
                    break;
                }

                if (!this.ringInitialized) {
                    this.buildCurrentRingTargets();
                }

                if (this.currentRingIndex < this.currentRingTargets.size()) {
                    CellTarget cell = this.currentRingTargets.get(this.currentRingIndex);
                    if (this.foundInCurrentRing && this.best != null && cell.distSqr() >= this.best.distSqr()) {
                        this.finalizeResult(level);
                        break;
                    }
                    this.currentRingIndex++;
                    evaluatedAny = true;
                    uncachedChecks += this.evaluateCell(cell, level, structureManager, cache, true);
                } else {
                    if (this.foundInCurrentRing && this.best != null) {
                        this.finalizeResult(level);
                        break;
                    }
                    this.currentRadius++;
                    this.ringInitialized = false;
                }
            }

            return this.done;
        }

        private void buildCurrentRingTargets() {
            int chunkOriginX = SectionPos.blockToSectionCoord(this.origin.getX());
            int chunkOriginZ = SectionPos.blockToSectionCoord(this.origin.getZ());
            int radius = this.currentRadius;
            List<CellTarget> targets = new ArrayList<>();

            for (Map.Entry<StructurePlacement, Set<Holder<Structure>>> entry : this.randomSpreadEntries) {
                RandomSpreadStructurePlacement rp = (RandomSpreadStructurePlacement) entry.getKey();
                int spacing = rp.spacing();
                int cellsForPlacement = Math.max(2, (MAX_SEARCH_BLOCKS / (Math.max(1, spacing) * 16)) + 1);
                if (radius > cellsForPlacement) {
                    continue;
                }
                for (int x = -radius; x <= radius; x++) {
                    boolean xEdge = x == -radius || x == radius;
                    for (int z = -radius; z <= radius; z++) {
                        boolean zEdge = z == -radius || z == radius;
                        if (!xEdge && !zEdge) {
                            continue;
                        }
                        int sectorX = chunkOriginX + spacing * x;
                        int sectorZ = chunkOriginZ + spacing * z;
                        ChunkPos chunkTarget = rp.getPotentialStructureChunk(this.seed, sectorX, sectorZ);
                        double distSqr = horizontalDistSqr(this.origin, rp.getLocatePos(chunkTarget));
                        if (distSqr <= this.maxDistSqr) {
                            targets.add(new CellTarget(rp, entry.getValue(), chunkTarget, distSqr));
                        }
                    }
                }
            }

            targets.sort(Comparator.comparingDouble(CellTarget::distSqr));
            this.currentRingTargets = targets;
            this.currentRingIndex = 0;
            this.ringInitialized = true;
            this.foundInCurrentRing = false;
        }

        private int evaluateCell(
                CellTarget cell,
                ServerLevel level,
                StructureManager structureManager,
                Map<CellKey, BlockPos> cache,
                boolean isRandomSpreadRing
        ) {
            if (this.structureRegistry == null) {
                return 0;
            }
            int uncached = 0;
            ChunkPos chunkTarget = cell.chunkPos();
            long packedChunk = chunkTarget.pack();

            for (Holder<Structure> holder : cell.structures()) {
                Identifier structureId = this.structureRegistry.getKey(holder.value());
                if (structureId == null || this.visited.isVisited(level.dimension(), structureId, chunkTarget)) {
                    continue;
                }

                CellKey cacheKey = new CellKey(structureId, packedChunk);
                BlockPos cachedPos = cache.get(cacheKey);
                if (cachedPos != null) {
                    if (!NO_STRUCTURE.equals(cachedPos)) {
                        this.recordHit(cachedPos, structureId, chunkTarget, cell.distSqr(), isRandomSpreadRing);
                        break;
                    }
                    continue;
                }

                uncached++;
                StructureCheckResult fastCheck = structureManager.checkStructurePresence(chunkTarget, holder.value(), cell.placement(), false);
                if (fastCheck == StructureCheckResult.START_NOT_PRESENT) {
                    cache.put(cacheKey, NO_STRUCTURE);
                    continue;
                }
                if (fastCheck == StructureCheckResult.START_PRESENT) {
                    BlockPos locatePos = cell.placement().getLocatePos(chunkTarget);
                    cache.put(cacheKey, locatePos);
                    this.recordHit(locatePos, structureId, chunkTarget, cell.distSqr(), isRandomSpreadRing);
                    break;
                }

                ChunkAccess chunk = level.getChunk(chunkTarget.x(), chunkTarget.z(), ChunkStatus.STRUCTURE_STARTS);
                StructureStart start = structureManager.getStartForStructure(SectionPos.bottomOf(chunk), holder.value(), chunk);
                if (start != null && start.isValid()) {
                    BlockPos locatePos = cell.placement().getLocatePos(start.getChunkPos());
                    cache.put(cacheKey, locatePos);
                    this.recordHit(locatePos, structureId, start.getChunkPos(), cell.distSqr(), isRandomSpreadRing);
                    break;
                } else {
                    cache.put(cacheKey, NO_STRUCTURE);
                }
            }
            return uncached;
        }

        private void recordHit(BlockPos pos, Identifier structureId, ChunkPos startChunk, double distSqr, boolean isRandomSpreadRing) {
            if (isRandomSpreadRing) {
                this.foundInCurrentRing = true;
            }
            if (this.best == null || distSqr < this.best.distSqr()) {
                this.best = new Candidate(pos, structureId, startChunk, distSqr);
            }
        }

        private void finalizeResult(ServerLevel level) {
            this.done = true;
            if (this.best == null || this.structureRegistry == null) {
                this.result = Optional.empty();
                return;
            }

            double horizDist = Math.hypot(this.best.pos().getX() - this.origin.getX(), this.best.pos().getZ() - this.origin.getZ());
            boolean close = horizDist < CLOSE_DISTANCE;
            BlockPos finalPos = this.best.pos();

            if (close) {
                int targetX = finalPos.getX();
                int targetZ = finalPos.getZ();
                Structure structure = this.structureRegistry.getValue(this.best.structureId());
                if (structure != null) {
                    ChunkAccess chunk = level.getChunk(this.best.startChunk().x(), this.best.startChunk().z(), ChunkStatus.STRUCTURE_STARTS);
                    StructureStart start = level.structureManager().getStartForStructure(SectionPos.bottomOf(chunk), structure, chunk);
                    if (start != null && start.isValid()) {
                        BoundingBox box = start.getBoundingBox();
                        targetX = (box.minX() + box.maxX()) / 2;
                        targetZ = (box.minZ() + box.maxZ()) / 2;
                    }
                }
                int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE, targetX, targetZ);
                finalPos = new BlockPos(targetX, surfaceY, targetZ);
            }

            this.result = Optional.of(new LocateResult(finalPos, this.best.structureId(), this.best.startChunk(), close));
        }
    }

    private static double horizontalDistSqr(BlockPos a, BlockPos b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }
}
