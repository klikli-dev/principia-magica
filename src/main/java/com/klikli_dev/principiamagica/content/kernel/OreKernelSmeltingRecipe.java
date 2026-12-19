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
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SingleItemRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;

/**
 * Smelts an ore kernel into the ingot of its metal in a furnace. The ingot is an ingot tag, which the recipe resolves when it loads, see
 * {@link OreKernels#ingotOf}. The ingot tag is written as the {@code ingot} field, so the recipe needs no item of a mod that may be absent.
 * <p>
 * The recipe is a smelting recipe, so the furnace and the recipe viewers take it like the vanilla smelting recipes.
 */
public class OreKernelSmeltingRecipe extends SmeltingRecipe {

    public static final MapCodec<SmeltingRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Recipe.CommonInfo.MAP_CODEC.forGetter(o -> ((OreKernelSmeltingRecipe) o).commonInfo),
            AbstractCookingRecipe.CookingBookInfo.MAP_CODEC.forGetter(o -> ((OreKernelSmeltingRecipe) o).bookInfo),
            Ingredient.CODEC.fieldOf("ingredient").forGetter(SingleItemRecipe::input),
            Ingredient.NON_AIR_HOLDER_SET_CODEC.fieldOf("ingot").forGetter(o -> ((OreKernelSmeltingRecipe) o).ingots),
            Codec.FLOAT.fieldOf("experience").orElse(0.0F).forGetter(AbstractCookingRecipe::experience),
            Codec.INT.fieldOf("cookingtime").orElse(200).forGetter(AbstractCookingRecipe::cookingTime)
    ).apply(instance, OreKernelSmeltingRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, SmeltingRecipe> STREAM_CODEC = StreamCodec.composite(
            Recipe.CommonInfo.STREAM_CODEC, o -> ((OreKernelSmeltingRecipe) o).commonInfo,
            AbstractCookingRecipe.CookingBookInfo.STREAM_CODEC, o -> ((OreKernelSmeltingRecipe) o).bookInfo,
            Ingredient.CONTENTS_STREAM_CODEC, SingleItemRecipe::input,
            ItemStackTemplate.STREAM_CODEC, o -> ((OreKernelSmeltingRecipe) o).result(),
            ByteBufCodecs.FLOAT, AbstractCookingRecipe::experience,
            ByteBufCodecs.INT, AbstractCookingRecipe::cookingTime,
            OreKernelSmeltingRecipe::new
    );

    public static final RecipeSerializer<SmeltingRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

    /**
     * The ingot tag, kept to encode the recipe. A recipe received from the server has the ingot it resolved to.
     */
    private final HolderSet<Item> ingots;

    /**
     * The ingot the tag resolves to, computed on first use. It is not computed when the recipe is decoded, as the tags are not bound yet
     * while the recipes are read.
     */
    private ItemStackTemplate resolved;

    public OreKernelSmeltingRecipe(Recipe.CommonInfo commonInfo, AbstractCookingRecipe.CookingBookInfo bookInfo, Ingredient ingredient,
                                   HolderSet<Item> ingots, float experience, int cookingTime) {
        // The placeholder is never read: result() and assemble() resolve the ingot. Air is not allowed as a template, so stone stands in.
        super(commonInfo, bookInfo, ingredient, new ItemStackTemplate(Items.STONE.builtInRegistryHolder(), 1, DataComponentPatch.EMPTY),
                experience, cookingTime);
        this.ingots = ingots;
    }

    private OreKernelSmeltingRecipe(Recipe.CommonInfo commonInfo, AbstractCookingRecipe.CookingBookInfo bookInfo, Ingredient ingredient,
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
    public RecipeSerializer<SmeltingRecipe> getSerializer() {
        return RecipeSerializerRegistry.ORE_KERNEL_SMELTING.get();
    }
}
