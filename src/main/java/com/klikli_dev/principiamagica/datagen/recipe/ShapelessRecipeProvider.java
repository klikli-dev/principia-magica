// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.recipe;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.datagen.tag.PrincipiaMagicaItemTagsProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponentPatch;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Crafting table recipes without a fixed shape.
 */
public class ShapelessRecipeProvider implements DataProvider {
    private static final String RECIPE_TYPE = "minecraft:crafting_shapeless";

    private final PackOutput.PathProvider pathProvider;
    private final CompletableFuture<HolderLookup.Provider> lookupProvider;

    private RegistryOps<JsonElement> registryOps;

    public ShapelessRecipeProvider(PackOutput packOutput, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        this.pathProvider = packOutput.createPathProvider(PackOutput.Target.DATA_PACK, "recipe");
        this.lookupProvider = lookupProvider;
    }

    @Override
    public String getName() {
        return "Shapeless Recipes/" + PrincipiaMagica.MODID;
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
        this.shapeless(consumer, ItemRegistry.PRINCIPIA.get(), 1, List.of(Items.CLAY_BALL, Items.CLAY_BALL, Items.CLAY_BALL, Items.SUGAR_CANE));

        // Two quickened clay, not one: the axiom tablet is the stylus and one quickened clay, so the imprint tablet must differ.
        this.shapeless(consumer, ItemRegistry.IMPRINT_TABLET.get(), 1, List.of(ItemRegistry.COPPER_STYLUS.get(), ItemRegistry.QUICKENED_CLAY.get(), ItemRegistry.QUICKENED_CLAY.get()));

        this.shapeless(consumer, ItemRegistry.AXIOM_TABLET.get(), 1, List.of(ItemRegistry.COPPER_STYLUS.get(), ItemRegistry.QUICKENED_CLAY.get()));

        // The earliest tablet: the stylus and two clay balls, no iron, like the other tablets of the golems.
        this.shapeless(consumer, ItemRegistry.RECIPE_TABLET.get(), 1, List.of(ItemRegistry.COPPER_STYLUS.get(), Items.CLAY_BALL, Items.CLAY_BALL));

        // Two clay balls for four seals: the cheapest way to label a container, from the first clay anyone gets.
        this.shapeless(consumer, ItemRegistry.CLAY_SEAL.get(), 4, List.of(Items.CLAY_BALL, Items.CLAY_BALL));

        // The two seals convert into each other, one for one, so a label can change its kind. The result is always a fresh seal: the settings
        // of the seal it came from do not come along.
        this.shapelessIngredients(consumer, PrincipiaMagica.loc("clay_attribute_seal_from_item_seal"), ItemRegistry.CLAY_ATTRIBUTE_SEAL.get(), 1,
                List.of(Ingredient.of(ItemRegistry.CLAY_SEAL.get())));
        this.shapelessIngredients(consumer, PrincipiaMagica.loc("clay_item_seal_from_attribute_seal"), ItemRegistry.CLAY_SEAL.get(), 1,
                List.of(Ingredient.of(ItemRegistry.CLAY_ATTRIBUTE_SEAL.get())));

        Ingredient natron = Ingredient.of(ItemRegistry.NATRON.get());
        this.shapelessIngredients(consumer, ItemRegistry.NATRON_SPONGE.get(), 1, List.of(
                Ingredient.of(ItemRegistry.QUICKENED_CLAY.get()),
                natron, natron, natron));

        // Only an empty clay phial: a filled one would be consumed with its principles, see the alembic recipe.
        this.shapelessIngredients(consumer, ItemRegistry.CRUDE_KOHL.get(), 1, List.of(
                Ingredient.of(Items.CHARCOAL),
                Ingredient.of(Items.BONE_MEAL),
                DataComponentIngredient.of(false, DataComponentPatch.builder().remove(DataComponentRegistry.STORED_LIBATION.get()).build(), ItemRegistry.CLAY_PHIAL.get())));

        this.shapeless(consumer, ItemRegistry.PITCH_CAKE.get(), 1, List.of(ItemRegistry.PITCH.get(), ItemRegistry.PITCH.get(), Items.CHARCOAL));

        this.shapeless(consumer, ItemRegistry.INCENSE_CONE.get(), 4, List.of(Items.CHARCOAL, Items.HONEYCOMB));

        this.shapeless(consumer, ItemRegistry.NATRON_PELLETS.get(), 3, List.of(ItemRegistry.NATRON.get(), ItemRegistry.NATRON.get(), Items.SUGAR));

        this.shapeless(consumer, ItemRegistry.SALTED_FLESH.get(), 1, List.of(ItemRegistry.NATRON.get(), Items.ROTTEN_FLESH));

        this.shapelessIngredients(consumer, ItemRegistry.SALTED_MEAT.get(), 1, List.of(
                Ingredient.of(ItemRegistry.NATRON.get()),
                Ingredient.of(HolderSet.emptyNamed(BuiltInRegistries.ITEM, PrincipiaMagicaItemTagsProvider.RAW_MEAT_OR_FISH))));

        this.shapeless(consumer, ItemRegistry.BRASS_NUGGET.get(), 9, List.of(ItemRegistry.BRASS_INGOT.get()));
        this.shapelessIngredients(consumer, PrincipiaMagica.loc("brass_ingot_from_nuggets"), ItemRegistry.BRASS_INGOT.get(), 1,
                List.of(Ingredient.of(ItemRegistry.BRASS_NUGGET.get()), Ingredient.of(ItemRegistry.BRASS_NUGGET.get()),
                        Ingredient.of(ItemRegistry.BRASS_NUGGET.get()), Ingredient.of(ItemRegistry.BRASS_NUGGET.get()),
                        Ingredient.of(ItemRegistry.BRASS_NUGGET.get()), Ingredient.of(ItemRegistry.BRASS_NUGGET.get()),
                        Ingredient.of(ItemRegistry.BRASS_NUGGET.get()), Ingredient.of(ItemRegistry.BRASS_NUGGET.get()),
                        Ingredient.of(ItemRegistry.BRASS_NUGGET.get())));
        this.shapelessIngredients(consumer, PrincipiaMagica.loc("brass_ingot_from_brass_block"), ItemRegistry.BRASS_INGOT.get(), 9,
                List.of(Ingredient.of(ItemRegistry.BRASS_BLOCK.get())));

        this.special(consumer, PrincipiaMagica.loc("casting_stylus_craft"), "principiamagica:casting_stylus_craft");
        this.special(consumer, PrincipiaMagica.loc("casting_stylus_upgrade"), "principiamagica:casting_stylus_upgrade");
    }

    private void special(BiConsumer<Identifier, JsonObject> consumer, Identifier id, String type) {
        JsonObject json = new JsonObject();
        json.addProperty("type", type);
        consumer.accept(id, json);
    }

    private void shapeless(BiConsumer<Identifier, JsonObject> consumer, ItemLike result, int count, List<ItemLike> ingredients) {
        this.shapelessIngredients(consumer, result, count, ingredients.stream().map(Ingredient::of).toList());
    }

    private void shapelessIngredients(BiConsumer<Identifier, JsonObject> consumer, ItemLike result, int count, List<Ingredient> ingredients) {
        this.shapelessIngredients(consumer, PrincipiaMagica.loc(this.itemPath(result)), result, count, ingredients);
    }

    private void shapelessIngredients(BiConsumer<Identifier, JsonObject> consumer, Identifier id, ItemLike result, int count, List<Ingredient> ingredients) {
        JsonObject json = new JsonObject();
        json.addProperty("type", RECIPE_TYPE);
        json.addProperty("category", "misc");

        JsonArray ingredientArray = new JsonArray();
        ingredients.forEach(ingredient -> ingredientArray.add(Ingredient.CODEC.encodeStart(this.registryOps, ingredient).getOrThrow()));
        json.add("ingredients", ingredientArray);

        json.add("result", ItemStackTemplate.CODEC.encodeStart(this.registryOps, new ItemStackTemplate(result.asItem().builtInRegistryHolder(), count, DataComponentPatch.EMPTY)).getOrThrow());

        consumer.accept(id, json);
    }

    private String itemPath(ItemLike item) {
        return BuiltInRegistries.ITEM.getKey(item.asItem()).getPath();
    }
}
