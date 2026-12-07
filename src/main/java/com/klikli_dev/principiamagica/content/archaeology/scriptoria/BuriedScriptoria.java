// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.scriptoria;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The Buried Scriptoria: a collapsed scribes' room under the sand of the arid biomes, with a weathered pillar on the surface above it.
 * <p>
 * The room is a single template, {@code data/principiamagica/structure/buried_scriptoria.nbt}, 7x5x7 and mostly buried. The roof of sand
 * and gravel is the dig-in point: the processor list turns a few of its blocks into suspicious blocks, which give the archaeology loot
 * table {@link #LOOT_TABLE}. The worldgen entries are written by datagen, see {@code BuriedScriptoriaWorldgen}.
 */
public final class BuriedScriptoria {

    /**
     * The template, as the id of the structure file in {@code data/principiamagica/structure}.
     */
    public static final String TEMPLATE = "principiamagica:buried_scriptoria";

    /**
     * The spacing and separation of the structure set, in chunks. Rare, but findable across the arid biomes.
     */
    public static final int SPACING = 48;
    public static final int SEPARATION = 16;

    /**
     * The salt of the structure set's random spread. Unique among the structure sets of the mod, so its placements stay apart from the others.
     */
    public static final int SALT = 1146309981;

    public static final ResourceKey<Structure> STRUCTURE = ResourceKey.create(Registries.STRUCTURE, PrincipiaMagica.loc("buried_scriptoria"));
    public static final ResourceKey<StructureSet> STRUCTURE_SET = ResourceKey.create(Registries.STRUCTURE_SET, PrincipiaMagica.loc("buried_scriptoria"));
    public static final ResourceKey<StructureTemplatePool> TEMPLATE_POOL = ResourceKey.create(Registries.TEMPLATE_POOL, PrincipiaMagica.loc("buried_scriptoria"));
    public static final ResourceKey<StructureProcessorList> PROCESSOR_LIST = ResourceKey.create(Registries.PROCESSOR_LIST, PrincipiaMagica.loc("buried_scriptoria"));

    /**
     * The archaeology table of the suspicious blocks of the scriptoria. The find profile is {@code FindProfiles.SCRIPTORIA}.
     */
    public static final ResourceKey<LootTable> LOOT_TABLE = ResourceKey.create(Registries.LOOT_TABLE, PrincipiaMagica.loc("archaeology/buried_scriptoria"));

    private BuriedScriptoria() {
    }
}
