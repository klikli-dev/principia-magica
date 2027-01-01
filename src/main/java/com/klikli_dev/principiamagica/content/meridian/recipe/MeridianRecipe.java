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

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A T2/T3 Meridian Dais optical ritual recipe. Combines a centerpiece item (or stack) with 1–6 ordered
 * {@link MeridianStep}s, where each step routes a specific Principle Chain through specific physical reagent items on
 * Lens Stands in exact travel order. Supports either a fixed {@code result} or an in-place {@code centerpiecePatch}
 * upgrade, optional stack scaling, optional byproduct output, and Great Work / Electrum Obelisk gating.
 */
public record MeridianRecipe(
        Ingredient centerpiece,
        List<MeridianStep> steps,
        SkyRequirement skyRequirement,
        int baseIsfet,
        int stepTime,
        Optional<ItemStackTemplate> result,
        Optional<DataComponentPatch> centerpiecePatch,
        int centerpieceCount,
        boolean scaleWithStack,
        Optional<ItemStackTemplate> byproduct,
        boolean requiresGreatWork,
        int minElectrumObelisks
) implements Recipe<MeridianInput> {

    public MeridianRecipe(
            Ingredient centerpiece,
            List<MeridianStep> steps,
            SkyRequirement skyRequirement,
            int baseIsfet,
            int stepTime,
            Optional<ItemStackTemplate> result,
            Optional<DataComponentPatch> centerpiecePatch
    ) {
        this(centerpiece, steps, skyRequirement, baseIsfet, stepTime, result, centerpiecePatch,
                1, false, Optional.empty(), false, 0);
    }

    public static final MapCodec<MeridianRecipe> MAP_CODEC = RecordCodecBuilder.<MeridianRecipe>mapCodec(instance -> instance.group(
            Ingredient.CODEC.fieldOf("centerpiece").forGetter(MeridianRecipe::centerpiece),
            MeridianStep.CODEC.listOf(1, 6).fieldOf("steps").forGetter(MeridianRecipe::steps),
            SkyRequirement.CODEC.optionalFieldOf("sky", SkyRequirement.ANY).forGetter(MeridianRecipe::skyRequirement),
            Codec.INT.optionalFieldOf("base_isfet", 0).forGetter(MeridianRecipe::baseIsfet),
            Codec.INT.optionalFieldOf("step_time", 100).forGetter(MeridianRecipe::stepTime),
            ItemStackTemplate.CODEC.optionalFieldOf("result").forGetter(MeridianRecipe::result),
            DataComponentPatch.CODEC.optionalFieldOf("centerpiece_patch").forGetter(MeridianRecipe::centerpiecePatch),
            Codec.intRange(1, 64).optionalFieldOf("centerpiece_count", 1).forGetter(MeridianRecipe::centerpieceCount),
            Codec.BOOL.optionalFieldOf("scale_with_stack", false).forGetter(MeridianRecipe::scaleWithStack),
            ItemStackTemplate.CODEC.optionalFieldOf("byproduct").forGetter(MeridianRecipe::byproduct),
            Codec.BOOL.optionalFieldOf("requires_great_work", false).forGetter(MeridianRecipe::requiresGreatWork),
            Codec.intRange(0, 16).optionalFieldOf("min_electrum_obelisks", 0).forGetter(MeridianRecipe::minElectrumObelisks)
    ).apply(instance, MeridianRecipe::new)).validate(recipe -> {
        if (recipe.result().isPresent() == recipe.centerpiecePatch().isPresent()) {
            return DataResult.error(() -> "Meridian recipe needs exactly one of result or centerpiece_patch");
        }
        if (recipe.scaleWithStack() && recipe.centerpiecePatch().isPresent()) {
            return DataResult.error(() -> "Meridian recipe cannot combine scale_with_stack with centerpiece_patch");
        }
        return DataResult.success(recipe);
    });

    private static final StreamCodec<RegistryFriendlyByteBuf, List<MeridianStep>> STEPS_STREAM_CODEC =
            MeridianStep.STREAM_CODEC.apply(ByteBufCodecs.list());
    private static final StreamCodec<RegistryFriendlyByteBuf, Optional<ItemStackTemplate>> OPTIONAL_TEMPLATE_CODEC =
            ByteBufCodecs.optional(ItemStackTemplate.STREAM_CODEC);
    private static final StreamCodec<RegistryFriendlyByteBuf, Optional<DataComponentPatch>> OPTIONAL_PATCH_CODEC =
            ByteBufCodecs.optional(DataComponentPatch.STREAM_CODEC);

    public static final StreamCodec<RegistryFriendlyByteBuf, MeridianRecipe> STREAM_CODEC = StreamCodec.of(
            (buf, recipe) -> {
                Ingredient.CONTENTS_STREAM_CODEC.encode(buf, recipe.centerpiece());
                STEPS_STREAM_CODEC.encode(buf, recipe.steps());
                SkyRequirement.STREAM_CODEC.encode(buf, recipe.skyRequirement());
                ByteBufCodecs.VAR_INT.encode(buf, recipe.baseIsfet());
                ByteBufCodecs.VAR_INT.encode(buf, recipe.stepTime());
                OPTIONAL_TEMPLATE_CODEC.encode(buf, recipe.result());
                OPTIONAL_PATCH_CODEC.encode(buf, recipe.centerpiecePatch());
                ByteBufCodecs.VAR_INT.encode(buf, recipe.centerpieceCount());
                ByteBufCodecs.BOOL.encode(buf, recipe.scaleWithStack());
                OPTIONAL_TEMPLATE_CODEC.encode(buf, recipe.byproduct());
                ByteBufCodecs.BOOL.encode(buf, recipe.requiresGreatWork());
                ByteBufCodecs.VAR_INT.encode(buf, recipe.minElectrumObelisks());
            },
            buf -> new MeridianRecipe(
                    Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
                    STEPS_STREAM_CODEC.decode(buf),
                    SkyRequirement.STREAM_CODEC.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    OPTIONAL_TEMPLATE_CODEC.decode(buf),
                    OPTIONAL_PATCH_CODEC.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf),
                    OPTIONAL_TEMPLATE_CODEC.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf)
            )
    );

    public MeridianRecipe {
        steps = List.copyOf(steps);
    }

    @Override
    public boolean matches(MeridianInput input, Level level) {
        if (!this.centerpiece.test(input.centerpiece())) {
            return false;
        }
        if (input.centerpiece().getCount() < this.centerpieceCount) {
            return false;
        }
        if (this.requiresGreatWork && !input.greatWork()) {
            return false;
        }
        if (input.electrumObeliskPairs() < this.minElectrumObelisks) {
            return false;
        }
        return input.network().matchesRecipe(this).isPresent();
    }

    @Override
    public ItemStack assemble(MeridianInput input) {
        return this.assembleFor(input.centerpiece());
    }

    public int batchSizeFor(ItemStack centerpiece) {
        if (!this.scaleWithStack) {
            return centerpiece.getCount() >= this.centerpieceCount ? 1 : 0;
        }
        return centerpiece.getCount() / this.centerpieceCount;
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

    public List<ItemStack> assembleBatch(ItemStack centerpiece, int batch) {
        ItemStack single = this.assembleFor(centerpiece);
        if (single.isEmpty() || batch <= 0) {
            return List.of();
        }
        return splitStacks(single, single.getCount() * batch);
    }

    public List<ItemStack> assembleByproduct(int batch) {
        if (this.byproduct.isEmpty() || batch <= 0) {
            return List.of();
        }
        ItemStack single = this.byproduct.get().create();
        if (single.isEmpty()) {
            return List.of();
        }
        return splitStacks(single, single.getCount() * batch);
    }

    private static List<ItemStack> splitStacks(ItemStack template, int totalCount) {
        List<ItemStack> stacks = new ArrayList<>();
        int max = Math.max(1, template.getMaxStackSize());
        int remaining = totalCount;
        while (remaining > 0) {
            int take = Math.min(max, remaining);
            stacks.add(template.copyWithCount(take));
            remaining -= take;
        }
        return stacks;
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

    public ItemStack displayByproduct() {
        return this.byproduct.map(ItemStackTemplate::create).orElse(ItemStack.EMPTY);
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
