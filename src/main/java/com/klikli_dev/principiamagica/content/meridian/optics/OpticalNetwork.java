// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.optics;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.meridian.recipe.MeridianRecipe;
import com.klikli_dev.principiamagica.content.meridian.recipe.MeridianStep;
import com.klikli_dev.principiamagica.content.meridian.recipe.SkyRequirement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Snapshot of all optical rays converging on a Meridian Dais, including visual beam segments for rendering and
 * structured {@link ChainSegment}s used to validate ordered {@link MeridianRecipe} steps. Each branch is one ray and
 * carries at most one phase segment; broken rays are recorded separately with the offending node and reason.
 */
public record OpticalNetwork(List<OpticalBranch> branches, List<BeamSegment> visualSegments,
                             List<BrokenRay> brokenRays, Map<BlockPos, MeridianFault> faults,
                             List<BlockPos> scannedNodes) {

    public static final OpticalNetwork EMPTY = new OpticalNetwork(List.of(), List.of(), List.of(), Map.of(), List.of());

    public OpticalNetwork {
        branches = List.copyOf(branches);
        visualSegments = List.copyOf(visualSegments);
        brokenRays = List.copyOf(brokenRays);
        faults = Map.copyOf(faults);
        scannedNodes = List.copyOf(scannedNodes);
    }

    public boolean isEmpty() {
        return this.branches.isEmpty();
    }

    /**
     * @return the dominant sky light kind across branches hitting the dais, or {@link SkyLightKind#NONE} if none reach it.
     */
    public SkyLightKind dominantSky() {
        float solar = 0.0F;
        float lunar = 0.0F;
        for (OpticalBranch branch : this.branches) {
            if (branch.skyKind() == SkyLightKind.SOLAR) {
                solar += branch.finalIntensity();
            } else if (branch.skyKind() == SkyLightKind.LUNAR) {
                lunar += branch.finalIntensity();
            }
        }
        if (solar <= 0.0F && lunar <= 0.0F) {
            return SkyLightKind.NONE;
        }
        return solar >= lunar ? SkyLightKind.SOLAR : SkyLightKind.LUNAR;
    }

    /**
     * @return the number of distinct valid rays that match the recipe's sky requirement and carry a phase segment.
     */
    public int usableRaysFor(MeridianRecipe recipe) {
        int count = 0;
        for (OpticalBranch branch : this.branches) {
            if (!recipe.skyRequirement().allows(branch.skyKind())) {
                continue;
            }
            if (!branch.segments().isEmpty()) {
                count++;
            }
        }
        return count;
    }

    /**
     * Matches every step of {@code recipe} against distinct valid rays reaching the Dais. Assignment between rays is
     * order-independent; the item order within each ray is exact. One ray can serve at most one step.
     */
    public Optional<List<MatchedStep>> matchesRecipe(MeridianRecipe recipe) {
        if (this.branches.isEmpty()) {
            return Optional.empty();
        }
        // One candidate per branch: a branch is one ray and carries at most its last chain segment.
        List<CandidateSegment> pool = new ArrayList<>();
        for (OpticalBranch branch : this.branches) {
            if (!recipe.skyRequirement().allows(branch.skyKind())) {
                continue;
            }
            if (branch.segments().isEmpty()) {
                continue;
            }
            pool.add(new CandidateSegment(branch, branch.segments().getLast()));
        }
        if (pool.size() < recipe.steps().size()) {
            return Optional.empty();
        }

        List<MatchedStep> chosen = new ArrayList<>(recipe.steps().size());
        Set<Integer> used = new HashSet<>();
        boolean requireBoth = recipe.skyRequirement() == SkyRequirement.SOLAR_AND_LUNAR;
        if (assignSteps(recipe.steps(), 0, pool, used, chosen, requireBoth)) {
            return Optional.of(List.copyOf(chosen));
        }
        return Optional.empty();
    }

    private static boolean assignSteps(List<MeridianStep> steps, int stepIndex, List<CandidateSegment> pool,
                                       Set<Integer> used, List<MatchedStep> chosen, boolean requireBoth) {
        if (stepIndex >= steps.size()) {
            if (requireBoth) {
                boolean hasSolar = false;
                boolean hasLunar = false;
                for (MatchedStep match : chosen) {
                    if (match.skyKind() == SkyLightKind.SOLAR) {
                        hasSolar = true;
                    } else if (match.skyKind() == SkyLightKind.LUNAR) {
                        hasLunar = true;
                    }
                }
                return hasSolar && hasLunar;
            }
            return true;
        }
        MeridianStep step = steps.get(stepIndex);
        for (int i = 0; i < pool.size(); i++) {
            if (used.contains(i)) {
                continue;
            }
            CandidateSegment candidate = pool.get(i);
            ChainSegment seg = candidate.segment();
            if (!seg.chain().equals(step.chain())) {
                continue;
            }
            if (seg.intensity() + 1.0E-4F < step.minIntensity()) {
                continue;
            }
            List<BlockPos> matchedLenses = matchItemsInOrder(seg.items(), step.items());
            if (matchedLenses == null) {
                continue;
            }
            used.add(i);
            chosen.add(new MatchedStep(candidate.branch().skyKind(), seg.prismPos(), seg.chain(), matchedLenses, candidate.branch().bounces()));
            if (assignSteps(steps, stepIndex + 1, pool, used, chosen, requireBoth)) {
                return true;
            }
            chosen.removeLast();
            used.remove(i);
        }
        return false;
    }

    /**
     * Checks that the Lens Stand items along a segment match {@code required} in exact travel order.
     */
    private static List<BlockPos> matchItemsInOrder(List<LensEntry> available, List<Ingredient> required) {
        if (required.isEmpty()) {
            return List.of();
        }
        if (available.size() < required.size()) {
            return null;
        }
        List<BlockPos> matched = new ArrayList<>(required.size());
        int cursor = 0;
        for (Ingredient ingredient : required) {
            int found = -1;
            for (int j = cursor; j < available.size(); j++) {
                if (ingredient.test(available.get(j).stack())) {
                    found = j;
                    break;
                }
            }
            if (found < 0) {
                return null;
            }
            matched.add(available.get(found).pos());
            cursor = found + 1;
        }
        return List.copyOf(matched);
    }

    private record CandidateSegment(OpticalBranch branch, ChainSegment segment) {
    }

    public record LensEntry(BlockPos pos, ItemStack stack) {
    }

    public record ChainSegment(BlockPos prismPos, Chain chain, List<LensEntry> items, float intensity, int bounces) {
        public ChainSegment {
            items = List.copyOf(items);
        }
    }

    public record OpticalBranch(
            BlockPos sourcePos,
            SkyLightKind skyKind,
            Vec3 entryDirection,
            int bounces,
            float pathLength,
            float finalIntensity,
            List<ChainSegment> segments,
            List<BlockPos> opticsVisited
    ) {
        public OpticalBranch {
            segments = List.copyOf(segments);
            opticsVisited = List.copyOf(opticsVisited);
        }
    }

    /**
     * A ray that broke a rule and ended at {@code offendingPos} without reaching the dais as a usable phase ray.
     */
    public record BrokenRay(BlockPos sourcePos, BlockPos offendingPos, MeridianFault fault) {
    }

    public record MatchedStep(SkyLightKind skyKind, BlockPos prismPos, Chain chain, List<BlockPos> lensPositions, int bounces) {
        public MatchedStep {
            lensPositions = List.copyOf(lensPositions);
        }
    }

    /**
     * Lightweight visual beam segment synced to clients for rendering rays across the chamber. {@code error} marks the
     * final segment of a broken ray so the renderer draws it in the existing error colour.
     */
    public record BeamSegment(Vec3 from, Vec3 to, SkyLightKind skyKind, int chainColor, boolean hasChain, float intensity, boolean error) {
        public static final Codec<BeamSegment> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Vec3.CODEC.fieldOf("from").forGetter(BeamSegment::from),
                Vec3.CODEC.fieldOf("to").forGetter(BeamSegment::to),
                SkyLightKind.CODEC.fieldOf("sky").forGetter(BeamSegment::skyKind),
                Codec.INT.fieldOf("color").forGetter(BeamSegment::chainColor),
                Codec.BOOL.fieldOf("has_chain").forGetter(BeamSegment::hasChain),
                Codec.FLOAT.fieldOf("intensity").forGetter(BeamSegment::intensity),
                Codec.BOOL.optionalFieldOf("error", false).forGetter(BeamSegment::error)
        ).apply(instance, BeamSegment::new));

        public static final StreamCodec<FriendlyByteBuf, BeamSegment> STREAM_CODEC = StreamCodec.composite(
                Vec3.STREAM_CODEC, BeamSegment::from,
                Vec3.STREAM_CODEC, BeamSegment::to,
                SkyLightKind.STREAM_CODEC, BeamSegment::skyKind,
                ByteBufCodecs.INT, BeamSegment::chainColor,
                ByteBufCodecs.BOOL, BeamSegment::hasChain,
                ByteBufCodecs.FLOAT, BeamSegment::intensity,
                ByteBufCodecs.BOOL, BeamSegment::error,
                BeamSegment::new
        );
    }
}
