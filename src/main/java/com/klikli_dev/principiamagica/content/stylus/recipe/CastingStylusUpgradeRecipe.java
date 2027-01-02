// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.recipe;

import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusData;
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
 * Installs a {@link StylusPartItem} (Shaft, Collet, or Handle) into an existing Casting Stylus,
 * preserving stored light (clamped to the new caps), active mode, active lens, last lens, and custom name.
 */
public class CastingStylusUpgradeRecipe extends CustomRecipe {

    public static final CastingStylusUpgradeRecipe INSTANCE = new CastingStylusUpgradeRecipe();
    public static final MapCodec<CastingStylusUpgradeRecipe> MAP_CODEC = MapCodec.unit(INSTANCE);
    public static final StreamCodec<RegistryFriendlyByteBuf, CastingStylusUpgradeRecipe> STREAM_CODEC =
            StreamCodec.unit(INSTANCE);
    public static final RecipeSerializer<CastingStylusUpgradeRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

    @Override
    public boolean matches(CraftingInput input, Level level) {
        ItemStack stylus = ItemStack.EMPTY;
        StylusPartItem part = null;
        int count = 0;

        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            count++;
            if (stack.is(ItemRegistry.CASTING_STYLUS.get()) && stylus.isEmpty()) {
                stylus = stack;
            } else if (stack.getItem() instanceof StylusPartItem candidate && part == null) {
                part = candidate;
            } else {
                return false;
            }
        }
        return count == 2 && !stylus.isEmpty() && part != null && !part.isAlreadyInstalled(stylus);
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack stylus = ItemStack.EMPTY;
        StylusPartItem part = null;

        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.is(ItemRegistry.CASTING_STYLUS.get())) {
                stylus = stack;
            } else if (stack.getItem() instanceof StylusPartItem candidate) {
                part = candidate;
            }
        }
        if (stylus.isEmpty() || part == null) {
            return ItemStack.EMPTY;
        }
        return CastingStylusData.applyPartUpgrade(stylus, part);
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        return NonNullList.withSize(input.size(), ItemStack.EMPTY);
    }

    @Override
    public RecipeSerializer<? extends CustomRecipe> getSerializer() {
        return RecipeSerializerRegistry.CASTING_STYLUS_UPGRADE.get();
    }
}
