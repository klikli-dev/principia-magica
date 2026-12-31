// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Stonecutter recipes: each slate relief converts into either of the other two, one for one.
 */
public class StonecutterRecipeProvider implements DataProvider {
    private static final String RECIPE_TYPE = "minecraft:stonecutting";

    private final PackOutput.PathProvider pathProvider;
    private final CompletableFuture<HolderLookup.Provider> lookupProvider;

    private RegistryOps<JsonElement> registryOps;

    public StonecutterRecipeProvider(PackOutput packOutput, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        this.pathProvider = packOutput.createPathProvider(PackOutput.Target.DATA_PACK, "recipe");
        this.lookupProvider = lookupProvider;
    }

    @Override
    public String getName() {
        return "Stonecutter Recipes/" + PrincipiaMagica.MODID;
    }

    @Override
    public CompletableFuture<?> run(CachedOutput output) {
        return this.lookupProvider.thenCompose(provider -> {
            this.registryOps = provider.createSerializationContext(JsonOps.INSTANCE);

            Map<Identifier, JsonObject> recipes = new LinkedHashMap<>();
            this.buildRecipes(RecipeDataWriter.collector(recipes));
            return RecipeDataWriter.save(output, this.pathProvider, recipes, Function.identity());
        });
    }

    private void buildRecipes(BiConsumer<Identifier, JsonObject> consumer) {
        this.stonecutterConversions(consumer, "slate_relief", ItemRegistry.SLATE_RELIEF.get(), "slate_relief_inlaid",
                ItemRegistry.SLATE_RELIEF_INLAID.get(), "slate_relief_gilded", ItemRegistry.SLATE_RELIEF_GILDED.get());
        this.stonecutterConversions(consumer, "slate_relief_inlaid", ItemRegistry.SLATE_RELIEF_INLAID.get(), "slate_relief",
                ItemRegistry.SLATE_RELIEF.get(), "slate_relief_gilded", ItemRegistry.SLATE_RELIEF_GILDED.get());
        this.stonecutterConversions(consumer, "slate_relief_gilded", ItemRegistry.SLATE_RELIEF_GILDED.get(), "slate_relief",
                ItemRegistry.SLATE_RELIEF.get(), "slate_relief_inlaid", ItemRegistry.SLATE_RELIEF_INLAID.get());
    }

    private void stonecutterConversions(BiConsumer<Identifier, JsonObject> consumer, String sourceId, Item source,
                                        String firstId, Item first, String secondId, Item second) {
        this.stonecutter(consumer, firstId + "_from_" + sourceId, source, first);
        this.stonecutter(consumer, secondId + "_from_" + sourceId, source, second);
    }

    private void stonecutter(BiConsumer<Identifier, JsonObject> consumer, String path, Item ingredient, Item result) {
        JsonObject json = new JsonObject();
        json.addProperty("type", RECIPE_TYPE);
        json.add("ingredient", Ingredient.CODEC.encodeStart(this.registryOps, Ingredient.of(ingredient)).getOrThrow());
        json.add("result", ItemStackTemplate.CODEC.encodeStart(this.registryOps,
                new ItemStackTemplate(result.builtInRegistryHolder(), 1, DataComponentPatch.EMPTY)).getOrThrow());
        consumer.accept(PrincipiaMagica.loc(path), json);
    }
}
