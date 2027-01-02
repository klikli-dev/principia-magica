// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.loot;

import com.klikli_dev.principiamagica.content.coffer.CofferBlockEntity;
import com.klikli_dev.principiamagica.content.research.desk.DeskPart;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskBlock;

import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.content.seal.SealItem;
import com.klikli_dev.principiamagica.content.seal.SealKind;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition;
import net.minecraft.advancements.criterion.StatePropertiesPredicate;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlock;
import com.klikli_dev.principiamagica.content.meridian.block.MeridianDaisBlock;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

import java.util.List;
import java.util.Set;

public class PrincipiaMagicaBlockLootSubProvider extends BlockLootSubProvider {

    public PrincipiaMagicaBlockLootSubProvider(HolderLookup.Provider registries) {
        super(Set.of(), FeatureFlags.DEFAULT_FLAGS, registries);
    }

    @Override
    protected void generate() {
        this.add(BlockRegistry.LIBATION_SLAB.get(), this.createSlabTable());
        this.dropSelf(BlockRegistry.LIBATION_SPOUT.get());
        this.dropSelf(BlockRegistry.VESSEL_TAP.get());
        this.dropSelf(BlockRegistry.DRYING_SLAB.get());
        this.add(BlockRegistry.SCRIBES_DESK.get(), this.createScribesDeskTable());
        this.add(BlockRegistry.CLAY_SEAL.get(), this.createSealTable(BlockRegistry.CLAY_SEAL.get(), SealKind.ITEMS));
        this.add(BlockRegistry.CLAY_ATTRIBUTE_SEAL.get(), this.createSealTable(BlockRegistry.CLAY_ATTRIBUTE_SEAL.get(), SealKind.ATTRIBUTES));
        this.add(BlockRegistry.CLAY_COFFER.get(), this.createCofferTable(BlockRegistry.CLAY_COFFER.get()));
        this.add(BlockRegistry.PITCH_LINED_COFFER.get(), this.createCofferTable(BlockRegistry.PITCH_LINED_COFFER.get()));
        this.add(BlockRegistry.GLAZED_COFFER.get(), this.createCofferTable(BlockRegistry.GLAZED_COFFER.get()));
        // The board and the shelf drop with their name; a shelf's tablets are dropped by its block entity when it is removed
        this.dropSelf(BlockRegistry.ORDER_BOARD.get());
        this.dropSelf(BlockRegistry.TABLET_SHELF.get());
        // Archive slates and the index drop themselves; a slate drops its own contents with its block entity, see ArchiveSlateBlockEntity.
        this.dropSelf(BlockRegistry.ARCHIVE_SLATE.get());
        this.dropSelf(BlockRegistry.ARCHIVE_INDEX.get());
        this.dropSelf(BlockRegistry.WORK_MAT.get());
        this.dropSelf(BlockRegistry.SCRIBAL_ORRERY.get());
        this.dropSelf(BlockRegistry.WATER_CLOCK.get());
        this.dropSelf(BlockRegistry.ASTROLABE_RING.get());
        this.dropSelf(BlockRegistry.SLATE_PILLAR.get());
        this.dropSelf(BlockRegistry.SLATE_RELIEF.get());
        this.dropSelf(BlockRegistry.SLATE_RELIEF_INLAID.get());
        this.dropSelf(BlockRegistry.SLATE_RELIEF_GILDED.get());
        this.dropSelf(BlockRegistry.COURTYARD_PAVING.get());
        this.add(BlockRegistry.IMBUING_TROUGH.get(), this.createImbuingTroughTable());
        this.add(BlockRegistry.WABET_BASIN.get(), this.createLibationContainerTable(BlockRegistry.WABET_BASIN.get()));
        this.add(BlockRegistry.STEEPING_JAR.get(), this.createLibationContainerTable(BlockRegistry.STEEPING_JAR.get()));
        this.add(BlockRegistry.ALEMBIC.get(), this.createLibationContainerTable(BlockRegistry.ALEMBIC.get()));
        this.add(BlockRegistry.NATRON_BED.get(), this.createLibationContainerTable(BlockRegistry.NATRON_BED.get()));
        this.add(BlockRegistry.STORAGE_JAR.get(), this.createLibationContainerTable(BlockRegistry.STORAGE_JAR.get()));
        this.add(BlockRegistry.DREGS_JAR.get(), this.createLibationContainerTable(BlockRegistry.DREGS_JAR.get()));
        this.add(BlockRegistry.NEMSET_JAR.get(), this.createLibationContainerTable(BlockRegistry.NEMSET_JAR.get()));
        this.add(BlockRegistry.LOTUS_VASE.get(), this.createLibationContainerTable(BlockRegistry.LOTUS_VASE.get()));
        this.add(BlockRegistry.PAPYRUS_VASE.get(), this.createLibationContainerTable(BlockRegistry.PAPYRUS_VASE.get()));
        this.add(BlockRegistry.SEMA_TABLE.get(), this.createLibationContainerTable(BlockRegistry.SEMA_TABLE.get()));
        this.add(BlockRegistry.LUSTRAL_BASIN.get(), this.createLibationContainerTable(BlockRegistry.LUSTRAL_BASIN.get()));
        this.add(BlockRegistry.ABZU_BASIN.get(), this.createLibationContainerTable(BlockRegistry.ABZU_BASIN.get()));
        this.add(BlockRegistry.FERMENTING_VAT.get(), this.createLibationContainerTable(BlockRegistry.FERMENTING_VAT.get()));
        this.add(BlockRegistry.ALABASTER_AMPHORA.get(), this.createLibationContainerTable(BlockRegistry.ALABASTER_AMPHORA.get()));
        this.add(BlockRegistry.ALABASTER_LOTUS_VASE.get(), this.createLibationContainerTable(BlockRegistry.ALABASTER_LOTUS_VASE.get()));
        this.add(BlockRegistry.ALABASTER_PAPYRUS_VASE.get(), this.createLibationContainerTable(BlockRegistry.ALABASTER_PAPYRUS_VASE.get()));
        this.add(BlockRegistry.LIBATION_CHANNEL.get(), this.createLibationContainerTable(BlockRegistry.LIBATION_CHANNEL.get()));
        this.dropSelf(BlockRegistry.LIBATION_RISER.get());
        this.add(BlockRegistry.LIBATION_LIFT.get(), this.createLibationContainerTable(BlockRegistry.LIBATION_LIFT.get()));
        this.add(BlockRegistry.GLAZED_LAMP.get(), this.createImbuementTable(BlockRegistry.GLAZED_LAMP.get()));
        this.dropSelf(BlockRegistry.CENSER.get());
        this.add(BlockRegistry.SEEP_JAR.get(), this.createSeepJarTable());
        this.add(BlockRegistry.PRINCIPLE_GAUGE.get(), this.createGaugeTable());
        this.dropSelf(BlockRegistry.BLACK_EARTH.get());
        this.add(BlockRegistry.BLACK_EARTH_FARMLAND.get(), this.createFarmlandTable());
        this.dropSelf(BlockRegistry.BRASS_BLOCK.get());
        this.add(BlockRegistry.MERIDIAN_DAIS.get(), this.createMeridianDaisTable());
        this.dropSelf(BlockRegistry.CELESTIAL_COLLECTOR.get());
        this.dropSelf(BlockRegistry.RELAY_MIRROR.get());
        this.dropSelf(BlockRegistry.ELECTRUM_RELAY_MIRROR.get());
        this.dropSelf(BlockRegistry.LENS_STAND.get());
        this.add(BlockRegistry.LIBATION_PRISM.get(), this.createLibationContainerTable(BlockRegistry.LIBATION_PRISM.get()));
        this.add(BlockRegistry.ELECTRUM_LIBATION_PRISM.get(), this.createLibationContainerTable(BlockRegistry.ELECTRUM_LIBATION_PRISM.get()));
        this.dropSelf(BlockRegistry.SPLITTER_PRISM.get());
        this.dropSelf(BlockRegistry.ALABASTER_OBELISK.get());
        this.dropSelf(BlockRegistry.BRASS_OBELISK.get());
        this.dropSelf(BlockRegistry.LAPIS_OBELISK.get());
        this.dropSelf(BlockRegistry.ELECTRUM_OBELISK.get());
        this.add(BlockRegistry.SUNFIRE_LAMP.get(), this.createLibationContainerTable(BlockRegistry.SUNFIRE_LAMP.get()));
        this.add(BlockRegistry.MOONVEIL_LAMP.get(), this.createLibationContainerTable(BlockRegistry.MOONVEIL_LAMP.get()));
        this.dropSelf(BlockRegistry.TRAVEL_ANCHOR.get());
    }

    /**
     * Drops the Meridian Dais itself, and also drops the installed Electrum Aperture when upgraded.
     */
    private LootTable.Builder createMeridianDaisTable() {
        return LootTable.lootTable()
                .withPool(LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1.0F))
                        .add(LootItem.lootTableItem(BlockRegistry.MERIDIAN_DAIS.get())))
                .withPool(LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1.0F))
                        .when(LootItemBlockStatePropertyCondition.hasBlockStateProperties(BlockRegistry.MERIDIAN_DAIS.get())
                                .setProperties(StatePropertiesPredicate.Builder.properties()
                                        .hasProperty(MeridianDaisBlock.GREAT_WORK, true)))
                        .add(LootItem.lootTableItem(ItemRegistry.ELECTRUM_APERTURE.get())));
    }

    /**
     * Drops the 1×2 Imbuing Trough from its lower half only, keeping its libation and pass state.
     */
    private LootTable.Builder createImbuingTroughTable() {
        return LootTable.lootTable()
                .withPool(LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1.0F))
                        .when(LootItemBlockStatePropertyCondition.hasBlockStateProperties(BlockRegistry.IMBUING_TROUGH.get())
                                .setProperties(StatePropertiesPredicate.Builder.properties()
                                        .hasProperty(ImbuingTroughBlock.HALF, DoubleBlockHalf.LOWER)))
                        .add(LootItem.lootTableItem(BlockRegistry.IMBUING_TROUGH.get())
                                .apply(CopyComponentsFunction.copyComponentsFromBlockEntity(LootContextParams.BLOCK_ENTITY)
                                        .include(DataComponentRegistry.STORED_LIBATION.get())
                                        .include(DataComponentRegistry.STORED_PASS.get()))));
    }

    /**
     * Drops the block with the libation it holds, stored in {@link DataComponentRegistry#STORED_LIBATION}, and the pass state of a
     * vessel, stored in {@link DataComponentRegistry#STORED_PASS}. Both are restored when the item is placed again.
     */
    private LootTable.Builder createLibationContainerTable(Block block) {
        return LootTable.lootTable()
                .withPool(LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1.0F))
                        .add(LootItem.lootTableItem(block)
                                .apply(CopyComponentsFunction.copyComponentsFromBlockEntity(LootContextParams.BLOCK_ENTITY)
                                        .include(DataComponentRegistry.STORED_LIBATION.get())
                                        .include(DataComponentRegistry.STORED_PASS.get()))));
    }

    /**
     * Drops the block with its {@link DataComponentRegistry#IMBUEMENT} modifiers, so a broken imbued block keeps them
     * when it is placed again. Used by the glazed lamp.
     */
    private LootTable.Builder createImbuementTable(Block block) {
        return LootTable.lootTable()
                .withPool(LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1.0F))
                        .add(LootItem.lootTableItem(block)
                                .apply(CopyComponentsFunction.copyComponentsFromBlockEntity(LootContextParams.BLOCK_ENTITY)
                                        .include(DataComponentRegistry.IMBUEMENT.get()))));
    }

    /**
     * Drops the seep jar with its {@link DataComponentRegistry#IMBUEMENT} modifiers and its seeped
     * {@link DataComponentRegistry#STORED_WATER}, restored when the item is placed again.
     */
    private LootTable.Builder createSeepJarTable() {
        return LootTable.lootTable()
                .withPool(LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1.0F))
                        .add(LootItem.lootTableItem(BlockRegistry.SEEP_JAR.get())
                                .apply(CopyComponentsFunction.copyComponentsFromBlockEntity(LootContextParams.BLOCK_ENTITY)
                                        .include(DataComponentRegistry.IMBUEMENT.get())
                                        .include(DataComponentRegistry.STORED_WATER.get()))));
    }

    /**
     * Drops the gauge with its {@link DataComponentRegistry#GAUGE_FILTER}, restored when the item is placed again.
     */
    private LootTable.Builder createGaugeTable() {
        return LootTable.lootTable()
                .withPool(LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1.0F))
                        .add(LootItem.lootTableItem(BlockRegistry.PRINCIPLE_GAUGE.get())
                                .apply(CopyComponentsFunction.copyComponentsFromBlockEntity(LootContextParams.BLOCK_ENTITY)
                                        .include(DataComponentRegistry.GAUGE_FILTER.get()))));
    }

    /**
     * Black earth farmland has no item of its own, like vanilla farmland: breaking it drops black earth.
     */
    private LootTable.Builder createFarmlandTable() {
        return LootTable.lootTable()
                .withPool(LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1.0F))
                        .add(LootItem.lootTableItem(BlockRegistry.BLACK_EARTH.get())));
    }

    /**
     * The desk is two halves, and only the scribe half drops the desk item, like the head of a bed. Breaking the offering half drops it too,
     * see {@link ScribesDeskBlock#playerWillDestroy}.
     */
    private LootTable.Builder createScribesDeskTable() {
        return this.createSinglePropConditionTable(BlockRegistry.SCRIBES_DESK.get(), ScribesDeskBlock.PART, DeskPart.SCRIBE);
    }

    /**
     * Drops the coffer with its name only. Its items are dropped by the block entity when the coffer is removed, see {@link CofferBlockEntity}.
     */
    private LootTable.Builder createCofferTable(Block block) {
        return LootTable.lootTable()
                .withPool(LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1.0F))
                        .add(LootItem.lootTableItem(block)
                                .apply(CopyComponentsFunction.copyComponentsFromBlockEntity(LootContextParams.BLOCK_ENTITY)
                                        .include(DataComponents.CUSTOM_NAME))));
    }

    /**
     * Drops the seal with its configuration, which the seal's block entity keeps in its implicit components.
     * A default seal drops as a plain item, so it stacks.
     */
    private LootTable.Builder createSealTable(Block block, SealKind kind) {
        return LootTable.lootTable()
                .withPool(LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1.0F))
                        .add(LootItem.lootTableItem(block)
                                .apply(CopyComponentsFunction.copyComponentsFromBlockEntity(LootContextParams.BLOCK_ENTITY)
                                        .include(SealItem.componentOf(kind)))));
    }

    /**
     * Drops the slab with the water, the libation and the queue it holds, stored in {@link DataComponentRegistry#STORED_WATER},
     * {@link DataComponentRegistry#STORED_LIBATION} and {@link DataComponentRegistry#STORED_QUEUE}. They are restored when the item is placed again.
     */
    private LootTable.Builder createSlabTable() {
        return LootTable.lootTable()
                .withPool(LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1.0F))
                        .add(LootItem.lootTableItem(BlockRegistry.LIBATION_SLAB.get())
                                .apply(CopyComponentsFunction.copyComponentsFromBlockEntity(LootContextParams.BLOCK_ENTITY)
                                        .include(DataComponentRegistry.STORED_LIBATION.get())
                                        .include(DataComponentRegistry.STORED_WATER.get())
                                        .include(DataComponentRegistry.STORED_QUEUE.get()))));
    }

    @Override
    protected Iterable<Block> getKnownBlocks() {
        return List.of(
                BlockRegistry.SCRIBES_DESK.get(),
                BlockRegistry.CLAY_COFFER.get(),
                BlockRegistry.PITCH_LINED_COFFER.get(),
                BlockRegistry.GLAZED_COFFER.get(),
                BlockRegistry.ORDER_BOARD.get(),
                BlockRegistry.TABLET_SHELF.get(),
                BlockRegistry.ARCHIVE_SLATE.get(),
                BlockRegistry.ARCHIVE_INDEX.get(),
                BlockRegistry.WORK_MAT.get(),
                BlockRegistry.SCRIBAL_ORRERY.get(),
                BlockRegistry.WATER_CLOCK.get(),
                BlockRegistry.ASTROLABE_RING.get(),
                BlockRegistry.SLATE_PILLAR.get(),
                BlockRegistry.SLATE_RELIEF.get(),
                BlockRegistry.SLATE_RELIEF_INLAID.get(),
                BlockRegistry.SLATE_RELIEF_GILDED.get(),
                BlockRegistry.COURTYARD_PAVING.get(),
                BlockRegistry.CLAY_SEAL.get(),
                BlockRegistry.CLAY_ATTRIBUTE_SEAL.get(),
                BlockRegistry.LIBATION_SLAB.get(),
                BlockRegistry.LIBATION_SPOUT.get(),
                BlockRegistry.LIBATION_RISER.get(),
                BlockRegistry.LIBATION_LIFT.get(),
                BlockRegistry.VESSEL_TAP.get(),
                BlockRegistry.IMBUING_TROUGH.get(),
                BlockRegistry.WABET_BASIN.get(),
                BlockRegistry.STEEPING_JAR.get(),
                BlockRegistry.ALEMBIC.get(),
                BlockRegistry.NATRON_BED.get(),
                BlockRegistry.STORAGE_JAR.get(),
                BlockRegistry.DREGS_JAR.get(),
                BlockRegistry.NEMSET_JAR.get(),
                BlockRegistry.LOTUS_VASE.get(),
                BlockRegistry.PAPYRUS_VASE.get(),
                BlockRegistry.SEMA_TABLE.get(),
                BlockRegistry.LUSTRAL_BASIN.get(),
                BlockRegistry.ABZU_BASIN.get(),
                BlockRegistry.FERMENTING_VAT.get(),
                BlockRegistry.ALABASTER_AMPHORA.get(),
                BlockRegistry.ALABASTER_LOTUS_VASE.get(),
                BlockRegistry.ALABASTER_PAPYRUS_VASE.get(),
                BlockRegistry.LIBATION_CHANNEL.get(),
                BlockRegistry.DRYING_SLAB.get(),
                BlockRegistry.GLAZED_LAMP.get(),
                BlockRegistry.CENSER.get(),
                BlockRegistry.SEEP_JAR.get(),
                BlockRegistry.PRINCIPLE_GAUGE.get(),
                BlockRegistry.BLACK_EARTH.get(),
                BlockRegistry.BLACK_EARTH_FARMLAND.get(),
                BlockRegistry.BRASS_BLOCK.get(),
                BlockRegistry.MERIDIAN_DAIS.get(),
                BlockRegistry.CELESTIAL_COLLECTOR.get(),
                BlockRegistry.RELAY_MIRROR.get(),
                BlockRegistry.ELECTRUM_RELAY_MIRROR.get(),
                BlockRegistry.LENS_STAND.get(),
                BlockRegistry.LIBATION_PRISM.get(),
                BlockRegistry.ELECTRUM_LIBATION_PRISM.get(),
                BlockRegistry.SPLITTER_PRISM.get(),
                BlockRegistry.ALABASTER_OBELISK.get(),
                BlockRegistry.BRASS_OBELISK.get(),
                BlockRegistry.LAPIS_OBELISK.get(),
                BlockRegistry.ELECTRUM_OBELISK.get(),
                BlockRegistry.SUNFIRE_LAMP.get(),
                BlockRegistry.MOONVEIL_LAMP.get(),
                BlockRegistry.TRAVEL_ANCHOR.get()
        );
    }
}
