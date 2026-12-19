// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.client.recipe;

import com.klikli_dev.modonomicon.client.render.page.PageRendererRegistry;
import com.klikli_dev.principiamagica.content.kernel.OreKernels;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.RecipeTypeRegistry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RecipesReceivedEvent;
import org.jspecify.annotations.Nullable;

import java.util.Collection;

/**
 * Principle recipes synced from the server, for JEI and client HUD/tooltip code.
 */
public class ClientRecipes {
    private static RecipeMap recipes = RecipeMap.EMPTY;

    public static <I extends RecipeInput, T extends Recipe<I>> Collection<RecipeHolder<T>> byType(RecipeType<T> type) {
        return recipes.byType(type);
    }

    /**
     * @return the synced recipe with the given key, or null if there is none.
     */
    public static @Nullable RecipeHolder<?> byKey(ResourceKey<Recipe<?>> recipeId) {
        return recipes.byKey(recipeId);
    }

    public static void onRecipesReceived(RecipesReceivedEvent event) {
        recipes = event.getRecipeMap();
        refreshOreKernels();
        hideInactiveKernels();
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        recipes = RecipeMap.EMPTY;
        refreshOreKernels();
    }

    /**
     * The ore kernels the server makes, from the synced crystallisation recipes. Without recipes no kernel is active. The client keeps its own
     * set, so an integrated server in the same JVM keeps its own, see {@link OreKernels.Side}.
     */
    private static void refreshOreKernels() {
        OreKernels.refreshActive(OreKernels.Side.CLIENT, byType(RecipeTypeRegistry.CRYSTALLISATION.get()).stream().map(RecipeHolder::value).toList());
    }

    /**
     * Hides the kernels that no crystallisation makes in the book, as Modonomicon does not render them. Modonomicon keeps the hidden items for
     * the rest of the session, so a kernel hidden on one server stays hidden on the next.
     */
    private static void hideInactiveKernels() {
        for (var kernel : ItemRegistry.ORE_KERNELS) {
            var item = kernel.get();
            if (!OreKernels.isActive(OreKernels.Side.CLIENT, item)) {
                PageRendererRegistry.registerItemStackNotToRender(new ItemStack(item));
            }
        }
    }
}
