// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.tag;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.job.farming.FarmingTargets;
import com.klikli_dev.principiamagica.content.golem.job.farming.crop.GourdHandler;
import com.klikli_dev.principiamagica.content.golem.job.farming.crop.StackedPlantHandler;
import com.klikli_dev.principiamagica.content.sight.SightGlintRule;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.BlockTagsProvider;

import java.util.concurrent.CompletableFuture;

public class PrincipiaMagicaBlockTagsProvider extends BlockTagsProvider {
    /**
     * The common brass storage block tag, which is also part of c:storage_blocks.
     */
    private static final TagKey<Block> BRASS_STORAGE_BLOCKS = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", "storage_blocks/brass"));

    public PrincipiaMagicaBlockTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        super(output, lookupProvider, PrincipiaMagica.MODID);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        this.tag(GourdHandler.HARVESTABLE)
                .add(Blocks.PUMPKIN)
                .add(Blocks.MELON);

        this.tag(StackedPlantHandler.HARVESTABLE)
                .add(Blocks.SUGAR_CANE)
                .add(Blocks.CACTUS)
                .add(Blocks.BAMBOO);

        this.tag(FarmingTargets.CLEARABLE)
                .addTag(BlockTags.SMALL_FLOWERS)
                .add(Blocks.SHORT_GRASS)
                .add(Blocks.TALL_GRASS)
                .add(Blocks.FERN)
                .add(Blocks.LARGE_FERN)
                .add(Blocks.DEAD_BUSH)
                .add(Blocks.BUSH)
                .add(Blocks.FIREFLY_BUSH)
                .add(Blocks.SHORT_DRY_GRASS)
                .add(Blocks.TALL_DRY_GRASS)
                .add(Blocks.LEAF_LITTER)
                .add(Blocks.SUNFLOWER)
                .add(Blocks.LILAC)
                .add(Blocks.ROSE_BUSH)
                .add(Blocks.PEONY);

        this.tag(BlockTags.MINEABLE_WITH_PICKAXE)
                .add(BlockRegistry.LIBATION_SLAB.get())
                .add(BlockRegistry.LIBATION_SPOUT.get())
                .add(BlockRegistry.VESSEL_TAP.get())
                .add(BlockRegistry.IMBUING_TROUGH.get())
                .add(BlockRegistry.WABET_BASIN.get())
                .add(BlockRegistry.STEEPING_JAR.get())
            .add(BlockRegistry.ALEMBIC.get())
            .add(BlockRegistry.NATRON_BED.get())
            .add(BlockRegistry.STORAGE_JAR.get())
            .add(BlockRegistry.DREGS_JAR.get())
            .add(BlockRegistry.NEMSET_JAR.get())
            .add(BlockRegistry.LOTUS_VASE.get())
            .add(BlockRegistry.PAPYRUS_VASE.get())
            .add(BlockRegistry.SEMA_TABLE.get())
            .add(BlockRegistry.LUSTRAL_BASIN.get())
            .add(BlockRegistry.ABZU_BASIN.get())
            .add(BlockRegistry.ALABASTER_AMPHORA.get())
            .add(BlockRegistry.ALABASTER_LOTUS_VASE.get())
            .add(BlockRegistry.ALABASTER_PAPYRUS_VASE.get())
            .add(BlockRegistry.LIBATION_CHANNEL.get())
                .add(BlockRegistry.LIBATION_RISER.get())
                .add(BlockRegistry.LIBATION_LIFT.get())
                .add(BlockRegistry.DRYING_SLAB.get())
                .add(BlockRegistry.GLAZED_LAMP.get())
                .add(BlockRegistry.CENSER.get())
                .add(BlockRegistry.SEEP_JAR.get())
                .add(BlockRegistry.PRINCIPLE_GAUGE.get())
                .add(BlockRegistry.BRASS_BLOCK.get())
                .add(BlockRegistry.CLAY_COFFER.get())
                .add(BlockRegistry.PITCH_LINED_COFFER.get())
                .add(BlockRegistry.GLAZED_COFFER.get())
                .add(BlockRegistry.ORDER_BOARD.get())
                .add(BlockRegistry.TABLET_SHELF.get())
                .add(BlockRegistry.MERIDIAN_DAIS.get())
                .add(BlockRegistry.CELESTIAL_COLLECTOR.get())
                .add(BlockRegistry.RELAY_MIRROR.get())
                .add(BlockRegistry.ELECTRUM_RELAY_MIRROR.get())
                .add(BlockRegistry.LENS_STAND.get())
                .add(BlockRegistry.LIBATION_PRISM.get())
                .add(BlockRegistry.ELECTRUM_LIBATION_PRISM.get())
                .add(BlockRegistry.SPLITTER_PRISM.get())
                .add(BlockRegistry.ALABASTER_OBELISK.get())
                .add(BlockRegistry.BRASS_OBELISK.get())
                .add(BlockRegistry.LAPIS_OBELISK.get())
                .add(BlockRegistry.ELECTRUM_OBELISK.get())
                .add(BlockRegistry.SUNFIRE_LAMP.get())
                .add(BlockRegistry.MOONVEIL_LAMP.get())
                .add(BlockRegistry.ARCHIVE_SLATE.get())
                .add(BlockRegistry.ARCHIVE_INDEX.get())
                .add(BlockRegistry.SCRIBAL_ORRERY.get())
                .add(BlockRegistry.WATER_CLOCK.get())
                .add(BlockRegistry.ASTROLABE_RING.get())
                .add(BlockRegistry.SLATE_PILLAR.get())
                .add(BlockRegistry.SLATE_RELIEF.get())
                .add(BlockRegistry.SLATE_RELIEF_INLAID.get())
                .add(BlockRegistry.SLATE_RELIEF_GILDED.get())
                .add(BlockRegistry.TRAVEL_ANCHOR.get());

        // The scribe's desk is wooden furniture: an axe and a pickaxe both break it quickly, and it drops with either, or by hand.
        this.tag(BlockTags.MINEABLE_WITH_AXE)
                .add(BlockRegistry.SCRIBES_DESK.get())
                .add(BlockRegistry.FERMENTING_VAT.get());
        this.tag(BlockTags.MINEABLE_WITH_PICKAXE)
                .add(BlockRegistry.SCRIBES_DESK.get());

        // The paving is stone: a pickaxe breaks it, and it needs a stone tool, as the brass does not.
        this.tag(BlockTags.MINEABLE_WITH_PICKAXE)
                .add(BlockRegistry.COURTYARD_PAVING.get());

        // The mat is woven wheat: a hoe cuts it, and anything breaks it by hand.
        this.tag(BlockTags.MINEABLE_WITH_HOE)
                .add(BlockRegistry.WORK_MAT.get());

        this.tag(BlockTags.NEEDS_STONE_TOOL)
                .add(BlockRegistry.BRASS_BLOCK.get());

        this.tag(BlockTags.MINEABLE_WITH_SHOVEL)
                .add(BlockRegistry.BLACK_EARTH.get())
                .add(BlockRegistry.BLACK_EARTH_FARMLAND.get());

        // Black earth farmland counts as farmland for crops: plantable through supports_crops, fast through grows_crops.
        this.tag(BlockTags.SUPPORTS_CROPS)
                .add(BlockRegistry.BLACK_EARTH_FARMLAND.get());

        this.tag(BlockTags.GROWS_CROPS)
                .add(BlockRegistry.BLACK_EARTH_FARMLAND.get());

        // Metal storage blocks are beacon bases, like the iron and gold blocks.
        this.tag(BlockTags.BEACON_BASE_BLOCKS)
                .add(BlockRegistry.BRASS_BLOCK.get());

        this.tag(BRASS_STORAGE_BLOCKS)
                .add(BlockRegistry.BRASS_BLOCK.get());

        this.tag(Tags.Blocks.STORAGE_BLOCKS)
                .addTag(BRASS_STORAGE_BLOCKS);

        // The suspicious blocks the Sight glints through, see SightGlintRule.
        this.tag(SightGlintRule.GLINTS)
                .add(Blocks.SUSPICIOUS_SAND)
                .add(Blocks.SUSPICIOUS_GRAVEL);

        // Sun motes are deliberately not replaceable: they persist until broken by hand or removed by commands/blasts.
    }
}
