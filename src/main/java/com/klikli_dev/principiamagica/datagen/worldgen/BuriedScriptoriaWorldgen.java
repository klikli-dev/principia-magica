// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.worldgen;

import com.klikli_dev.principiamagica.content.archaeology.scriptoria.BuriedScriptoria;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.data.worldgen.Pools;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.heightproviders.ConstantHeight;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.AlwaysTrueTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.CappedProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.PosAlwaysTrueTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.ProcessorRule;
import net.minecraft.world.level.levelgen.structure.templatesystem.RandomBlockMatchTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.RuleProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.minecraft.world.level.levelgen.structure.templatesystem.rule.blockentity.AppendLoot;

import java.util.List;

/**
 * The worldgen entries of the Buried Scriptoria, written to {@code src/generated/resources} by the data run. The entries are bootstrapped
 * in dependency order: the processor list, the template pool, the structure, and the structure set, each one only referencing the ones before.
 * <p>
 * The structure is a jigsaw with no children, so it places its one template. It starts 5 blocks below the surface, with the beard terrain
 * adaptation filling the ground under the room. The local y=4 layer is the surface, so the pillar marker of the template stands on the ground.
 * <p>
 * The biomes are the arid ones: desert, badlands and savanna. The structure is biome-gated, so the spacing only counts those chunks.
 */
public final class BuriedScriptoriaWorldgen {

    /**
     * The arid biomes the scriptoria is placed in: the desert, the badlands and the savanna.
     */
    static final List<ResourceKey<Biome>> BIOMES = List.of(
            Biomes.DESERT,
            Biomes.BADLANDS,
            Biomes.ERODED_BADLANDS,
            Biomes.WOODED_BADLANDS,
            Biomes.SAVANNA,
            Biomes.SAVANNA_PLATEAU,
            Biomes.WINDSWEPT_SAVANNA
    );

    /**
     * The start height of the jigsaw, relative to the first free block above the surface. The room's roof is one block under the surface.
     */
    static final int START_HEIGHT = -5;

    /**
     * The processors: a few sand and gravel blocks of the roof become suspicious, and each one gets the scriptoria loot table. The cap keeps
     * the dig-in points to a handful per room.
     */
    public static void bootstrapProcessorList(BootstrapContext<StructureProcessorList> context) {
        List<StructureProcessor> processors = List.of(
                new CappedProcessor(
                        new RuleProcessor(List.of(
                                new ProcessorRule(
                                        new RandomBlockMatchTest(Blocks.SAND, 0.12F),
                                        AlwaysTrueTest.INSTANCE,
                                        PosAlwaysTrueTest.INSTANCE,
                                        Blocks.SUSPICIOUS_SAND.defaultBlockState(),
                                        new AppendLoot(BuriedScriptoria.LOOT_TABLE)
                                ),
                                new ProcessorRule(
                                        new RandomBlockMatchTest(Blocks.GRAVEL, 0.12F),
                                        AlwaysTrueTest.INSTANCE,
                                        PosAlwaysTrueTest.INSTANCE,
                                        Blocks.SUSPICIOUS_GRAVEL.defaultBlockState(),
                                        new AppendLoot(BuriedScriptoria.LOOT_TABLE)
                                )
                        )),
                        ConstantInt.of(6)
                )
        );
        context.register(BuriedScriptoria.PROCESSOR_LIST, new StructureProcessorList(processors));
    }

    /**
     * The pool holds the one template of the scriptoria, with its processors. The fallback is the empty pool, as in vanilla.
     */
    public static void bootstrapTemplatePool(BootstrapContext<StructureTemplatePool> context) {
        Holder<StructureTemplatePool> empty = context.lookup(Registries.TEMPLATE_POOL).getOrThrow(Pools.EMPTY);
        Holder<StructureProcessorList> processors = context.lookup(Registries.PROCESSOR_LIST).getOrThrow(BuriedScriptoria.PROCESSOR_LIST);
        context.register(BuriedScriptoria.TEMPLATE_POOL, new StructureTemplatePool(
                empty,
                List.of(Pair.of(StructurePoolElement.single(BuriedScriptoria.TEMPLATE, processors), 1)),
                StructureTemplatePool.Projection.RIGID
        ));
    }

    /**
     * The structure: a jigsaw of one piece, placed on the surface of the arid biomes, with no children.
     */
    public static void bootstrapStructure(BootstrapContext<Structure> context) {
        HolderGetter<Biome> biomes = context.lookup(Registries.BIOME);
        HolderSet<Biome> biomeSet = HolderSet.direct(BIOMES.stream().map(biomes::getOrThrow).toList());
        Holder<StructureTemplatePool> pool = context.lookup(Registries.TEMPLATE_POOL).getOrThrow(BuriedScriptoria.TEMPLATE_POOL);

        context.register(BuriedScriptoria.STRUCTURE, new JigsawStructure(
                new Structure.StructureSettings.Builder(biomeSet)
                        .terrainAdapation(TerrainAdjustment.BEARD_THIN)
                        .build(),
                pool,
                0,
                ConstantHeight.of(VerticalAnchor.absolute(START_HEIGHT)),
                false,
                Heightmap.Types.WORLD_SURFACE_WG
        ));
    }

    /**
     * The structure set: the scriptoria alone, on a random spread of rare chunks, so it is findable but not common.
     */
    public static void bootstrapStructureSet(BootstrapContext<StructureSet> context) {
        Holder<Structure> structure = context.lookup(Registries.STRUCTURE).getOrThrow(BuriedScriptoria.STRUCTURE);
        context.register(BuriedScriptoria.STRUCTURE_SET, new StructureSet(
                structure,
                new RandomSpreadStructurePlacement(BuriedScriptoria.SPACING, BuriedScriptoria.SEPARATION, RandomSpreadType.LINEAR, BuriedScriptoria.SALT)
        ));
    }
}
