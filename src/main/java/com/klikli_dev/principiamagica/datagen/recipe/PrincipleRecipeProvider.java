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
import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.principle.recipe.CrystallisationRecipe;
import com.klikli_dev.principiamagica.content.principle.recipe.DryingRecipe;
import com.klikli_dev.principiamagica.content.principle.recipe.ImbuedVariants;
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

import java.util.LinkedHashMap;
import java.util.List;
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
        this.drying(consumer, "axiom_of_storage", ItemRegistry.WET_AXIOM_OF_STORAGE.get(), ItemRegistry.AXIOM_OF_STORAGE.get());
        this.drying(consumer, "axiom_of_crafting", ItemRegistry.WET_AXIOM_OF_CRAFTING.get(), ItemRegistry.AXIOM_OF_CRAFTING.get());
        this.drying(consumer, "clay_phial", ItemRegistry.UNFIRED_CLAY_PHIAL.get(), ItemRegistry.CLAY_PHIAL.get());
        this.drying(consumer, "salted_flesh", ItemRegistry.SALTED_FLESH.get(), Items.LEATHER);
        this.drying(consumer, "salted_meat", ItemRegistry.SALTED_MEAT.get(), ItemRegistry.CURED_MEAT.get());
        this.drying(consumer, "mud", Items.MUD, Items.PACKED_MUD);
        this.drying(consumer, "kelp", Items.KELP, Items.DRIED_KELP);
        this.drying(consumer, "sugar_cane", Items.SUGAR_CANE, Items.PAPER, 2);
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
        this.drying(consumer, name, wet, result, 1);
    }

    /**
     * A drying recipe that gives {@code count} of the result for each wet item, at the standard drying time.
     */
    private void drying(BiConsumer<Identifier, Recipe<?>> consumer, String name, Item wet, Item result, int count) {
        consumer.accept(PrincipiaMagica.loc("drying/" + name), new DryingRecipe(Ingredient.of(wet), new ItemStackTemplate(result, count), DRYING_TIME));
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

        // Every variant family: the base recipe and, per relevant primal, the single and doubled extra principle.
        for (ImbuedVariants.Family family : ImbuedVariants.families()) {
            this.imbuingFamily(consumer, family);
        }

        this.imbuing(consumer, "black_earth", Items.DIRT,
                Chain.of(link(PrincipleRegistry.LOAM, 1)),
                new ImbuingRecipe.Cost.PerItem(50),
                ItemRegistry.BLACK_EARTH.get());

        // Coffers are imbued one tier at a time, each with its exact chain. The pitch lining takes Bitumen then Silt, the glazed coffer takes
        // Loam, Bitumen then Glaze, and both are the coffer of the previous tier. The result is the recipe's template, so a name is not kept.
        consumer.accept(PrincipiaMagica.loc("imbuing/pitch_lined_coffer"),
                new ImbuingRecipe(Ingredient.of(ItemRegistry.CLAY_COFFER.get()),
                        Chain.of(link(PrincipleRegistry.BITUMEN, 1), link(PrincipleRegistry.SILT, 1)),
                        new ItemStackTemplate(ItemRegistry.PITCH_LINED_COFFER.get(), 1),
                        new ImbuingRecipe.Cost.PerItem(100), IMBUING_TIME));

        consumer.accept(PrincipiaMagica.loc("imbuing/glazed_coffer"),
                new ImbuingRecipe(Ingredient.of(ItemRegistry.PITCH_LINED_COFFER.get()),
                        Chain.of(link(PrincipleRegistry.LOAM, 1), link(PrincipleRegistry.BITUMEN, 1), link(PrincipleRegistry.GLAZE, 1)),
                        new ItemStackTemplate(ItemRegistry.GLAZED_COFFER.get(), 1),
                        new ImbuingRecipe.Cost.PerItem(200), IMBUING_TIME * 2));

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

        // Casting Stylus Tier 2 parts (PRINCIPIA-97)
        this.imbuing(consumer, "sun_inlaid_brass_shaft", ItemRegistry.BRASS_INGOT.get(),
                Chain.of(link(PrincipleRegistry.GLEAM, 1)),
                new ImbuingRecipe.Cost.PerItem(200),
                ItemRegistry.SUN_INLAID_BRASS_SHAFT.get());
        this.imbuing(consumer, "moon_inlaid_brass_shaft", ItemRegistry.BRASS_INGOT.get(),
                Chain.of(link(PrincipleRegistry.KOHL, 1)),
                new ImbuingRecipe.Cost.PerItem(200),
                ItemRegistry.MOON_INLAID_BRASS_SHAFT.get());
        this.imbuing(consumer, "glazed_collet", ItemRegistry.BRASS_COLLET.get(),
                Chain.of(link(PrincipleRegistry.GLAZE, 1)),
                new ImbuingRecipe.Cost.PerItem(200),
                ItemRegistry.GLAZED_COLLET.get());
        this.imbuing(consumer, "quickened_grip", ItemRegistry.PITCH_WRAPPED_GRIP.get(),
                Chain.of(link(PrincipleRegistry.UNGUENT, 1)),
                new ImbuingRecipe.Cost.PerItem(200),
                ItemRegistry.QUICKENED_GRIP.get());

        // Casting Stylus Tier 1 Lenses (PRINCIPIA-97)
        this.imbuing(consumer, "lens_of_cleaving", ItemRegistry.BLANK_LENS.get(),
                Chain.of(link(PrincipleRegistry.SHARD, 1), link(PrincipleRegistry.GLEAM, 1)),
                new ImbuingRecipe.Cost.PerItem(250),
                ItemRegistry.LENS_OF_CLEAVING.get());
        this.imbuing(consumer, "lens_of_searing", ItemRegistry.BLANK_LENS.get(),
                Chain.of(link(PrincipleRegistry.GLAZE, 1), link(PrincipleRegistry.ASH, 1)),
                new ImbuingRecipe.Cost.PerItem(250),
                ItemRegistry.LENS_OF_SEARING.get());
        this.imbuing(consumer, "lens_of_illumination", ItemRegistry.BLANK_LENS.get(),
                Chain.of(link(PrincipleRegistry.GLEAM, 1), link(PrincipleRegistry.KOHL, 1)),
                new ImbuingRecipe.Cost.PerItem(250),
                ItemRegistry.LENS_OF_ILLUMINATION.get());
        this.imbuing(consumer, "lens_of_verdure", ItemRegistry.BLANK_LENS.get(),
                Chain.of(link(PrincipleRegistry.SAP, 1), link(PrincipleRegistry.LOAM, 1)),
                new ImbuingRecipe.Cost.PerItem(250),
                ItemRegistry.LENS_OF_VERDURE.get());
    }

    private void imbuing(BiConsumer<Identifier, Recipe<?>> consumer, String name, Item input, Chain chain, ImbuingRecipe.Cost cost, Item result) {
        this.imbuingIngredient(consumer, name, Ingredient.of(input), chain, cost, result);
    }

    private void imbuingIngredient(BiConsumer<Identifier, Recipe<?>> consumer, String name, Ingredient input, Chain chain, ImbuingRecipe.Cost cost, Item result) {
        consumer.accept(PrincipiaMagica.loc("imbuing/" + name),
                new ImbuingRecipe(input, chain, new ItemStackTemplate(result, 1), cost, IMBUING_TIME));
    }

    /**
     * The variant family of one imbued item, see {@link ImbuedVariants}: the base recipe with the base chain and the plain
     * result, then for each relevant primal the chain with the primal appended once and twice, the result carrying the
     * {@link DataComponentRegistry#IMBUEMENT} component with that one extra principle. The Ka scales with the chain weight over
     * the base chain weight: {@code baseKa * chainWeight / baseWeight}.
     */
    private void imbuingFamily(BiConsumer<Identifier, Recipe<?>> consumer, ImbuedVariants.Family family) {
        this.imbuingIngredient(consumer, family.name(), family.input(), family.baseChain(),
                new ImbuingRecipe.Cost.PerItem(family.baseKa()), family.result());
        int baseWeight = family.baseChain().weight();
        for (Holder<Principle> primal : family.primals()) {
            String primalName = primal.getKey().identifier().getPath();
            for (int multiplicity = 1; multiplicity <= 2; multiplicity++) {
                Link extra = new Link(primal, multiplicity);
                Chain chain = family.baseChain().append(List.of(extra));
                int ka = family.baseKa() * chain.weight() / baseWeight;
                DataComponentPatch patch = DataComponentPatch.builder()
                        .set(DataComponentRegistry.IMBUEMENT.get(), new Imbuement(List.of(extra)))
                        .build();
                String suffix = multiplicity == 2 ? "_2" : "";
                consumer.accept(PrincipiaMagica.loc("imbuing/" + family.name() + "_" + primalName + suffix),
                        new ImbuingRecipe(family.input(), chain,
                                new ItemStackTemplate(family.result(), patch),
                                new ImbuingRecipe.Cost.PerItem(ka), IMBUING_TIME));
            }
        }
    }

    /**
     * The ores of the metals are crystallised into their kernels, see {@link OreKernelRecipeProvider}. The recipes here are the other seeds.
     */
    private void crystallisations(BiConsumer<Identifier, Recipe<?>> consumer) {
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
