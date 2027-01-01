// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.optics;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.libation.vessel.BeamVesselBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.CelestialCollectorBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.LensStandBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.LibationPrismBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.MeridianDaisBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.RelayMirrorBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.SplitterPrismBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/**
 * Traces celestial light rays from all {@link CelestialCollectorBlockEntity} sources around a {@link MeridianDaisBlockEntity}.
 * <p>
 * Rules enforced by the trace itself:
 * <ul>
 *     <li>Consecutive ray nodes (collector, any optic, dais) need at least one empty block between them: Chebyshev
 *     distance of their block positions must be at least 2.</li>
 *     <li>After every Lens Stand holding an item the ray must be bent at a Relay Mirror, Libation Prism or
 *     Splitter/Combiner whose outgoing direction differs from the incoming direction, before it reaches another
 *     item-holding Lens Stand or the dais. An empty Lens Stand passes through without requiring a bend; an empty
 *     Libation Prism is a normal bending optic.</li>
 *     <li>A ray carries one phase: the last filled Libation Prism sets the chain and resets the items, and splitter
 *     branches or a combiner start fresh after the split/merge, so trunk content never counts for a branch.</li>
 * </ul>
 * A ray that breaks a rule ends at the offending node with a {@link MeridianFault}, its final beam segment marked as
 * error and the fault recorded for that node and the dais.
 */
public final class OpticalTrace {

    public static final int COLLECTOR_SCAN_RADIUS = 16;
    public static final double MAX_HOP_RANGE = 16.0;
    public static final int MAX_HOPS = 24;
    public static final int MIN_NODE_SPACING = 2;
    private static final double NODE_HIT_RADIUS = 0.56;
    private static final double MIN_INTENSITY = 0.05;
    private static final float SOLAR_MIRROR_LOSS = 0.04F;
    private static final float LUNAR_MIRROR_LOSS = 0.10F;
    private static final float SPLITTER_FACTOR = 0.85F;
    private static final float COMBINER_MAX_INTENSITY = 1.5F;

    private OpticalTrace() {
    }

    /**
     * Scans the area around {@code daisPos} and traces every active collector beam to produce an {@link OpticalNetwork}.
     */
    public static OpticalNetwork survey(Level level, BlockPos daisPos) {
        List<BlockPos> collectors = new ArrayList<>();
        List<BlockPos> nodes = new ArrayList<>();
        for (int dx = -COLLECTOR_SCAN_RADIUS; dx <= COLLECTOR_SCAN_RADIUS; dx++) {
            for (int dy = -6; dy <= 10; dy++) {
                for (int dz = -COLLECTOR_SCAN_RADIUS; dz <= COLLECTOR_SCAN_RADIUS; dz++) {
                    BlockPos p = daisPos.offset(dx, dy, dz);
                    if (!level.hasChunkAt(p)) {
                        continue;
                    }
                    BlockEntity be = level.getBlockEntity(p);
                    if (be instanceof OpticNode) {
                        nodes.add(p.immutable());
                        if (be instanceof CelestialCollectorBlockEntity) {
                            collectors.add(p.immutable());
                        }
                    }
                }
            }
        }

        Context context = new Context(level, daisPos, nodes);
        for (BlockPos collectorPos : collectors) {
            if (!(level.getBlockEntity(collectorPos) instanceof CelestialCollectorBlockEntity collector)) {
                continue;
            }
            SkyLightKind sky = collector.currentSkyLight(level);
            float intensity = collector.currentIntensity(level, sky);
            if (sky == SkyLightKind.NONE || intensity <= MIN_INTENSITY) {
                continue;
            }
            trace(context, collectorPos, collectorPos, collector.opticalCenter(), collector.aim().direction(),
                    sky, intensity, 0, 0.0F, Chain.EMPTY, null, List.of(), false, new HashSet<>());
        }

        while (!context.pendingCombiners.isEmpty()) {
            BlockPos combinerPos = context.pendingCombiners.poll();
            if (!context.processedCombiners.add(combinerPos)) {
                continue;
            }
            CombinerAccumulator acc = context.combiners.get(combinerPos);
            if (acc == null || acc.intensity < MIN_INTENSITY) {
                continue;
            }
            if (!(level.getBlockEntity(combinerPos) instanceof OpticNode node)) {
                continue;
            }
            trace(context, acc.sourcePos, combinerPos, node.opticalCenter(), acc.direction, acc.sky,
                    acc.intensity, acc.bounces, acc.pathLength, Chain.EMPTY, null, List.of(),
                    false, new HashSet<>(acc.visited));
        }

        return new OpticalNetwork(context.branches, context.visuals, context.brokenRays, context.faults, nodes);
    }

    /**
     * Result of surveying beams reaching a {@link BeamVesselBlockEntity} (Lustral Basin or Abzu Basin).
     */
    public record BeamReception(SkyLightKind sky, float intensity, List<OpticalNetwork.BeamSegment> segments, boolean nearbyDais) {
        public static final BeamReception EMPTY = new BeamReception(SkyLightKind.NONE, 0.0F, List.of(), false);
    }

    /**
     * Surveys active celestial beams arriving at {@code receiverPos} through Relay Mirrors, Prisms, Lens Stands, and
     * Splitter/Combiners without enforcing Dais-only spacing or bend rules.
     */
    public static BeamReception surveyBeamReceiver(Level level, BlockPos receiverPos, SkyLightKind requiredSky) {
        List<BlockPos> collectors = new ArrayList<>();
        List<BlockPos> nodes = new ArrayList<>();
        boolean nearbyDais = false;
        for (int dx = -COLLECTOR_SCAN_RADIUS; dx <= COLLECTOR_SCAN_RADIUS; dx++) {
            for (int dy = -6; dy <= 10; dy++) {
                for (int dz = -COLLECTOR_SCAN_RADIUS; dz <= COLLECTOR_SCAN_RADIUS; dz++) {
                    BlockPos p = receiverPos.offset(dx, dy, dz);
                    if (!level.hasChunkAt(p)) {
                        continue;
                    }
                    BlockEntity be = level.getBlockEntity(p);
                    if (be instanceof OpticNode) {
                        nodes.add(p.immutable());
                        if (be instanceof CelestialCollectorBlockEntity) {
                            collectors.add(p.immutable());
                        }
                        if (be instanceof MeridianDaisBlockEntity) {
                            nearbyDais = true;
                        }
                    }
                }
            }
        }

        if (collectors.isEmpty()) {
            return new BeamReception(SkyLightKind.NONE, 0.0F, List.of(), nearbyDais);
        }

        ReceiverContext ctx = new ReceiverContext(level, receiverPos, requiredSky, nodes);
        for (BlockPos collectorPos : collectors) {
            if (!(level.getBlockEntity(collectorPos) instanceof CelestialCollectorBlockEntity collector)) {
                continue;
            }
            SkyLightKind sky = collector.currentSkyLight(level);
            float intensity = collector.currentIntensity(level, sky);
            if (sky == SkyLightKind.NONE || intensity <= MIN_INTENSITY) {
                continue;
            }
            traceReceiver(ctx, collectorPos, collector.opticalCenter(), collector.aim().direction(), sky, intensity,
                    new ArrayList<>(), new HashSet<>());
        }

        while (!ctx.pendingCombiners.isEmpty()) {
            BlockPos combinerPos = ctx.pendingCombiners.poll();
            if (!ctx.processedCombiners.add(combinerPos)) {
                continue;
            }
            ReceiverCombiner acc = ctx.combiners.get(combinerPos);
            if (acc == null || acc.intensity < MIN_INTENSITY) {
                continue;
            }
            if (!(level.getBlockEntity(combinerPos) instanceof OpticNode node)) {
                continue;
            }
            traceReceiver(ctx, combinerPos, node.opticalCenter(), acc.direction, acc.sky, acc.intensity,
                    new ArrayList<>(acc.path), new HashSet<>(acc.visited));
        }

        if (ctx.matchingIntensity > 0.0F) {
            return new BeamReception(requiredSky, Math.min(COMBINER_MAX_INTENSITY, ctx.matchingIntensity),
                    List.copyOf(ctx.segments), nearbyDais);
        }
        if (ctx.otherIntensity > 0.0F && ctx.otherSky != SkyLightKind.NONE) {
            return new BeamReception(ctx.otherSky, Math.min(COMBINER_MAX_INTENSITY, ctx.otherIntensity),
                    List.copyOf(ctx.segments), nearbyDais);
        }
        return new BeamReception(SkyLightKind.NONE, 0.0F, List.of(), nearbyDais);
    }

    private static void traceReceiver(
            ReceiverContext ctx,
            BlockPos currentPos,
            Vec3 from,
            Vec3 dir,
            SkyLightKind sky,
            float intensity,
            List<OpticalNetwork.BeamSegment> path,
            Set<BlockPos> visited
    ) {
        if (intensity < MIN_INTENSITY || visited.size() >= MAX_HOPS) {
            return;
        }
        if (!visited.add(currentPos)) {
            return;
        }

        BlockPos hitPos = null;
        double bestDist = MAX_HOP_RANGE;
        for (BlockPos candidate : ctx.nodes) {
            if (candidate.equals(currentPos) || visited.contains(candidate)) {
                continue;
            }
            if (!(ctx.level.getBlockEntity(candidate) instanceof OpticNode node)) {
                continue;
            }
            double d = intersectRayWithSphere(from, dir, node.opticalCenter(), NODE_HIT_RADIUS, bestDist);
            if (d >= 0.0 && d < bestDist) {
                bestDist = d;
                hitPos = candidate;
            }
        }

        double solidDist = solidBlockDistance(ctx.level, from, dir, bestDist, currentPos, hitPos);
        if (hitPos == null || solidDist < bestDist - 0.05) {
            return;
        }
        if (!(ctx.level.getBlockEntity(hitPos) instanceof OpticNode hitNode)) {
            return;
        }

        Vec3 hitCenter = hitNode.opticalCenter();
        OpticalNetwork.BeamSegment segment = new OpticalNetwork.BeamSegment(from, hitCenter, sky, sky.haloColor(), false, intensity, false);
        List<OpticalNetwork.BeamSegment> nextPath = new ArrayList<>(path);
        nextPath.add(segment);

        if (hitPos.equals(ctx.receiverPos)) {
            if (sky == ctx.requiredSky) {
                ctx.matchingIntensity += intensity;
            } else {
                ctx.otherSky = sky;
                ctx.otherIntensity += intensity;
            }
            ctx.segments.addAll(nextPath);
            return;
        }

        BlockEntity hitBe = ctx.level.getBlockEntity(hitPos);
        if (hitBe instanceof RelayMirrorBlockEntity mirror) {
            float loss = mirror.bounceLoss(sky);
            traceReceiver(ctx, hitPos, hitCenter, mirror.aim().direction(), sky, intensity - loss, nextPath, new HashSet<>(visited));
        } else if (hitBe instanceof LensStandBlockEntity lens) {
            traceReceiver(ctx, hitPos, hitCenter, lens.aim().direction(), sky, intensity, nextPath, new HashSet<>(visited));
        } else if (hitBe instanceof LibationPrismBlockEntity prism) {
            traceReceiver(ctx, hitPos, hitCenter, prism.aim().direction(), sky, intensity, nextPath, new HashSet<>(visited));
        } else if (hitBe instanceof SplitterPrismBlockEntity splitter) {
            OpticAim aim = splitter.aim();
            if (splitter.isCombiner()) {
                ctx.combine(hitPos, sky, intensity, aim.direction(), nextPath, visited);
            } else {
                for (int yawOffset : new int[]{-2, 2}) {
                    Vec3 outDir = aim.withYawOffset(yawOffset).direction();
                    traceReceiver(ctx, hitPos, hitCenter, outDir, sky, intensity * SPLITTER_FACTOR, nextPath, new HashSet<>(visited));
                }
            }
        }
    }

    private static final class ReceiverContext {
        private final Level level;
        private final BlockPos receiverPos;
        private final SkyLightKind requiredSky;
        private final List<BlockPos> nodes;
        private final List<OpticalNetwork.BeamSegment> segments = new ArrayList<>();
        private final Map<BlockPos, ReceiverCombiner> combiners = new HashMap<>();
        private final Queue<BlockPos> pendingCombiners = new ArrayDeque<>();
        private final Set<BlockPos> processedCombiners = new HashSet<>();
        private float matchingIntensity;
        private float otherIntensity;
        private SkyLightKind otherSky = SkyLightKind.NONE;

        private ReceiverContext(Level level, BlockPos receiverPos, SkyLightKind requiredSky, List<BlockPos> nodes) {
            this.level = level;
            this.receiverPos = receiverPos;
            this.requiredSky = requiredSky;
            this.nodes = nodes;
        }

        private void combine(BlockPos combinerPos, SkyLightKind sky, float intensity, Vec3 outgoingDir,
                             List<OpticalNetwork.BeamSegment> path, Set<BlockPos> visited) {
            if (this.processedCombiners.contains(combinerPos)) {
                return;
            }
            ReceiverCombiner acc = this.combiners.get(combinerPos);
            if (acc == null) {
                acc = new ReceiverCombiner(sky, outgoingDir);
                this.combiners.put(combinerPos, acc);
                this.pendingCombiners.add(combinerPos);
            }
            if (acc.sky != sky) {
                return;
            }
            acc.intensity = Math.min(COMBINER_MAX_INTENSITY, acc.intensity + intensity);
            acc.path.addAll(path);
            acc.visited.addAll(visited);
        }
    }

    private static final class ReceiverCombiner {
        private final SkyLightKind sky;
        private final Vec3 direction;
        private final List<OpticalNetwork.BeamSegment> path = new ArrayList<>();
        private final Set<BlockPos> visited = new HashSet<>();
        private float intensity;

        private ReceiverCombiner(SkyLightKind sky, Vec3 direction) {
            this.sky = sky;
            this.direction = direction;
        }
    }

    /**
     * Casts a single sighting preview ray from an optic for the client-side Stylus/Sight overlay.
     */
    public static PreviewHit preview(Level level, BlockPos startPos, OpticAim aim) {
        if (!(level.getBlockEntity(startPos) instanceof OpticNode startNode)) {
            Vec3 origin = Vec3.atCenterOf(startPos);
            return new PreviewHit(origin, origin.add(aim.direction().scale(MAX_HOP_RANGE)), null);
        }
        Vec3 from = startNode.opticalCenter();
        Vec3 dir = aim.direction();
        Vec3 end = from.add(dir.scale(MAX_HOP_RANGE));

        BlockPos hitNode = null;
        double bestDist = MAX_HOP_RANGE;
        for (int dx = -16; dx <= 16; dx++) {
            for (int dy = -10; dy <= 10; dy++) {
                for (int dz = -16; dz <= 16; dz++) {
                    BlockPos p = startPos.offset(dx, dy, dz);
                    if (p.equals(startPos) || !level.hasChunkAt(p)) {
                        continue;
                    }
                    if (!(level.getBlockEntity(p) instanceof OpticNode node)) {
                        continue;
                    }
                    double d = intersectRayWithSphere(from, dir, node.opticalCenter(), NODE_HIT_RADIUS, bestDist);
                    if (d >= 0.0 && d < bestDist) {
                        bestDist = d;
                        hitNode = p.immutable();
                    }
                }
            }
        }

        double solidDist = solidBlockDistance(level, from, dir, bestDist, startPos, hitNode);
        if (solidDist < bestDist - 0.05) {
            return new PreviewHit(from, from.add(dir.scale(solidDist)), null);
        }
        if (hitNode != null && level.getBlockEntity(hitNode) instanceof OpticNode target) {
            return new PreviewHit(from, target.opticalCenter(), hitNode);
        }
        return new PreviewHit(from, end, null);
    }

    public record PreviewHit(Vec3 from, Vec3 to, @Nullable BlockPos hitNode) {
    }

    public enum Alignment {
        ALIGNED,
        OUT_OF_RANGE,
        OFF_AXIS
    }

    /**
     * Checks whether a ray from {@code from} along {@code dir} intersects {@code targetCenter} within {@link #MAX_HOP_RANGE}.
     */
    public static Alignment checkAlignment(Vec3 from, Vec3 dir, Vec3 targetCenter) {
        if (from.distanceTo(targetCenter) > MAX_HOP_RANGE) {
            return Alignment.OUT_OF_RANGE;
        }
        double hit = intersectRayWithSphere(from, dir, targetCenter, NODE_HIT_RADIUS, MAX_HOP_RANGE);
        return hit >= 0.0 ? Alignment.ALIGNED : Alignment.OFF_AXIS;
    }

    private static void trace(
            Context context,
            BlockPos sourcePos,
            BlockPos currentPos,
            Vec3 from,
            Vec3 dir,
            SkyLightKind sky,
            float intensity,
            int bounces,
            float pathLength,
            Chain activeChain,
            @Nullable BlockPos activePrismPos,
            List<OpticalNetwork.LensEntry> activeItems,
            boolean needsBend,
            Set<BlockPos> visited
    ) {
        if (intensity < MIN_INTENSITY || visited.size() >= MAX_HOPS) {
            return;
        }
        if (!visited.add(currentPos)) {
            return;
        }

        BlockPos hitPos = null;
        double bestDist = MAX_HOP_RANGE;
        for (BlockPos candidate : context.nodes) {
            if (candidate.equals(currentPos) || visited.contains(candidate)) {
                continue;
            }
            if (!(context.level.getBlockEntity(candidate) instanceof OpticNode node)) {
                continue;
            }
            double d = intersectRayWithSphere(from, dir, node.opticalCenter(), NODE_HIT_RADIUS, bestDist);
            if (d >= 0.0 && d < bestDist) {
                bestDist = d;
                hitPos = candidate;
            }
        }

        double solidDist = solidBlockDistance(context.level, from, dir, bestDist, currentPos, hitPos);
        int chainColor = activeChain.isEmpty() ? sky.haloColor() : activeChain.links().getFirst().principle().value().color();
        if (solidDist < bestDist - 0.05) {
            Vec3 stop = from.add(dir.scale(solidDist));
            context.visuals.add(new OpticalNetwork.BeamSegment(from, stop, sky, chainColor, !activeChain.isEmpty(), intensity, false));
            return;
        }
        if (hitPos == null || !(context.level.getBlockEntity(hitPos) instanceof OpticNode hitNode)) {
            Vec3 stop = from.add(dir.scale(MAX_HOP_RANGE));
            context.visuals.add(new OpticalNetwork.BeamSegment(from, stop, sky, chainColor, !activeChain.isEmpty(), intensity, false));
            return;
        }

        BlockEntity hitBe = context.level.getBlockEntity(hitPos);
        Vec3 hitCenter = hitNode.opticalCenter();
        float newLen = pathLength + (float) bestDist;

        MeridianFault failure = null;
        if (isTooClose(currentPos, hitPos)) {
            failure = MeridianFault.TOO_CLOSE;
        } else if (hitPos.equals(context.daisPos) && hitBe instanceof MeridianDaisBlockEntity && needsBend) {
            failure = MeridianFault.NOT_BENT_AFTER_INGREDIENT;
        } else if (hitBe instanceof LensStandBlockEntity lens && !lens.getItem().isEmpty() && needsBend) {
            failure = MeridianFault.NOT_BENT_AFTER_INGREDIENT;
        }

        if (failure != null) {
            context.visuals.add(new OpticalNetwork.BeamSegment(from, hitCenter, sky, chainColor, !activeChain.isEmpty(), intensity, true));
            context.brokenRays.add(new OpticalNetwork.BrokenRay(sourcePos, hitPos, failure));
            context.faults.putIfAbsent(hitPos, failure);
            return;
        }

        context.visuals.add(new OpticalNetwork.BeamSegment(from, hitCenter, sky, chainColor, !activeChain.isEmpty(), intensity, false));

        if (hitBe instanceof BeamVesselBlockEntity) {
            // Basins absorb directed celestial beams for their own refinement passes.
            return;
        }

        if (hitPos.equals(context.daisPos) && hitBe instanceof MeridianDaisBlockEntity) {
            List<OpticalNetwork.ChainSegment> segments = new ArrayList<>();
            if (activePrismPos != null && !activeChain.isEmpty()) {
                segments.add(new OpticalNetwork.ChainSegment(activePrismPos, activeChain, activeItems, intensity, bounces));
            }
            context.branches.add(new OpticalNetwork.OpticalBranch(
                    sourcePos, sky, dir, bounces, newLen, intensity, segments, new ArrayList<>(visited)));
            return;
        }

        if (hitBe instanceof RelayMirrorBlockEntity mirror) {
            Vec3 outDir = mirror.aim().direction();
            boolean nextNeedsBend = needsBend && !directionChanged(dir, outDir);
            float loss = mirror.bounceLoss(sky);
            trace(context, sourcePos, hitPos, hitCenter, outDir, sky, intensity - loss, bounces + 1, newLen,
                    activeChain, activePrismPos, activeItems, nextNeedsBend, new HashSet<>(visited));
        } else if (hitBe instanceof LensStandBlockEntity lens) {
            ItemStack held = lens.getItem();
            Vec3 outDir = lens.aim().direction();
            if (held.isEmpty()) {
                // An empty stand simply passes the ray through: no ingredient and no bend requirement.
                trace(context, sourcePos, hitPos, hitCenter, outDir, sky, intensity, bounces, newLen,
                        activeChain, activePrismPos, activeItems, needsBend, new HashSet<>(visited));
            } else {
                List<OpticalNetwork.LensEntry> nextItems = new ArrayList<>(activeItems);
                if (activePrismPos != null) {
                    nextItems.add(new OpticalNetwork.LensEntry(hitPos, held.copyWithCount(1)));
                }
                trace(context, sourcePos, hitPos, hitCenter, outDir, sky, intensity, bounces, newLen,
                        activeChain, activePrismPos, nextItems, true, new HashSet<>(visited));
            }
        } else if (hitBe instanceof LibationPrismBlockEntity prism) {
            Vec3 outDir = prism.aim().direction();
            boolean nextNeedsBend = needsBend && !directionChanged(dir, outDir);
            if (!prism.getLibation().isEmpty()) {
                // The last filled prism sets the phase chain and resets the ordered items.
                trace(context, sourcePos, hitPos, hitCenter, outDir, sky, intensity, bounces, newLen,
                        prism.getLibation().chain(), hitPos, List.of(), nextNeedsBend, new HashSet<>(visited));
            } else {
                // An empty prism is a normal bending optic and does not change the phase.
                trace(context, sourcePos, hitPos, hitCenter, outDir, sky, intensity, bounces, newLen,
                        activeChain, activePrismPos, activeItems, nextNeedsBend, new HashSet<>(visited));
            }
        } else if (hitBe instanceof SplitterPrismBlockEntity splitter) {
            OpticAim aim = splitter.aim();
            if (splitter.isCombiner()) {
                context.combine(hitPos, sourcePos, sky, intensity, bounces, newLen, aim.direction(), visited);
            } else {
                // Branches are separate rays with fresh phase content: trunk content never counts for a branch.
                for (int yawOffset : new int[]{-2, 2}) {
                    Vec3 outDir = aim.withYawOffset(yawOffset).direction();
                    trace(context, sourcePos, hitPos, hitCenter, outDir, sky, intensity * SPLITTER_FACTOR,
                            bounces + 1, newLen, Chain.EMPTY, null, List.of(), false, new HashSet<>(visited));
                }
            }
        }
    }

    private static boolean isTooClose(BlockPos a, BlockPos b) {
        int dx = Math.abs(a.getX() - b.getX());
        int dy = Math.abs(a.getY() - b.getY());
        int dz = Math.abs(a.getZ() - b.getZ());
        return Math.max(dx, Math.max(dy, dz)) < MIN_NODE_SPACING;
    }

    private static boolean directionChanged(Vec3 incoming, Vec3 outgoing) {
        return incoming.distanceToSqr(outgoing) > 1.0E-6;
    }

    private static final class Context {
        private final Level level;
        private final BlockPos daisPos;
        private final List<BlockPos> nodes;
        private final List<OpticalNetwork.OpticalBranch> branches = new ArrayList<>();
        private final List<OpticalNetwork.BeamSegment> visuals = new ArrayList<>();
        private final List<OpticalNetwork.BrokenRay> brokenRays = new ArrayList<>();
        private final Map<BlockPos, MeridianFault> faults = new HashMap<>();
        private final Map<BlockPos, CombinerAccumulator> combiners = new HashMap<>();
        private final Queue<BlockPos> pendingCombiners = new ArrayDeque<>();
        private final Set<BlockPos> processedCombiners = new HashSet<>();

        private Context(Level level, BlockPos daisPos, List<BlockPos> nodes) {
            this.level = level;
            this.daisPos = daisPos;
            this.nodes = nodes;
        }

        private void combine(BlockPos combinerPos, BlockPos sourcePos, SkyLightKind sky, float intensity, int bounces,
                             float pathLength, Vec3 outgoingDir, Set<BlockPos> visited) {
            if (this.processedCombiners.contains(combinerPos)) {
                return;
            }
            CombinerAccumulator acc = this.combiners.get(combinerPos);
            if (acc == null) {
                acc = new CombinerAccumulator(combinerPos, sourcePos, sky, outgoingDir);
                this.combiners.put(combinerPos, acc);
                this.pendingCombiners.add(combinerPos);
            }
            if (acc.sky != sky) {
                return;
            }
            acc.intensity = Math.min(COMBINER_MAX_INTENSITY, acc.intensity + intensity);
            acc.bounces = Math.max(acc.bounces, bounces + 1);
            acc.pathLength = Math.max(acc.pathLength, pathLength);
            acc.visited.addAll(visited);
        }
    }

    private static final class CombinerAccumulator {
        private final BlockPos pos;
        private final BlockPos sourcePos;
        private final SkyLightKind sky;
        private final Vec3 direction;
        private final Set<BlockPos> visited = new HashSet<>();
        private float intensity;
        private int bounces;
        private float pathLength;

        private CombinerAccumulator(BlockPos pos, BlockPos sourcePos, SkyLightKind sky, Vec3 direction) {
            this.pos = pos;
            this.sourcePos = sourcePos;
            this.sky = sky;
            this.direction = direction;
        }
    }

    private static double intersectRayWithSphere(Vec3 origin, Vec3 dir, Vec3 center, double radius, double maxDist) {
        Vec3 oc = center.subtract(origin);
        double proj = oc.dot(dir);
        if (proj < 0.05 || proj > maxDist) {
            return -1.0;
        }
        double distSq = oc.lengthSqr() - proj * proj;
        if (distSq > radius * radius) {
            return -1.0;
        }
        return proj;
    }

    private static double solidBlockDistance(Level level, Vec3 from, Vec3 dir, double maxDist, BlockPos ignoreStart, @Nullable BlockPos ignoreEnd) {
        Vec3 to = from.add(dir.scale(maxDist));
        Vec3 castFrom = from;
        for (int attempt = 0; attempt < 12; attempt++) {
            BlockHitResult hit = level.clip(new ClipContext(castFrom, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
            if (hit.getType() == HitResult.Type.MISS) {
                return maxDist;
            }
            BlockPos bp = hit.getBlockPos();
            if (bp.equals(ignoreStart)) {
                // The optical centre often sits inside its own block shape, so skip the start block cell and cast on.
                double exit = blockExitDistance(castFrom, dir, ignoreStart);
                if (!(exit > 0.0) || from.distanceTo(castFrom) + exit >= maxDist) {
                    return maxDist;
                }
                castFrom = castFrom.add(dir.scale(exit + 1.0E-3));
                continue;
            }
            if (ignoreEnd != null && bp.equals(ignoreEnd)) {
                return maxDist;
            }
            BlockState state = level.getBlockState(bp);
            if (!state.canOcclude()) {
                // Non-occluding optics and decoration blocks are transparent to rays: skip their cell and keep casting to solid blocks behind.
                double exit = blockExitDistance(castFrom, dir, bp);
                if (!(exit > 0.0) || from.distanceTo(castFrom) + exit >= maxDist) {
                    return maxDist;
                }
                castFrom = castFrom.add(dir.scale(exit + 1.0E-3));
                continue;
            }
            return from.distanceTo(hit.getLocation());
        }
        return maxDist;
    }

    private static double blockExitDistance(Vec3 from, Vec3 dir, BlockPos cell) {
        double distance = Double.POSITIVE_INFINITY;
        distance = Math.min(distance, axisExitDistance(from.x, dir.x, cell.getX()));
        distance = Math.min(distance, axisExitDistance(from.y, dir.y, cell.getY()));
        distance = Math.min(distance, axisExitDistance(from.z, dir.z, cell.getZ()));
        return distance;
    }

    private static double axisExitDistance(double from, double dir, int cellMin) {
        if (dir > 1.0E-7) {
            return (cellMin + 1.0 - from) / dir;
        }
        if (dir < -1.0E-7) {
            return (cellMin - from) / dir;
        }
        return Double.POSITIVE_INFINITY;
    }
}
