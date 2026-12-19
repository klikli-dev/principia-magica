// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.kernel;

import com.klikli_dev.principiamagica.registry.RecipeSerializerRegistry;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.BlastingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SingleItemRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;

/**
 * Blasts an ore kernel into the ingot of its metal in a blast furnace. The blasting twin of {@link OreKernelSmeltingRecipe}: the same ingot
 * tag, resolved on load, and the blasting time of the vanilla blasting recipes.
 */
public class OreKernelBlastingRecipe extends BlastingRecipe {

    public static final MapCodec<BlastingRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Recipe.CommonInfo.MAP_CODEC.forGetter(o -> ((OreKernelBlastingRecipe) o).commonInfo),
            AbstractCookingRecipe.CookingBookInfo.MAP_CODEC.forGetter(o -> ((OreKernelBlastingRecipe) o).bookInfo),
            Ingredient.CODEC.fieldOf("ingredient").forGetter(SingleItemRecipe::input),
            Ingredient.NON_AIR_HOLDER_SET_CODEC.fieldOf("ingot").forGetter(o -> ((OreKernelBlastingRecipe) o).ingots),
            Codec.FLOAT.fieldOf("experience").orElse(0.0F).forGetter(AbstractCookingRecipe::experience),
            Codec.INT.fieldOf("cookingtime").orElse(100).forGetter(AbstractCookingRecipe::cookingTime)
    ).apply(instance, OreKernelBlastingRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, BlastingRecipe> STREAM_CODEC = StreamCodec.composite(
            Recipe.CommonInfo.STREAM_CODEC, o -> ((OreKernelBlastingRecipe) o).commonInfo,
            AbstractCookingRecipe.CookingBookInfo.STREAM_CODEC, o -> ((OreKernelBlastingRecipe) o).bookInfo,
            Ingredient.CONTENTS_STREAM_CODEC, SingleItemRecipe::input,
            ItemStackTemplate.STREAM_CODEC, o -> ((OreKernelBlastingRecipe) o).result(),
            ByteBufCodecs.FLOAT, AbstractCookingRecipe::experience,
            ByteBufCodecs.INT, AbstractCookingRecipe::cookingTime,
            OreKernelBlastingRecipe::new
    );

    public static final RecipeSerializer<BlastingRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

    /**
     * The ingot tag, kept to encode the recipe. A recipe received from the server has the ingot it resolved to.
     */
    private final HolderSet<Item> ingots;

    /**
     * The ingot the tag resolves to, computed on first use. It is not computed when the recipe is decoded, as the tags are not bound yet
     * while the recipes are read.
     */
    private ItemStackTemplate resolved;

    public OreKernelBlastingRecipe(Recipe.CommonInfo commonInfo, AbstractCookingRecipe.CookingBookInfo bookInfo, Ingredient ingredient,
                                   HolderSet<Item> ingots, float experience, int cookingTime) {
        // The placeholder is never read: result() and assemble() resolve the ingot. Air is not allowed as a template, so stone stands in.
        super(commonInfo, bookInfo, ingredient, new ItemStackTemplate(Items.STONE.builtInRegistryHolder(), 1, DataComponentPatch.EMPTY),
                experience, cookingTime);
        this.ingots = ingots;
    }

    private OreKernelBlastingRecipe(Recipe.CommonInfo commonInfo, AbstractCookingRecipe.CookingBookInfo bookInfo, Ingredient ingredient,
                                    ItemStackTemplate result, float experience, int cookingTime) {
        super(commonInfo, bookInfo, ingredient, result, experience, cookingTime);
        this.ingots = HolderSet.direct(result.typeHolder());
        this.resolved = result;
    }

    @Override
    protected ItemStackTemplate result() {
        if (this.resolved == null) {
            this.resolved = OreKernels.ingotOf(this.ingots);
        }
        return this.resolved;
    }

    @Override
    public ItemStack assemble(SingleRecipeInput input) {
        return this.result().create();
    }

    @Override
    public RecipeSerializer<BlastingRecipe> getSerializer() {
        return RecipeSerializerRegistry.ORE_KERNEL_BLASTING.get();
    }
}
