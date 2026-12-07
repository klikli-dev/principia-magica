// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.loot;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.archaeology.relic.FindProfile;
import com.klikli_dev.principiamagica.content.archaeology.relic.FindProfiles;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicFindModifier;
import com.klikli_dev.principiamagica.content.archaeology.scriptoria.BuriedScriptoria;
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
 * Writes the relic find modifiers: one per vanilla archaeology table, each with the find profile of its site. The modifier files go to
 * {@code data/principiamagica/loot_modifiers}, and the list that activates them to {@code data/neoforge/loot_modifiers/global_loot_modifiers.json}.
 * <p>
 * To tune a site: change its profile in {@link FindProfiles}. To add a site: add its table with its profile to {@link #SITES}.
 */
public class PrincipiaMagicaGlobalLootModifierProvider extends GlobalLootModifierProvider {

    /**
     * An archaeology table that brushing draws from, with the find profile of its site.
     *
     * @param table   the id of the table.
     * @param profile the find profile of the site.
     */
    record Site(Identifier table, FindProfile profile) {
    }

    /**
     * The archaeology tables that brushing draws from: the vanilla desert wells and pyramids, the ocean ruins, and the trail ruins, and
     * the buried scriptoria of the mod.
     */
    static final List<Site> SITES = List.of(
            new Site(vanilla("archaeology/desert_well"), FindProfiles.DESERT),
            new Site(vanilla("archaeology/desert_pyramid"), FindProfiles.DESERT),
            new Site(vanilla("archaeology/ocean_ruin_cold"), FindProfiles.OCEAN),
            new Site(vanilla("archaeology/ocean_ruin_warm"), FindProfiles.OCEAN),
            new Site(vanilla("archaeology/trail_ruins_common"), FindProfiles.TRAIL),
            new Site(vanilla("archaeology/trail_ruins_rare"), FindProfiles.TRAIL),
            new Site(BuriedScriptoria.LOOT_TABLE.identifier(), FindProfiles.SCRIPTORIA)
    );

    private static final String GLOBAL_LIST_NAME = "global_loot_modifiers";

    private final PackOutput output;

    public PrincipiaMagicaGlobalLootModifierProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries, PrincipiaMagica.MODID);
        this.output = output;
    }

    @Override
    protected void start() {
        for (Site site : SITES) {
            LootItemCondition[] conditions = new LootItemCondition[]{LootTableIdCondition.builder(site.table()).build()};
            this.add(modifierName(site.table()), new RelicFindModifier(conditions, IGlobalLootModifier.DEFAULT_PRIORITY, site.profile()));
        }
    }

    /**
     * @return the id of a vanilla table, in the minecraft namespace.
     */
    static Identifier vanilla(String path) {
        return Identifier.fromNamespaceAndPath("minecraft", path);
    }

    /**
     * Writes the modifiers, then the list that makes NeoForge load them.
     */
    @Override
    protected CompletableFuture<?> run(CachedOutput cache, HolderLookup.Provider registries) {
        CompletableFuture<?> modifiers = super.run(cache, registries);

        List<Identifier> entries = new ArrayList<>();
        for (Site site : SITES) {
            entries.add(PrincipiaMagica.loc(modifierName(site.table())));
        }
        // The provider's own namespace: the modifiers are named after their tables, so they never clash with the vanilla tables.
        Path list = this.output.getOutputFolder(PackOutput.Target.DATA_PACK)
                .resolve("neoforge").resolve("loot_modifiers").resolve(GLOBAL_LIST_NAME + ".json");
        CompletableFuture<?> written = DataProvider.saveStable(cache, registries, GlobalList.CODEC, new GlobalList(false, entries), list);
        return CompletableFuture.allOf(modifiers, written);
    }

    /**
     * @return the file name of the modifier of the table: the table's path with the slash made an underscore.
     */
    static String modifierName(Identifier table) {
        return "relic_find_" + table.getPath().replace('/', '_');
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
