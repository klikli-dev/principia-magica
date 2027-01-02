// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.registry;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.archaeology.brush.ScribesBrushItem;
import com.klikli_dev.principiamagica.content.archaeology.relic.EncrustedRelicItem;
import com.klikli_dev.principiamagica.content.archaeology.relic.ostracon.FormulaOstraconItem;
import com.klikli_dev.principiamagica.content.archaeology.relic.ostracon.TeachingOstraconItem;
import com.klikli_dev.principiamagica.content.archaeology.scarab.ScarabData;
import com.klikli_dev.principiamagica.content.archaeology.scarab.SeekingScarabItem;
import com.klikli_dev.principiamagica.content.archaeology.seal.CylinderSealItem;
import com.klikli_dev.principiamagica.content.golem.item.AxiomItem;
import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import com.klikli_dev.principiamagica.content.golem.item.GolemItem;
import com.klikli_dev.principiamagica.content.golem.item.ImprintTabletItem;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.item.QuickenedClayItem;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardBlockItem;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.OrreryBlockItem;
import com.klikli_dev.principiamagica.content.golem.workshop.board.PortableOrderBoardItem;
import com.klikli_dev.principiamagica.content.golem.job.farming.FarmingJob;
import com.klikli_dev.principiamagica.content.golem.job.lumberjack.LumberjackJob;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftingJob;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageJob;
import com.klikli_dev.principiamagica.content.item.NatronPelletsItem;
import com.klikli_dev.principiamagica.content.item.SandalsItem;
import com.klikli_dev.principiamagica.content.item.UnguentSalveItem;
import com.klikli_dev.principiamagica.content.item.book.PrincipiaItem;
import com.klikli_dev.principiamagica.content.kernel.OreKernelItem;
import com.klikli_dev.principiamagica.content.kernel.OreKernels;
import com.klikli_dev.principiamagica.content.libation.gauge.PrincipleGaugeItem;
import com.klikli_dev.principiamagica.content.libation.item.ClayPhialItem;
import com.klikli_dev.principiamagica.content.libation.lamp.GlazedLampItem;
import com.klikli_dev.principiamagica.content.libation.item.LibationSlabBlockItem;
import com.klikli_dev.principiamagica.content.libation.item.VesselBlockItem;
import com.klikli_dev.principiamagica.content.libation.item.NatronSpongeItem;
import com.klikli_dev.principiamagica.content.meridian.block.MeridianObeliskBlockItem;
import com.klikli_dev.principiamagica.content.meridian.item.AegisOfMaatItem;
import com.klikli_dev.principiamagica.content.meridian.item.ElectrumStylusItem;
import com.klikli_dev.principiamagica.content.soil.BlackEarthFarmlandBlock;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaPapyrusItem;
import com.klikli_dev.principiamagica.content.seal.SealItem;
import com.klikli_dev.principiamagica.content.seal.SealKind;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusItem;
import com.klikli_dev.principiamagica.content.stylus.item.StylusCollet;
import com.klikli_dev.principiamagica.content.stylus.item.StylusHandle;
import com.klikli_dev.principiamagica.content.stylus.item.StylusPartItem;
import com.klikli_dev.principiamagica.content.stylus.item.StylusShaft;
import com.klikli_dev.principiamagica.content.stylus.lens.StylusLensItem;
import com.klikli_dev.principiamagica.content.stylus.lens.StylusLensKind;
import com.klikli_dev.principiamagica.content.stylus.pouch.LensPouchItem;
import com.klikli_dev.principiamagica.content.sight.KohlMakeupItem;
import com.klikli_dev.principiamagica.content.sight.SightEffect;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.equipment.ArmorType;
import java.util.List;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ItemRegistry {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(PrincipiaMagica.MODID);

    private static final int WET_AXIOM_STACK_SIZE = 16;
    private static final int MATERIAL_STACK_SIZE = 64;
    private static final int KOHL_STACK_SIZE = 16;
    private static final float KOHL_USE_SECONDS = 1.0F;

    public static final DeferredItem<PrincipiaItem> PRINCIPIA = ITEMS.registerItem("principia", p -> new PrincipiaItem(p.stacksTo(1)));

    public static final DeferredItem<GolemItem> GOLEM = ITEMS.registerItem("golem", p -> new GolemItem(p.stacksTo(16)));

    public static final DeferredItem<StylusItem> COPPER_STYLUS = ITEMS.registerItem("copper_stylus",
            p -> new StylusItem(p.stacksTo(1).craftRemainder(selfTemplate("copper_stylus"))));

    /**
     * Scribe's brush, a brass brush that excavates about three times as fast as the vanilla brush. The vanilla brush keeps working.
     */
    public static final DeferredItem<ScribesBrushItem> SCRIBES_BRUSH = ITEMS.registerItem("scribes_brush",
            p -> new ScribesBrushItem(p.durability(ScribesBrushItem.DURABILITY)));

    /**
     * A Principia find from excavation. Its payload is hidden until it is dried on the Drying Slab, see {@link EncrustedRelicItem}.
     */
    public static final DeferredItem<EncrustedRelicItem> ENCRUSTED_RELIC = ITEMS.registerItem("encrusted_relic",
            p -> new EncrustedRelicItem(p.stacksTo(EncrustedRelicItem.STACK_SIZE)));

    /**
     * A teaching ostracon: read in the hand, it teaches the chain of its item.
     */
    public static final DeferredItem<TeachingOstraconItem> TEACHING_OSTRACON = ITEMS.registerItem("teaching_ostracon",
            p -> new TeachingOstraconItem(p.stacksTo(TeachingOstraconItem.STACK_SIZE)));

    /**
     * A formula ostracon: a carved chain, poured in the offering slot of the Scribe's Desk like a clay phial.
     */
    public static final DeferredItem<FormulaOstraconItem> FORMULA_OSTRACON = ITEMS.registerItem("formula_ostracon",
            p -> new FormulaOstraconItem(p.stacksTo(FormulaOstraconItem.STACK_SIZE)));

    /**
     * A cylinder seal: a limited-charge item attuned to a family or polarity, which probes the open gaps of a papyrus at the Scribe's Desk.
     */
    public static final DeferredItem<CylinderSealItem> CYLINDER_SEAL = ITEMS.registerItem("cylinder_seal",
            p -> new CylinderSealItem(p.stacksTo(1)));

    public static final DeferredItem<ImprintTabletItem> IMPRINT_TABLET = ITEMS.registerItem("imprint_tablet",
            p -> new ImprintTabletItem(p.stacksTo(1)));

    public static final DeferredItem<LibationSlabBlockItem> LIBATION_SLAB = ITEMS.registerItem("libation_slab", p -> new LibationSlabBlockItem(BlockRegistry.LIBATION_SLAB.get(), p));

    public static final DeferredItem<BlockItem> LIBATION_SPOUT = ITEMS.registerSimpleBlockItem("libation_spout", BlockRegistry.LIBATION_SPOUT);

    public static final DeferredItem<BlockItem> VESSEL_TAP = ITEMS.registerSimpleBlockItem("vessel_tap", BlockRegistry.VESSEL_TAP);

    public static final DeferredItem<BlockItem> IMBUING_TROUGH = ITEMS.registerSimpleBlockItem("imbuing_trough", BlockRegistry.IMBUING_TROUGH);

    public static final DeferredItem<VesselBlockItem> WABET_BASIN = ITEMS.registerItem("wabet_basin", p -> new VesselBlockItem(BlockRegistry.WABET_BASIN.get(), p));

    public static final DeferredItem<VesselBlockItem> STEEPING_JAR = ITEMS.registerItem("steeping_jar", p -> new VesselBlockItem(BlockRegistry.STEEPING_JAR.get(), p));

    public static final DeferredItem<BlockItem> DRYING_SLAB = ITEMS.registerSimpleBlockItem("drying_slab", BlockRegistry.DRYING_SLAB);
    public static final DeferredItem<VesselBlockItem> ALEMBIC = ITEMS.registerItem("alembic", p -> new VesselBlockItem(BlockRegistry.ALEMBIC.get(), p));
    public static final DeferredItem<VesselBlockItem> NATRON_BED = ITEMS.registerItem("natron_bed", p -> new VesselBlockItem(BlockRegistry.NATRON_BED.get(), p));
    public static final DeferredItem<VesselBlockItem> STORAGE_JAR = ITEMS.registerItem("storage_jar", p -> new VesselBlockItem(BlockRegistry.STORAGE_JAR.get(), p));
    public static final DeferredItem<VesselBlockItem> LIBATION_CHANNEL = ITEMS.registerItem("libation_channel", p -> new VesselBlockItem(BlockRegistry.LIBATION_CHANNEL.get(), p));

    public static final DeferredItem<VesselBlockItem> LIBATION_LIFT = ITEMS.registerItem("libation_lift", p -> new VesselBlockItem(BlockRegistry.LIBATION_LIFT.get(), p));

    public static final DeferredItem<BlockItem> LIBATION_RISER = ITEMS.registerSimpleBlockItem("libation_riser", BlockRegistry.LIBATION_RISER);
    public static final DeferredItem<VesselBlockItem> DREGS_JAR = ITEMS.registerItem("dregs_jar", p -> new VesselBlockItem(BlockRegistry.DREGS_JAR.get(), p));

    public static final DeferredItem<VesselBlockItem> NEMSET_JAR = ITEMS.registerItem("nemset_jar", p -> new VesselBlockItem(BlockRegistry.NEMSET_JAR.get(), p));

    public static final DeferredItem<VesselBlockItem> LOTUS_VASE = ITEMS.registerItem("lotus_vase", p -> new VesselBlockItem(BlockRegistry.LOTUS_VASE.get(), p));

    public static final DeferredItem<VesselBlockItem> PAPYRUS_VASE = ITEMS.registerItem("papyrus_vase", p -> new VesselBlockItem(BlockRegistry.PAPYRUS_VASE.get(), p));

    public static final DeferredItem<VesselBlockItem> LUSTRAL_BASIN = ITEMS.registerItem("lustral_basin", p -> new VesselBlockItem(BlockRegistry.LUSTRAL_BASIN.get(), p));

    public static final DeferredItem<VesselBlockItem> ABZU_BASIN = ITEMS.registerItem("abzu_basin", p -> new VesselBlockItem(BlockRegistry.ABZU_BASIN.get(), p));

    public static final DeferredItem<VesselBlockItem> FERMENTING_VAT = ITEMS.registerItem("fermenting_vat", p -> new VesselBlockItem(BlockRegistry.FERMENTING_VAT.get(), p));

    public static final DeferredItem<VesselBlockItem> ALABASTER_AMPHORA = ITEMS.registerItem("alabaster_amphora", p -> new VesselBlockItem(BlockRegistry.ALABASTER_AMPHORA.get(), p));

    public static final DeferredItem<VesselBlockItem> ALABASTER_LOTUS_VASE = ITEMS.registerItem("alabaster_lotus_vase", p -> new VesselBlockItem(BlockRegistry.ALABASTER_LOTUS_VASE.get(), p));

    public static final DeferredItem<VesselBlockItem> ALABASTER_PAPYRUS_VASE = ITEMS.registerItem("alabaster_papyrus_vase", p -> new VesselBlockItem(BlockRegistry.ALABASTER_PAPYRUS_VASE.get(), p));

    public static final DeferredItem<VesselBlockItem> SEMA_TABLE = ITEMS.registerItem("sema_table", p -> new VesselBlockItem(BlockRegistry.SEMA_TABLE.get(), p));

    public static final DeferredItem<ClayPhialItem> CLAY_PHIAL = ITEMS.registerItem("clay_phial",
            p -> new ClayPhialItem(p.stacksTo(ClayPhialItem.STACK_SIZE)));

    public static final DeferredItem<Item> UNFIRED_CLAY_PHIAL = registerStackable("unfired_clay_phial", ClayPhialItem.STACK_SIZE);

    /**
     * Dummy items that only exist to be drawn by the clay phial renderer. They are not in any creative tab.
     */
    public static final DeferredItem<Item> CLAY_PHIAL_OPEN_ICON = ITEMS.registerItem("clay_phial_open_icon", Item::new);

    public static final DeferredItem<Item> CLAY_PHIAL_LABELED_ICON = ITEMS.registerItem("clay_phial_labeled_icon", Item::new);

    public static final DeferredItem<NatronSpongeItem> NATRON_SPONGE = ITEMS.registerItem("natron_sponge",
            p -> new NatronSpongeItem(p.stacksTo(1)));

    public static final DeferredItem<BlockItem> SCRIBES_DESK = ITEMS.registerSimpleBlockItem("scribes_desk", BlockRegistry.SCRIBES_DESK);

    public static final DeferredItem<BlockItem> CLAY_COFFER = ITEMS.registerSimpleBlockItem("clay_coffer", BlockRegistry.CLAY_COFFER);
    public static final DeferredItem<BlockItem> PITCH_LINED_COFFER = ITEMS.registerSimpleBlockItem("pitch_lined_coffer", BlockRegistry.PITCH_LINED_COFFER);
    public static final DeferredItem<BlockItem> GLAZED_COFFER = ITEMS.registerSimpleBlockItem("glazed_coffer", BlockRegistry.GLAZED_COFFER);
    public static final DeferredItem<BlockItem> ARCHIVE_SLATE = ITEMS.registerSimpleBlockItem("archive_slate", BlockRegistry.ARCHIVE_SLATE);
    public static final DeferredItem<BlockItem> ARCHIVE_INDEX = ITEMS.registerSimpleBlockItem("archive_index", BlockRegistry.ARCHIVE_INDEX);
    public static final DeferredItem<BlockItem> WORK_MAT = ITEMS.registerSimpleBlockItem("work_mat", BlockRegistry.WORK_MAT);
    public static final DeferredItem<BlockItem> SCRIBAL_ORRERY = ITEMS.registerSimpleBlockItem("scribal_orrery", BlockRegistry.SCRIBAL_ORRERY);
    public static final DeferredItem<BlockItem> WATER_CLOCK = ITEMS.registerItem("water_clock",
            p -> new OrreryBlockItem(BlockRegistry.WATER_CLOCK.get(), p.useBlockDescriptionPrefix()));
    public static final DeferredItem<BlockItem> ASTROLABE_RING = ITEMS.registerItem("astrolabe_ring",
            p -> new OrreryBlockItem(BlockRegistry.ASTROLABE_RING.get(), p.useBlockDescriptionPrefix()));
    public static final DeferredItem<BlockItem> SLATE_PILLAR = ITEMS.registerSimpleBlockItem("slate_pillar", BlockRegistry.SLATE_PILLAR);
    public static final DeferredItem<BlockItem> SLATE_RELIEF = ITEMS.registerSimpleBlockItem("slate_relief", BlockRegistry.SLATE_RELIEF);
    public static final DeferredItem<BlockItem> SLATE_RELIEF_INLAID = ITEMS.registerSimpleBlockItem("slate_relief_inlaid", BlockRegistry.SLATE_RELIEF_INLAID);
    public static final DeferredItem<BlockItem> SLATE_RELIEF_GILDED = ITEMS.registerSimpleBlockItem("slate_relief_gilded", BlockRegistry.SLATE_RELIEF_GILDED);
    public static final DeferredItem<BlockItem> COURTYARD_PAVING = ITEMS.registerSimpleBlockItem("courtyard_paving", BlockRegistry.COURTYARD_PAVING);
    public static final DeferredItem<BlockItem> ORDER_BOARD = ITEMS.registerItem("order_board",
            p -> new OrderBoardBlockItem(BlockRegistry.ORDER_BOARD.get(), p.useBlockDescriptionPrefix()));

    /**
     * The handheld order board: bound to one board of a workshop, it opens that board's screen from the inventory, see {@link PortableOrderBoardItem}.
     */
    public static final DeferredItem<PortableOrderBoardItem> PORTABLE_ORDER_BOARD = ITEMS.registerItem("portable_order_board",
            p -> new PortableOrderBoardItem(p.stacksTo(1)));
    public static final DeferredItem<BlockItem> TABLET_SHELF = ITEMS.registerSimpleBlockItem("tablet_shelf", BlockRegistry.TABLET_SHELF);

    public static final DeferredItem<SealItem> CLAY_SEAL = ITEMS.registerItem("clay_seal", p -> new SealItem(BlockRegistry.CLAY_SEAL.get(), SealKind.ITEMS, p));

    public static final DeferredItem<SealItem> CLAY_ATTRIBUTE_SEAL = ITEMS.registerItem("clay_attribute_seal", p -> new SealItem(BlockRegistry.CLAY_ATTRIBUTE_SEAL.get(), SealKind.ATTRIBUTES, p));

    /**
     * A seshta papyrus, one per seshta and player. Not stackable, each papyrus holds its own progress.
     */
    public static final DeferredItem<SeshtaPapyrusItem> SESHTA_PAPYRUS = ITEMS.registerItem("seshta_papyrus",
            p -> new SeshtaPapyrusItem(p.stacksTo(1)));

    public static final DeferredItem<Item> AXIOM_TABLET = registerStackable("axiom_tablet", MATERIAL_STACK_SIZE);

    public static final DeferredItem<QuickenedClayItem> QUICKENED_CLAY = ITEMS.registerItem("quickened_clay", p -> new QuickenedClayItem(p.stacksTo(MATERIAL_STACK_SIZE)));

    /**
     * Natron, crystallised from sand. Crafting ingredient for the Wabet Basin, Natron Bed, Natron Sponge and Seeking Scarab.
     */
    public static final DeferredItem<Item> NATRON = registerStackable("natron", MATERIAL_STACK_SIZE);

    /**
     * Natron pellets, pressed with sugar: eaten, they wash out every harmful effect. Always edible and quick to eat.
     */
    public static final DeferredItem<NatronPelletsItem> NATRON_PELLETS = ITEMS.registerItem("natron_pellets", p -> new NatronPelletsItem(p
            .food(new FoodProperties.Builder().nutrition(0).saturationModifier(0.0F).alwaysEdible().build(),
                    Consumable.builder().consumeSeconds(0.8F).build())));

    /**
     * Pitch, imbued from charcoal with bitumen.
     */
    public static final DeferredItem<Item> PITCH = registerStackable("pitch", MATERIAL_STACK_SIZE);

    /**
     * A cake of pitch, pressed with charcoal: furnace fuel that burns four times as long as coal, also in the Fire Lift.
     */
    public static final DeferredItem<Item> PITCH_CAKE = registerStackable("pitch_cake", MATERIAL_STACK_SIZE);

    /**
     * Rotten flesh stiffened with natron: on the Drying Slab it dries into leather.
     */
    public static final DeferredItem<Item> SALTED_FLESH = registerStackable("salted_flesh", MATERIAL_STACK_SIZE);

    /**
     * Raw meat or fish stiffened with natron, not yet cured: on the Drying Slab it dries into cured meat.
     */
    public static final DeferredItem<Item> SALTED_MEAT = registerStackable("salted_meat", MATERIAL_STACK_SIZE);

    /**
     * Meat cured on the Drying Slab from salted meat: keeps well and eats well.
     */
    public static final DeferredItem<Item> CURED_MEAT = ITEMS.registerItem("cured_meat", p -> new Item(p
            .food(new FoodProperties.Builder().nutrition(6).saturationModifier(1.0F).build())));

    /**
     * Unguent salve, imbued from honeycomb: heals the user and cures poison, or fully repairs the golems around a clicked one.
     */
    public static final DeferredItem<UnguentSalveItem> UNGUENT_SALVE = ITEMS.registerItem("unguent_salve", p -> new UnguentSalveItem(p
            .stacksTo(16)
            .component(DataComponents.CONSUMABLE, Consumable.builder().consumeSeconds(1.6F).build())));

    /**
     * Sandals, imbued from leather boots with a Sap chain: leather protection, a little speed of their own, and more speed, step
     * height and softer falls from the extra principles of their imbuement, see {@link SandalsItem}.
     */
    public static final DeferredItem<SandalsItem> SANDALS = ITEMS.registerItem("sandals",
            p -> new SandalsItem(p.humanoidArmor(SandalsItem.MATERIAL, ArmorType.BOOTS)));

    /**
     * Crude kohl: charcoal and bone meal in an empty clay phial, the early Sight. Anointing the eyes takes about a second, the phial comes back.
     */
    public static final DeferredItem<Item> CRUDE_KOHL = ITEMS.registerItem("crude_kohl", p -> new Item(p
            .stacksTo(KOHL_STACK_SIZE)
            .usingConvertsTo(CLAY_PHIAL.get())
            .component(DataComponents.CONSUMABLE, Consumable.builder()
                    .consumeSeconds(KOHL_USE_SECONDS)
                    .onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffectRegistry.SIGHT, SightEffect.CRUDE_KOHL_DURATION_TICKS)))
                    .build())));

    /**
     * Kohl makeup, imbued in the Imbuing Trough with a kohl chain. It gives the Sight for three minutes. The clay phial comes back.
     */
    public static final DeferredItem<KohlMakeupItem> KOHL_MAKEUP = ITEMS.registerItem("kohl_makeup", p -> new KohlMakeupItem(p
            .stacksTo(KOHL_STACK_SIZE)
            .usingConvertsTo(CLAY_PHIAL.get())
            .component(DataComponents.CONSUMABLE, Consumable.builder()
                    .consumeSeconds(KOHL_USE_SECONDS)
                    .build())));

    /**
     * Brass, the yellowing of copper crystallised with gleam, loam and ash.
     */
    public static final DeferredItem<Item> BRASS_INGOT = registerStackable("brass_ingot", MATERIAL_STACK_SIZE);

    /**
     * A ninth of a brass ingot, for the small parts.
     */
    public static final DeferredItem<Item> BRASS_NUGGET = registerStackable("brass_nugget", MATERIAL_STACK_SIZE);

    public static final DeferredItem<BlockItem> BRASS_BLOCK = ITEMS.registerSimpleBlockItem("brass_block", BlockRegistry.BRASS_BLOCK);

    /**
     * A clay oil lamp before firing. Fired in a furnace or on a campfire it becomes a clay lamp, see the cooking recipes.
     */
    public static final DeferredItem<Item> UNFIRED_CLAY_LAMP = registerStackable("unfired_clay_lamp", MATERIAL_STACK_SIZE);

    /**
     * A fired clay oil lamp: plain, it gives no light. Imbued with a Glaze chain at the Imbuing Trough it becomes a glazed lamp.
     */
    public static final DeferredItem<Item> CLAY_LAMP = registerStackable("clay_lamp", MATERIAL_STACK_SIZE);

    /**
     * The glazed lamp: a placeable oil lamp that lights at level 14, the light of a torch. Its extra principles give it effects and a
     * name of its type, see {@link GlazedLampItem} and {@code LampType}.
     */
    public static final DeferredItem<GlazedLampItem> GLAZED_LAMP = ITEMS.registerItem("glazed_lamp", p -> new GlazedLampItem(BlockRegistry.GLAZED_LAMP.get(), p));

    /**
     * A plain incense cone of charcoal and honeycomb. It burns in a censer without extra principles.
     */
    public static final DeferredItem<Item> INCENSE_CONE = registerStackable("incense_cone", MATERIAL_STACK_SIZE);

    /**
     * An incense cone imbued with a Myrrh chain: its extra principles strengthen the censer it burns in, see {@code CenserBlockEntity}.
     */
    public static final DeferredItem<Item> MYRRH_INCENSE_CONE = registerStackable("myrrh_incense_cone", MATERIAL_STACK_SIZE);

    /**
     * The censer, a clay body on brass feet: burns one incense cone at a time, growing crops and regenerating players around it.
     */
    public static final DeferredItem<BlockItem> CENSER = ITEMS.registerSimpleBlockItem("censer", BlockRegistry.CENSER);

    /**
     * A storage jar imbued with a Mire chain: it seeps water into its tank and streams it to the water receivers within five blocks.
     */
    public static final DeferredItem<BlockItem> SEEP_JAR = ITEMS.registerSimpleBlockItem("seep_jar", BlockRegistry.SEEP_JAR);

    /**
     * A brass gauge for the side of a libation container: fill level, or one principle's share of the chain with a filter.
     */
    public static final DeferredItem<BlockItem> PRINCIPLE_GAUGE = ITEMS.registerItem("principle_gauge",
            p -> new PrincipleGaugeItem(BlockRegistry.PRINCIPLE_GAUGE.get(), p.useBlockDescriptionPrefix()));

    // Meridian Dais & Optics
    public static final DeferredItem<BlockItem> MERIDIAN_DAIS = ITEMS.registerSimpleBlockItem("meridian_dais", BlockRegistry.MERIDIAN_DAIS);
    public static final DeferredItem<BlockItem> CELESTIAL_COLLECTOR = ITEMS.registerSimpleBlockItem("celestial_collector", BlockRegistry.CELESTIAL_COLLECTOR);
    public static final DeferredItem<BlockItem> RELAY_MIRROR = ITEMS.registerSimpleBlockItem("relay_mirror", BlockRegistry.RELAY_MIRROR);
    public static final DeferredItem<BlockItem> ELECTRUM_RELAY_MIRROR = ITEMS.registerSimpleBlockItem("electrum_relay_mirror", BlockRegistry.ELECTRUM_RELAY_MIRROR);
    public static final DeferredItem<BlockItem> LENS_STAND = ITEMS.registerSimpleBlockItem("lens_stand", BlockRegistry.LENS_STAND);
    public static final DeferredItem<BlockItem> LIBATION_PRISM = ITEMS.registerSimpleBlockItem("libation_prism", BlockRegistry.LIBATION_PRISM);
    public static final DeferredItem<BlockItem> ELECTRUM_LIBATION_PRISM = ITEMS.registerSimpleBlockItem("electrum_libation_prism", BlockRegistry.ELECTRUM_LIBATION_PRISM);
    public static final DeferredItem<BlockItem> SPLITTER_PRISM = ITEMS.registerSimpleBlockItem("splitter_prism", BlockRegistry.SPLITTER_PRISM);
    public static final DeferredItem<BlockItem> ALABASTER_OBELISK = ITEMS.registerItem("alabaster_obelisk", p -> new MeridianObeliskBlockItem(BlockRegistry.ALABASTER_OBELISK.get(), p.useBlockDescriptionPrefix()));
    public static final DeferredItem<BlockItem> BRASS_OBELISK = ITEMS.registerItem("brass_obelisk", p -> new MeridianObeliskBlockItem(BlockRegistry.BRASS_OBELISK.get(), p.useBlockDescriptionPrefix()));
    public static final DeferredItem<BlockItem> LAPIS_OBELISK = ITEMS.registerItem("lapis_obelisk", p -> new MeridianObeliskBlockItem(BlockRegistry.LAPIS_OBELISK.get(), p.useBlockDescriptionPrefix()));
    public static final DeferredItem<BlockItem> ELECTRUM_OBELISK = ITEMS.registerItem("electrum_obelisk", p -> new MeridianObeliskBlockItem(BlockRegistry.ELECTRUM_OBELISK.get(), p.useBlockDescriptionPrefix()));
    public static final DeferredItem<BlockItem> SUNFIRE_LAMP = ITEMS.registerSimpleBlockItem("sunfire_lamp", BlockRegistry.SUNFIRE_LAMP);
    public static final DeferredItem<BlockItem> MOONVEIL_LAMP = ITEMS.registerSimpleBlockItem("moonveil_lamp", BlockRegistry.MOONVEIL_LAMP);
    public static final DeferredItem<BlockItem> TRAVEL_ANCHOR = ITEMS.registerItem("travel_anchor",
            p -> new BlockItem(BlockRegistry.TRAVEL_ANCHOR.get(), p.useBlockDescriptionPrefix()));

    // T3 Great Work items
    public static final DeferredItem<Item> ELECTRUM_INGOT = ITEMS.registerSimpleItem("electrum_ingot");
    public static final DeferredItem<Item> ELECTRUM_APERTURE = ITEMS.registerSimpleItem("electrum_aperture", p -> p.stacksTo(1));
    public static final DeferredItem<Item> ELECTRUM_NIB = ITEMS.registerSimpleItem("electrum_nib", p -> p.stacksTo(16));
    public static final DeferredItem<ElectrumStylusItem> ELECTRUM_STYLUS = ITEMS.registerItem("electrum_stylus",
            p -> new ElectrumStylusItem(p.stacksTo(1).craftRemainder(selfTemplate("electrum_stylus"))));
    public static final DeferredItem<AegisOfMaatItem> AEGIS_OF_MAAT = ITEMS.registerItem("aegis_of_maat",
            p -> new AegisOfMaatItem(p.stacksTo(1)));

    // Casting Stylus, Upgrade Parts, Cut Lenses & Lens Pouch (PRINCIPIA-97)
    public static final DeferredItem<CastingStylusItem> CASTING_STYLUS = ITEMS.registerItem("casting_stylus",
            p -> new CastingStylusItem(p.stacksTo(1)));

    public static final DeferredItem<StylusPartItem> BRASS_COLLET = ITEMS.registerItem("brass_collet",
            p -> StylusPartItem.collet(p.stacksTo(16), StylusCollet.BRASS));
    public static final DeferredItem<StylusPartItem> PITCH_WRAPPED_GRIP = ITEMS.registerItem("pitch_wrapped_grip",
            p -> StylusPartItem.handle(p.stacksTo(16), StylusHandle.PITCH));
    public static final DeferredItem<StylusPartItem> SUN_INLAID_BRASS_SHAFT = ITEMS.registerItem("sun_inlaid_brass_shaft",
            p -> StylusPartItem.shaft(p.stacksTo(16), StylusShaft.SUN_BRASS));
    public static final DeferredItem<StylusPartItem> MOON_INLAID_BRASS_SHAFT = ITEMS.registerItem("moon_inlaid_brass_shaft",
            p -> StylusPartItem.shaft(p.stacksTo(16), StylusShaft.MOON_BRASS));
    public static final DeferredItem<StylusPartItem> GLAZED_COLLET = ITEMS.registerItem("glazed_collet",
            p -> StylusPartItem.collet(p.stacksTo(16), StylusCollet.GLAZED));
    public static final DeferredItem<StylusPartItem> QUICKENED_GRIP = ITEMS.registerItem("quickened_grip",
            p -> StylusPartItem.handle(p.stacksTo(16), StylusHandle.QUICKENED));
    public static final DeferredItem<StylusPartItem> ALABASTER_SHAFT = ITEMS.registerItem("alabaster_shaft",
            p -> StylusPartItem.shaft(p.stacksTo(16), StylusShaft.ALABASTER));
    public static final DeferredItem<StylusPartItem> LAPIS_COLLET = ITEMS.registerItem("lapis_collet",
            p -> StylusPartItem.collet(p.stacksTo(16), StylusCollet.LAPIS));
    public static final DeferredItem<StylusPartItem> GILDED_GRIP = ITEMS.registerItem("gilded_grip",
            p -> StylusPartItem.handle(p.stacksTo(16), StylusHandle.GILDED));

    public static final DeferredItem<Item> BLANK_LENS = registerStackable("blank_lens", 16);
    public static final DeferredItem<StylusLensItem> LENS_OF_CLEAVING = ITEMS.registerItem("lens_of_cleaving",
            p -> new StylusLensItem(p.stacksTo(1), StylusLensKind.CLEAVING));
    public static final DeferredItem<StylusLensItem> LENS_OF_SEARING = ITEMS.registerItem("lens_of_searing",
            p -> new StylusLensItem(p.stacksTo(1), StylusLensKind.SEARING));
    public static final DeferredItem<StylusLensItem> LENS_OF_ILLUMINATION = ITEMS.registerItem("lens_of_illumination",
            p -> new StylusLensItem(p.stacksTo(1), StylusLensKind.ILLUMINATION));
    public static final DeferredItem<StylusLensItem> LENS_OF_VERDURE = ITEMS.registerItem("lens_of_verdure",
            p -> new StylusLensItem(p.stacksTo(1), StylusLensKind.VERDURE));
    public static final DeferredItem<StylusLensItem> LENS_OF_PASSAGE = ITEMS.registerItem("lens_of_passage",
            p -> new StylusLensItem(p.stacksTo(1), StylusLensKind.PASSAGE));
    public static final DeferredItem<StylusLensItem> LENS_OF_WARDING = ITEMS.registerItem("lens_of_warding",
            p -> new StylusLensItem(p.stacksTo(1), StylusLensKind.WARDING));
    public static final DeferredItem<StylusLensItem> LENS_OF_MENDING = ITEMS.registerItem("lens_of_mending",
            p -> new StylusLensItem(p.stacksTo(1), StylusLensKind.MENDING));

    public static final DeferredItem<LensPouchItem> LENS_POUCH = ITEMS.registerItem("lens_pouch",
            p -> new LensPouchItem(p.stacksTo(1).component(DataComponentRegistry.LENS_POUCH_AUTO_SLIP.get(), true)));

    /**
     * Black earth, dirt imbued with a Loam chain. Tilled with a hoe it becomes farmland that never dries out.
     */
    public static final DeferredItem<BlockItem> BLACK_EARTH = ITEMS.registerSimpleBlockItem("black_earth", BlockRegistry.BLACK_EARTH);

    /**
     * The farmland tilled from black earth, as an item: places the farmland directly (falling back to black earth where the
     * farmland cannot survive, see {@link BlackEarthFarmlandBlock#getStateForPlacement}). Vanilla farmland has no item, this
     * one exists so the farmland is reachable from the creative tab and JEI; breaking it still drops black earth.
     */
    public static final DeferredItem<BlockItem> BLACK_EARTH_FARMLAND = ITEMS.registerSimpleBlockItem("black_earth_farmland", BlockRegistry.BLACK_EARTH_FARMLAND);

    /**
     * Axioms imbued in the trough, before they are dried into axioms.
     */
    public static final DeferredItem<Item> WET_AXIOM_OF_HARVEST = registerStackable("wet_axiom_of_harvest", WET_AXIOM_STACK_SIZE);

    public static final DeferredItem<Item> WET_AXIOM_OF_FELLING = registerStackable("wet_axiom_of_felling", WET_AXIOM_STACK_SIZE);

    public static final DeferredItem<Item> WET_AXIOM_OF_STORAGE = registerStackable("wet_axiom_of_storage", WET_AXIOM_STACK_SIZE);

    public static final DeferredItem<Item> WET_AXIOM_OF_CRAFTING = registerStackable("wet_axiom_of_crafting", WET_AXIOM_STACK_SIZE);

    public static final DeferredItem<AxiomItem> AXIOM_OF_HARVEST = ITEMS.registerItem("axiom_of_harvest", p -> new AxiomItem(p.stacksTo(1), FarmingJob.KEY));

    public static final DeferredItem<AxiomItem> AXIOM_OF_FELLING = ITEMS.registerItem("axiom_of_felling", p -> new AxiomItem(p.stacksTo(1), LumberjackJob.KEY));

    public static final DeferredItem<AxiomItem> AXIOM_OF_STORAGE = ITEMS.registerItem("axiom_of_storage", p -> new AxiomItem(p.stacksTo(1), StorageJob.KEY));

    public static final DeferredItem<AxiomItem> AXIOM_OF_CRAFTING = ITEMS.registerItem("axiom_of_crafting", p -> new AxiomItem(p.stacksTo(1), CraftingJob.KEY));

    /**
     * A Recipe Tablet, see {@link RecipeTabletItem}. Blank until a recipe is written on it.
     */
    public static final DeferredItem<RecipeTabletItem> RECIPE_TABLET = ITEMS.registerItem("recipe_tablet", p -> new RecipeTabletItem(p.stacksTo(16)));

    public static final DeferredItem<SeekingScarabItem> SEEKING_SCARAB = ITEMS.registerItem("seeking_scarab",
            p -> new SeekingScarabItem(p.stacksTo(1).component(DataComponentRegistry.SCARAB_DATA.get(), ScarabData.EMPTY)));

    /**
     * The ore kernels, one per metal in {@link OreKernels#METALS}. Crystallised from ore in the Imbuing Trough, smelted into the ingot of the metal.
     */
    public static final List<DeferredItem<OreKernelItem>> ORE_KERNELS = OreKernels.METALS.stream()
            .map(metal -> ITEMS.registerItem(OreKernels.itemName(metal), p -> new OreKernelItem(p.stacksTo(MATERIAL_STACK_SIZE), metal)))
            .toList();

    /**
     * A plain item with the given maximum stack size.
     */
    private static DeferredItem<Item> registerStackable(String name, int maxStackSize) {
        return ITEMS.registerItem(name, p -> new Item(p.stacksTo(maxStackSize)));
    }

    /**
     * Crafting remainder that returns the item itself. The item is not bound yet while its properties are built, so the holder is resolved lazily.
     */
    private static ItemStackTemplate selfTemplate(String name) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, PrincipiaMagica.loc(name));
        return new ItemStackTemplate(DeferredHolder.create(key), 1, DataComponentPatch.EMPTY);
    }
}
