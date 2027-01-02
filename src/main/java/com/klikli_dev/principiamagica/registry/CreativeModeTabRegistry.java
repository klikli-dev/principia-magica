// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.registry;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.archaeology.relic.EncrustedRelicItem;
import com.klikli_dev.principiamagica.content.archaeology.relic.ostracon.FormulaOstraconItem;
import com.klikli_dev.principiamagica.content.archaeology.relic.ostracon.TeachingOstraconItem;
import com.klikli_dev.principiamagica.content.archaeology.relic.payload.TeachingOstracon;
import com.klikli_dev.principiamagica.content.archaeology.scarab.SeekingScarabItem;
import com.klikli_dev.principiamagica.content.archaeology.seal.Attunement;
import com.klikli_dev.principiamagica.content.archaeology.seal.CylinderSealItem;
import com.klikli_dev.principiamagica.content.golem.item.GolemItem;
import com.klikli_dev.principiamagica.content.golem.spec.GolemSpec;
import com.klikli_dev.principiamagica.content.kernel.OreKernels;
import com.klikli_dev.principiamagica.content.libation.Offerings;
import com.klikli_dev.principiamagica.content.libation.item.ClayPhialItem;
import com.klikli_dev.principiamagica.content.principle.recipe.ImbuedVariants;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaPapyrusItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class CreativeModeTabRegistry {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, PrincipiaMagica.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> PRINCIPIA_MAGICA = CREATIVE_MODE_TABS.register(PrincipiaMagica.MODID, () -> CreativeModeTab.builder()
            .withTabsBefore(CreativeModeTabs.COMBAT)
            .icon(() -> GolemItem.createStack(GolemSpec.of(GolemMaterialRegistry.WOOD)))
            .title(Component.translatable("itemGroup." + PrincipiaMagica.MODID))
            .displayItems((parameters, output) -> {
                output.accept(GolemItem.createStack(GolemSpec.of(GolemMaterialRegistry.WOOD)));
                output.accept(ItemRegistry.PRINCIPIA.get());
                output.accept(ItemRegistry.LIBATION_SLAB.get());
                output.accept(ItemRegistry.LIBATION_SPOUT.get());
                output.accept(ItemRegistry.LIBATION_CHANNEL.get());
        output.accept(ItemRegistry.LIBATION_LIFT.get());
        output.accept(ItemRegistry.LIBATION_RISER.get());
                output.accept(ItemRegistry.IMBUING_TROUGH.get());
                output.accept(ItemRegistry.WABET_BASIN.get());
                output.accept(ItemRegistry.STEEPING_JAR.get());
                output.accept(ItemRegistry.ALEMBIC.get());
                output.accept(ItemRegistry.SCRIBES_DESK.get());
                output.accept(ItemRegistry.CLAY_COFFER.get());
                output.accept(ItemRegistry.PITCH_LINED_COFFER.get());
                output.accept(ItemRegistry.GLAZED_COFFER.get());
                output.accept(ItemRegistry.ARCHIVE_SLATE.get());
                output.accept(ItemRegistry.ARCHIVE_INDEX.get());
                output.accept(ItemRegistry.WORK_MAT.get());
                output.accept(ItemRegistry.SCRIBAL_ORRERY.get());
                output.accept(ItemRegistry.WATER_CLOCK.get());
                output.accept(ItemRegistry.ASTROLABE_RING.get());
                output.accept(ItemRegistry.SLATE_PILLAR.get());
                output.accept(ItemRegistry.SLATE_RELIEF.get());
                output.accept(ItemRegistry.SLATE_RELIEF_INLAID.get());
                output.accept(ItemRegistry.SLATE_RELIEF_GILDED.get());
                output.accept(ItemRegistry.COURTYARD_PAVING.get());
                output.accept(ItemRegistry.ORDER_BOARD.get());
                output.accept(ItemRegistry.PORTABLE_ORDER_BOARD.get());
                output.accept(ItemRegistry.TABLET_SHELF.get());
                output.accept(ItemRegistry.CLAY_SEAL.get());
                output.accept(ItemRegistry.CLAY_ATTRIBUTE_SEAL.get());
                output.accept(ItemRegistry.NATRON_BED.get());
                output.accept(ItemRegistry.STORAGE_JAR.get());
                output.accept(ItemRegistry.DREGS_JAR.get());
                output.accept(ItemRegistry.NEMSET_JAR.get());
                output.accept(ItemRegistry.LOTUS_VASE.get());
                output.accept(ItemRegistry.PAPYRUS_VASE.get());
                output.accept(ItemRegistry.SEMA_TABLE.get());
                output.accept(ItemRegistry.LUSTRAL_BASIN.get());
                output.accept(ItemRegistry.ABZU_BASIN.get());
                output.accept(ItemRegistry.FERMENTING_VAT.get());
                output.accept(ItemRegistry.ALABASTER_AMPHORA.get());
                output.accept(ItemRegistry.ALABASTER_LOTUS_VASE.get());
                output.accept(ItemRegistry.ALABASTER_PAPYRUS_VASE.get());
                output.accept(ItemRegistry.VESSEL_TAP.get());
                output.accept(ItemRegistry.DRYING_SLAB.get());
                output.accept(ItemRegistry.UNFIRED_CLAY_PHIAL.get());
                output.accept(ItemRegistry.CLAY_PHIAL.get());
                // A full phial of each principle, for testing. Listed after the empty phial, in registry order.
                PrincipiaMagicaRegistries.PRINCIPLE.listElements().forEach(principle -> output.accept(ClayPhialItem.createFilled(principle)));
                output.accept(ItemRegistry.NATRON_SPONGE.get());
                output.accept(ItemRegistry.COPPER_STYLUS.get());
        output.accept(ItemRegistry.SCRIBES_BRUSH.get());
                // The finds of excavation and the research they feed, as working stacks: an encrusted relic holding a teaching
                // ostracon of dirt, that ostracon, a formula ostracon of the dirt chain, and a seal per attunement at full charges.
                // One representative each for the ostraca and the relic, whose payloads are hidden: in the finds every offering
                // item and chain can turn up. The papyruses are unbound, one per seshta in the registry, and bind on first use.
                Offerings.get(Items.DIRT).ifPresent(offering -> {
                    output.accept(EncrustedRelicItem.create(new TeachingOstracon(BuiltInRegistries.ITEM.getKey(Items.DIRT))));
                    output.accept(TeachingOstraconItem.create(BuiltInRegistries.ITEM.getKey(Items.DIRT)));
                    output.accept(FormulaOstraconItem.create(offering.chain()));
                });
                for (Attunement attunement : Attunement.values()) {
                    output.accept(CylinderSealItem.create(attunement));
                }
                parameters.holders().lookupOrThrow(PrincipiaMagicaRegistries.Keys.SESHTA).listElements()
                        .forEach(holder -> output.accept(SeshtaPapyrusItem.unboundTemplate(holder.getKey().identifier()).create()));
                output.accept(ItemRegistry.IMPRINT_TABLET.get());
                output.accept(ItemRegistry.AXIOM_TABLET.get());
                output.accept(ItemRegistry.QUICKENED_CLAY.get());
                output.accept(ItemRegistry.NATRON.get());
                output.accept(ItemRegistry.NATRON_PELLETS.get());
                output.accept(ItemRegistry.SALTED_FLESH.get());
                output.accept(ItemRegistry.SALTED_MEAT.get());
                output.accept(ItemRegistry.CURED_MEAT.get());
                output.accept(ItemRegistry.UNGUENT_SALVE.get());
                acceptVariants(output, ItemRegistry.UNGUENT_SALVE.get());
                output.accept(ItemRegistry.SANDALS.get());
                acceptVariants(output, ItemRegistry.SANDALS.get());
                output.accept(ItemRegistry.PITCH.get());
                output.accept(ItemRegistry.PITCH_CAKE.get());
                output.accept(ItemRegistry.CRUDE_KOHL.get());
                output.accept(ItemRegistry.KOHL_MAKEUP.get());
                acceptVariants(output, ItemRegistry.KOHL_MAKEUP.get());
                output.accept(ItemRegistry.BRASS_INGOT.get());
                output.accept(ItemRegistry.BRASS_NUGGET.get());
                output.accept(ItemRegistry.BRASS_BLOCK.get());
                // Only the ore kernels that a crystallisation makes: a metal without its mod's ores has no kernel to list, see OreKernels.
                for (var kernel : ItemRegistry.ORE_KERNELS) {
                    if (OreKernels.isActive(OreKernels.Side.CLIENT, kernel.get())) {
                        output.accept(kernel.get());
                    }
                }
                output.accept(ItemRegistry.UNFIRED_CLAY_LAMP.get());
                output.accept(ItemRegistry.CLAY_LAMP.get());
                output.accept(ItemRegistry.GLAZED_LAMP.get());
                acceptVariants(output, ItemRegistry.GLAZED_LAMP.get());
                output.accept(ItemRegistry.INCENSE_CONE.get());
                output.accept(ItemRegistry.MYRRH_INCENSE_CONE.get());
                acceptVariants(output, ItemRegistry.MYRRH_INCENSE_CONE.get());
                output.accept(ItemRegistry.CENSER.get());
                output.accept(ItemRegistry.SEEP_JAR.get());
                acceptVariants(output, ItemRegistry.SEEP_JAR.get());
                output.accept(ItemRegistry.PRINCIPLE_GAUGE.get());
                output.accept(ItemRegistry.MERIDIAN_DAIS.get());
                output.accept(ItemRegistry.CELESTIAL_COLLECTOR.get());
                output.accept(ItemRegistry.RELAY_MIRROR.get());
                output.accept(ItemRegistry.ELECTRUM_RELAY_MIRROR.get());
                output.accept(ItemRegistry.LENS_STAND.get());
                output.accept(ItemRegistry.LIBATION_PRISM.get());
                output.accept(ItemRegistry.ELECTRUM_LIBATION_PRISM.get());
                output.accept(ItemRegistry.SPLITTER_PRISM.get());
                output.accept(ItemRegistry.ALABASTER_OBELISK.get());
                output.accept(ItemRegistry.BRASS_OBELISK.get());
                output.accept(ItemRegistry.LAPIS_OBELISK.get());
                output.accept(ItemRegistry.ELECTRUM_OBELISK.get());
                output.accept(ItemRegistry.ELECTRUM_INGOT.get());
                output.accept(ItemRegistry.ELECTRUM_APERTURE.get());
                output.accept(ItemRegistry.ELECTRUM_NIB.get());
                output.accept(ItemRegistry.ELECTRUM_STYLUS.get());
                output.accept(ItemRegistry.AEGIS_OF_MAAT.get());
                output.accept(ItemRegistry.CASTING_STYLUS.get());
                output.accept(ItemRegistry.BRASS_COLLET.get());
                output.accept(ItemRegistry.PITCH_WRAPPED_GRIP.get());
                output.accept(ItemRegistry.SUN_INLAID_BRASS_SHAFT.get());
                output.accept(ItemRegistry.MOON_INLAID_BRASS_SHAFT.get());
                output.accept(ItemRegistry.GLAZED_COLLET.get());
                output.accept(ItemRegistry.QUICKENED_GRIP.get());
                output.accept(ItemRegistry.ALABASTER_SHAFT.get());
                output.accept(ItemRegistry.LAPIS_COLLET.get());
                output.accept(ItemRegistry.GILDED_GRIP.get());
                output.accept(ItemRegistry.BLANK_LENS.get());
                output.accept(ItemRegistry.LENS_OF_CLEAVING.get());
                output.accept(ItemRegistry.LENS_OF_SEARING.get());
                output.accept(ItemRegistry.LENS_OF_ILLUMINATION.get());
                output.accept(ItemRegistry.LENS_OF_VERDURE.get());
                output.accept(ItemRegistry.LENS_OF_PASSAGE.get());
                output.accept(ItemRegistry.LENS_OF_WARDING.get());
                output.accept(ItemRegistry.LENS_OF_MENDING.get());
                output.accept(ItemRegistry.LENS_POUCH.get());
                output.accept(ItemRegistry.TRAVEL_ANCHOR.get());
                output.accept(ItemRegistry.SUNFIRE_LAMP.get());
                output.accept(ItemRegistry.MOONVEIL_LAMP.get());
                output.accept(ItemRegistry.BLACK_EARTH.get());
                output.accept(ItemRegistry.BLACK_EARTH_FARMLAND.get());
                output.accept(ItemRegistry.WET_AXIOM_OF_HARVEST.get());
                acceptVariants(output, ItemRegistry.WET_AXIOM_OF_HARVEST.get());
                output.accept(ItemRegistry.WET_AXIOM_OF_FELLING.get());
                acceptVariants(output, ItemRegistry.WET_AXIOM_OF_FELLING.get());
                output.accept(ItemRegistry.AXIOM_OF_HARVEST.get());
                acceptDriedVariants(output, ItemRegistry.AXIOM_OF_HARVEST.get());
                output.accept(ItemRegistry.AXIOM_OF_FELLING.get());
                acceptDriedVariants(output, ItemRegistry.AXIOM_OF_FELLING.get());
                output.accept(ItemRegistry.WET_AXIOM_OF_STORAGE.get());
                acceptVariants(output, ItemRegistry.WET_AXIOM_OF_STORAGE.get());
                output.accept(ItemRegistry.AXIOM_OF_STORAGE.get());
                acceptDriedVariants(output, ItemRegistry.AXIOM_OF_STORAGE.get());
                output.accept(ItemRegistry.RECIPE_TABLET.get());
        output.accept(ItemRegistry.WET_AXIOM_OF_CRAFTING.get());
                acceptVariants(output, ItemRegistry.WET_AXIOM_OF_CRAFTING.get());
                output.accept(ItemRegistry.AXIOM_OF_CRAFTING.get());
                acceptDriedVariants(output, ItemRegistry.AXIOM_OF_CRAFTING.get());
                output.accept(ItemRegistry.SEEKING_SCARAB.get());
                output.accept(SeekingScarabItem.createCharged());
            }).build());

    /**
     * Accepts every variant of the imbued item right after its base item: for each relevant primal the single and the
     * doubled extra principle, in family order, see {@link ImbuedVariants}.
     */
    private static void acceptVariants(CreativeModeTab.Output output, Item result) {
        ImbuedVariants.families().stream()
                .filter(family -> family.result() == result)
                .findFirst()
                .ifPresent(family -> ImbuedVariants.variantStacks(family).forEach(stack -> output.accept(stack)));
    }

    /**
     * Accepts the dried variants of a dry axiom right after it: the extra principles drying copies from the wet axiom.
     */
    private static void acceptDriedVariants(CreativeModeTab.Output output, Item result) {
        ImbuedVariants.driedVariantStacks().stream()
                .filter(stack -> stack.is(result))
                .forEach(stack -> output.accept(stack));
    }
}
