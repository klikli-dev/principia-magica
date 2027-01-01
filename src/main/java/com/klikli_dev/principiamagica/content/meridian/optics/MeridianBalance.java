// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.optics;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.libation.incense.CenserBlock;
import com.klikli_dev.principiamagica.content.libation.vessel.FermentingVatBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.MeridianObeliskBlock;
import com.klikli_dev.principiamagica.content.meridian.block.MoonveilLampBlock;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Evaluates deterministic Ma'at (order/symmetry/furnishings) vs. Isfet (recipe load, polarity agitation, asymmetry)
 * for a Meridian Dais chamber.
 */
public record MeridianBalance(
        float maat,
        float recipeIsfet,
        float polarityIsfet,
        float netIsfet,
        float speedMultiplier,
        float kaMultiplier,
        float convergenceSymmetry,
        float pathSymmetry,
        int mirroredObeliskPairs,
        int unmatchedObelisks,
        int activeCensers,
        int electrumObeliskPairs
) {

    public static final MeridianBalance EMPTY = new MeridianBalance(0, 0, 0, 0, 1.0F, 1.0F, 0, 0, 0, 0, 0, 0);

    public static final Codec<MeridianBalance> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.FLOAT.fieldOf("maat").forGetter(MeridianBalance::maat),
            Codec.FLOAT.fieldOf("recipe_isfet").forGetter(MeridianBalance::recipeIsfet),
            Codec.FLOAT.fieldOf("polarity_isfet").forGetter(MeridianBalance::polarityIsfet),
            Codec.FLOAT.fieldOf("net_isfet").forGetter(MeridianBalance::netIsfet),
            Codec.FLOAT.fieldOf("speed_multiplier").forGetter(MeridianBalance::speedMultiplier),
            Codec.FLOAT.fieldOf("ka_multiplier").forGetter(MeridianBalance::kaMultiplier),
            Codec.FLOAT.fieldOf("convergence_symmetry").forGetter(MeridianBalance::convergenceSymmetry),
            Codec.FLOAT.fieldOf("path_symmetry").forGetter(MeridianBalance::pathSymmetry),
            Codec.INT.fieldOf("mirrored_obelisk_pairs").forGetter(MeridianBalance::mirroredObeliskPairs),
            Codec.INT.fieldOf("unmatched_obelisks").forGetter(MeridianBalance::unmatchedObelisks),
            Codec.INT.fieldOf("active_censers").forGetter(MeridianBalance::activeCensers),
            Codec.INT.optionalFieldOf("electrum_obelisk_pairs", 0).forGetter(MeridianBalance::electrumObeliskPairs)
    ).apply(instance, MeridianBalance::new));

    private static final int OBELISK_RADIUS = 8;
    private static final int CENSER_RADIUS = 6;
    private static final int BUFFER_RADIUS = 4;

    public static MeridianBalance evaluate(Level level, BlockPos daisPos, OpticalNetwork network, int baseRecipeIsfet) {
        List<OpticalNetwork.OpticalBranch> branches = network.branches();
        float convergenceSym = 0.0F;
        float pathSym = 0.0F;
        if (branches.size() >= 2) {
            Vec3 sumDir = Vec3.ZERO;
            int minBounce = Integer.MAX_VALUE;
            int maxBounce = Integer.MIN_VALUE;
            for (OpticalNetwork.OpticalBranch branch : branches) {
                Vec3 h = new Vec3(branch.entryDirection().x, 0.0, branch.entryDirection().z);
                if (h.lengthSqr() > 1.0E-6) {
                    sumDir = sumDir.add(h.normalize());
                }
                minBounce = Math.min(minBounce, branch.bounces());
                maxBounce = Math.max(maxBounce, branch.bounces());
            }
            float imbalance = (float) Math.min(1.0, sumDir.length() / branches.size());
            convergenceSym = 1.0F - imbalance;
            pathSym = minBounce == maxBounce ? 1.0F : Math.max(0.0F, 1.0F - (maxBounce - minBounce) * 0.35F);
        }

        float maat = convergenceSym * 4.0F + pathSym * 3.0F;
        float polarityIsfet = 0.0F;
        float kaMult = 1.0F;
        boolean hasLunarDarkDiscount = false;

        for (OpticalNetwork.OpticalBranch branch : branches) {
            boolean hasDark = false;
            boolean hasLight = false;
            for (OpticalNetwork.ChainSegment seg : branch.segments()) {
                if (isDarkChain(seg.chain())) {
                    hasDark = true;
                    if (branch.skyKind() == SkyLightKind.SOLAR && !isDarkBuffered(level, seg.prismPos())) {
                        polarityIsfet += 2.0F;
                    } else if (branch.skyKind() == SkyLightKind.LUNAR) {
                        hasLunarDarkDiscount = true;
                    }
                }
                if (isLightChain(seg.chain())) {
                    hasLight = true;
                }
            }
            if (branch.skyKind() == SkyLightKind.SOLAR && hasLight) {
                maat += 0.5F;
            }
            if (branch.skyKind() == SkyLightKind.LUNAR && branch.bounces() >= 1) {
                maat += 1.0F;
            }
            if (branch.skyKind() == SkyLightKind.LUNAR && hasDark) {
                maat += 0.5F;
            }
        }
        if (hasLunarDarkDiscount) {
            kaMult *= 0.80F;
        }

        // Survey mirrored Obelisks within OBELISK_RADIUS
        Set<BlockPos> checked = new HashSet<>();
        int alabasterPairs = 0;
        int brassPairs = 0;
        int lapisPairs = 0;
        int electrumPairs = 0;
        int unmatched = 0;
        for (int dx = -OBELISK_RADIUS; dx <= OBELISK_RADIUS; dx++) {
            for (int dy = -2; dy <= 3; dy++) {
                for (int dz = -OBELISK_RADIUS; dz <= OBELISK_RADIUS; dz++) {
                    if (dx == 0 && dz == 0) {
                        continue;
                    }
                    BlockPos pos = daisPos.offset(dx, dy, dz);
                    if (checked.contains(pos) || !level.hasChunkAt(pos)) {
                        continue;
                    }
                    BlockState state = level.getBlockState(pos);
                    if (!(state.getBlock() instanceof MeridianObeliskBlock obelisk)) {
                        continue;
                    }
                    int height = obelisk.heightIfComplete(level, pos);
                    if (height == 0) {
                        continue;
                    }
                    BlockPos mirror = daisPos.offset(-dx, dy, -dz);
                    checked.add(pos.immutable());
                    checked.add(mirror.immutable());
                    BlockState mirrorState = level.hasChunkAt(mirror) ? level.getBlockState(mirror) : null;
                    if (mirrorState != null && mirrorState.is(obelisk)
                            && obelisk.heightIfComplete(level, mirror) == height) {
                        switch (obelisk.kind()) {
                            case ALABASTER -> alabasterPairs++;
                            case BRASS -> brassPairs++;
                            case LAPIS -> lapisPairs++;
                            case ELECTRUM -> electrumPairs++;
                        }
                    } else {
                        unmatched++;
                    }
                }
            }
        }
        int totalPairs = alabasterPairs + brassPairs + lapisPairs + electrumPairs;
        maat += alabasterPairs * 2.0F + electrumPairs * 4.0F - unmatched * 1.0F;
        float speedMult = 1.0F + Math.min(0.75F, brassPairs * 0.15F + electrumPairs * 0.10F);
        kaMult *= Math.max(0.55F, 1.0F - lapisPairs * 0.10F - electrumPairs * 0.05F);

        // Survey lit Myrrh Censers within CENSER_RADIUS
        int censers = 0;
        for (int dx = -CENSER_RADIUS; dx <= CENSER_RADIUS; dx++) {
            for (int dy = -2; dy <= 3; dy++) {
                for (int dz = -CENSER_RADIUS; dz <= CENSER_RADIUS; dz++) {
                    BlockPos pos = daisPos.offset(dx, dy, dz);
                    if (level.hasChunkAt(pos)) {
                        BlockState state = level.getBlockState(pos);
                        if (state.getBlock() instanceof CenserBlock && state.getValue(BlockStateProperties.LIT)) {
                            censers++;
                        }
                        if (level.getBlockEntity(pos) instanceof FermentingVatBlockEntity vat && vat.isEmittingIsfet()) {
                            polarityIsfet += 2.0F;
                        }
                    }
                }
            }
        }
        maat += Math.min(3.0F, censers * 1.5F);
        float net = Math.max(0.0F, baseRecipeIsfet + polarityIsfet - maat);
        return new MeridianBalance(maat, baseRecipeIsfet, polarityIsfet, net, speedMult, kaMult,
                convergenceSym, pathSym, totalPairs, unmatched, censers, electrumPairs);
    }

    public static boolean isDarkChain(Chain chain) {
        for (Link link : chain.links()) {
            Principle p = link.principle().value();
            if (p.grade() == Principle.Grade.COMPOUND && p.polarity().orElse(null) == Principle.Polarity.DARK) {
                return true;
            }
            if (p.grade() == Principle.Grade.EXALTED) {
                String path = link.principle().getKey() != null ? link.principle().getKey().identifier().getPath() : "";
                if (path.equals("marrow") || path.equals("sinew") || path.equals("brine") || path.equals("veil")) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean isLightChain(Chain chain) {
        for (Link link : chain.links()) {
            Principle p = link.principle().value();
            if (p.grade() == Principle.Grade.COMPOUND && p.polarity().orElse(null) == Principle.Polarity.LIGHT) {
                return true;
            }
            if (p.grade() == Principle.Grade.EXALTED) {
                String path = link.principle().getKey() != null ? link.principle().getKey().identifier().getPath() : "";
                if (path.equals("alabaster") || path.equals("faience") || path.equals("kyphi") || path.equals("stele")) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isDarkBuffered(Level level, BlockPos prismPos) {
        for (int dx = -BUFFER_RADIUS; dx <= BUFFER_RADIUS; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -BUFFER_RADIUS; dz <= BUFFER_RADIUS; dz++) {
                    BlockPos p = prismPos.offset(dx, dy, dz);
                    if (!level.hasChunkAt(p)) {
                        continue;
                    }
                    BlockState state = level.getBlockState(p);
                    if (state.getBlock() instanceof MoonveilLampBlock && state.getValue(BlockStateProperties.LIT)) {
                        return true;
                    }
                    if (state.getBlock() instanceof CenserBlock && state.getValue(BlockStateProperties.LIT)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
