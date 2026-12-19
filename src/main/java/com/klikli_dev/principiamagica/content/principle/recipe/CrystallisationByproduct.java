// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.principle.recipe;

import com.klikli_dev.principiamagica.content.kernel.OreKernels;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStackTemplate;

import java.util.List;
import java.util.Optional;

/**
 * A chance of a second item from a {@link CrystallisationRecipe}, made next to its result. The candidates are tried in order: the first one
 * that is available is made, see {@link #available}. A candidate is available unless it is an ore kernel that no crystallisation recipe makes,
 * see {@link OreKernels#isAvailable}, so a byproduct never names a kernel that cannot be obtained.
 *
 * @param candidates the items the byproduct can be, in order of preference.
 * @param chance     the chance in [0, 1] that the byproduct is made on each crystallisation.
 */
public record CrystallisationByproduct(List<ItemStackTemplate> candidates, float chance) {

    public static final Codec<CrystallisationByproduct> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStackTemplate.CODEC.listOf().fieldOf("candidates").forGetter(CrystallisationByproduct::candidates),
            Codec.floatRange(0.0F, 1.0F).fieldOf("chance").forGetter(CrystallisationByproduct::chance)
    ).apply(instance, CrystallisationByproduct::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, CrystallisationByproduct> STREAM_CODEC = StreamCodec.composite(
            ItemStackTemplate.STREAM_CODEC.apply(ByteBufCodecs.list()), CrystallisationByproduct::candidates,
            ByteBufCodecs.FLOAT, CrystallisationByproduct::chance,
            CrystallisationByproduct::new
    );

    /**
     * @param side the side whose active kernels decide, see {@link OreKernels.Side}.
     * @return the first candidate that is available, or empty if none is.
     */
    public Optional<ItemStackTemplate> available(OreKernels.Side side) {
        return this.availableCandidates(side).stream().findFirst();
    }

    /**
     * @param side the side whose active kernels decide, see {@link OreKernels.Side}.
     * @return all candidates that are available, in order, see {@link #available}.
     */
    public List<ItemStackTemplate> availableCandidates(OreKernels.Side side) {
        return this.candidates.stream()
                .filter(candidate -> OreKernels.isAvailable(side, candidate.item().value()))
                .toList();
    }
}
