// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.scarab;

import com.mojang.datafixers.util.Pair;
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
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Locates the nearest unvisited archaeological structure matching a {@link ScarabTarget}.
 */
public final class ScarabLocator {

    public static final int MAX_SEARCH_BLOCKS = 2500;
    public static final double CLOSE_DISTANCE = 60.0;

    public record LocateResult(BlockPos targetPos, Identifier structureId, ChunkPos startChunk, boolean close) {
    }

    private record Candidate(BlockPos pos, Identifier structureId, ChunkPos startChunk, double distSqr) {
    }

    private ScarabLocator() {
    }

    public static Optional<LocateResult> findNearestUnvisited(ServerLevel level, BlockPos origin, ScarabTarget target, ScarabVisitedSites visited) {
        Registry<Structure> structureRegistry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        Optional<HolderSet.Named<Structure>> tagSet = structureRegistry.get(target.tag());
        if (tagSet.isEmpty() || tagSet.get().size() == 0) {
            return Optional.empty();
        }

        ChunkGeneratorStructureState generatorState = level.getChunkSource().getGeneratorState();
        StructureManager structureManager = level.structureManager();

        Map<StructurePlacement, Set<Holder<Structure>>> placementScans = new Object2ObjectArrayMap<>();
        for (Holder<Structure> holder : tagSet.get()) {
            for (StructurePlacement placement : generatorState.getPlacementsForStructure(holder)) {
                placementScans.computeIfAbsent(placement, p -> new ObjectArraySet<>()).add(holder);
            }
        }
        if (placementScans.isEmpty()) {
            return Optional.empty();
        }

        double maxDistSqr = (double) MAX_SEARCH_BLOCKS * MAX_SEARCH_BLOCKS;
        Candidate best = null;
        List<Map.Entry<StructurePlacement, Set<Holder<Structure>>>> randomSpreadEntries = new ArrayList<>();

        for (Map.Entry<StructurePlacement, Set<Holder<Structure>>> entry : placementScans.entrySet()) {
            if (entry.getKey() instanceof ConcentricRingsStructurePlacement rings) {
                Candidate found = scanRings(entry.getValue(), level, structureRegistry, structureManager, origin, rings, visited, maxDistSqr);
                if (found != null && (best == null || found.distSqr() < best.distSqr())) {
                    best = found;
                }
            } else if (entry.getKey() instanceof RandomSpreadStructurePlacement) {
                randomSpreadEntries.add(entry);
            }
        }

        if (!randomSpreadEntries.isEmpty()) {
            int maxCellRadius = 1;
            for (Map.Entry<StructurePlacement, Set<Holder<Structure>>> entry : randomSpreadEntries) {
                RandomSpreadStructurePlacement rp = (RandomSpreadStructurePlacement) entry.getKey();
                int cells = Math.max(2, (MAX_SEARCH_BLOCKS / (Math.max(1, rp.spacing()) * 16)) + 1);
                if (cells > maxCellRadius) {
                    maxCellRadius = cells;
                }
            }

            int chunkOriginX = SectionPos.blockToSectionCoord(origin.getX());
            int chunkOriginZ = SectionPos.blockToSectionCoord(origin.getZ());
            long seed = generatorState.getLevelSeed();

            for (int radius = 0; radius <= maxCellRadius; radius++) {
                boolean foundInRing = false;
                for (Map.Entry<StructurePlacement, Set<Holder<Structure>>> entry : randomSpreadEntries) {
                    RandomSpreadStructurePlacement rp = (RandomSpreadStructurePlacement) entry.getKey();
                    int cellsForPlacement = Math.max(2, (MAX_SEARCH_BLOCKS / (Math.max(1, rp.spacing()) * 16)) + 1);
                    if (radius > cellsForPlacement) {
                        continue;
                    }
                    Candidate found = scanRandomSpreadRing(entry.getValue(), level, structureRegistry, structureManager,
                            origin, chunkOriginX, chunkOriginZ, radius, seed, rp, visited, maxDistSqr);
                    if (found != null) {
                        foundInRing = true;
                        if (best == null || found.distSqr() < best.distSqr()) {
                            best = found;
                        }
                    }
                }
                if (foundInRing && best != null) {
                    break;
                }
            }
        }

        if (best == null) {
            return Optional.empty();
        }

        double horizDist = Math.hypot(best.pos().getX() - origin.getX(), best.pos().getZ() - origin.getZ());
        boolean close = horizDist < CLOSE_DISTANCE;
        BlockPos finalPos = best.pos();

        if (close) {
            int targetX = finalPos.getX();
            int targetZ = finalPos.getZ();
            Structure structure = structureRegistry.getValue(best.structureId());
            if (structure != null) {
                ChunkAccess chunk = level.getChunk(best.startChunk().x(), best.startChunk().z(), ChunkStatus.STRUCTURE_STARTS);
                StructureStart start = structureManager.getStartForStructure(SectionPos.bottomOf(chunk), structure, chunk);
                if (start != null && start.isValid()) {
                    BoundingBox box = start.getBoundingBox();
                    targetX = (box.minX() + box.maxX()) / 2;
                    targetZ = (box.minZ() + box.maxZ()) / 2;
                }
            }
            int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE, targetX, targetZ);
            finalPos = new BlockPos(targetX, surfaceY, targetZ);
        }

        return Optional.of(new LocateResult(finalPos, best.structureId(), best.startChunk(), close));
    }

    private static @Nullable Candidate scanRings(
            Set<Holder<Structure>> structures,
            ServerLevel level,
            Registry<Structure> structureRegistry,
            StructureManager structureManager,
            BlockPos origin,
            ConcentricRingsStructurePlacement rings,
            ScarabVisitedSites visited,
            double maxDistSqr
    ) {
        List<ChunkPos> positions = level.getChunkSource().getGeneratorState().getRingPositionsFor(rings);
        if (positions == null) {
            return null;
        }
        Candidate closest = null;
        for (ChunkPos chunkPos : positions) {
            BlockPos rough = rings.getLocatePos(chunkPos);
            double distSqr = horizontalDistSqr(origin, rough);
            if (distSqr > maxDistSqr || (closest != null && distSqr >= closest.distSqr())) {
                continue;
            }
            Pair<BlockPos, Identifier> hit = checkCandidate(structures, level, structureRegistry, structureManager, rings, chunkPos, visited);
            if (hit != null) {
                closest = new Candidate(hit.getFirst(), hit.getSecond(), chunkPos, distSqr);
            }
        }
        return closest;
    }

    private static @Nullable Candidate scanRandomSpreadRing(
            Set<Holder<Structure>> structures,
            ServerLevel level,
            Registry<Structure> structureRegistry,
            StructureManager structureManager,
            BlockPos origin,
            int chunkOriginX,
            int chunkOriginZ,
            int radius,
            long seed,
            RandomSpreadStructurePlacement placement,
            ScarabVisitedSites visited,
            double maxDistSqr
    ) {
        int spacing = placement.spacing();
        Candidate closest = null;
        for (int x = -radius; x <= radius; x++) {
            boolean xEdge = x == -radius || x == radius;
            for (int z = -radius; z <= radius; z++) {
                boolean zEdge = z == -radius || z == radius;
                if (!xEdge && !zEdge) {
                    continue;
                }
                int sectorX = chunkOriginX + spacing * x;
                int sectorZ = chunkOriginZ + spacing * z;
                ChunkPos chunkTarget = placement.getPotentialStructureChunk(seed, sectorX, sectorZ);
                BlockPos rough = placement.getLocatePos(chunkTarget);
                double distSqr = horizontalDistSqr(origin, rough);
                if (distSqr > maxDistSqr || (closest != null && distSqr >= closest.distSqr())) {
                    continue;
                }
                Pair<BlockPos, Identifier> hit = checkCandidate(structures, level, structureRegistry, structureManager, placement, chunkTarget, visited);
                if (hit != null) {
                    closest = new Candidate(hit.getFirst(), hit.getSecond(), chunkTarget, distSqr);
                }
            }
        }
        return closest;
    }

    private static @Nullable Pair<BlockPos, Identifier> checkCandidate(
            Set<Holder<Structure>> structures,
            ServerLevel level,
            Registry<Structure> structureRegistry,
            StructureManager structureManager,
            StructurePlacement placement,
            ChunkPos chunkTarget,
            ScarabVisitedSites visited
    ) {
        for (Holder<Structure> holder : structures) {
            Identifier structureId = structureRegistry.getKey(holder.value());
            if (structureId == null || visited.isVisited(level.dimension(), structureId, chunkTarget)) {
                continue;
            }
            StructureCheckResult fastCheck = structureManager.checkStructurePresence(chunkTarget, holder.value(), placement, false);
            if (fastCheck == StructureCheckResult.START_NOT_PRESENT) {
                continue;
            }
            if (fastCheck == StructureCheckResult.START_PRESENT) {
                return Pair.of(placement.getLocatePos(chunkTarget), structureId);
            }
            ChunkAccess chunk = level.getChunk(chunkTarget.x(), chunkTarget.z(), ChunkStatus.STRUCTURE_STARTS);
            StructureStart start = structureManager.getStartForStructure(SectionPos.bottomOf(chunk), holder.value(), chunk);
            if (start != null && start.isValid()) {
                return Pair.of(placement.getLocatePos(start.getChunkPos()), structureId);
            }
        }
        return null;
    }

    private static double horizontalDistSqr(BlockPos a, BlockPos b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }
}
