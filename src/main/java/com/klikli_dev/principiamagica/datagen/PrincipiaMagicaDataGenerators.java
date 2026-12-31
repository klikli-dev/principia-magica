// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen;

import com.klikli_dev.modonomicon.api.datagen.LanguageProviderCache;
import com.klikli_dev.modonomicon.api.datagen.NeoBookProvider;
import com.klikli_dev.modonomicon.api.datagen.NeoResearchProvider;
import com.klikli_dev.modonomicon.api.datagen.research.ResearchCache;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.datagen.PrincipiaMagicaDataGenerators;
import com.klikli_dev.principiamagica.datagen.advancement.PrincipiaMagicaAdvancementSubProvider;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaBookProvider;
import com.klikli_dev.principiamagica.datagen.datamap.PrincipiaMagicaDataMapProvider;
import com.klikli_dev.principiamagica.datagen.seshta.PrincipiaSeshta;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.klikli_dev.principiamagica.datagen.lang.ENUSProvider;
import com.klikli_dev.principiamagica.datagen.loot.PrincipiaMagicaGlobalLootModifierProvider;
import com.klikli_dev.principiamagica.datagen.loot.PrincipiaMagicaBlockLootSubProvider;
import com.klikli_dev.principiamagica.datagen.model.ArchiveInscriptionModelProvider;
import com.klikli_dev.principiamagica.datagen.model.PrincipiaEquipmentAssetProvider;
import com.klikli_dev.principiamagica.datagen.model.PrincipiaMagicaModelProvider;
import com.klikli_dev.principiamagica.datagen.particle.PrincipiaMagicaParticleDescriptionProvider;
import com.klikli_dev.principiamagica.datagen.research.PrincipiaResearch;
import com.klikli_dev.principiamagica.datagen.recipe.CookingRecipeProvider;
import com.klikli_dev.principiamagica.datagen.recipe.MeridianRecipeProvider;
import com.klikli_dev.principiamagica.datagen.recipe.ShapedRecipeProvider;
import com.klikli_dev.principiamagica.datagen.recipe.ShapelessRecipeProvider;
import com.klikli_dev.principiamagica.datagen.recipe.StonecutterRecipeProvider;
import com.klikli_dev.principiamagica.datagen.recipe.OreKernelRecipeProvider;
import com.klikli_dev.principiamagica.datagen.recipe.PrincipleRecipeProvider;
import com.klikli_dev.principiamagica.datagen.sound.PrincipiaMagicaSoundDefinitionsProvider;
import com.klikli_dev.principiamagica.datagen.tag.PrincipiaMagicaBlockTagsProvider;
import com.klikli_dev.principiamagica.datagen.tag.PrincipiaMagicaEntityTypeTagsProvider;
import com.klikli_dev.principiamagica.datagen.tag.PrincipiaMagicaItemTagsProvider;
import com.klikli_dev.principiamagica.datagen.tag.PrincipiaMagicaStructureTagsProvider;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.advancements.AdvancementProvider;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.neoforge.common.data.DatapackBuiltinEntriesProvider;
import net.neoforged.neoforge.data.event.GatherDataEvent;

import java.util.List;
import java.util.Set;

public class PrincipiaMagicaDataGenerators {

    public static void onGatherData(GatherDataEvent.Client event) {
        DataGenerator generator = event.getGenerator();

        generator.addProvider(true, new PrincipiaMagicaBlockTagsProvider(generator.getPackOutput(), event.getLookupProvider()));
        generator.addProvider(true, new PrincipiaMagicaItemTagsProvider(generator.getPackOutput(), event.getLookupProvider()));
        generator.addProvider(true, new PrincipiaMagicaStructureTagsProvider(generator.getPackOutput(), event.getLookupProvider()));
        generator.addProvider(true, new PrincipiaMagicaEntityTypeTagsProvider(generator.getPackOutput(), event.getLookupProvider()));
        generator.addProvider(true, new LootTableProvider(generator.getPackOutput(), Set.of(), List.of(
                new LootTableProvider.SubProviderEntry(PrincipiaMagicaBlockLootSubProvider::new, LootContextParamSets.BLOCK)
        ), event.getLookupProvider()));
        generator.addProvider(true, new PrincipiaMagicaSoundDefinitionsProvider(generator.getPackOutput()));
        generator.addProvider(true, new PrincipiaMagicaParticleDescriptionProvider(generator.getPackOutput()));
        var langCache = new LanguageProviderCache("en_us");
        var researchCache = new ResearchCache();

        generator.addProvider(true, NeoBookProvider.of(event, langCache, researchCache,
                new PrincipiaBookProvider()
        ));
        generator.addProvider(true, NeoResearchProvider.of(event, langCache, researchCache,
                new PrincipiaResearch()
        ));

        //Important: the lang provider needs to be added after the book provider to process the texts added by the book provider
        generator.addProvider(true, new ENUSProvider(generator.getPackOutput(), langCache));
        generator.addProvider(true, new PrincipiaMagicaModelProvider(generator.getPackOutput()));
        generator.addProvider(true, new ArchiveInscriptionModelProvider(generator.getPackOutput()));
        generator.addProvider(true, new PrincipiaEquipmentAssetProvider(generator.getPackOutput()));
        generator.addProvider(true, new ShapedRecipeProvider(generator.getPackOutput(), event.getLookupProvider()));
        generator.addProvider(true, new ShapelessRecipeProvider(generator.getPackOutput(), event.getLookupProvider()));
        generator.addProvider(true, new CookingRecipeProvider(generator.getPackOutput(), event.getLookupProvider()));
        generator.addProvider(true, new StonecutterRecipeProvider(generator.getPackOutput(), event.getLookupProvider()));
        generator.addProvider(true, new PrincipleRecipeProvider(generator.getPackOutput(), event.getLookupProvider()));
        generator.addProvider(true, new MeridianRecipeProvider(generator.getPackOutput(), event.getLookupProvider()));
        generator.addProvider(true, new OreKernelRecipeProvider(generator.getPackOutput(), event.getLookupProvider()));
        generator.addProvider(true, new PrincipiaMagicaDataMapProvider(generator.getPackOutput(), event.getLookupProvider()));
        generator.addProvider(true, new PrincipiaMagicaGlobalLootModifierProvider(generator.getPackOutput(), event.getLookupProvider()));
        generator.addProvider(true, new DatapackBuiltinEntriesProvider(generator.getPackOutput(), event.getLookupProvider(),
                new RegistrySetBuilder()
                        .add(PrincipiaMagicaRegistries.Keys.SESHTA, PrincipiaSeshta::bootstrap),
                Set.of(PrincipiaMagica.MODID)));
        generator.addProvider(true, new AdvancementProvider(generator.getPackOutput(), event.getLookupProvider(), List.of(
                new PrincipiaMagicaAdvancementSubProvider()
        )));
    }
}
