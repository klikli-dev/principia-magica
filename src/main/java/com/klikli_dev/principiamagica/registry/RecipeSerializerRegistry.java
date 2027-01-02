// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.registry;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.kernel.OreKernelBlastingRecipe;
import com.klikli_dev.principiamagica.content.kernel.OreKernelSmeltingRecipe;
import com.klikli_dev.principiamagica.content.principle.recipe.CrystallisationRecipe;
import com.klikli_dev.principiamagica.content.principle.recipe.DryingRecipe;
import com.klikli_dev.principiamagica.content.principle.recipe.ImbuingRecipe;
import com.klikli_dev.principiamagica.content.meridian.recipe.MeridianRecipe;
import com.klikli_dev.principiamagica.content.stylus.recipe.CastingStylusCraftRecipe;
import com.klikli_dev.principiamagica.content.stylus.recipe.CastingStylusUpgradeRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.BlastingRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class RecipeSerializerRegistry {
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, PrincipiaMagica.MODID);

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<DryingRecipe>> DRYING = RECIPE_SERIALIZERS.register("drying",
            () -> new RecipeSerializer<>(DryingRecipe.MAP_CODEC, DryingRecipe.STREAM_CODEC));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<ImbuingRecipe>> IMBUING = RECIPE_SERIALIZERS.register("imbuing",
            () -> new RecipeSerializer<>(ImbuingRecipe.MAP_CODEC, ImbuingRecipe.STREAM_CODEC));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<CrystallisationRecipe>> CRYSTALLISATION = RECIPE_SERIALIZERS.register("crystallisation",
            () -> new RecipeSerializer<>(CrystallisationRecipe.MAP_CODEC, CrystallisationRecipe.STREAM_CODEC));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<MeridianRecipe>> MERIDIAN = RECIPE_SERIALIZERS.register("meridian",
            () -> new RecipeSerializer<>(MeridianRecipe.MAP_CODEC, MeridianRecipe.STREAM_CODEC));

    /**
     * The smelting of an ore kernel into its ingot, see {@link OreKernelSmeltingRecipe}. Its recipes are of the smelting type.
     */
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<SmeltingRecipe>> ORE_KERNEL_SMELTING = RECIPE_SERIALIZERS.register("ore_kernel_smelting",
            () -> OreKernelSmeltingRecipe.SERIALIZER);

    /**
     * The blasting of an ore kernel into its ingot, see {@link OreKernelBlastingRecipe}. Its recipes are of the blasting type.
     */
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<BlastingRecipe>> ORE_KERNEL_BLASTING = RECIPE_SERIALIZERS.register("ore_kernel_blasting",
            () -> OreKernelBlastingRecipe.SERIALIZER);

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<CastingStylusCraftRecipe>> CASTING_STYLUS_CRAFT = RECIPE_SERIALIZERS.register("casting_stylus_craft",
            () -> CastingStylusCraftRecipe.SERIALIZER);

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<CastingStylusUpgradeRecipe>> CASTING_STYLUS_UPGRADE = RECIPE_SERIALIZERS.register("casting_stylus_upgrade",
            () -> CastingStylusUpgradeRecipe.SERIALIZER);
}
