// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.recipe;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.List;

/**
 * One ordered step of a {@link MeridianRecipe}: a ray carrying {@code chain} from a Libation Prism must pass
 * through Lens Stands holding {@code items} in the exact order listed before reaching the Meridian Dais.
 *
 * @param chain        the exact Principle chain the Libation Prism must hold for this step.
 * @param ka           the base Ka consumed from that Libation Prism when this step completes.
 * @param items        ordered physical reagent items placed on Lens Stands along the ray.
 * @param minIntensity minimum beam intensity required at the end of this segment (0..1.5).
 */
public record MeridianStep(Chain chain, int ka, List<Ingredient> items, float minIntensity) {

    public static final Codec<MeridianStep> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Chain.CODEC.fieldOf("chain").forGetter(MeridianStep::chain),
            Codec.INT.fieldOf("ka").forGetter(MeridianStep::ka),
            Ingredient.CODEC.listOf(0, 6).fieldOf("items").forGetter(MeridianStep::items),
            Codec.FLOAT.optionalFieldOf("min_intensity", 0.35F).forGetter(MeridianStep::minIntensity)
    ).apply(instance, MeridianStep::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, MeridianStep> STREAM_CODEC = StreamCodec.composite(
            Chain.STREAM_CODEC, MeridianStep::chain,
            ByteBufCodecs.VAR_INT, MeridianStep::ka,
            Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()), MeridianStep::items,
            ByteBufCodecs.FLOAT, MeridianStep::minIntensity,
            MeridianStep::new
    );

    public MeridianStep {
        items = List.copyOf(items);
    }
}
