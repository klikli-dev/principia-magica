// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.loot;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.archaeology.relic.FindProfiles;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicFindModifier;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.data.GlobalLootModifierProvider;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootTableIdCondition;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Writes the relic find modifiers: one per vanilla archaeology table, so each table can get its own profile later. The modifier files go to
 * {@code data/principiamagica/loot_modifiers}, and the list that activates them to {@code data/neoforge/loot_modifiers/global_loot_modifiers.json}.
 * <p>
 * To add a location pool: add its table ids to {@link #TABLES} with a profile, or give a table another profile id, see {@link FindProfiles}.
 */
public class PrincipiaMagicaGlobalLootModifierProvider extends GlobalLootModifierProvider {

    /**
     * The vanilla archaeology tables that brushing draws from: the desert wells and pyramids, the ocean ruins, and the trail ruins.
     */
    static final List<String> TABLES = List.of(
            "archaeology/desert_well",
            "archaeology/desert_pyramid",
            "archaeology/ocean_ruin_cold",
            "archaeology/ocean_ruin_warm",
            "archaeology/trail_ruins_common",
            "archaeology/trail_ruins_rare"
    );

    private static final String GLOBAL_LIST_NAME = "global_loot_modifiers";

    private final PackOutput output;

    public PrincipiaMagicaGlobalLootModifierProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries, PrincipiaMagica.MODID);
        this.output = output;
    }

    @Override
    protected void start() {
        for (String table : TABLES) {
            Identifier tableId = Identifier.fromNamespaceAndPath("minecraft", table);
            LootItemCondition[] conditions = new LootItemCondition[]{LootTableIdCondition.builder(tableId).build()};
            this.add(modifierName(table), new RelicFindModifier(conditions, IGlobalLootModifier.DEFAULT_PRIORITY, FindProfiles.DEFAULT_ID));
        }
    }

    /**
     * Writes the modifiers, then the list that makes NeoForge load them.
     */
    @Override
    protected CompletableFuture<?> run(CachedOutput cache, HolderLookup.Provider registries) {
        CompletableFuture<?> modifiers = super.run(cache, registries);

        List<Identifier> entries = new ArrayList<>();
        for (String table : TABLES) {
            entries.add(PrincipiaMagica.loc(modifierName(table)));
        }
        Path list = this.output.getOutputFolder(PackOutput.Target.DATA_PACK)
                .resolve("neoforge").resolve("loot_modifiers").resolve(GLOBAL_LIST_NAME + ".json");
        CompletableFuture<?> written = DataProvider.saveStable(cache, registries, GlobalList.CODEC, new GlobalList(false, entries), list);
        return CompletableFuture.allOf(modifiers, written);
    }

    /**
     * @return the file name of the modifier of the table: the table's path with the slash made an underscore.
     */
    static String modifierName(String table) {
        return "relic_find_" + table.replace('/', '_');
    }

    /**
     * The contents of {@code neoforge:loot_modifiers/global_loot_modifiers.json}, the list of active modifiers.
     *
     * @param replace whether the list replaces the lists of other mods.
     * @param entries the modifiers to activate.
     */
    record GlobalList(boolean replace, List<Identifier> entries) {

        static final Codec<GlobalList> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.BOOL.optionalFieldOf("replace", false).forGetter(GlobalList::replace),
                Identifier.CODEC.listOf().fieldOf("entries").forGetter(GlobalList::entries)
        ).apply(instance, GlobalList::new));
    }
}
