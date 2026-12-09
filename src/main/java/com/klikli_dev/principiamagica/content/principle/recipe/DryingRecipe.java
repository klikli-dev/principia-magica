// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.principle.recipe;

import com.klikli_dev.principiamagica.content.archaeology.relic.RelicPayload;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicPayloads;
import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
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
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

/**
 * Dries an item on the Drying Slab, e.g. a wet axiom into an axiom. The time is in ticks at full speed, which the slab reaches at light 12, see
 * {@code DryingSlabBlockEntity#DRYING_FULL_LIGHT}.
 * <p>
 * An unwrapping recipe ({@link #unwrapPayload}) dries an encrusted relic: the output is the payload of the relic, see
 * {@link RelicPayload#unwrap()}. Its {@link #result} only names the carrier, the item of the relic. It matches only relics that hold a payload,
 * so a relic without one does not dry. Unwrapping reads the payload from the stack, so hoppers and pipes unwrap too, without a player.
 *
 * @param ingredient     the item that dries.
 * @param result         the dried item. For an unwrapping recipe, the carrier item, see above.
 * @param time           the ticks at full light.
 * @param unwrapPayload  true if the output is the payload of the input relic, not {@link #result}. Optional in the datapack, default false.
 */
public record DryingRecipe(Ingredient ingredient, ItemStackTemplate result, int time, boolean unwrapPayload) implements PrincipleRecipe<SingleRecipeInput> {

    public static final MapCodec<DryingRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Ingredient.CODEC.fieldOf("ingredient").forGetter(DryingRecipe::ingredient),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(DryingRecipe::result),
            Codec.INT.fieldOf("time").forGetter(DryingRecipe::time),
            Codec.BOOL.optionalFieldOf("unwrap_payload", false).forGetter(DryingRecipe::unwrapPayload)
    ).apply(instance, DryingRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, DryingRecipe> STREAM_CODEC = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC, DryingRecipe::ingredient,
            ItemStackTemplate.STREAM_CODEC, DryingRecipe::result,
            ByteBufCodecs.VAR_INT, DryingRecipe::time,
            ByteBufCodecs.BOOL, DryingRecipe::unwrapPayload,
            DryingRecipe::new
    );

    /**
     * A drying recipe that gives {@link #result}, as the datapack does by default.
     */
    public DryingRecipe(Ingredient ingredient, ItemStackTemplate result, int time) {
        this(ingredient, result, time, false);
    }

    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        return this.ingredient.test(input.item()) && (!this.unwrapPayload || RelicPayloads.of(input.item()).isPresent());
    }

    /**
     * The dried result copies the imbuement of the input, so an imbued item keeps its potency and modifiers while it dries. An unwrapping
     * recipe gives the payload of the relic instead, see {@link #unwrapPayload}.
     */
    @Override
    public ItemStack assemble(SingleRecipeInput input) {
        if (this.unwrapPayload) {
            return RelicPayloads.of(input.item()).map(RelicPayload::unwrap).orElse(ItemStack.EMPTY);
        }
        ItemStack stack = this.result.create();
        Imbuement imbuement = input.item().get(DataComponentRegistry.IMBUEMENT.get());
        if (imbuement != null) {
            stack.set(DataComponentRegistry.IMBUEMENT.get(), imbuement);
        }
        return stack;
    }

    @Override
    public RecipeSerializer<? extends Recipe<SingleRecipeInput>> getSerializer() {
        return RecipeSerializerRegistry.DRYING.get();
    }

    @Override
    public RecipeType<? extends Recipe<SingleRecipeInput>> getType() {
        return RecipeTypeRegistry.DRYING.get();
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.create(this.ingredient);
    }
}
