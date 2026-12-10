// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.archaeology.scarab.ScarabData;
import com.klikli_dev.principiamagica.content.archaeology.scarab.SeekingScarabItem;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.principle.recipe.CrystallisationRecipe;
import com.klikli_dev.principiamagica.content.principle.recipe.DryingRecipe;
import com.klikli_dev.principiamagica.content.principle.recipe.ImbuingRecipe;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;

/**
 * Recipes of the libation blocks: drying (wet axioms into axioms), imbuing (in the Imbuing Trough) and crystallisation (in the Imbuing
 * Trough). Dissolution reads the offerings data map, and the libation rules are not recipes.
 */
public class PrincipleRecipeProvider implements DataProvider {
    private static final int DRYING_TIME = 400;
    /**
     * An encrusted relic takes longer than the axioms and phials, the crust is thicker. Ticks at full light.
     */
    private static final int RELIC_DRYING_TIME = 1200;
    private static final int IMBUING_TIME = 200;
    private static final int CRYSTALLISATION_TIME = 400;

    private static final int AXIOM_KA = 250;

    private static final int KOHL_KA = 250;

    private final PackOutput.PathProvider pathProvider;
    private final CompletableFuture<HolderLookup.Provider> lookupProvider;

    private RegistryOps<JsonElement> registryOps;
    private HolderGetter<Item> items;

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
            this.items = provider.lookupOrThrow(Registries.ITEM);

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
        this.imbuings(consumer);
        this.crystallisations(consumer);
    }

    private void dryings(BiConsumer<Identifier, Recipe<?>> consumer) {
        this.drying(consumer, "axiom_of_harvest", ItemRegistry.WET_AXIOM_OF_HARVEST.get(), ItemRegistry.AXIOM_OF_HARVEST.get());
        this.drying(consumer, "axiom_of_felling", ItemRegistry.WET_AXIOM_OF_FELLING.get(), ItemRegistry.AXIOM_OF_FELLING.get());
        this.drying(consumer, "clay_phial", ItemRegistry.UNFIRED_CLAY_PHIAL.get(), ItemRegistry.CLAY_PHIAL.get());
        this.drying(consumer, "salted_flesh", ItemRegistry.SALTED_FLESH.get(), Items.LEATHER);
        this.drying(consumer, "salted_meat", ItemRegistry.SALTED_MEAT.get(), ItemRegistry.CURED_MEAT.get());
        this.drying(consumer, "mud", Items.MUD, Items.PACKED_MUD);
        this.drying(consumer, "kelp", Items.KELP, Items.DRIED_KELP);
        this.unwrapDrying(consumer, "encrusted_relic", ItemRegistry.ENCRUSTED_RELIC.get());
    }

    /**
     * An encrusted relic dries in the light into its hidden payload, see {@link DryingRecipe#unwrapPayload}. The result names the relic, which
     * is the carrier: the output is the payload.
     */
    private void unwrapDrying(BiConsumer<Identifier, Recipe<?>> consumer, String name, Item relic) {
        consumer.accept(PrincipiaMagica.loc("drying/" + name), new DryingRecipe(Ingredient.of(relic), new ItemStackTemplate(relic, 1), RELIC_DRYING_TIME, true));
    }

    private void drying(BiConsumer<Identifier, Recipe<?>> consumer, String name, Item wet, Item result) {
        consumer.accept(PrincipiaMagica.loc("drying/" + name), new DryingRecipe(Ingredient.of(wet), new ItemStackTemplate(result, 1), DRYING_TIME));
    }

    private void imbuings(BiConsumer<Identifier, Recipe<?>> consumer) {
        this.imbuing(consumer, "quickened_clay", Items.CLAY_BALL,
                Chain.of(link(PrincipleRegistry.UNGUENT, 1)),
                new ImbuingRecipe.Cost.PerItem(50),
                ItemRegistry.QUICKENED_CLAY.get());

        this.imbuing(consumer, "pitch", Items.CHARCOAL,
                Chain.of(link(PrincipleRegistry.BITUMEN, 1)),
                new ImbuingRecipe.Cost.PerItem(50),
                ItemRegistry.PITCH.get());

        this.imbuing(consumer, "wet_axiom_of_felling", ItemRegistry.AXIOM_TABLET.get(),
                Chain.of(link(PrincipleRegistry.SHARD, 1), link(PrincipleRegistry.SAP, 1)),
                new ImbuingRecipe.Cost.PerItem(AXIOM_KA, true),
                ItemRegistry.WET_AXIOM_OF_FELLING.get());

        this.imbuing(consumer, "wet_axiom_of_harvest", ItemRegistry.AXIOM_TABLET.get(),
                Chain.of(link(PrincipleRegistry.LOAM, 1), link(PrincipleRegistry.SAP, 1)),
                new ImbuingRecipe.Cost.PerItem(AXIOM_KA, true),
                ItemRegistry.WET_AXIOM_OF_HARVEST.get());

        // Kohl makeup is imbued into an unfired phial: a fired phial may hold a libation, which the ingredient would consume
        this.imbuing(consumer, "kohl_makeup", ItemRegistry.UNFIRED_CLAY_PHIAL.get(),
                Chain.of(link(PrincipleRegistry.KOHL, 1)),
                new ImbuingRecipe.Cost.PerItem(KOHL_KA, true),
                ItemRegistry.KOHL_MAKEUP.get());

        this.imbuing(consumer, "unguent_salve", Items.HONEYCOMB,
                Chain.of(link(PrincipleRegistry.UNGUENT, 1)),
                new ImbuingRecipe.Cost.PerItem(100, true),
                ItemRegistry.UNGUENT_SALVE.get());

        this.imbuing(consumer, "sandals", Items.LEATHER_BOOTS,
                Chain.of(link(PrincipleRegistry.SAP, 1)),
                new ImbuingRecipe.Cost.PerItem(100, true),
                ItemRegistry.SANDALS.get());

        this.imbuing(consumer, "glazed_lamp", ItemRegistry.CLAY_LAMP.get(),
                Chain.of(link(PrincipleRegistry.GLAZE, 1)),
                new ImbuingRecipe.Cost.PerItem(100, true),
                ItemRegistry.GLAZED_LAMP.get());

        this.imbuing(consumer, "myrrh_incense_cone", ItemRegistry.INCENSE_CONE.get(),
                Chain.of(link(PrincipleRegistry.MYRRH, 1)),
                new ImbuingRecipe.Cost.PerItem(100, true),
                ItemRegistry.MYRRH_INCENSE_CONE.get());

        // Only an empty storage jar: a jar holding libation is refused, so its libation is never lost into a seep jar.
        Ingredient emptyJar = DataComponentIngredient.of(false,
                DataComponentPatch.builder().remove(DataComponentRegistry.STORED_LIBATION.get()).build(),
                ItemRegistry.STORAGE_JAR.get());
        this.imbuingIngredient(consumer, "seep_jar", emptyJar,
                Chain.of(link(PrincipleRegistry.MIRE, 1)),
                new ImbuingRecipe.Cost.PerItem(100, true),
                ItemRegistry.SEEP_JAR.get());

        this.imbuing(consumer, "black_earth", Items.DIRT,
                Chain.of(link(PrincipleRegistry.LOAM, 1)),
                new ImbuingRecipe.Cost.PerItem(50, false),
                ItemRegistry.BLACK_EARTH.get());

        // Seeking Scarab recharges with pure Gleam at the Imbuing Trough.
        DataComponentPatch fullScarab = DataComponentPatch.builder()
                .set(DataComponentRegistry.SCARAB_DATA.get(), ScarabData.FULL)
                .build();
        consumer.accept(PrincipiaMagica.loc("imbuing/seeking_scarab"),
                new ImbuingRecipe(
                        Ingredient.of(ItemRegistry.SEEKING_SCARAB.get()),
                        Chain.of(link(PrincipleRegistry.GLEAM, 1)),
                        new ItemStackTemplate(ItemRegistry.SEEKING_SCARAB.get().builtInRegistryHolder(), 1, fullScarab),
                        new ImbuingRecipe.Cost.PerCharge(SeekingScarabItem.KA_PER_CHARGE),
                        IMBUING_TIME
                ));
    }

    private void imbuing(BiConsumer<Identifier, Recipe<?>> consumer, String name, Item input, Chain core, ImbuingRecipe.Cost cost, Item result) {
        this.imbuingIngredient(consumer, name, Ingredient.of(input), core, cost, result);
    }

    private void imbuingIngredient(BiConsumer<Identifier, Recipe<?>> consumer, String name, Ingredient input, Chain core, ImbuingRecipe.Cost cost, Item result) {
        consumer.accept(PrincipiaMagica.loc("imbuing/" + name),
                new ImbuingRecipe(input, core, new ItemStackTemplate(result, 1), cost, IMBUING_TIME));
    }

    private void crystallisations(BiConsumer<Identifier, Recipe<?>> consumer) {
        // Shard is the light union of Silt and Ash, so the ores need the Wabet Basin's union before they refine.
        this.crystallisation(consumer, "iron_ingot", Ingredient.of(Items.RAW_IRON),
                Chain.of(link(PrincipleRegistry.SHARD, 1)), 500,
                Items.IRON_INGOT, 2);

        this.crystallisation(consumer, "copper_ingot", Ingredient.of(Items.RAW_COPPER),
                Chain.of(link(PrincipleRegistry.LOAM, 1), link(PrincipleRegistry.ASH, 1)), 500,
                Items.COPPER_INGOT, 2);

        this.crystallisation(consumer, "gold_ingot", Ingredient.of(Items.RAW_GOLD),
                Chain.of(link(PrincipleRegistry.GLAZE, 1), link(PrincipleRegistry.GLEAM, 1)), 1000,
                Items.GOLD_INGOT, 2);

        // Natron is the sand refined by the Imbuing Trough: the same chain as sand dissolves to, with the light union of Gleam.
        this.crystallisation(consumer, "natron", Ingredient.of(this.items.getOrThrow(ItemTags.SAND)),
                Chain.of(link(PrincipleRegistry.SILT, 1), link(PrincipleRegistry.ASH, 1), link(PrincipleRegistry.GLEAM, 1)), 100,
                ItemRegistry.NATRON.get(), 1);

        // Brass is the yellowing of copper: Gleam, Loam and Ash.
        this.crystallisation(consumer, "brass_ingot", Ingredient.of(Items.COPPER_INGOT),
                Chain.of(link(PrincipleRegistry.GLEAM, 1), link(PrincipleRegistry.LOAM, 1), link(PrincipleRegistry.ASH, 1)), 250,
                ItemRegistry.BRASS_INGOT.get(), 1);
    }

    private void crystallisation(BiConsumer<Identifier, Recipe<?>> consumer, String name, Ingredient seed, Chain chain, int ka, Item result, int count) {
        consumer.accept(PrincipiaMagica.loc("crystallisation/" + name),
                new CrystallisationRecipe(chain, Optional.of(seed), ka, new ItemStackTemplate(result, count), CRYSTALLISATION_TIME));
    }

    private static Link link(Holder<Principle> principle, int multiplicity) {
        return new Link(principle, multiplicity);
    }
}
