// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.loot;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.archaeology.relic.FindProfile;
import com.klikli_dev.principiamagica.content.archaeology.relic.FindProfiles;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicFindModifier;
import com.klikli_dev.principiamagica.content.archaeology.scriptoria.BuriedScriptoria;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.data.GlobalLootModifierProvider;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootTableIdCondition;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Writes the relic find modifiers: one per archaeology table, each with the find profile of its site. They go to
 * {@code data/principiamagica/loot_modifiers}, where NeoForge loads every modifier file of every namespace, so no list is needed to activate them.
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

    public PrincipiaMagicaGlobalLootModifierProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries, PrincipiaMagica.MODID);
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
     * @return the file name of the modifier of the table: the table's path with the slash made an underscore.
     */
    static String modifierName(Identifier table) {
        return "relic_find_" + table.getPath().replace('/', '_');
    }
}
