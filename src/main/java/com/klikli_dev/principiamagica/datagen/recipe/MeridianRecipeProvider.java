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
 * Datagen provider for T2/T3 Meridian Dais optical ritual recipes, including T2 Khemia vessel progression bridges,
 * T2→T3 Electrum Sanctuary bridges, and T3 Great Work / stack-capable rites.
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
        // --- Early Meridian Dais recipes (T1 Primal/Compound chains) ---

        // 1. Sunfire Lamp (SOLAR_ONLY — bright solar counterpart to the Moonveil Lamp)
        consumer.accept(PrincipiaMagica.loc("meridian/sunfire_lamp"), new MeridianRecipe(
                Ingredient.of(ItemRegistry.CLAY_LAMP.get()),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.GLAZE, 1), link(PrincipleRegistry.ASH, 1)),
                                150, List.of(Ingredient.of(Items.GOLD_INGOT), Ingredient.of(ItemRegistry.PITCH_CAKE.get())), 0.50F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.SHARD, 1), link(PrincipleRegistry.GLEAM, 1)),
                                150, List.of(Ingredient.of(Items.GLOWSTONE_DUST)), 0.50F)
                ),
                SkyRequirement.SOLAR_ONLY, 4, 120,
                Optional.of(new ItemStackTemplate(ItemRegistry.SUNFIRE_LAMP.get(), 1)), Optional.empty()));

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

        // --- T2 Khemia progression bridge recipes (forged on early Meridian Dais) ---

        consumer.accept(PrincipiaMagica.loc("meridian/lustral_basin"), new MeridianRecipe(
                Ingredient.of(ItemRegistry.WABET_BASIN.get()),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.GLAZE, 1), link(PrincipleRegistry.GLEAM, 1)),
                                120, List.of(Ingredient.of(Items.QUARTZ), Ingredient.of(ItemRegistry.BRASS_INGOT.get())), 0.35F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.SILT, 1), link(PrincipleRegistry.GLEAM, 1)),
                                100, List.of(Ingredient.of(Items.GOLD_INGOT)), 0.35F)
                ),
                SkyRequirement.ANY, 2, 100,
                Optional.of(new ItemStackTemplate(ItemRegistry.LUSTRAL_BASIN.get(), 1)), Optional.empty()));

        consumer.accept(PrincipiaMagica.loc("meridian/abzu_basin"), new MeridianRecipe(
                Ingredient.of(ItemRegistry.WABET_BASIN.get()),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.KOHL, 1), link(PrincipleRegistry.ASH, 1)),
                                120, List.of(Ingredient.of(Items.LAPIS_LAZULI), Ingredient.of(ItemRegistry.BRASS_INGOT.get())), 0.35F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.SAP, 1), link(PrincipleRegistry.ASH, 1)),
                                100, List.of(Ingredient.of(Items.OBSIDIAN)), 0.35F)
                ),
                SkyRequirement.ANY, 2, 100,
                Optional.of(new ItemStackTemplate(ItemRegistry.ABZU_BASIN.get(), 1)), Optional.empty()));

        consumer.accept(PrincipiaMagica.loc("meridian/fermenting_vat"), new MeridianRecipe(
                Ingredient.of(ItemRegistry.STEEPING_JAR.get()),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.BITUMEN, 1)),
                                100, List.of(Ingredient.of(ItemRegistry.PITCH_CAKE.get()), Ingredient.of(ItemRegistry.BRASS_INGOT.get())), 0.35F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.UNGUENT, 1)),
                                100, List.of(Ingredient.of(Items.COPPER_INGOT)), 0.35F)
                ),
                SkyRequirement.ANY, 3, 100,
                Optional.of(new ItemStackTemplate(ItemRegistry.FERMENTING_VAT.get(), 1)), Optional.empty()));

        consumer.accept(PrincipiaMagica.loc("meridian/alabaster_amphora"), new MeridianRecipe(
                Ingredient.of(ItemRegistry.STORAGE_JAR.get()),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.SILT, 1), link(PrincipleRegistry.GLEAM, 1)),
                                100, List.of(Ingredient.of(Items.QUARTZ), Ingredient.of(ItemRegistry.NATRON.get())), 0.35F)
                ),
                SkyRequirement.ANY, 1, 80,
                Optional.of(new ItemStackTemplate(ItemRegistry.ALABASTER_AMPHORA.get(), 1)), Optional.empty()));

        consumer.accept(PrincipiaMagica.loc("meridian/alabaster_lotus_vase"), new MeridianRecipe(
                Ingredient.of(ItemRegistry.LOTUS_VASE.get()),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.SILT, 1), link(PrincipleRegistry.GLEAM, 1)),
                                100, List.of(Ingredient.of(Items.QUARTZ), Ingredient.of(ItemRegistry.BRASS_INGOT.get())), 0.35F)
                ),
                SkyRequirement.ANY, 1, 80,
                Optional.of(new ItemStackTemplate(ItemRegistry.ALABASTER_LOTUS_VASE.get(), 1)), Optional.empty()));

        consumer.accept(PrincipiaMagica.loc("meridian/alabaster_papyrus_vase"), new MeridianRecipe(
                Ingredient.of(ItemRegistry.PAPYRUS_VASE.get()),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.SAP, 1), link(PrincipleRegistry.ASH, 1)),
                                100, List.of(Ingredient.of(Items.QUARTZ), Ingredient.of(ItemRegistry.BRASS_INGOT.get())), 0.35F)
                ),
                SkyRequirement.ANY, 1, 80,
                Optional.of(new ItemStackTemplate(ItemRegistry.ALABASTER_PAPYRUS_VASE.get(), 1)), Optional.empty()));

        // --- T2 → T3 bridge recipes (Exalted chains, early Dais) ---

        consumer.accept(PrincipiaMagica.loc("meridian/electrum_ingot"), new MeridianRecipe(
                Ingredient.of(Items.GOLD_INGOT),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.ALABASTER, 1)),
                                150, List.of(Ingredient.of(Items.COPPER_INGOT), Ingredient.of(Items.QUARTZ)), 0.35F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.MARROW, 1)),
                                150, List.of(Ingredient.of(ItemRegistry.BRASS_INGOT.get())), 0.35F)
                ),
                SkyRequirement.ANY, 3, 100,
                Optional.of(new ItemStackTemplate(ItemRegistry.ELECTRUM_INGOT.get(), 2)), Optional.empty()));

        consumer.accept(PrincipiaMagica.loc("meridian/electrum_aperture"), new MeridianRecipe(
                Ingredient.of(ItemRegistry.BRASS_BLOCK.get()),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.FAIENCE, 1)),
                                200, List.of(Ingredient.of(ItemRegistry.ELECTRUM_INGOT.get()), Ingredient.of(Items.AMETHYST_SHARD)), 0.45F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.KYPHI, 1)),
                                200, List.of(Ingredient.of(Items.GOLD_INGOT)), 0.45F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.SINEW, 1)),
                                200, List.of(Ingredient.of(ItemRegistry.ELECTRUM_INGOT.get())), 0.45F)
                ),
                SkyRequirement.ANY, 5, 120,
                Optional.of(new ItemStackTemplate(ItemRegistry.ELECTRUM_APERTURE.get(), 1)), Optional.empty()));

        consumer.accept(PrincipiaMagica.loc("meridian/electrum_obelisk"), new MeridianRecipe(
                Ingredient.of(ItemRegistry.ALABASTER_OBELISK.get()),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.STELE, 1)),
                                150, List.of(Ingredient.of(ItemRegistry.ELECTRUM_INGOT.get())), 0.40F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.ALABASTER, 1)),
                                150, List.of(Ingredient.of(Items.QUARTZ)), 0.40F)
                ),
                SkyRequirement.ANY, 3, 100,
                Optional.of(new ItemStackTemplate(ItemRegistry.ELECTRUM_OBELISK.get(), 6)), Optional.empty()));

        consumer.accept(PrincipiaMagica.loc("meridian/electrum_relay_mirror"), new MeridianRecipe(
                Ingredient.of(ItemRegistry.RELAY_MIRROR.get()),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.FAIENCE, 1)),
                                150, List.of(Ingredient.of(ItemRegistry.ELECTRUM_INGOT.get()), Ingredient.of(Items.GLASS)), 0.40F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.ALABASTER, 1)),
                                150, List.of(Ingredient.of(Items.QUARTZ)), 0.40F)
                ),
                SkyRequirement.ANY, 2, 100,
                Optional.of(new ItemStackTemplate(ItemRegistry.ELECTRUM_RELAY_MIRROR.get(), 1)), Optional.empty()));

        consumer.accept(PrincipiaMagica.loc("meridian/electrum_libation_prism"), new MeridianRecipe(
                Ingredient.of(ItemRegistry.LIBATION_PRISM.get()),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.FAIENCE, 1)),
                                180, List.of(Ingredient.of(ItemRegistry.ELECTRUM_INGOT.get()), Ingredient.of(Items.AMETHYST_SHARD)), 0.40F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.MARROW, 1)),
                                180, List.of(Ingredient.of(Items.LAPIS_LAZULI)), 0.40F)
                ),
                SkyRequirement.ANY, 3, 100,
                Optional.of(new ItemStackTemplate(ItemRegistry.ELECTRUM_LIBATION_PRISM.get(), 1)), Optional.empty()));

        // --- T3 Great Work rites (Electrum Aperture required) ---

        consumer.accept(PrincipiaMagica.loc("meridian/electrum_nib"), new MeridianRecipe(
                Ingredient.of(ItemRegistry.ELECTRUM_INGOT.get()),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.FAIENCE, 1)),
                                150, List.of(Ingredient.of(Items.AMETHYST_SHARD)), 0.40F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.KYPHI, 1)),
                                150, List.of(Ingredient.of(Items.GOLD_NUGGET)), 0.40F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.BRINE, 1)),
                                150, List.of(Ingredient.of(Items.LAPIS_LAZULI)), 0.40F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.VEIL, 1)),
                                150, List.of(Ingredient.of(Items.QUARTZ)), 0.40F)
                ),
                SkyRequirement.SOLAR_AND_LUNAR, 6, 120,
                Optional.of(new ItemStackTemplate(ItemRegistry.ELECTRUM_NIB.get(), 1)), Optional.empty(),
                1, false, Optional.empty(), true, 1));

        consumer.accept(PrincipiaMagica.loc("meridian/electrum_stylus"), new MeridianRecipe(
                Ingredient.of(ItemRegistry.COPPER_STYLUS.get()),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.STELE, 1)),
                                200, List.of(Ingredient.of(ItemRegistry.ELECTRUM_NIB.get())), 0.40F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.ALABASTER, 1)),
                                150, List.of(Ingredient.of(ItemRegistry.ELECTRUM_INGOT.get())), 0.40F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.MARROW, 1)),
                                150, List.of(Ingredient.of(Items.LAPIS_LAZULI)), 0.40F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.SINEW, 1)),
                                150, List.of(Ingredient.of(Items.AMETHYST_SHARD)), 0.40F)
                ),
                SkyRequirement.SOLAR_AND_LUNAR, 8, 120,
                Optional.of(new ItemStackTemplate(ItemRegistry.ELECTRUM_STYLUS.get(), 1)), Optional.empty(),
                1, false, Optional.empty(), true, 1));

        consumer.accept(PrincipiaMagica.loc("meridian/aegis_of_maat"), new MeridianRecipe(
                Ingredient.of(ItemRegistry.ELECTRUM_APERTURE.get()),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.ALABASTER, 1)),
                                200, List.of(Ingredient.of(Items.GOLD_INGOT)), 0.45F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.FAIENCE, 1)),
                                200, List.of(Ingredient.of(Items.LAPIS_LAZULI)), 0.45F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.KYPHI, 1)),
                                200, List.of(Ingredient.of(Items.GLOWSTONE_DUST)), 0.45F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.MARROW, 1)),
                                200, List.of(Ingredient.of(Items.AMETHYST_SHARD)), 0.45F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.VEIL, 1)),
                                200, List.of(Ingredient.of(Items.OBSIDIAN)), 0.45F)
                ),
                SkyRequirement.SOLAR_AND_LUNAR, 10, 140,
                Optional.of(new ItemStackTemplate(ItemRegistry.AEGIS_OF_MAAT.get(), 1)), Optional.empty(),
                1, false, Optional.empty(), true, 2));

        // --- Stack-capable Projection & Multiplication rites ---

        consumer.accept(PrincipiaMagica.loc("meridian/projection_iron_to_gold"), new MeridianRecipe(
                Ingredient.of(Items.IRON_INGOT),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.ALABASTER, 1)),
                                100, List.of(Ingredient.of(Items.GLOWSTONE_DUST)), 0.35F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.FAIENCE, 1)),
                                100, List.of(Ingredient.of(Items.QUARTZ)), 0.35F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.MARROW, 1)),
                                100, List.of(Ingredient.of(Items.COAL)), 0.35F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.BRINE, 1)),
                                100, List.of(Ingredient.of(Items.LAPIS_LAZULI)), 0.35F)
                ),
                SkyRequirement.SOLAR_AND_LUNAR, 6, 100,
                Optional.of(new ItemStackTemplate(Items.GOLD_INGOT, 1)), Optional.empty(),
                2, true, Optional.of(new ItemStackTemplate(Items.IRON_NUGGET, 1)), true, 1));

        consumer.accept(PrincipiaMagica.loc("meridian/projection_copper_to_electrum"), new MeridianRecipe(
                Ingredient.of(Items.COPPER_INGOT),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.KYPHI, 1)),
                                100, List.of(Ingredient.of(Items.GOLD_NUGGET)), 0.35F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.STELE, 1)),
                                100, List.of(Ingredient.of(Items.QUARTZ)), 0.35F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.SINEW, 1)),
                                100, List.of(Ingredient.of(Items.AMETHYST_SHARD)), 0.35F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.VEIL, 1)),
                                100, List.of(Ingredient.of(Items.LAPIS_LAZULI)), 0.35F)
                ),
                SkyRequirement.SOLAR_AND_LUNAR, 6, 100,
                Optional.of(new ItemStackTemplate(ItemRegistry.ELECTRUM_INGOT.get(), 1)), Optional.empty(),
                2, true, Optional.empty(), true, 1));

        consumer.accept(PrincipiaMagica.loc("meridian/multiplication_raw_iron"), new MeridianRecipe(
                Ingredient.of(Items.RAW_IRON),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.ALABASTER, 1)),
                                100, List.of(Ingredient.of(Items.QUARTZ)), 0.35F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.STELE, 1)),
                                100, List.of(Ingredient.of(ItemRegistry.NATRON.get())), 0.35F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.MARROW, 1)),
                                100, List.of(Ingredient.of(Items.COAL)), 0.35F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.BRINE, 1)),
                                100, List.of(Ingredient.of(Items.FLINT)), 0.35F)
                ),
                SkyRequirement.ANY, 5, 100,
                Optional.of(new ItemStackTemplate(Items.RAW_IRON, 2)), Optional.empty(),
                1, true, Optional.of(new ItemStackTemplate(Items.IRON_NUGGET, 1)), true, 1));

        // --- Casting Stylus Tier 3 Parts & Tier 2 Lenses (PRINCIPIA-97) ---

        consumer.accept(PrincipiaMagica.loc("meridian/alabaster_shaft"), new MeridianRecipe(
                Ingredient.of(ItemRegistry.SUN_INLAID_BRASS_SHAFT.get(), ItemRegistry.MOON_INLAID_BRASS_SHAFT.get()),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.SILT, 1), link(PrincipleRegistry.GLEAM, 1)),
                                150, List.of(Ingredient.of(Items.QUARTZ), Ingredient.of(Items.GOLD_INGOT)), 0.35F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.KOHL, 1)),
                                150, List.of(Ingredient.of(Items.GLOWSTONE_DUST)), 0.35F)
                ),
                SkyRequirement.SOLAR_AND_LUNAR, 3, 100,
                Optional.of(new ItemStackTemplate(ItemRegistry.ALABASTER_SHAFT.get(), 1)), Optional.empty()));

        consumer.accept(PrincipiaMagica.loc("meridian/lapis_collet"), new MeridianRecipe(
                Ingredient.of(ItemRegistry.GLAZED_COLLET.get()),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.GLAZE, 1), link(PrincipleRegistry.SILT, 1)),
                                150, List.of(Ingredient.of(Items.LAPIS_LAZULI), Ingredient.of(ItemRegistry.BRASS_INGOT.get())), 0.35F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.GLEAM, 1)),
                                150, List.of(Ingredient.of(Items.AMETHYST_SHARD)), 0.35F)
                ),
                SkyRequirement.ANY, 3, 100,
                Optional.of(new ItemStackTemplate(ItemRegistry.LAPIS_COLLET.get(), 1)), Optional.empty()));

        consumer.accept(PrincipiaMagica.loc("meridian/gilded_grip"), new MeridianRecipe(
                Ingredient.of(ItemRegistry.QUICKENED_GRIP.get()),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.MYRRH, 1), link(PrincipleRegistry.GLEAM, 1)),
                                150, List.of(Ingredient.of(Items.GOLD_INGOT), Ingredient.of(ItemRegistry.BRASS_INGOT.get())), 0.35F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.UNGUENT, 1)),
                                150, List.of(Ingredient.of(Items.HONEYCOMB)), 0.35F)
                ),
                SkyRequirement.ANY, 3, 100,
                Optional.of(new ItemStackTemplate(ItemRegistry.GILDED_GRIP.get(), 1)), Optional.empty()));

        consumer.accept(PrincipiaMagica.loc("meridian/travel_anchor"), new MeridianRecipe(
                Ingredient.of(ItemRegistry.ALABASTER_OBELISK.get()),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.ALABASTER, 1), link(PrincipleRegistry.GLEAM, 1)),
                                150, List.of(Ingredient.of(Items.LAPIS_LAZULI), Ingredient.of(ItemRegistry.BRASS_INGOT.get())), 0.40F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.KOHL, 1), link(PrincipleRegistry.GLAZE, 1)),
                                120, List.of(Ingredient.of(Items.LAPIS_LAZULI), Ingredient.of(ItemRegistry.BRASS_INGOT.get())), 0.35F)
                ),
                SkyRequirement.ANY, 3, 100,
                Optional.of(new ItemStackTemplate(ItemRegistry.TRAVEL_ANCHOR.get(), 1)), Optional.empty()));

        consumer.accept(PrincipiaMagica.loc("meridian/lens_of_passage"), new MeridianRecipe(
                Ingredient.of(ItemRegistry.BLANK_LENS.get()),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.GLAZE, 1)),
                                150, List.of(Ingredient.of(Items.ENDER_PEARL)), 0.40F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.KOHL, 1)),
                                150, List.of(Ingredient.of(Items.LAPIS_LAZULI)), 0.40F)
                ),
                SkyRequirement.SOLAR_AND_LUNAR, 4, 100,
                Optional.of(new ItemStackTemplate(ItemRegistry.LENS_OF_PASSAGE.get(), 1)), Optional.empty()));

        consumer.accept(PrincipiaMagica.loc("meridian/lens_of_warding"), new MeridianRecipe(
                Ingredient.of(ItemRegistry.BLANK_LENS.get()),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.SHARD, 1), link(PrincipleRegistry.SILT, 1)),
                                150, List.of(Ingredient.of(Items.OBSIDIAN), Ingredient.of(ItemRegistry.BRASS_INGOT.get())), 0.35F)
                ),
                SkyRequirement.ANY, 3, 100,
                Optional.of(new ItemStackTemplate(ItemRegistry.LENS_OF_WARDING.get(), 1)), Optional.empty()));

        consumer.accept(PrincipiaMagica.loc("meridian/lens_of_mending"), new MeridianRecipe(
                Ingredient.of(ItemRegistry.BLANK_LENS.get()),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.MYRRH, 1), link(PrincipleRegistry.UNGUENT, 1)),
                                150, List.of(Ingredient.of(Items.HONEYCOMB), Ingredient.of(Items.GOLD_INGOT)), 0.35F)
                ),
                SkyRequirement.ANY, 3, 100,
                Optional.of(new ItemStackTemplate(ItemRegistry.LENS_OF_MENDING.get(), 1)), Optional.empty()));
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
