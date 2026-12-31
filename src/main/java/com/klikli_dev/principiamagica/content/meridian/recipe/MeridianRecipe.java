// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.recipe;

import com.klikli_dev.principiamagica.registry.RecipeSerializerRegistry;
import com.klikli_dev.principiamagica.registry.RecipeTypeRegistry;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

/**
 * A T2/T3 Meridian Dais optical ritual recipe. Combines a centerpiece item with 1–6 ordered {@link MeridianStep}s,
 * where each step routes a specific Principle Chain through specific physical reagent items on Lens Stands in exact
 * travel order. Supports either a fixed {@code result} or an in-place {@code centerpiecePatch} upgrade.
 */
public record MeridianRecipe(
        Ingredient centerpiece,
        List<MeridianStep> steps,
        SkyRequirement skyRequirement,
        int baseIsfet,
        int stepTime,
        Optional<ItemStackTemplate> result,
        Optional<DataComponentPatch> centerpiecePatch
) implements Recipe<MeridianInput> {

    public static final MapCodec<MeridianRecipe> MAP_CODEC = RecordCodecBuilder.<MeridianRecipe>mapCodec(instance -> instance.group(
            Ingredient.CODEC.fieldOf("centerpiece").forGetter(MeridianRecipe::centerpiece),
            MeridianStep.CODEC.listOf(1, 6).fieldOf("steps").forGetter(MeridianRecipe::steps),
            SkyRequirement.CODEC.optionalFieldOf("sky", SkyRequirement.ANY).forGetter(MeridianRecipe::skyRequirement),
            Codec.INT.optionalFieldOf("base_isfet", 0).forGetter(MeridianRecipe::baseIsfet),
            Codec.INT.optionalFieldOf("step_time", 100).forGetter(MeridianRecipe::stepTime),
            ItemStackTemplate.CODEC.optionalFieldOf("result").forGetter(MeridianRecipe::result),
            DataComponentPatch.CODEC.optionalFieldOf("centerpiece_patch").forGetter(MeridianRecipe::centerpiecePatch)
    ).apply(instance, MeridianRecipe::new)).validate(recipe ->
            recipe.result().isPresent() == recipe.centerpiecePatch().isPresent()
                    ? DataResult.error(() -> "Meridian recipe needs exactly one of result or centerpiece_patch")
                    : DataResult.success(recipe));

    public static final StreamCodec<RegistryFriendlyByteBuf, MeridianRecipe> STREAM_CODEC = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC, MeridianRecipe::centerpiece,
            MeridianStep.STREAM_CODEC.apply(ByteBufCodecs.list()), MeridianRecipe::steps,
            SkyRequirement.STREAM_CODEC, MeridianRecipe::skyRequirement,
            ByteBufCodecs.VAR_INT, MeridianRecipe::baseIsfet,
            ByteBufCodecs.VAR_INT, MeridianRecipe::stepTime,
            ByteBufCodecs.optional(ItemStackTemplate.STREAM_CODEC), MeridianRecipe::result,
            ByteBufCodecs.optional(DataComponentPatch.STREAM_CODEC), MeridianRecipe::centerpiecePatch,
            MeridianRecipe::new
    );

    public MeridianRecipe {
        steps = List.copyOf(steps);
    }

    @Override
    public boolean matches(MeridianInput input, Level level) {
        if (!this.centerpiece.test(input.centerpiece())) {
            return false;
        }
        return input.network().matchesRecipe(this).isPresent();
    }

    @Override
    public ItemStack assemble(MeridianInput input) {
        return this.assembleFor(input.centerpiece());
    }

    public ItemStack assembleFor(ItemStack centerpiece) {
        if (this.result.isPresent()) {
            ItemStack out = this.result.get().create();
            Component customName = centerpiece.get(DataComponents.CUSTOM_NAME);
            if (customName != null && !out.has(DataComponents.CUSTOM_NAME)) {
                out.set(DataComponents.CUSTOM_NAME, customName);
            }
            return out;
        }
        ItemStack upgraded = centerpiece.copyWithCount(1);
        this.centerpiecePatch.ifPresent(upgraded::applyComponents);
        return upgraded;
    }

    public ItemStack displayResult() {
        if (this.result.isPresent()) {
            return this.result.get().create();
        }
        ItemStack base = this.centerpiece.items().findFirst().map(ItemStack::new).orElse(ItemStack.EMPTY);
        if (!base.isEmpty()) {
            this.centerpiecePatch.ifPresent(base::applyComponents);
        }
        return base;
    }

    @Override
    public RecipeSerializer<? extends Recipe<MeridianInput>> getSerializer() {
        return RecipeSerializerRegistry.MERIDIAN.get();
    }

    @Override
    public RecipeType<? extends Recipe<MeridianInput>> getType() {
        return RecipeTypeRegistry.MERIDIAN.get();
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.NOT_PLACEABLE;
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return RecipeBookCategories.CRAFTING_MISC;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public boolean showNotification() {
        return false;
    }

    @Override
    public String group() {
        return "";
    }
}
