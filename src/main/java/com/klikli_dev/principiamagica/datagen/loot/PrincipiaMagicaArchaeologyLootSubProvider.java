// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.loot;

import com.klikli_dev.principiamagica.content.archaeology.scriptoria.BuriedScriptoria;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.data.loot.LootTableSubProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

import java.util.function.BiConsumer;

/**
 * The archaeology tables of the mod. A brushed block gives one of the finds of its table, and the find profile of the table, see
 * {@code FindProfiles}, decides whether a relic takes that place.
 * <p>
 * The Buried Scriptoria table gives sherds, clay, paper and the T1 materials of the scribe: natron, pitch, brass nuggets and quickened clay.
 */
public class PrincipiaMagicaArchaeologyLootSubProvider implements LootTableSubProvider {

    @Override
    public void generate(BiConsumer<ResourceKey<LootTable>, LootTable.Builder> output) {
        output.accept(BuriedScriptoria.LOOT_TABLE, LootTable.lootTable()
                .setParamSet(LootContextParamSets.ARCHAEOLOGY)
                .withPool(LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1.0F))
                        // Sherds: the scribe's jars, most of the finds.
                        .add(LootItem.lootTableItem(Items.ARCHER_POTTERY_SHERD).setWeight(2))
                        .add(LootItem.lootTableItem(Items.PRIZE_POTTERY_SHERD).setWeight(2))
                        .add(LootItem.lootTableItem(Items.ARMS_UP_POTTERY_SHERD).setWeight(2))
                        .add(LootItem.lootTableItem(Items.SKULL_POTTERY_SHERD).setWeight(1))
                        // Clay and paper: the tablets and the scribe's room.
                        .add(LootItem.lootTableItem(Items.CLAY_BALL).setWeight(4))
                        .add(LootItem.lootTableItem(Items.PAPER).setWeight(4))
                        // Mod T1 materials.
                        .add(LootItem.lootTableItem(ItemRegistry.NATRON.get()).setWeight(2))
                        .add(LootItem.lootTableItem(ItemRegistry.PITCH.get()).setWeight(2))
                        .add(LootItem.lootTableItem(ItemRegistry.BRASS_NUGGET.get()).setWeight(2))
                        .add(LootItem.lootTableItem(ItemRegistry.QUICKENED_CLAY.get()).setWeight(1))
                ));
    }
}
