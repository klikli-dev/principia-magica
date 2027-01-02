// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.recipe;

import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusData;
import com.klikli_dev.principiamagica.content.stylus.item.StylusCollet;
import com.klikli_dev.principiamagica.content.stylus.item.StylusHandle;
import com.klikli_dev.principiamagica.content.stylus.item.StylusPartItem;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.RecipeSerializerRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Crafts the starter Casting Stylus from Copper Stylus + Brass Collet + Pitch-Wrapped Grip.
 * Consumes the Copper Stylus (overriding {@link #getRemainingItems}) so it is not duplicated by its craftRemainder.
 */
public class CastingStylusCraftRecipe extends CustomRecipe {

    public static final CastingStylusCraftRecipe INSTANCE = new CastingStylusCraftRecipe();
    public static final MapCodec<CastingStylusCraftRecipe> MAP_CODEC = MapCodec.unit(INSTANCE);
    public static final StreamCodec<RegistryFriendlyByteBuf, CastingStylusCraftRecipe> STREAM_CODEC =
            StreamCodec.unit(INSTANCE);
    public static final RecipeSerializer<CastingStylusCraftRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

    @Override
    public boolean matches(CraftingInput input, Level level) {
        boolean hasStylus = false;
        boolean hasCollet = false;
        boolean hasGrip = false;
        int count = 0;

        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            count++;
            if (stack.is(ItemRegistry.COPPER_STYLUS.get()) && !hasStylus) {
                hasStylus = true;
            } else if (stack.getItem() instanceof StylusPartItem part && part.collet() == StylusCollet.BRASS && !hasCollet) {
                hasCollet = true;
            } else if (stack.getItem() instanceof StylusPartItem part && part.handle() == StylusHandle.PITCH && !hasGrip) {
                hasGrip = true;
            } else {
                return false;
            }
        }
        return count == 3 && hasStylus && hasCollet && hasGrip;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        return CastingStylusData.createStarter();
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        return NonNullList.withSize(input.size(), ItemStack.EMPTY);
    }

    @Override
    public RecipeSerializer<? extends CustomRecipe> getSerializer() {
        return RecipeSerializerRegistry.CASTING_STYLUS_CRAFT.get();
    }
}
