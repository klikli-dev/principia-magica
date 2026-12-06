// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.principle.recipe;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.registry.RecipeSerializerRegistry;
import com.klikli_dev.principiamagica.registry.RecipeTypeRegistry;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import java.util.Optional;

/**
 * Crystallises a result in the Imbuing Trough from an exact libation chain and an optional seed in the input slot. The libation loses
 * {@code ka} Ka, the seed is used up. Like drying, it needs light, and the time is in ticks at full light (15).
 * <p>
 * Without a seed the recipe only needs the chain, and the input slot is ignored.
 *
 * @param chain  the exact chain of the libation in the tank.
 * @param seed   the item in the input slot that is used up, if the recipe needs one.
 * @param ka     the Ka the crystal takes from the libation.
 * @param result the item made.
 * @param time   the time of the crystallisation in ticks at full light.
 */
public record CrystallisationRecipe(Chain chain, Optional<Ingredient> seed, int ka, ItemStackTemplate result, int time) implements PrincipleRecipe<CrystallisationInput> {

    public static final MapCodec<CrystallisationRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Chain.CODEC.fieldOf("chain").forGetter(CrystallisationRecipe::chain),
            Ingredient.CODEC.optionalFieldOf("seed").forGetter(CrystallisationRecipe::seed),
            Codec.INT.fieldOf("ka").forGetter(CrystallisationRecipe::ka),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(CrystallisationRecipe::result),
            Codec.INT.fieldOf("time").forGetter(CrystallisationRecipe::time)
    ).apply(instance, CrystallisationRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, CrystallisationRecipe> STREAM_CODEC = StreamCodec.composite(
            Chain.STREAM_CODEC, CrystallisationRecipe::chain,
            ByteBufCodecs.optional(Ingredient.CONTENTS_STREAM_CODEC), CrystallisationRecipe::seed,
            ByteBufCodecs.VAR_INT, CrystallisationRecipe::ka,
            ItemStackTemplate.STREAM_CODEC, CrystallisationRecipe::result,
            ByteBufCodecs.VAR_INT, CrystallisationRecipe::time,
            CrystallisationRecipe::new
    );

    /**
     * @return the outcome of crystallising from the libation: the Ka it takes, or why it cannot run.
     */
    public Outcome<Integer> plan(Libation libation) {
        if (!this.chain.equals(libation.chain())) {
            return new Outcome.Blocked<Integer>(Outcome.Reason.WRONG_CHAIN);
        }
        if (libation.ka() < this.ka) {
            return new Outcome.Blocked<Integer>(Outcome.Reason.NOT_ENOUGH_KA);
        }
        return new Outcome.Ok<Integer>(this.ka);
    }

    /**
     * @return true if the item is the seed of this recipe, or the recipe needs no seed.
     */
    public boolean acceptsSeed(ItemStack stack) {
        return this.seed.map(ingredient -> ingredient.test(stack)).orElse(true);
    }

    /**
     * @return true if the item can be the seed of this recipe, regardless of the libation.
     */
    public boolean seedMatches(ItemStack stack) {
        return this.seed.isPresent() && this.seed.get().test(stack);
    }

    @Override
    public boolean matches(CrystallisationInput input, Level level) {
        return this.chain.equals(input.libation().chain()) && this.acceptsSeed(input.seed());
    }

    @Override
    public ItemStack assemble(CrystallisationInput input) {
        return this.result.create();
    }

    @Override
    public RecipeSerializer<? extends Recipe<CrystallisationInput>> getSerializer() {
        return RecipeSerializerRegistry.CRYSTALLISATION.get();
    }

    @Override
    public RecipeType<? extends Recipe<CrystallisationInput>> getType() {
        return RecipeTypeRegistry.CRYSTALLISATION.get();
    }

    @Override
    public PlacementInfo placementInfo() {
        return this.seed.map(PlacementInfo::create).orElse(PlacementInfo.NOT_PLACEABLE);
    }
}
