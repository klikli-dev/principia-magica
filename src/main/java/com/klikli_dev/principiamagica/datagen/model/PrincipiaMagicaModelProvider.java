// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.model;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.seal.SealBlock;
import com.klikli_dev.principiamagica.content.seal.SealKind;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelBlock;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelSide;
import com.klikli_dev.principiamagica.content.libation.client.ClayPhialRenderer;
import com.klikli_dev.principiamagica.content.libation.lift.FireLiftBlock;
import com.klikli_dev.principiamagica.content.libation.lift.FireRiserBlock;
import com.klikli_dev.principiamagica.content.libation.slab.LibationSlabBlock;
import com.klikli_dev.principiamagica.content.libation.slab.SpoutSide;
import com.klikli_dev.principiamagica.content.libation.spout.LibationSpoutBlock;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlock;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import com.klikli_dev.principiamagica.content.libation.spout.SpoutHostKind;
import com.klikli_dev.principiamagica.content.libation.spout.VesselTapBlock;
import com.klikli_dev.principiamagica.content.libation.vessel.DregsJarBlock;
import com.klikli_dev.principiamagica.content.libation.vessel.SteepingJarBlock;
import com.klikli_dev.principiamagica.content.research.desk.DeskPart;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskBlock;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.content.meridian.block.MeridianDaisBlock;
import com.klikli_dev.principiamagica.content.meridian.block.MeridianObeliskBlock;
import com.klikli_dev.principiamagica.content.meridian.block.SplitterPrismBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveIndexBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveSlateBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.decor.SlatePillarBlock;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.ModelProvider;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import java.util.List;
import net.minecraft.client.data.models.blockstates.ConditionBuilder;
import net.minecraft.client.data.models.blockstates.MultiPartGenerator;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.renderer.block.dispatch.VariantMutator;
import net.minecraft.client.renderer.item.properties.select.DisplayContext;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import org.jetbrains.annotations.NotNull;

public class PrincipiaMagicaModelProvider extends ModelProvider {

    public PrincipiaMagicaModelProvider(PackOutput packOutput) {
        super(packOutput, PrincipiaMagica.MODID);
    }

    @Override
    public @NotNull String getName() {
        return "Model Definitions - " + this.modId;
    }

    @Override
    protected void registerModels(@NotNull BlockModelGenerators blockModels, @NotNull ItemModelGenerators itemModels) {
        GolemItemModels.register(itemModels);
        ScarabItemModels.register(itemModels);
        OreKernelModels.register(itemModels);
        CastingStylusModels.register(blockModels, itemModels);
        itemModels.generateFlatItem(ItemRegistry.COPPER_STYLUS.get(), ModelTemplates.FLAT_HANDHELD_ITEM);
        itemModels.generateFlatItem(ItemRegistry.SCRIBES_BRUSH.get(), ModelTemplates.FLAT_HANDHELD_ITEM);
        itemModels.generateFlatItem(ItemRegistry.ENCRUSTED_RELIC.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.TEACHING_OSTRACON.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.FORMULA_OSTRACON.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.CYLINDER_SEAL.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.IMPRINT_TABLET.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.PRINCIPIA.get(), ModelTemplates.FLAT_ITEM);
        Identifier axiomTabletModel = ModelTemplates.FLAT_ITEM.create(ModelLocationUtils.getModelLocation(ItemRegistry.AXIOM_TABLET.get()),
                TextureMapping.layer0(new Material(PrincipiaMagica.loc("item/axiom_unfired"))), itemModels.modelOutput);
        itemModels.itemModelOutput.accept(ItemRegistry.AXIOM_TABLET.get(), ItemModelUtils.plainModel(axiomTabletModel));

        // A blank tablet has neither recipe component, see RecipeTabletItem: the written look is kept while either the crafting form or the machine form
        // is there, so a machine tablet looks written too.
        Identifier blankTablet = ModelTemplates.FLAT_ITEM.create(ModelLocationUtils.getModelLocation(ItemRegistry.RECIPE_TABLET.get()),
                TextureMapping.layer0(new Material(PrincipiaMagica.loc("item/recipe_tablet"))), itemModels.modelOutput);
        Identifier writtenTablet = ModelTemplates.FLAT_ITEM.create(PrincipiaMagica.loc("item/recipe_tablet_written"),
                TextureMapping.layer0(new Material(PrincipiaMagica.loc("item/recipe_tablet_written"))), itemModels.modelOutput);
        itemModels.itemModelOutput.accept(ItemRegistry.RECIPE_TABLET.get(), ItemModelUtils.conditional(
                ItemModelUtils.hasComponent(DataComponentRegistry.RECIPE_TABLET.get()),
                ItemModelUtils.plainModel(writtenTablet),
                ItemModelUtils.conditional(
                        ItemModelUtils.hasComponent(DataComponentRegistry.RECIPE_MACHINE.get()),
                        ItemModelUtils.plainModel(writtenTablet),
                        ItemModelUtils.plainModel(blankTablet))));
        itemModels.generateFlatItem(ItemRegistry.QUICKENED_CLAY.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.NATRON.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.NATRON_PELLETS.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.SALTED_FLESH.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.SALTED_MEAT.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.CURED_MEAT.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.UNGUENT_SALVE.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.SANDALS.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.SESHTA_PAPYRUS.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.PITCH.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.PITCH_CAKE.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.CRUDE_KOHL.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.KOHL_MAKEUP.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.BRASS_INGOT.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.BRASS_NUGGET.get(), ModelTemplates.FLAT_ITEM);
        blockModels.createTrivialCube(BlockRegistry.BRASS_BLOCK.get());
        blockModels.createTrivialCube(BlockRegistry.BLACK_EARTH.get());
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(BlockRegistry.BLACK_EARTH_FARMLAND.get(), plainVariant("black_earth_farmland")));
        itemModels.itemModelOutput.accept(ItemRegistry.BLACK_EARTH_FARMLAND.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/black_earth_farmland")));
        itemModels.generateFlatItem(ItemRegistry.WET_AXIOM_OF_HARVEST.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.WET_AXIOM_OF_FELLING.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.AXIOM_OF_HARVEST.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.AXIOM_OF_FELLING.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.WET_AXIOM_OF_STORAGE.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.AXIOM_OF_STORAGE.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.WET_AXIOM_OF_CRAFTING.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.AXIOM_OF_CRAFTING.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.NATRON_SPONGE.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.UNFIRED_CLAY_PHIAL.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.UNFIRED_CLAY_LAMP.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.CLAY_LAMP.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.INCENSE_CONE.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.MYRRH_INCENSE_CONE.get(), ModelTemplates.FLAT_ITEM);
        itemModels.itemModelOutput.accept(ItemRegistry.CENSER.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/censer")));
        censerBlockState(blockModels, BlockRegistry.CENSER.get());
        itemModels.itemModelOutput.accept(ItemRegistry.SEEP_JAR.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/seep_jar")));
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(BlockRegistry.SEEP_JAR.get(), plainVariant("seep_jar")));
        itemModels.itemModelOutput.accept(ItemRegistry.PRINCIPLE_GAUGE.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/principle_gauge")));
        principleGaugeBlockState(blockModels, BlockRegistry.PRINCIPLE_GAUGE.get());
        itemModels.itemModelOutput.accept(ItemRegistry.GLAZED_LAMP.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/glazed_lamp")));
        glazedLampBlockState(blockModels, BlockRegistry.GLAZED_LAMP.get());

        // The fired phial is drawn by ClayPhialRenderer, which picks the open or closed body and draws the label and principle.
        // Its base model is a static resource and has no elements, like Theurgy's derivative_base.
        // Only the GUI shows the principle at full size on shift. Other display contexts keep the normal view.
        Identifier phialBase = PrincipiaMagica.loc("item/clay_phial_base");
        itemModels.itemModelOutput.accept(ItemRegistry.CLAY_PHIAL.get(),
                ItemModelUtils.select(new DisplayContext(),
                        ItemModelUtils.specialModel(phialBase, new ClayPhialRenderer.Unbaked(false)),
                        ItemModelUtils.when(ItemDisplayContext.GUI, ItemModelUtils.specialModel(phialBase, new ClayPhialRenderer.Unbaked(true)))));
        registerIconItem(itemModels, ItemRegistry.CLAY_PHIAL_OPEN_ICON.get(), "clay_phial");
        registerIconItem(itemModels, ItemRegistry.CLAY_PHIAL_LABELED_ICON.get(), "clay_phial_closed_labeled");

        slabBlockState(blockModels, BlockRegistry.LIBATION_SLAB.get());
        imbuingTroughBlockState(blockModels, BlockRegistry.IMBUING_TROUGH.get());
        itemModels.itemModelOutput.accept(ItemRegistry.IMBUING_TROUGH.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/imbuing_trough_item")));
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(BlockRegistry.DRYING_SLAB.get(), plainVariant("drying_slab")));

        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(BlockRegistry.WABET_BASIN.get(), plainVariant("wabet_basin")));
        jarBlockState(blockModels, BlockRegistry.STEEPING_JAR.get());
        alembicBlockState(blockModels, BlockRegistry.ALEMBIC.get());
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(BlockRegistry.NATRON_BED.get(), plainVariant("natron_bed")));
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(BlockRegistry.STORAGE_JAR.get(), plainVariant("storage_jar")));
        dregsJarBlockState(blockModels, BlockRegistry.DREGS_JAR.get());
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(BlockRegistry.NEMSET_JAR.get(), plainVariant("nemset_jar")));
        // Placeholders: the vases use the jar geometry with the textures of the other vessels, until they have their own models
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(BlockRegistry.LOTUS_VASE.get(), plainVariant("lotus_vase")));
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(BlockRegistry.PAPYRUS_VASE.get(), plainVariant("papyrus_vase")));
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(BlockRegistry.SEMA_TABLE.get(), plainVariant("sema_table")));
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(BlockRegistry.LUSTRAL_BASIN.get(), plainVariant("lustral_basin")));
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(BlockRegistry.ABZU_BASIN.get(), plainVariant("abzu_basin")));
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(BlockRegistry.FERMENTING_VAT.get(), plainVariant("fermenting_vat")));
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(BlockRegistry.ALABASTER_AMPHORA.get(), plainVariant("alabaster_amphora")));
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(BlockRegistry.ALABASTER_LOTUS_VASE.get(), plainVariant("alabaster_lotus_vase")));
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(BlockRegistry.ALABASTER_PAPYRUS_VASE.get(), plainVariant("alabaster_papyrus_vase")));
        scribesDeskBlockState(blockModels, BlockRegistry.SCRIBES_DESK.get());
        itemModels.itemModelOutput.accept(ItemRegistry.SCRIBES_DESK.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("item/scribes_desk")));

        orderBoardBlockState(blockModels, BlockRegistry.ORDER_BOARD.get());
        itemModels.itemModelOutput.accept(ItemRegistry.ORDER_BOARD.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/order_board")));
        // Until an artist draws its own sprite, the handheld board wears the imprint tablet's model, the closest existing flat item, see the report
        itemModels.generateFlatItem(ItemRegistry.PORTABLE_ORDER_BOARD.get(), ModelTemplates.FLAT_ITEM);
        tabletShelfBlockState(blockModels, BlockRegistry.TABLET_SHELF.get());
        itemModels.itemModelOutput.accept(ItemRegistry.TABLET_SHELF.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/tablet_shelf")));
        cofferBlockState(blockModels, BlockRegistry.CLAY_COFFER.get(), "clay_coffer");
        cofferBlockState(blockModels, BlockRegistry.PITCH_LINED_COFFER.get(), "pitch_lined_coffer");
        cofferBlockState(blockModels, BlockRegistry.GLAZED_COFFER.get(), "glazed_coffer");
        sealBlockState(blockModels, BlockRegistry.CLAY_SEAL.get(), SealKind.ITEMS);
        itemModels.generateFlatItem(ItemRegistry.CLAY_SEAL.get(), ModelTemplates.FLAT_ITEM);
        sealBlockState(blockModels, BlockRegistry.CLAY_ATTRIBUTE_SEAL.get(), SealKind.ATTRIBUTES);
        itemModels.generateFlatItem(ItemRegistry.CLAY_ATTRIBUTE_SEAL.get(), ModelTemplates.FLAT_ITEM);
        itemModels.itemModelOutput.accept(ItemRegistry.CLAY_COFFER.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/clay_coffer")));
        itemModels.itemModelOutput.accept(ItemRegistry.PITCH_LINED_COFFER.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/pitch_lined_coffer")));
        itemModels.itemModelOutput.accept(ItemRegistry.GLAZED_COFFER.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/glazed_coffer")));
        archiveSlateBlockState(blockModels, BlockRegistry.ARCHIVE_SLATE.get());
        archiveIndexBlockState(blockModels, BlockRegistry.ARCHIVE_INDEX.get());
        itemModels.itemModelOutput.accept(ItemRegistry.ARCHIVE_SLATE.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/archive_slate")));
        itemModels.itemModelOutput.accept(ItemRegistry.ARCHIVE_INDEX.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/archive_index_item")));
        workMatBlockState(blockModels, BlockRegistry.WORK_MAT.get());
        itemModels.itemModelOutput.accept(ItemRegistry.WORK_MAT.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/work_mat")));
        orreryBlockState(blockModels, BlockRegistry.SCRIBAL_ORRERY.get());
        itemModels.itemModelOutput.accept(ItemRegistry.SCRIBAL_ORRERY.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/scribal_orrery_item")));
        waterClockBlockState(blockModels, BlockRegistry.WATER_CLOCK.get());
        itemModels.itemModelOutput.accept(ItemRegistry.WATER_CLOCK.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/water_clock_item")));
        ringBlockState(blockModels, BlockRegistry.ASTROLABE_RING.get());
        itemModels.itemModelOutput.accept(ItemRegistry.ASTROLABE_RING.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/astrolabe_ring_item")));
        slatePillarBlockState(blockModels, BlockRegistry.SLATE_PILLAR.get());
        itemModels.itemModelOutput.accept(ItemRegistry.SLATE_PILLAR.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/slate_pillar")));
        slateReliefBlock(blockModels, itemModels, BlockRegistry.SLATE_RELIEF.get(), ItemRegistry.SLATE_RELIEF.get(), "slate_relief");
        slateReliefBlock(blockModels, itemModels, BlockRegistry.SLATE_RELIEF_INLAID.get(), ItemRegistry.SLATE_RELIEF_INLAID.get(), "slate_relief_inlaid");
        slateReliefBlock(blockModels, itemModels, BlockRegistry.SLATE_RELIEF_GILDED.get(), ItemRegistry.SLATE_RELIEF_GILDED.get(), "slate_relief_gilded");
        // The paving is a cube with three looks: the first is the most common, the other two are rare, and each block picks one as it is placed.
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(BlockRegistry.COURTYARD_PAVING.get(), pavingVariants()));
        itemModels.itemModelOutput.accept(ItemRegistry.COURTYARD_PAVING.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/courtyard_paving")));

        spoutBlockState(blockModels, BlockRegistry.LIBATION_SPOUT.get());
        vesselTapBlockState(blockModels, BlockRegistry.VESSEL_TAP.get());
        channelBlockState(blockModels, BlockRegistry.LIBATION_CHANNEL.get());
        itemModels.itemModelOutput.accept(ItemRegistry.LIBATION_CHANNEL.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/libation_channel")));
        liftBlockState(blockModels, BlockRegistry.LIBATION_LIFT.get());
        itemModels.itemModelOutput.accept(ItemRegistry.LIBATION_LIFT.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/libation_lift")));
        riserBlockState(blockModels, BlockRegistry.LIBATION_RISER.get());
        itemModels.itemModelOutput.accept(ItemRegistry.LIBATION_RISER.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/libation_riser")));

        meridianModels(blockModels, itemModels);
        // The Sun-Mote is drawn by its persistent aura node particle, so its block model is invisible.
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(BlockRegistry.SUN_MOTE.get(),
                BlockModelGenerators.plainVariant(Identifier.withDefaultNamespace("block/air"))));
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(BlockRegistry.TRAVEL_ANCHOR.get(), plainVariant("travel_anchor")));
        itemModels.itemModelOutput.accept(ItemRegistry.TRAVEL_ANCHOR.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/travel_anchor")));
    }

    private static void meridianModels(BlockModelGenerators blockModels, ItemModelGenerators itemModels) {
        MultiPartGenerator dais = MultiPartGenerator.multiPart(BlockRegistry.MERIDIAN_DAIS.get());
        dais.with(new ConditionBuilder().term(MeridianDaisBlock.GREAT_WORK, false), plainVariant("meridian_dais"));
        dais.with(new ConditionBuilder().term(MeridianDaisBlock.GREAT_WORK, true), plainVariant("meridian_dais_great_work"));
        blockModels.blockStateOutput.accept(dais);
        itemModels.itemModelOutput.accept(ItemRegistry.MERIDIAN_DAIS.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/meridian_dais")));
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(BlockRegistry.CELESTIAL_COLLECTOR.get(), plainVariant("celestial_collector")));
        itemModels.itemModelOutput.accept(ItemRegistry.CELESTIAL_COLLECTOR.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/celestial_collector")));
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(BlockRegistry.RELAY_MIRROR.get(), plainVariant("relay_mirror")));
        itemModels.itemModelOutput.accept(ItemRegistry.RELAY_MIRROR.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/relay_mirror")));
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(BlockRegistry.ELECTRUM_RELAY_MIRROR.get(), plainVariant("electrum_relay_mirror")));
        itemModels.itemModelOutput.accept(ItemRegistry.ELECTRUM_RELAY_MIRROR.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/electrum_relay_mirror")));
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(BlockRegistry.LENS_STAND.get(), plainVariant("lens_stand")));
        itemModels.itemModelOutput.accept(ItemRegistry.LENS_STAND.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/lens_stand")));
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(BlockRegistry.LIBATION_PRISM.get(), plainVariant("libation_prism")));
        itemModels.itemModelOutput.accept(ItemRegistry.LIBATION_PRISM.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/libation_prism")));
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(BlockRegistry.ELECTRUM_LIBATION_PRISM.get(), plainVariant("electrum_libation_prism")));
        itemModels.itemModelOutput.accept(ItemRegistry.ELECTRUM_LIBATION_PRISM.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/electrum_libation_prism")));

        MultiPartGenerator splitter = MultiPartGenerator.multiPart(BlockRegistry.SPLITTER_PRISM.get());
        splitter.with(new ConditionBuilder().term(SplitterPrismBlock.COMBINER, false), plainVariant("splitter_prism"));
        splitter.with(new ConditionBuilder().term(SplitterPrismBlock.COMBINER, true), plainVariant("splitter_prism_combiner"));
        blockModels.blockStateOutput.accept(splitter);
        itemModels.itemModelOutput.accept(ItemRegistry.SPLITTER_PRISM.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/splitter_prism")));

        obeliskBlockState(blockModels, itemModels, BlockRegistry.ALABASTER_OBELISK.get(), ItemRegistry.ALABASTER_OBELISK.get(), "alabaster_obelisk");
        obeliskBlockState(blockModels, itemModels, BlockRegistry.BRASS_OBELISK.get(), ItemRegistry.BRASS_OBELISK.get(), "brass_obelisk");
        obeliskBlockState(blockModels, itemModels, BlockRegistry.LAPIS_OBELISK.get(), ItemRegistry.LAPIS_OBELISK.get(), "lapis_obelisk");
        obeliskBlockState(blockModels, itemModels, BlockRegistry.ELECTRUM_OBELISK.get(), ItemRegistry.ELECTRUM_OBELISK.get(), "electrum_obelisk");

        MultiPartGenerator sunfire = MultiPartGenerator.multiPart(BlockRegistry.SUNFIRE_LAMP.get());
        sunfire.with(new ConditionBuilder().term(BlockStateProperties.LIT, true), plainVariant("sunfire_lamp"));
        sunfire.with(new ConditionBuilder().term(BlockStateProperties.LIT, false), plainVariant("sunfire_lamp_off"));
        blockModels.blockStateOutput.accept(sunfire);
        itemModels.itemModelOutput.accept(ItemRegistry.SUNFIRE_LAMP.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/sunfire_lamp")));

        MultiPartGenerator moonveil = MultiPartGenerator.multiPart(BlockRegistry.MOONVEIL_LAMP.get());
        moonveil.with(new ConditionBuilder().term(BlockStateProperties.LIT, true), plainVariant("moonveil_lamp"));
        moonveil.with(new ConditionBuilder().term(BlockStateProperties.LIT, false), plainVariant("moonveil_lamp_off"));
        blockModels.blockStateOutput.accept(moonveil);
        itemModels.itemModelOutput.accept(ItemRegistry.MOONVEIL_LAMP.get(), ItemModelUtils.plainModel(PrincipiaMagica.loc("block/moonveil_lamp")));

        itemModels.generateFlatItem(ItemRegistry.ELECTRUM_INGOT.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.ELECTRUM_APERTURE.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.ELECTRUM_NIB.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ItemRegistry.ELECTRUM_STYLUS.get(), ModelTemplates.FLAT_HANDHELD_ITEM);
        itemModels.generateFlatItem(ItemRegistry.AEGIS_OF_MAAT.get(), ModelTemplates.FLAT_ITEM);
    }

    private static void obeliskBlockState(BlockModelGenerators blockModels, ItemModelGenerators itemModels, Block block, Item item, String name) {
        MultiPartGenerator generator = MultiPartGenerator.multiPart(block);
        for (MeridianObeliskBlock.Form form : MeridianObeliskBlock.Form.values()) {
            generator.with(new ConditionBuilder().term(MeridianObeliskBlock.FORM, form),
                    plainVariant(name + "_" + form.getSerializedName()));
        }
        blockModels.blockStateOutput.accept(generator);
        itemModels.itemModelOutput.accept(item, ItemModelUtils.plainModel(PrincipiaMagica.loc("block/" + name + "_block")));
    }

    /**
     * The model is modelled for north with the firebox at the front, so it turns to the facing. The lit model swaps in while it moves
     * libation. Each inlet is modelled for north on its side, and turns to that side.
     */
    private static void liftBlockState(BlockModelGenerators blockModels, Block block) {
        MultiPartGenerator generator = MultiPartGenerator.multiPart(block);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VariantMutator rotation = yRotation(facing);
            generator.with(facingCondition(facing).term(BlockStateProperties.LIT, false), plainVariant("libation_lift").with(rotation));
            generator.with(facingCondition(facing).term(BlockStateProperties.LIT, true), plainVariant("libation_lift_lit").with(rotation));
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            generator.with(new ConditionBuilder().term(FireLiftBlock.inletProperty(side), true), plainVariant("libation_lift_inlet").with(yRotation(side)));
        }
        blockModels.blockStateOutput.accept(generator);
    }

    /**
     * The pipe is always there. The cap closes an open top with nothing above it, and each outlet is modelled for north and turned to its side.
     */
    private static void riserBlockState(BlockModelGenerators blockModels, Block block) {
        MultiPartGenerator generator = MultiPartGenerator.multiPart(block);
        generator.with(plainVariant("libation_riser"));
        generator.with(new ConditionBuilder().term(FireRiserBlock.CAP, true), plainVariant("libation_riser_cap"));
        for (Direction side : Direction.Plane.HORIZONTAL) {
            generator.with(new ConditionBuilder().term(FireRiserBlock.outletProperty(side), true), plainVariant("libation_riser_outlet").with(yRotation(side)));
        }
        blockModels.blockStateOutput.accept(generator);
    }

    /**
     * A flat item with the given texture. Used for the dummy items that the phial renderer draws.
     */
    private static void registerIconItem(ItemModelGenerators itemModels, Item item, String texture) {
        Identifier model = ModelTemplates.FLAT_ITEM.create(ModelLocationUtils.getModelLocation(item),
                TextureMapping.layer0(new Material(PrincipiaMagica.loc("item/" + texture))), itemModels.modelOutput);
        itemModels.itemModelOutput.accept(item, ItemModelUtils.plainModel(model));
    }

    /**
     * The rim has a hole on the side where a spout is attached. Without a spout the rim is closed.
     */
    private static void slabBlockState(BlockModelGenerators blockModels, Block block) {
        MultiPartGenerator generator = MultiPartGenerator.multiPart(block);
        generator.with(new ConditionBuilder().term(LibationSlabBlock.SPOUT, SpoutSide.NONE), plainVariant("libation_slab"));
        for (Direction side : Direction.Plane.HORIZONTAL) {
            generator.with(new ConditionBuilder().term(LibationSlabBlock.SPOUT, SpoutSide.of(side)), plainVariant("libation_slab_spout").with(yRotation(side)));
        }
        blockModels.blockStateOutput.accept(generator);
    }

    /**
     * The jar gets its lid while it cures.
     */
    private static void dregsJarBlockState(BlockModelGenerators blockModels, Block block) {
        MultiPartGenerator generator = MultiPartGenerator.multiPart(block);
        generator.with(plainVariant("dregs_jar"));
        generator.with(new ConditionBuilder().term(DregsJarBlock.UP, true), plainVariant("dregs_jar_support"));
        blockModels.blockStateOutput.accept(generator);
    }

    private static void jarBlockState(BlockModelGenerators blockModels, Block block) {
        MultiPartGenerator generator = MultiPartGenerator.multiPart(block);
        generator.with(plainVariant("steeping_jar"));
        generator.with(new ConditionBuilder().term(SteepingJarBlock.LIDDED, true), plainVariant("steeping_jar_lid"));
        blockModels.blockStateOutput.accept(generator);
    }

    /**
     * The alembic model has its beak to the east. It is rotated so the beak points to the facing.
     */
    /**
     * The two halves are modelled for north, and turned to the facing of the desk. Each half has its own model, picked by its part.
     */
    private static void scribesDeskBlockState(BlockModelGenerators blockModels, Block block) {
        MultiPartGenerator generator = MultiPartGenerator.multiPart(block);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VariantMutator rotation = yRotation(facing);
            generator.with(facingCondition(facing).term(ScribesDeskBlock.PART, DeskPart.SCRIBE), plainVariant("scribes_desk_scribe").with(rotation));
            generator.with(facingCondition(facing).term(ScribesDeskBlock.PART, DeskPart.OFFERING), plainVariant("scribes_desk_offering").with(rotation));
        }
        blockModels.blockStateOutput.accept(generator);
    }

    /**
     * The order board is modelled for north, with its back to the wall on the south side, and turns to its facing.
     */
    private static void orderBoardBlockState(BlockModelGenerators blockModels, Block block) {
        MultiPartGenerator generator = MultiPartGenerator.multiPart(block);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            generator.with(facingCondition(facing), plainVariant("order_board").with(yRotation(facing)));
        }
        blockModels.blockStateOutput.accept(generator);
    }

    /**
     * The tablet shelf is its plate alone; the tablets are drawn by the block entity renderer as their real item models.
     */
    private static void tabletShelfBlockState(BlockModelGenerators blockModels, Block block) {
        MultiPartGenerator generator = MultiPartGenerator.multiPart(block);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            generator.with(facingCondition(facing), plainVariant("tablet_shelf").with(yRotation(facing)));
        }
        blockModels.blockStateOutput.accept(generator);
    }

    /**
     * A coffer is modelled for north, with its front at north, and turns to its facing. The open model swaps in while the OPEN state is set.
     */
    private static void cofferBlockState(BlockModelGenerators blockModels, Block block, String id) {
        MultiPartGenerator generator = MultiPartGenerator.multiPart(block);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VariantMutator rotation = yRotation(facing);
            generator.with(facingCondition(facing).term(BlockStateProperties.OPEN, false), plainVariant(id).with(rotation));
            generator.with(facingCondition(facing).term(BlockStateProperties.OPEN, true), plainVariant(id + "_open").with(rotation));
        }
        blockModels.blockStateOutput.accept(generator);
    }

    /**
     * An archive slate is modelled for north, with its front at north, and turns to its facing. A formed wall uses the formed slate model and
     * the frame pieces selected by the formed and frame flags; an unformed slate uses the unformed model without a frame. The used slots'
     * inscriptions are drawn by the block entity renderer, and the claimed overlay is shown while an order claims the slate.
     */
    private static void archiveSlateBlockState(BlockModelGenerators blockModels, Block block) {
        MultiPartGenerator generator = MultiPartGenerator.multiPart(block);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VariantMutator rotation = yRotation(facing);
            generator.with(facingCondition(facing).term(ArchiveBlock.FORMED, false), plainVariant("archive_slate_unformed").with(rotation));
            generator.with(facingCondition(facing).term(ArchiveBlock.FORMED, true), plainVariant("archive_slate").with(rotation));
            generator.with(facingCondition(facing).term(ArchiveBlock.FORMED, true).term(ArchiveBlock.FRAME_LEFT, true),
                    plainVariant("archive_frame_left").with(rotation));
            generator.with(facingCondition(facing).term(ArchiveBlock.FORMED, true).term(ArchiveBlock.FRAME_RIGHT, true),
                    plainVariant("archive_frame_right").with(rotation));
            generator.with(facingCondition(facing).term(ArchiveBlock.FORMED, true).term(ArchiveBlock.FRAME_TOP, true),
                    plainVariant("archive_frame_top").with(rotation));
            generator.with(facingCondition(facing).term(ArchiveBlock.FORMED, true).term(ArchiveBlock.FRAME_BOTTOM, true),
                    plainVariant("archive_frame_bottom").with(rotation));
            generator.with(facingCondition(facing).term(ArchiveBlock.FORMED, true).term(ArchiveBlock.FRAME_TOP, true)
                    .term(ArchiveBlock.FRAME_LEFT, true), plainVariant("archive_frame_top_left").with(rotation));
            generator.with(facingCondition(facing).term(ArchiveBlock.FORMED, true).term(ArchiveBlock.FRAME_TOP, true)
                    .term(ArchiveBlock.FRAME_RIGHT, true), plainVariant("archive_frame_top_right").with(rotation));
            generator.with(facingCondition(facing).term(ArchiveBlock.FORMED, true).term(ArchiveBlock.FRAME_BOTTOM, true)
                    .term(ArchiveBlock.FRAME_LEFT, true), plainVariant("archive_frame_bottom_left").with(rotation));
            generator.with(facingCondition(facing).term(ArchiveBlock.FORMED, true).term(ArchiveBlock.FRAME_BOTTOM, true)
                    .term(ArchiveBlock.FRAME_RIGHT, true), plainVariant("archive_frame_bottom_right").with(rotation));
            generator.with(facingCondition(facing).term(ArchiveSlateBlock.CLAIMED, true), plainVariant("archive_slate_claimed").with(rotation));
        }
        blockModels.blockStateOutput.accept(generator);
    }

    /**
     * An archive index is modelled for north and turns to its facing. Its formed or unformed model is picked by FORMEd, and its glow overlay
     * by ACTIVE; the turning dial is a block entity renderer.
     */
    private static void archiveIndexBlockState(BlockModelGenerators blockModels, Block block) {
        MultiPartGenerator generator = MultiPartGenerator.multiPart(block);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VariantMutator rotation = yRotation(facing);
            generator.with(facingCondition(facing).term(ArchiveBlock.FORMED, false), plainVariant("archive_index_unformed").with(rotation));
            generator.with(facingCondition(facing).term(ArchiveBlock.FORMED, true), plainVariant("archive_index").with(rotation));
            generator.with(facingCondition(facing).term(ArchiveBlock.FORMED, true).term(ArchiveBlock.FRAME_LEFT, true),
                    plainVariant("archive_frame_left").with(rotation));
            generator.with(facingCondition(facing).term(ArchiveBlock.FORMED, true).term(ArchiveBlock.FRAME_RIGHT, true),
                    plainVariant("archive_frame_right").with(rotation));
            generator.with(facingCondition(facing).term(ArchiveBlock.FORMED, true).term(ArchiveBlock.FRAME_TOP, true),
                    plainVariant("archive_frame_top").with(rotation));
            generator.with(facingCondition(facing).term(ArchiveBlock.FORMED, true).term(ArchiveBlock.FRAME_BOTTOM, true),
                    plainVariant("archive_frame_bottom").with(rotation));
            generator.with(facingCondition(facing).term(ArchiveBlock.FORMED, true).term(ArchiveBlock.FRAME_TOP, true)
                    .term(ArchiveBlock.FRAME_LEFT, true), plainVariant("archive_frame_top_left").with(rotation));
            generator.with(facingCondition(facing).term(ArchiveBlock.FORMED, true).term(ArchiveBlock.FRAME_TOP, true)
                    .term(ArchiveBlock.FRAME_RIGHT, true), plainVariant("archive_frame_top_right").with(rotation));
            generator.with(facingCondition(facing).term(ArchiveBlock.FORMED, true).term(ArchiveBlock.FRAME_BOTTOM, true)
                    .term(ArchiveBlock.FRAME_LEFT, true), plainVariant("archive_frame_bottom_left").with(rotation));
            generator.with(facingCondition(facing).term(ArchiveBlock.FORMED, true).term(ArchiveBlock.FRAME_BOTTOM, true)
                    .term(ArchiveBlock.FRAME_RIGHT, true), plainVariant("archive_frame_bottom_right").with(rotation));
            generator.with(facingCondition(facing).term(ArchiveIndexBlock.ACTIVE, true), plainVariant("archive_index_glow").with(rotation));
        }
        blockModels.blockStateOutput.accept(generator);
    }

    /**
     * The work mat is modelled for north, with its long side across the front, and turns to its facing.
     */
    private static void workMatBlockState(BlockModelGenerators blockModels, Block block) {
        MultiPartGenerator generator = MultiPartGenerator.multiPart(block);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            generator.with(facingCondition(facing), plainVariant("work_mat").with(yRotation(facing)));
        }
        blockModels.blockStateOutput.accept(generator);
    }

    /**
     * The scribal orrery is modelled for north and turns to its facing. The world draws only the static base; the moving parts are standalone
     * models registered by the client, so the blockstate does not select a part.
     */
    private static void orreryBlockState(BlockModelGenerators blockModels, Block block) {
        MultiPartGenerator generator = MultiPartGenerator.multiPart(block);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            generator.with(facingCondition(facing), plainVariant("scribal_orrery").with(yRotation(facing)));
        }
        blockModels.blockStateOutput.accept(generator);
    }

    /**
     * A water clock is modelled for north and turns to its facing. The world draws the static body from the blockstate model; the moving water,
     * float, gear and glow are drawn by the block entity renderer from standalone models.
     */
    private static void waterClockBlockState(BlockModelGenerators blockModels, Block block) {
        MultiPartGenerator generator = MultiPartGenerator.multiPart(block);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            generator.with(facingCondition(facing), plainVariant("water_clock").with(yRotation(facing)));
        }
        blockModels.blockStateOutput.accept(generator);
    }

    /**
     * An astrolabe ring is modelled for north and turns to its facing. The world draws only the empty static model (it carries the break particle);
     * the ring, its bead and its glow are drawn by the block entity renderer from standalone models.
     */
    private static void ringBlockState(BlockModelGenerators blockModels, Block block) {
        MultiPartGenerator generator = MultiPartGenerator.multiPart(block);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            generator.with(facingCondition(facing), plainVariant("astrolabe_ring_static").with(yRotation(facing)));
        }
        blockModels.blockStateOutput.accept(generator);
    }

    /**
     * The slate pillar picks its model by how it connects vertically.
     */
    private static void slatePillarBlockState(BlockModelGenerators blockModels, Block block) {
        MultiPartGenerator generator = MultiPartGenerator.multiPart(block);
        generator.with(new ConditionBuilder().term(SlatePillarBlock.PART, SlatePillarBlock.PillarPart.SINGLE), plainVariant("slate_pillar"));
        generator.with(new ConditionBuilder().term(SlatePillarBlock.PART, SlatePillarBlock.PillarPart.BASE), plainVariant("slate_pillar_base"));
        generator.with(new ConditionBuilder().term(SlatePillarBlock.PART, SlatePillarBlock.PillarPart.SHAFT), plainVariant("slate_pillar_shaft"));
        generator.with(new ConditionBuilder().term(SlatePillarBlock.PART, SlatePillarBlock.PillarPart.CAPITAL), plainVariant("slate_pillar_capital"));
        blockModels.blockStateOutput.accept(generator);
    }

    /**
     * Each slate relief is a plain cube with its own fixed carving.
     */
    private static void slateReliefBlock(BlockModelGenerators blockModels, ItemModelGenerators itemModels, Block block, Item item, String model) {
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, plainVariant(model)));
        itemModels.itemModelOutput.accept(item, ItemModelUtils.plainModel(PrincipiaMagica.loc("block/" + model)));
    }

        /**
     * A seal is modelled for north, with its front at north, and turns to its facing. Both kinds share the more mark. The inverted badge is the
     * item seal's only, so only its block has that state.
     */
    private static void sealBlockState(BlockModelGenerators blockModels, Block block, SealKind kind) {
        MultiPartGenerator generator = MultiPartGenerator.multiPart(block);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            generator.with(facingCondition(facing), plainVariant(kind.id()).with(yRotation(facing)));
            generator.with(facingCondition(facing).term(SealBlock.MORE, true), plainVariant("clay_seal_more").with(yRotation(facing)));
            if (kind == SealKind.ITEMS) {
                generator.with(facingCondition(facing).term(SealBlock.INVERTED, true), plainVariant("clay_seal_inverted").with(yRotation(facing)));
            }
        }
        blockModels.blockStateOutput.accept(generator);
    }

    private static void alembicBlockState(BlockModelGenerators blockModels, Block block) {
        MultiPartGenerator generator = MultiPartGenerator.multiPart(block);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            generator.with(facingCondition(facing), plainVariant("alembic").with(alembicRotation(facing)));
        }
        blockModels.blockStateOutput.accept(generator);
    }

    private static VariantMutator alembicRotation(Direction facing) {
        return switch (facing) {
            case SOUTH -> BlockModelGenerators.Y_ROT_90;
            case WEST -> BlockModelGenerators.Y_ROT_180;
            case NORTH -> BlockModelGenerators.Y_ROT_270;
            default -> BlockModelGenerators.NOP;
        };
    }

    /**
     * The model is rotated by facing and picked by OPEN, so each facing gets its own parts.
     */
    /**
     * The vessel tap: open or closed, turned to its facing.
     */
    private static void vesselTapBlockState(BlockModelGenerators blockModels, Block block) {
        MultiPartGenerator generator = MultiPartGenerator.multiPart(block);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VariantMutator rotation = yRotation(facing);
            generator.with(facingCondition(facing).term(BlockStateProperties.OPEN, false), plainVariant("vessel_tap_closed").with(rotation));
            generator.with(facingCondition(facing).term(BlockStateProperties.OPEN, true), plainVariant("vessel_tap_open").with(rotation));
        }
        blockModels.blockStateOutput.accept(generator);
    }

    /**
     * The 1×2 Anointing Basin (Imbuing Trough): the lower half is its core, four walls (notched where a spout sits), and the
     * rear crane post turned to its facing. The upper half is the pouring arch turned to the same facing.
     */
    private static void imbuingTroughBlockState(BlockModelGenerators blockModels, Block block) {
        MultiPartGenerator generator = MultiPartGenerator.multiPart(block);
        generator.with(new ConditionBuilder().term(ImbuingTroughBlock.HALF, DoubleBlockHalf.LOWER), plainVariant("imbuing_trough_core"));
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BooleanProperty spout = ImbuingTroughBlock.spoutProperty(side);
            generator.with(new ConditionBuilder().term(ImbuingTroughBlock.HALF, DoubleBlockHalf.LOWER).term(spout, false),
                    plainVariant("imbuing_trough_wall").with(yRotation(side)));
            generator.with(new ConditionBuilder().term(ImbuingTroughBlock.HALF, DoubleBlockHalf.LOWER).term(spout, true),
                    plainVariant("imbuing_trough_wall_notched").with(yRotation(side)));
        }
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VariantMutator rotation = yRotation(facing);
            generator.with(facingCondition(facing).term(ImbuingTroughBlock.HALF, DoubleBlockHalf.LOWER),
                    plainVariant("imbuing_trough_lower_post").with(rotation));
            generator.with(facingCondition(facing).term(ImbuingTroughBlock.HALF, DoubleBlockHalf.UPPER),
                    plainVariant("imbuing_trough_upper").with(rotation));
        }
        blockModels.blockStateOutput.accept(generator);
    }

    /**
     * The spout is modelled for each kind of host: the slab, and the trough with the trough's colours. Open and closed turn with the facing,
     * as an openable block does.
     */
    private static void spoutBlockState(BlockModelGenerators blockModels, Block block) {
        MultiPartGenerator generator = MultiPartGenerator.multiPart(block);
        for (SpoutHostKind host : SpoutHostKind.values()) {
            String closedName = switch (host) {
                case SLAB -> "libation_spout_off";
                case TROUGH -> "libation_spout_off_mid_trough";
            };
            String openName = switch (host) {
                case SLAB -> "libation_spout_on";
                case TROUGH -> "libation_spout_on_mid_trough";
            };
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                VariantMutator rotation = yRotation(facing);
                generator.with(facingCondition(facing).term(BlockStateProperties.OPEN, false).term(LibationSpoutBlock.HOST, host),
                        plainVariant(closedName).with(rotation));
                generator.with(facingCondition(facing).term(BlockStateProperties.OPEN, true).term(LibationSpoutBlock.HOST, host),
                        plainVariant(openName).with(rotation));
            }
        }
        blockModels.blockStateOutput.accept(generator);
    }

    /**
     * The core has its exit plate while a receiver is below it. Each side is an open arm when connected, and a closed wall otherwise. The
     * side parts are modelled for north and turned to their side. An empty side is closed by a wall, a sealed side by a clay plug with a cap.
     * A parted side, a sealed side of a parallel run, is closed by the same wall as an empty side.
     */
    private static void channelBlockState(BlockModelGenerators blockModels, Block block) {
        MultiPartGenerator generator = MultiPartGenerator.multiPart(block);
        generator.with(new ConditionBuilder().term(ChannelBlock.EXIT, false), plainVariant("libation_channel_core"));
        generator.with(new ConditionBuilder().term(ChannelBlock.EXIT, true), plainVariant("libation_channel_core_exit"));
        for (Direction side : Direction.Plane.HORIZONTAL) {
            EnumProperty<ChannelSide> property = ChannelBlock.sideProperty(side);
            generator.with(new ConditionBuilder().term(property, ChannelSide.CONNECTED), plainVariant("libation_channel_side").with(yRotation(side)));
            generator.with(new ConditionBuilder().term(property, ChannelSide.NONE), plainVariant("libation_channel_wall").with(yRotation(side)));
            generator.with(new ConditionBuilder().term(property, ChannelSide.PARTED), plainVariant("libation_channel_wall").with(yRotation(side)));
            generator.with(new ConditionBuilder().term(property, ChannelSide.SEALED), plainVariant("libation_channel_sealed").with(yRotation(side)));
        }
        blockModels.blockStateOutput.accept(generator);
    }

    /**
     * The lamp is modelled lit or unlit. The light level is light only and never changes the model.
     */
    private static void glazedLampBlockState(BlockModelGenerators blockModels, Block block) {
        MultiPartGenerator generator = MultiPartGenerator.multiPart(block);
        generator.with(new ConditionBuilder().term(BlockStateProperties.LIT, true), plainVariant("glazed_lamp"));
        generator.with(new ConditionBuilder().term(BlockStateProperties.LIT, false), plainVariant("glazed_lamp_off"));
        blockModels.blockStateOutput.accept(generator);
    }

    private static void censerBlockState(BlockModelGenerators blockModels, Block block) {
        MultiPartGenerator generator = MultiPartGenerator.multiPart(block);
        generator.with(new ConditionBuilder().term(BlockStateProperties.LIT, false), plainVariant("censer"));
        generator.with(new ConditionBuilder().term(BlockStateProperties.LIT, true), plainVariant("censer_lit"));
        blockModels.blockStateOutput.accept(generator);
    }

    /**
     * The gauge is modelled for north, with its host to the south, so it turns to its facing like a spout.
     */
    private static void principleGaugeBlockState(BlockModelGenerators blockModels, Block block) {
        MultiPartGenerator generator = MultiPartGenerator.multiPart(block);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            generator.with(facingCondition(facing), plainVariant("principle_gauge").with(yRotation(facing)));
        }
        blockModels.blockStateOutput.accept(generator);
    }

    private static MultiVariant plainVariant(String name) {
        return BlockModelGenerators.plainVariant(PrincipiaMagica.loc("block/" + name));
    }

    /**
     * The paving in its three looks, weighted six to one to one, so the first look is the common one.
     */
    private static MultiVariant pavingVariants() {
        var common = plainVariant("courtyard_paving").variants().unwrap().get(0).value();
        var second = plainVariant("courtyard_paving_1").variants().unwrap().get(0).value();
        var third = plainVariant("courtyard_paving_2").variants().unwrap().get(0).value();
        return new MultiVariant(WeightedList.of(List.of(new Weighted<>(common, 6), new Weighted<>(second, 1), new Weighted<>(third, 1))));
    }

    private static ConditionBuilder facingCondition(Direction facing) {
        return new ConditionBuilder().term(BlockStateProperties.HORIZONTAL_FACING, facing);
    }

    private static VariantMutator yRotation(Direction facing) {
        return switch (facing) {
            case EAST -> BlockModelGenerators.Y_ROT_90;
            case SOUTH -> BlockModelGenerators.Y_ROT_180;
            case WEST -> BlockModelGenerators.Y_ROT_270;
            default -> BlockModelGenerators.NOP;
        };
    }
}
