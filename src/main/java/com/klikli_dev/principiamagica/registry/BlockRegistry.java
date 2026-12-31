// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.registry;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.libation.drying.DryingSlabBlock;
import com.klikli_dev.principiamagica.content.libation.gauge.PrincipleGaugeBlock;
import com.klikli_dev.principiamagica.content.libation.incense.CenserBlock;
import com.klikli_dev.principiamagica.content.libation.lamp.GlazedLampBlock;
import com.klikli_dev.principiamagica.content.libation.seep.SeepJarBlock;
import com.klikli_dev.principiamagica.content.libation.slab.LibationSlabBlock;
import com.klikli_dev.principiamagica.content.libation.spout.LibationSpoutBlock;
import com.klikli_dev.principiamagica.content.libation.spout.VesselTapBlock;
import com.klikli_dev.principiamagica.content.libation.sema.SemaTableBlock;
import com.klikli_dev.principiamagica.content.libation.vessel.LotusVaseBlock;
import com.klikli_dev.principiamagica.content.libation.vessel.NemsetJarBlock;
import com.klikli_dev.principiamagica.content.libation.vessel.PapyrusVaseBlock;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlock;
import com.klikli_dev.principiamagica.content.libation.vessel.AlembicBlock;
import com.klikli_dev.principiamagica.content.libation.vessel.NatronBedBlock;
import com.klikli_dev.principiamagica.content.coffer.CofferBlock;
import com.klikli_dev.principiamagica.content.coffer.CofferTier;
import com.klikli_dev.principiamagica.content.golem.workshop.silo.SiloBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.silo.SiloTier;
import com.klikli_dev.principiamagica.content.golem.workshop.desk.PlanningDeskBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.mat.WorkMatBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlock;
import com.klikli_dev.principiamagica.content.seal.SealBlock;
import com.klikli_dev.principiamagica.content.seal.SealKind;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskBlock;
import com.klikli_dev.principiamagica.content.soil.BlackEarthBlock;
import com.klikli_dev.principiamagica.content.soil.BlackEarthFarmlandBlock;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelBlock;
import com.klikli_dev.principiamagica.content.libation.lift.FireLiftBlock;
import com.klikli_dev.principiamagica.content.libation.lift.FireRiserBlock;
import com.klikli_dev.principiamagica.content.libation.vessel.DregsJarBlock;
import com.klikli_dev.principiamagica.content.libation.vessel.StorageJarBlock;
import com.klikli_dev.principiamagica.content.libation.vessel.SteepingJarBlock;
import com.klikli_dev.principiamagica.content.libation.vessel.WabetBasinBlock;
import com.klikli_dev.principiamagica.content.meridian.block.CelestialCollectorBlock;
import com.klikli_dev.principiamagica.content.meridian.block.LensStandBlock;
import com.klikli_dev.principiamagica.content.meridian.block.LibationPrismBlock;
import com.klikli_dev.principiamagica.content.meridian.block.MeridianDaisBlock;
import com.klikli_dev.principiamagica.content.meridian.block.MeridianObeliskBlock;
import com.klikli_dev.principiamagica.content.meridian.block.MoonveilLampBlock;
import com.klikli_dev.principiamagica.content.meridian.block.RelayMirrorBlock;
import com.klikli_dev.principiamagica.content.meridian.block.SplitterPrismBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public class BlockRegistry {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(PrincipiaMagica.MODID);

    /**
     * Bare hands take {@code hardness * 100} ticks, so 0.6 matches breaking planks by hand (3s), and blocks drop their
     * contents regardless of the tool used. The mineable pickaxe tag makes pickaxes faster.
     */
    private static final float HARDNESS = 0.6F;

    public static final DeferredBlock<LibationSlabBlock> LIBATION_SLAB = BLOCKS.registerBlock("libation_slab", LibationSlabBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .strength(HARDNESS, 6.0F)
                    .sound(SoundType.STONE)
                    .noOcclusion());

    public static final DeferredBlock<LibationSpoutBlock> LIBATION_SPOUT = BLOCKS.registerBlock("libation_spout", LibationSpoutBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .strength(HARDNESS, 6.0F)
                    .sound(SoundType.STONE)
                    .noOcclusion()
                    .forceSolidOn());

    public static final DeferredBlock<ChannelBlock> LIBATION_CHANNEL = BLOCKS.registerBlock("libation_channel", ChannelBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .strength(HARDNESS, 6.0F)
                    .sound(SoundType.STONE)
                    .noOcclusion()
                    .forceSolidOn());

    public static final DeferredBlock<FireLiftBlock> LIBATION_LIFT = BLOCKS.registerBlock("libation_lift", FireLiftBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .strength(HARDNESS, 6.0F)
                    .sound(SoundType.STONE)
                    .noOcclusion());

    public static final DeferredBlock<FireRiserBlock> LIBATION_RISER = BLOCKS.registerBlock("libation_riser", FireRiserBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .strength(HARDNESS, 6.0F)
                    .sound(SoundType.STONE)
                    .noOcclusion());

    public static final DeferredBlock<VesselTapBlock> VESSEL_TAP = BLOCKS.registerBlock("vessel_tap", VesselTapBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(HARDNESS, 6.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .forceSolidOn());

    public static final DeferredBlock<ImbuingTroughBlock> IMBUING_TROUGH = BLOCKS.registerBlock("imbuing_trough", ImbuingTroughBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_ORANGE)
                    .strength(HARDNESS, 4.2F)
                    .sound(SoundType.DECORATED_POT)
                    .noOcclusion());

    public static final DeferredBlock<WabetBasinBlock> WABET_BASIN = BLOCKS.registerBlock("wabet_basin", WabetBasinBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SAND)
                    .strength(HARDNESS, 0.8F)
                    .sound(SoundType.STONE)
                    .noOcclusion());

    public static final DeferredBlock<SteepingJarBlock> STEEPING_JAR = BLOCKS.registerBlock("steeping_jar", SteepingJarBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_RED)
                    .strength(HARDNESS, 6.0F)
                    .sound(SoundType.DECORATED_POT)
                    .noOcclusion());

    /**
     * Where seshta papyruses are solved, see {@link ScribesDeskBlock}.
     */
    public static final DeferredBlock<ScribesDeskBlock> SCRIBES_DESK = BLOCKS.registerBlock("scribes_desk", ScribesDeskBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_YELLOW)
                    .strength(2.0F)
                    .sound(SoundType.WOOD)
                    .noOcclusion());

    /**
     * The clay coffers, see {@link CofferBlock}. The tiers share their look and their hardness, clay-like as in vanilla, and differ only in size.
     */
    public static final DeferredBlock<CofferBlock> CLAY_COFFER = BLOCKS.registerBlock("clay_coffer",
            properties -> new CofferBlock(properties, CofferTier.CLAY),
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_ORANGE)
                    .strength(HARDNESS)
                    .sound(SoundType.STONE));

    public static final DeferredBlock<CofferBlock> PITCH_LINED_COFFER = BLOCKS.registerBlock("pitch_lined_coffer",
            properties -> new CofferBlock(properties, CofferTier.PITCH_LINED),
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(HARDNESS)
                    .sound(SoundType.STONE));

    public static final DeferredBlock<CofferBlock> GLAZED_COFFER = BLOCKS.registerBlock("glazed_coffer",
            properties -> new CofferBlock(properties, CofferTier.GLAZED),
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_LIGHT_BLUE)
                    .strength(HARDNESS)
                    .sound(SoundType.STONE));

    /**
     * The silos of a workshop, see {@link SiloBlock}: two blocks high, the contents in the lower half. The tiers share their look and hardness, clay-like
     * as the coffers do, and differ in size.
     */
    public static final DeferredBlock<SiloBlock> CLAY_SILO = BLOCKS.registerBlock("clay_silo",
            properties -> new SiloBlock(properties, SiloTier.CLAY),
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_ORANGE)
                    .strength(HARDNESS)
                    .sound(SoundType.STONE)
                    .noOcclusion());

    public static final DeferredBlock<SiloBlock> PITCH_SILO = BLOCKS.registerBlock("pitch_silo",
            properties -> new SiloBlock(properties, SiloTier.PITCH_LINED),
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(HARDNESS)
                    .sound(SoundType.STONE)
                    .noOcclusion());

    public static final DeferredBlock<SiloBlock> GLAZED_SILO = BLOCKS.registerBlock("glazed_silo",
            properties -> new SiloBlock(properties, SiloTier.GLAZED),
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_LIGHT_BLUE)
                    .strength(HARDNESS)
                    .sound(SoundType.STONE)
                    .noOcclusion());

    /**
     * The work mat of a workshop, see {@link WorkMatBlock}: a flat mat, the seat of one golem.
     */
    public static final DeferredBlock<WorkMatBlock> WORK_MAT = BLOCKS.registerBlock("work_mat", WorkMatBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BROWN)
                    .strength(0.6F)
                    .sound(SoundType.GRASS)
                    .noOcclusion());

    /**
     * The planning desk of a workshop, see {@link PlanningDeskBlock}: a low desk, one block, with no logic.
     */
    public static final DeferredBlock<PlanningDeskBlock> PLANNING_DESK = BLOCKS.registerBlock("planning_desk", PlanningDeskBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_YELLOW)
                    .strength(2.0F)
                    .sound(SoundType.WOOD)
                    .noOcclusion());

    /**
     * The courtyard paving of a workshop: a decorative stone cube, drawn in three looks, see the blockstate.
     */
    public static final DeferredBlock<Block> COURTYARD_PAVING = BLOCKS.registerBlock("courtyard_paving", Block::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .strength(1.5F, 6.0F)
                    .sound(SoundType.STONE));

    /**
     * The order board of a workshop, see {@link OrderBoardBlock}. A thin board on a wall: not a full cube, so it does not occlude.
     */
    public static final DeferredBlock<OrderBoardBlock> ORDER_BOARD = BLOCKS.registerBlock("order_board", OrderBoardBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.0F)
                    .sound(SoundType.WOOD)
                    .noOcclusion());

    /**
     * The tablet shelf of a workshop, holding nine Recipe Tablets, see {@link TabletShelfBlock}. A thin plate on a wall, not a full cube.
     */
    public static final DeferredBlock<TabletShelfBlock> TABLET_SHELF = BLOCKS.registerBlock("tablet_shelf", TabletShelfBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.0F)
                    .sound(SoundType.WOOD)
                    .noOcclusion());

    /**
     * The clay seal, a thin label mounted on a horizontal face of a container, see {@link SealBlock}. It is clay, so it breaks with the rest of the clay.
     */
    public static final DeferredBlock<SealBlock> CLAY_SEAL = BLOCKS.registerBlock("clay_seal", properties -> new SealBlock(SealKind.ITEMS, properties),
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_ORANGE)
                    .strength(HARDNESS)
                    .sound(SoundType.STONE)
                    .noOcclusion()
                    // A flat seal on the front of a container must not block the cell in front of it: golems stand there to reach the container.
                    // Clicks still hit the seal, since the player's target uses the outline shape.
                    .noCollision());

    /**
     * The clay attribute seal, the item seal's twin for attribute rules, see {@link SealBlock}. It is clay too, so it breaks with the rest of the clay.
     */
    public static final DeferredBlock<SealBlock> CLAY_ATTRIBUTE_SEAL = BLOCKS.registerBlock("clay_attribute_seal", properties -> new SealBlock(SealKind.ATTRIBUTES, properties),
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_LIGHT_BLUE)
                    .strength(HARDNESS)
                    .sound(SoundType.STONE)
                    .noOcclusion()
                    // As the item seal: a flat seal must not block the cell in front of a container, and clicks still hit the seal.
                    .noCollision());

    public static final DeferredBlock<AlembicBlock> ALEMBIC = BLOCKS.registerBlock("alembic", AlembicBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_ORANGE)
                    .strength(HARDNESS, 6.0F)
                    .sound(SoundType.DECORATED_POT)
                    .noOcclusion());

    public static final DeferredBlock<NatronBedBlock> NATRON_BED = BLOCKS.registerBlock("natron_bed", NatronBedBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_WHITE)
                    .strength(HARDNESS, 6.0F)
                    .sound(SoundType.STONE)
                    .noOcclusion());

    public static final DeferredBlock<StorageJarBlock> STORAGE_JAR = BLOCKS.registerBlock("storage_jar", StorageJarBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_BROWN)
                    .strength(HARDNESS, 6.0F)
                    .sound(SoundType.DECORATED_POT)
                    .noOcclusion());

    public static final DeferredBlock<NemsetJarBlock> NEMSET_JAR = BLOCKS.registerBlock("nemset_jar", NemsetJarBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_BROWN)
                    .strength(HARDNESS, 6.0F)
                    .sound(SoundType.DECORATED_POT)
                    .noOcclusion());

    public static final DeferredBlock<LotusVaseBlock> LOTUS_VASE = BLOCKS.registerBlock("lotus_vase", LotusVaseBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_CYAN)
                    .strength(HARDNESS, 6.0F)
                    .sound(SoundType.DECORATED_POT)
                    .noOcclusion());

    public static final DeferredBlock<PapyrusVaseBlock> PAPYRUS_VASE = BLOCKS.registerBlock("papyrus_vase", PapyrusVaseBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_GREEN)
                    .strength(HARDNESS, 6.0F)
                    .sound(SoundType.DECORATED_POT)
                    .noOcclusion());

    public static final DeferredBlock<SemaTableBlock> SEMA_TABLE = BLOCKS.registerBlock("sema_table", SemaTableBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SAND)
                    .strength(HARDNESS, 6.0F)
                    .sound(SoundType.DECORATED_POT)
                    .noOcclusion());

    public static final DeferredBlock<DregsJarBlock> DREGS_JAR = BLOCKS.registerBlock("dregs_jar", DregsJarBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_BLACK)
                    .strength(HARDNESS, 6.0F)
                    .sound(SoundType.DECORATED_POT)
                    .noOcclusion());

    public static final DeferredBlock<DryingSlabBlock> DRYING_SLAB = BLOCKS.registerBlock("drying_slab", DryingSlabBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SAND)
                    .strength(HARDNESS, 0.8F)
                    .sound(SoundType.STONE)
                    .noOcclusion()
                    .forceSolidOn());

    public static final DeferredBlock<GlazedLampBlock> GLAZED_LAMP = BLOCKS.registerBlock("glazed_lamp", GlazedLampBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLUE)
                    .strength(HARDNESS, 4.2F)
                    .sound(SoundType.DECORATED_POT)
                    .noOcclusion()
                    .lightLevel(GlazedLampBlock::emittedLight));

    public static final DeferredBlock<CenserBlock> CENSER = BLOCKS.registerBlock("censer", CenserBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.GOLD)
                    .strength(HARDNESS, 6.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? 6 : 0));

    public static final DeferredBlock<SeepJarBlock> SEEP_JAR = BLOCKS.registerBlock("seep_jar", SeepJarBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GREEN)
                    .strength(HARDNESS, 6.0F)
                    .sound(SoundType.DECORATED_POT)
                    .noOcclusion());

    public static final DeferredBlock<PrincipleGaugeBlock> PRINCIPLE_GAUGE = BLOCKS.registerBlock("principle_gauge", PrincipleGaugeBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.GOLD)
                    .strength(HARDNESS, 6.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .forceSolidOn());

    /**
     * Black earth, Kemet soil: dirt imbued with Loam. A hoe tills it into {@link BlackEarthFarmlandBlock}.
     */
    public static final DeferredBlock<BlackEarthBlock> BLACK_EARTH = BLOCKS.registerBlock("black_earth", BlackEarthBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DIRT)
                    .strength(0.5F)
                    .sound(SoundType.GRAVEL));

    /**
     * Farmland tilled from black earth. Unlike vanilla farmland it has its own item, so it can be placed directly from the
     * creative tab and shows in JEI; broken, it still drops black earth.
     */
    public static final DeferredBlock<BlackEarthFarmlandBlock> BLACK_EARTH_FARMLAND = BLOCKS.registerBlock("black_earth_farmland", BlackEarthFarmlandBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DIRT)
                    .strength(0.6F)
                    .sound(SoundType.GRAVEL)
                    .randomTicks());

    /**
     * Storage block of brass ingots, with the strength and sound of an iron block. It needs a pickaxe to drop.
     */
    public static final DeferredBlock<Block> BRASS_BLOCK = BLOCKS.registerBlock("brass_block", Block::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.GOLD)
                    .strength(5.0F, 6.0F)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops());

    // --- Meridian Dais & Optical Crafting (T2/T3) ---

    public static final DeferredBlock<MeridianDaisBlock> MERIDIAN_DAIS = BLOCKS.registerBlock("meridian_dais", MeridianDaisBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SAND)
                    .strength(2.0F, 6.0F)
                    .sound(SoundType.STONE)
                    .noOcclusion());

    public static final DeferredBlock<CelestialCollectorBlock> CELESTIAL_COLLECTOR = BLOCKS.registerBlock("celestial_collector", CelestialCollectorBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.GOLD)
                    .strength(1.5F, 6.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion());

    public static final DeferredBlock<RelayMirrorBlock> RELAY_MIRROR = BLOCKS.registerBlock("relay_mirror", RelayMirrorBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SAND)
                    .strength(1.2F, 6.0F)
                    .sound(SoundType.STONE)
                    .noOcclusion());

    public static final DeferredBlock<LensStandBlock> LENS_STAND = BLOCKS.registerBlock("lens_stand", LensStandBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SAND)
                    .strength(1.2F, 6.0F)
                    .sound(SoundType.STONE)
                    .noOcclusion());

    public static final DeferredBlock<LibationPrismBlock> LIBATION_PRISM = BLOCKS.registerBlock("libation_prism", LibationPrismBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.QUARTZ)
                    .strength(1.5F, 6.0F)
                    .sound(SoundType.GLASS)
                    .noOcclusion());

    public static final DeferredBlock<SplitterPrismBlock> SPLITTER_PRISM = BLOCKS.registerBlock("splitter_prism", SplitterPrismBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_CYAN)
                    .strength(1.5F, 6.0F)
                    .sound(SoundType.GLASS)
                    .noOcclusion());

    public static final DeferredBlock<MeridianObeliskBlock> ALABASTER_OBELISK = BLOCKS.registerBlock("alabaster_obelisk",
            props -> new MeridianObeliskBlock(props, MeridianObeliskBlock.Kind.ALABASTER),
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.QUARTZ)
                    .strength(1.8F, 6.0F)
                    .sound(SoundType.STONE));

    public static final DeferredBlock<MeridianObeliskBlock> BRASS_OBELISK = BLOCKS.registerBlock("brass_obelisk",
            props -> new MeridianObeliskBlock(props, MeridianObeliskBlock.Kind.BRASS),
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.GOLD)
                    .strength(2.0F, 6.0F)
                    .sound(SoundType.METAL));

    public static final DeferredBlock<MeridianObeliskBlock> LAPIS_OBELISK = BLOCKS.registerBlock("lapis_obelisk",
            props -> new MeridianObeliskBlock(props, MeridianObeliskBlock.Kind.LAPIS),
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.LAPIS)
                    .strength(1.8F, 6.0F)
                    .sound(SoundType.STONE));

    public static final DeferredBlock<MoonveilLampBlock> MOONVEIL_LAMP = BLOCKS.registerBlock("moonveil_lamp", MoonveilLampBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.LAPIS)
                    .strength(1.0F, 4.2F)
                    .sound(SoundType.GLASS)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? 10 : 0));
}
