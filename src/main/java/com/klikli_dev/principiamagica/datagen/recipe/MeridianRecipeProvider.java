// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.meridian.recipe.MeridianRecipe;
import com.klikli_dev.principiamagica.content.meridian.recipe.MeridianStep;
import com.klikli_dev.principiamagica.content.meridian.recipe.SkyRequirement;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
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
 * Datagen provider for T2/T3 Meridian Dais optical ritual recipes.
 */
public class MeridianRecipeProvider implements DataProvider {

    private final PackOutput.PathProvider pathProvider;
    private final CompletableFuture<HolderLookup.Provider> lookupProvider;
    private RegistryOps<JsonElement> registryOps;

    public MeridianRecipeProvider(PackOutput packOutput, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        this.pathProvider = packOutput.createPathProvider(PackOutput.Target.DATA_PACK, "recipe");
        this.lookupProvider = lookupProvider;
    }

    @Override
    public String getName() {
        return "Meridian Recipes/" + PrincipiaMagica.MODID;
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
        // 1. Sunfire Lamp (SOLAR_ONLY — unlocks PRINCIPIA-66 via Exalted Faience + Ash imbuement patch!)
        DataComponentPatch sunfirePatch = DataComponentPatch.builder()
                .set(DataComponentRegistry.IMBUEMENT.get(), new Imbuement(List.of(
                        link(PrincipleRegistry.FAIENCE, 1),
                        link(PrincipleRegistry.ASH, 1))))
                .build();
        consumer.accept(PrincipiaMagica.loc("meridian/sunfire_lamp"), new MeridianRecipe(
                Ingredient.of(ItemRegistry.GLAZED_LAMP.get()),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.GLAZE, 1), link(PrincipleRegistry.ASH, 1)),
                                150, List.of(Ingredient.of(Items.GOLD_INGOT), Ingredient.of(ItemRegistry.PITCH_CAKE.get())), 0.50F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.SHARD, 1), link(PrincipleRegistry.GLEAM, 1)),
                                150, List.of(Ingredient.of(Items.GLOWSTONE_DUST)), 0.50F)
                ),
                SkyRequirement.SOLAR_ONLY, 4, 120,
                Optional.empty(), Optional.of(sunfirePatch)));

        // 2. Moonveil Lamp (LUNAR_ONLY — dark lunar counterpart to the Sunfire Lamp)
        consumer.accept(PrincipiaMagica.loc("meridian/moonveil_lamp"), new MeridianRecipe(
                Ingredient.of(ItemRegistry.CLAY_LAMP.get()),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.KOHL, 1), link(PrincipleRegistry.GLEAM, 1)),
                                150, List.of(Ingredient.of(Items.LAPIS_LAZULI), Ingredient.of(Items.AMETHYST_SHARD)), 0.35F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.BITUMEN, 1)),
                                100, List.of(Ingredient.of(Items.COAL)), 0.35F)
                ),
                SkyRequirement.LUNAR_ONLY, 4, 120,
                Optional.of(new ItemStackTemplate(ItemRegistry.MOONVEIL_LAMP.get(), 1)), Optional.empty()));

        // 3. Splitter / Combiner Prism (ANY — dual-sky shared recipe)
        consumer.accept(PrincipiaMagica.loc("meridian/splitter_prism"), new MeridianRecipe(
                Ingredient.of(ItemRegistry.RELAY_MIRROR.get()),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.GLAZE, 1)),
                                100, List.of(Ingredient.of(Items.GLASS), Ingredient.of(ItemRegistry.BRASS_INGOT.get())), 0.35F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.SHARD, 1)),
                                100, List.of(Ingredient.of(Items.QUARTZ)), 0.35F)
                ),
                SkyRequirement.ANY, 2, 100,
                Optional.of(new ItemStackTemplate(ItemRegistry.SPLITTER_PRISM.get(), 1)), Optional.empty()));

        // 4. Alabaster Obelisk pair (ANY)
        this.pairObelisk(consumer, "alabaster_obelisk",
                Chain.of(link(PrincipleRegistry.SILT, 1), link(PrincipleRegistry.GLEAM, 1)),
                100, List.of(Ingredient.of(Items.QUARTZ), Ingredient.of(ItemRegistry.NATRON.get())),
                ItemRegistry.ALABASTER_OBELISK.get());

        // 5. Brass Obelisk pair (ANY)
        this.pairObelisk(consumer, "brass_obelisk",
                Chain.of(link(PrincipleRegistry.GLEAM, 1), link(PrincipleRegistry.LOAM, 1), link(PrincipleRegistry.ASH, 1)),
                120, List.of(Ingredient.of(ItemRegistry.BRASS_INGOT.get()), Ingredient.of(Items.COPPER_INGOT)),
                ItemRegistry.BRASS_OBELISK.get());

        // 6. Lapis Obelisk pair (ANY)
        this.pairObelisk(consumer, "lapis_obelisk",
                Chain.of(link(PrincipleRegistry.GLAZE, 1), link(PrincipleRegistry.SILT, 1)),
                120, List.of(Ingredient.of(Items.LAPIS_LAZULI), Ingredient.of(ItemRegistry.BRASS_INGOT.get())),
                ItemRegistry.LAPIS_OBELISK.get());

        // 7. Awakened Sandals (ANY — in-place centerpiecePatch upgrade)
        DataComponentPatch awakenedSandals = DataComponentPatch.builder()
                .set(DataComponentRegistry.IMBUEMENT.get(), new Imbuement(List.of(
                        link(PrincipleRegistry.SAP, 2),
                        link(PrincipleRegistry.GLEAM, 2))))
                .build();
        consumer.accept(PrincipiaMagica.loc("meridian/awakened_sandals"), new MeridianRecipe(
                Ingredient.of(ItemRegistry.SANDALS.get()),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.MYRRH, 1)),
                                150, List.of(Ingredient.of(Items.FEATHER), Ingredient.of(Items.GOLD_INGOT)), 0.35F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.UNGUENT, 1)),
                                150, List.of(Ingredient.of(ItemRegistry.BRASS_INGOT.get())), 0.35F)
                ),
                SkyRequirement.ANY, 3, 100,
                Optional.empty(), Optional.of(awakenedSandals)));
    }

    private void pairObelisk(BiConsumer<Identifier, Recipe<?>> consumer, String name, Chain chain, int ka,
                             List<Ingredient> items, Item obelisk) {
        consumer.accept(PrincipiaMagica.loc("meridian/" + name), new MeridianRecipe(
                Ingredient.of(Items.SANDSTONE),
                List.of(new MeridianStep(chain, ka, items, 0.35F)),
                SkyRequirement.ANY, 1, 80,
                Optional.of(new ItemStackTemplate(obelisk, 6)), Optional.empty()));
    }

    private static Link link(Holder<Principle> principle, int multiplicity) {
        return new Link(principle, multiplicity);
    }
}
