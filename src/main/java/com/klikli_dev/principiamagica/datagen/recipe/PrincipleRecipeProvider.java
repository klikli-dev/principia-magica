// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.principle.recipe.DryingRecipe;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;

/**
 * Recipes of the libation blocks: drying. Dissolution reads the offerings data map, and curing, steeping and the libation recipes
 * are removed. Imbuing and crystallisation recipes come in later steps.
 */
public class PrincipleRecipeProvider implements DataProvider {
    private static final int DRYING_TIME = 400;

    private final PackOutput.PathProvider pathProvider;
    private final CompletableFuture<HolderLookup.Provider> lookupProvider;

    private RegistryOps<JsonElement> registryOps;

    public PrincipleRecipeProvider(PackOutput packOutput, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        this.pathProvider = packOutput.createPathProvider(PackOutput.Target.DATA_PACK, "recipe");
        this.lookupProvider = lookupProvider;
    }

    @Override
    public String getName() {
        return "Principle Recipes/" + PrincipiaMagica.MODID;
    }

    @Override
    public CompletableFuture<?> run(CachedOutput output) {
        return this.lookupProvider.thenCompose(provider -> {
            this.registryOps = provider.createSerializationContext(JsonOps.INSTANCE);

            Map<Identifier, Recipe<?>> recipes = new LinkedHashMap<>();
            this.buildRecipes(RecipeDataWriter.collector(recipes));
            return RecipeDataWriter.save(output, this.pathProvider, recipes, this::encode);
        });
    }

    private JsonObject encode(Recipe<?> recipe) {
        return Recipe.CODEC.encodeStart(this.registryOps, recipe).getOrThrow().getAsJsonObject();
    }

    private void buildRecipes(BiConsumer<Identifier, Recipe<?>> consumer) {
        this.dryings(consumer);
    }

    private void dryings(BiConsumer<Identifier, Recipe<?>> consumer) {
        this.drying(consumer, "axiom_of_harvest", ItemRegistry.AXIOM_OF_HARVEST_UNFIRED_STEEPED.get(), ItemRegistry.AXIOM_OF_HARVEST.get());
        this.drying(consumer, "axiom_of_felling", ItemRegistry.AXIOM_OF_FELLING_UNFIRED_STEEPED.get(), ItemRegistry.AXIOM_OF_FELLING.get());
    }

    private void drying(BiConsumer<Identifier, Recipe<?>> consumer, String name, Item steeped, Item result) {
        consumer.accept(PrincipiaMagica.loc("drying/" + name), new DryingRecipe(Ingredient.of(steeped), new ItemStackTemplate(result, 1), DRYING_TIME));
    }
}
