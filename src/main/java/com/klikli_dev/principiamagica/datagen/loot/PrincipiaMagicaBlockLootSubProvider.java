// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.loot;

import com.klikli_dev.principiamagica.content.coffer.CofferBlockEntity;
import com.klikli_dev.principiamagica.content.research.desk.DeskPart;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.silo.SiloBlock;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.content.seal.SealItem;
import com.klikli_dev.principiamagica.content.seal.SealKind;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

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
        // A silo drops its item from the lower half only, once: the upper half is the other half of the same silo. Its contents drop with the lower half's
        // block entity, see SiloBlockEntity.
        this.dropSelf(BlockRegistry.WORK_MAT.get());
        this.dropSelf(BlockRegistry.PLANNING_DESK.get());
        this.dropSelf(BlockRegistry.COURTYARD_PAVING.get());
        this.add(BlockRegistry.CLAY_SILO.get(), this.createSinglePropConditionTable(BlockRegistry.CLAY_SILO.get(), SiloBlock.HALF, DoubleBlockHalf.LOWER));
        this.add(BlockRegistry.PITCH_SILO.get(), this.createSinglePropConditionTable(BlockRegistry.PITCH_SILO.get(), SiloBlock.HALF, DoubleBlockHalf.LOWER));
        this.add(BlockRegistry.GLAZED_SILO.get(), this.createSinglePropConditionTable(BlockRegistry.GLAZED_SILO.get(), SiloBlock.HALF, DoubleBlockHalf.LOWER));
        this.add(BlockRegistry.IMBUING_TROUGH.get(), this.createLibationContainerTable(BlockRegistry.IMBUING_TROUGH.get()));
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
                BlockRegistry.CLAY_SILO.get(),
                BlockRegistry.PITCH_SILO.get(),
                BlockRegistry.GLAZED_SILO.get(),
                BlockRegistry.WORK_MAT.get(),
                BlockRegistry.PLANNING_DESK.get(),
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
                BlockRegistry.LIBATION_CHANNEL.get(),
                BlockRegistry.DRYING_SLAB.get(),
                BlockRegistry.GLAZED_LAMP.get(),
                BlockRegistry.CENSER.get(),
                BlockRegistry.SEEP_JAR.get(),
                BlockRegistry.PRINCIPLE_GAUGE.get(),
                BlockRegistry.BLACK_EARTH.get(),
                BlockRegistry.BLACK_EARTH_FARMLAND.get(),
                BlockRegistry.BRASS_BLOCK.get()
        );
    }
}
