// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.registry;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.seal.SealBlockEntity;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelBlockEntity;
import com.klikli_dev.principiamagica.content.libation.lift.FireLiftBlockEntity;
import com.klikli_dev.principiamagica.content.libation.lift.FireRiserBlockEntity;
import com.klikli_dev.principiamagica.content.libation.drying.DryingSlabBlockEntity;
import com.klikli_dev.principiamagica.content.libation.gauge.PrincipleGaugeBlockEntity;
import com.klikli_dev.principiamagica.content.libation.incense.CenserBlockEntity;
import com.klikli_dev.principiamagica.content.libation.lamp.GlazedLampBlockEntity;
import com.klikli_dev.principiamagica.content.libation.seep.SeepJarBlockEntity;
import com.klikli_dev.principiamagica.content.libation.slab.LibationSlabBlockEntity;
import com.klikli_dev.principiamagica.content.libation.spout.LibationSpoutBlockEntity;
import com.klikli_dev.principiamagica.content.libation.spout.VesselTapBlockEntity;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlockEntity;
import com.klikli_dev.principiamagica.content.libation.sema.SemaTableBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.BeamVesselBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.FermentingVatBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.optics.SkyLightKind;
import com.klikli_dev.principiamagica.content.coffer.CofferBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveIndexBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveSlateBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.AstrolabeRingBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.ScribalOrreryBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.WaterClockBlockEntity;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselProperties;
import com.klikli_dev.principiamagica.content.meridian.block.CelestialCollectorBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.LensStandBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.LibationPrismBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.MeridianDaisBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.MoonveilLampBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.RelayMirrorBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.SplitterPrismBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.SunfireLampBlockEntity;
import com.klikli_dev.principiamagica.content.stylus.world.SunMoteBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class BlockEntityTypeRegistry {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, PrincipiaMagica.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LibationSlabBlockEntity>> LIBATION_SLAB = BLOCK_ENTITY_TYPES.register("libation_slab",
            () -> new BlockEntityType<>(LibationSlabBlockEntity::new, BlockRegistry.LIBATION_SLAB.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LibationSpoutBlockEntity>> LIBATION_SPOUT = BLOCK_ENTITY_TYPES.register("libation_spout",
            () -> new BlockEntityType<>(LibationSpoutBlockEntity::new, BlockRegistry.LIBATION_SPOUT.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChannelBlockEntity>> LIBATION_CHANNEL = BLOCK_ENTITY_TYPES.register("libation_channel",
            () -> new BlockEntityType<>(ChannelBlockEntity::new, BlockRegistry.LIBATION_CHANNEL.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FireLiftBlockEntity>> FIRE_LIFT = BLOCK_ENTITY_TYPES.register("fire_lift",
            () -> new BlockEntityType<>(FireLiftBlockEntity::new, BlockRegistry.LIBATION_LIFT.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FireRiserBlockEntity>> FIRE_RISER = BLOCK_ENTITY_TYPES.register("fire_riser",
            () -> new BlockEntityType<>(FireRiserBlockEntity::new, BlockRegistry.LIBATION_RISER.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VesselTapBlockEntity>> VESSEL_TAP = BLOCK_ENTITY_TYPES.register("vessel_tap",
            () -> new BlockEntityType<>(VesselTapBlockEntity::new, BlockRegistry.VESSEL_TAP.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ImbuingTroughBlockEntity>> IMBUING_TROUGH = BLOCK_ENTITY_TYPES.register("imbuing_trough",
            () -> new BlockEntityType<>(ImbuingTroughBlockEntity::new, BlockRegistry.IMBUING_TROUGH.get()));

    /**
     * The vessels of both types are the same block entity, configured by their properties. The factories refer to the holders
     * by their qualified names, which is fine because they only run once the registry is filled.
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VesselBlockEntity>> WABET_BASIN = BLOCK_ENTITY_TYPES.register("wabet_basin",
            () -> new BlockEntityType<>((pos, state) -> new VesselBlockEntity(BlockEntityTypeRegistry.WABET_BASIN.get(), pos, state, VesselProperties.WABET_BASIN),
                    BlockRegistry.WABET_BASIN.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VesselBlockEntity>> STEEPING_JAR = BLOCK_ENTITY_TYPES.register("steeping_jar",
            () -> new BlockEntityType<>((pos, state) -> new VesselBlockEntity(BlockEntityTypeRegistry.STEEPING_JAR.get(), pos, state, VesselProperties.STEEPING_JAR),
                    BlockRegistry.STEEPING_JAR.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ScribesDeskBlockEntity>> SCRIBES_DESK = BLOCK_ENTITY_TYPES.register("scribes_desk",
            () -> new BlockEntityType<>(ScribesDeskBlockEntity::new, BlockRegistry.SCRIBES_DESK.get()));

    /**
     * The order board: holds the id of its workshop, see {@link OrderBoardBlockEntity}.
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<OrderBoardBlockEntity>> ORDER_BOARD = BLOCK_ENTITY_TYPES.register("order_board",
            () -> new BlockEntityType<>(OrderBoardBlockEntity::new, BlockRegistry.ORDER_BOARD.get()));

    /**
     * The tablet shelf: nine Recipe Tablets, see {@link TabletShelfBlockEntity}.
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TabletShelfBlockEntity>> TABLET_SHELF = BLOCK_ENTITY_TYPES.register("tablet_shelf",
            () -> new BlockEntityType<>(TabletShelfBlockEntity::new, BlockRegistry.TABLET_SHELF.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CofferBlockEntity>> COFFER = BLOCK_ENTITY_TYPES.register("coffer",
            () -> new BlockEntityType<>(CofferBlockEntity::new,
                    BlockRegistry.CLAY_COFFER.get(), BlockRegistry.PITCH_LINED_COFFER.get(), BlockRegistry.GLAZED_COFFER.get()));

    /**
     * The archive slates: each holds its own nine slots, see {@link ArchiveSlateBlockEntity}.
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ArchiveSlateBlockEntity>> ARCHIVE_SLATE = BLOCK_ENTITY_TYPES.register(
            "archive_slate", () -> new BlockEntityType<>(ArchiveSlateBlockEntity::new, BlockRegistry.ARCHIVE_SLATE.get()));

    /**
     * The archive index: the formed wall's shape, see {@link ArchiveIndexBlockEntity}.
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ArchiveIndexBlockEntity>> ARCHIVE_INDEX = BLOCK_ENTITY_TYPES.register(
            "archive_index", () -> new BlockEntityType<>(ArchiveIndexBlockEntity::new, BlockRegistry.ARCHIVE_INDEX.get()));

    /**
     * The scribal orrery, which keeps the cached scan and the water clock tracking, see {@link ScribalOrreryBlockEntity}.
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ScribalOrreryBlockEntity>> SCRIBAL_ORRERY = BLOCK_ENTITY_TYPES.register(
            "scribal_orrery", () -> new BlockEntityType<>(ScribalOrreryBlockEntity::new, BlockRegistry.SCRIBAL_ORRERY.get()));

    /**
     * A water clock around the orrery, see {@link WaterClockBlockEntity}.
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WaterClockBlockEntity>> WATER_CLOCK = BLOCK_ENTITY_TYPES.register(
            "water_clock", () -> new BlockEntityType<>(WaterClockBlockEntity::new, BlockRegistry.WATER_CLOCK.get()));

    /**
     * An astrolabe ring around the orrery, see {@link AstrolabeRingBlockEntity}.
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AstrolabeRingBlockEntity>> ASTROLABE_RING = BLOCK_ENTITY_TYPES.register(
            "astrolabe_ring", () -> new BlockEntityType<>(AstrolabeRingBlockEntity::new, BlockRegistry.ASTROLABE_RING.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VesselBlockEntity>> ALEMBIC = BLOCK_ENTITY_TYPES.register("alembic",
            () -> new BlockEntityType<>((pos, state) -> new VesselBlockEntity(BlockEntityTypeRegistry.ALEMBIC.get(), pos, state, VesselProperties.ALEMBIC),
                    BlockRegistry.ALEMBIC.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VesselBlockEntity>> NATRON_BED = BLOCK_ENTITY_TYPES.register("natron_bed",
            () -> new BlockEntityType<>((pos, state) -> new VesselBlockEntity(BlockEntityTypeRegistry.NATRON_BED.get(), pos, state, VesselProperties.NATRON_BED),
                    BlockRegistry.NATRON_BED.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VesselBlockEntity>> STORAGE_JAR = BLOCK_ENTITY_TYPES.register("storage_jar",
            () -> new BlockEntityType<>((pos, state) -> new VesselBlockEntity(BlockEntityTypeRegistry.STORAGE_JAR.get(), pos, state, VesselProperties.STORAGE_JAR),
                    BlockRegistry.STORAGE_JAR.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VesselBlockEntity>> DREGS_JAR = BLOCK_ENTITY_TYPES.register("dregs_jar",
            () -> new BlockEntityType<>((pos, state) -> new VesselBlockEntity(BlockEntityTypeRegistry.DREGS_JAR.get(), pos, state, VesselProperties.DREGS_JAR),
                    BlockRegistry.DREGS_JAR.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VesselBlockEntity>> NEMSET_JAR = BLOCK_ENTITY_TYPES.register("nemset_jar",
            () -> new BlockEntityType<>((pos, state) -> new VesselBlockEntity(BlockEntityTypeRegistry.NEMSET_JAR.get(), pos, state,
                    VesselProperties.NEMSET_JAR), BlockRegistry.NEMSET_JAR.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VesselBlockEntity>> LOTUS_VASE = BLOCK_ENTITY_TYPES.register("lotus_vase",
            () -> new BlockEntityType<>((pos, state) -> new VesselBlockEntity(BlockEntityTypeRegistry.LOTUS_VASE.get(), pos, state,
                    VesselProperties.LOTUS_VASE), BlockRegistry.LOTUS_VASE.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VesselBlockEntity>> PAPYRUS_VASE = BLOCK_ENTITY_TYPES.register("papyrus_vase",
            () -> new BlockEntityType<>((pos, state) -> new VesselBlockEntity(BlockEntityTypeRegistry.PAPYRUS_VASE.get(), pos, state,
                    VesselProperties.PAPYRUS_VASE), BlockRegistry.PAPYRUS_VASE.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VesselBlockEntity>> SEMA_TABLE = BLOCK_ENTITY_TYPES.register("sema_table",
            () -> new BlockEntityType<VesselBlockEntity>((pos, state) -> new SemaTableBlockEntity(pos, state), BlockRegistry.SEMA_TABLE.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BeamVesselBlockEntity>> LUSTRAL_BASIN = BLOCK_ENTITY_TYPES.register("lustral_basin",
            () -> new BlockEntityType<>((pos, state) -> new BeamVesselBlockEntity(BlockEntityTypeRegistry.LUSTRAL_BASIN.get(), pos, state,
                    VesselProperties.LUSTRAL_BASIN, SkyLightKind.SOLAR), BlockRegistry.LUSTRAL_BASIN.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BeamVesselBlockEntity>> ABZU_BASIN = BLOCK_ENTITY_TYPES.register("abzu_basin",
            () -> new BlockEntityType<>((pos, state) -> new BeamVesselBlockEntity(BlockEntityTypeRegistry.ABZU_BASIN.get(), pos, state,
                    VesselProperties.ABZU_BASIN, SkyLightKind.LUNAR), BlockRegistry.ABZU_BASIN.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FermentingVatBlockEntity>> FERMENTING_VAT = BLOCK_ENTITY_TYPES.register("fermenting_vat",
            () -> new BlockEntityType<>((pos, state) -> new FermentingVatBlockEntity(BlockEntityTypeRegistry.FERMENTING_VAT.get(), pos, state,
                    VesselProperties.FERMENTING_VAT), BlockRegistry.FERMENTING_VAT.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VesselBlockEntity>> ALABASTER_AMPHORA = BLOCK_ENTITY_TYPES.register("alabaster_amphora",
            () -> new BlockEntityType<>((pos, state) -> new VesselBlockEntity(BlockEntityTypeRegistry.ALABASTER_AMPHORA.get(), pos, state,
                    VesselProperties.ALABASTER_AMPHORA), BlockRegistry.ALABASTER_AMPHORA.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VesselBlockEntity>> ALABASTER_LOTUS_VASE = BLOCK_ENTITY_TYPES.register("alabaster_lotus_vase",
            () -> new BlockEntityType<>((pos, state) -> new VesselBlockEntity(BlockEntityTypeRegistry.ALABASTER_LOTUS_VASE.get(), pos, state,
                    VesselProperties.ALABASTER_LOTUS_VASE), BlockRegistry.ALABASTER_LOTUS_VASE.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VesselBlockEntity>> ALABASTER_PAPYRUS_VASE = BLOCK_ENTITY_TYPES.register("alabaster_papyrus_vase",
            () -> new BlockEntityType<>((pos, state) -> new VesselBlockEntity(BlockEntityTypeRegistry.ALABASTER_PAPYRUS_VASE.get(), pos, state,
                    VesselProperties.ALABASTER_PAPYRUS_VASE), BlockRegistry.ALABASTER_PAPYRUS_VASE.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SealBlockEntity>> SEAL = BLOCK_ENTITY_TYPES.register("seal",
            () -> new BlockEntityType<>(SealBlockEntity::new, BlockRegistry.CLAY_SEAL.get(), BlockRegistry.CLAY_ATTRIBUTE_SEAL.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DryingSlabBlockEntity>> DRYING_SLAB = BLOCK_ENTITY_TYPES.register("drying_slab",
            () -> new BlockEntityType<>(DryingSlabBlockEntity::new, BlockRegistry.DRYING_SLAB.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GlazedLampBlockEntity>> GLAZED_LAMP = BLOCK_ENTITY_TYPES.register("glazed_lamp",
            () -> new BlockEntityType<>(GlazedLampBlockEntity::new, BlockRegistry.GLAZED_LAMP.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SunfireLampBlockEntity>> SUNFIRE_LAMP = BLOCK_ENTITY_TYPES.register("sunfire_lamp",
            () -> new BlockEntityType<>(SunfireLampBlockEntity::new, BlockRegistry.SUNFIRE_LAMP.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MoonveilLampBlockEntity>> MOONVEIL_LAMP = BLOCK_ENTITY_TYPES.register("moonveil_lamp",
            () -> new BlockEntityType<>(MoonveilLampBlockEntity::new, BlockRegistry.MOONVEIL_LAMP.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CenserBlockEntity>> CENSER = BLOCK_ENTITY_TYPES.register("censer",
            () -> new BlockEntityType<>(CenserBlockEntity::new, BlockRegistry.CENSER.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SeepJarBlockEntity>> SEEP_JAR = BLOCK_ENTITY_TYPES.register("seep_jar",
            () -> new BlockEntityType<>(SeepJarBlockEntity::new, BlockRegistry.SEEP_JAR.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PrincipleGaugeBlockEntity>> PRINCIPLE_GAUGE = BLOCK_ENTITY_TYPES.register("principle_gauge",
            () -> new BlockEntityType<>(PrincipleGaugeBlockEntity::new, BlockRegistry.PRINCIPLE_GAUGE.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MeridianDaisBlockEntity>> MERIDIAN_DAIS = BLOCK_ENTITY_TYPES.register("meridian_dais",
            () -> new BlockEntityType<>(MeridianDaisBlockEntity::new, BlockRegistry.MERIDIAN_DAIS.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CelestialCollectorBlockEntity>> CELESTIAL_COLLECTOR = BLOCK_ENTITY_TYPES.register("celestial_collector",
            () -> new BlockEntityType<>(CelestialCollectorBlockEntity::new, BlockRegistry.CELESTIAL_COLLECTOR.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RelayMirrorBlockEntity>> RELAY_MIRROR = BLOCK_ENTITY_TYPES.register("relay_mirror",
            () -> new BlockEntityType<>(RelayMirrorBlockEntity::new, BlockRegistry.RELAY_MIRROR.get(), BlockRegistry.ELECTRUM_RELAY_MIRROR.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LensStandBlockEntity>> LENS_STAND = BLOCK_ENTITY_TYPES.register("lens_stand",
            () -> new BlockEntityType<>(LensStandBlockEntity::new, BlockRegistry.LENS_STAND.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LibationPrismBlockEntity>> LIBATION_PRISM = BLOCK_ENTITY_TYPES.register("libation_prism",
            () -> new BlockEntityType<>(LibationPrismBlockEntity::new, BlockRegistry.LIBATION_PRISM.get(), BlockRegistry.ELECTRUM_LIBATION_PRISM.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SplitterPrismBlockEntity>> SPLITTER_PRISM = BLOCK_ENTITY_TYPES.register("splitter_prism",
            () -> new BlockEntityType<>(SplitterPrismBlockEntity::new, BlockRegistry.SPLITTER_PRISM.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SunMoteBlockEntity>> SUN_MOTE = BLOCK_ENTITY_TYPES.register("sun_mote",
            () -> new BlockEntityType<>(SunMoteBlockEntity::new, BlockRegistry.SUN_MOTE.get()));
}
