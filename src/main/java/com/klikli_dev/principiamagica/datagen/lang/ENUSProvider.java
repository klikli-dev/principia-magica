// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.lang;

import com.klikli_dev.principiamagica.PrincipiaMagicaConstants;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.modonomicon.api.datagen.LanguageProviderCache;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.compat.jade.JadeUids;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.common.data.LanguageProvider;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

public class ENUSProvider extends LanguageProvider implements TooltipLanguageProvider {
    private final LanguageProviderCache langCache;
    private final Set<String> tooltipDescriptions = new HashSet<>();

    @Override
    public void addTooltip(Supplier<? extends Item> key, String tooltip) {
        if (tooltip != null) {
            this.tooltipDescriptions.add(key.get().getDescriptionId());
        }
        TooltipLanguageProvider.super.addTooltip(key, tooltip);
    }

    /**
     * Every item of this mod must carry a base ({@code .tooltip}) tooltip, except the dummy icons that only exist
     * to be drawn by the clay phial renderer and are never obtainable.
     */
    private void verifyEveryItemHasTooltip() {
        Set<Identifier> excluded = Set.of(
                PrincipiaMagica.loc("clay_phial_open_icon"),
                PrincipiaMagica.loc("clay_phial_labeled_icon"));
        List<String> missing = new ArrayList<>();
        for (var entry : BuiltInRegistries.ITEM.entrySet()) {
            Identifier id = entry.getKey().identifier();
            if (!PrincipiaMagica.MODID.equals(id.getNamespace()) || excluded.contains(id)) {
                continue;
            }
            if (!this.tooltipDescriptions.contains(entry.getValue().getDescriptionId())) {
                missing.add(id.toString());
            }
        }
        if (!missing.isEmpty()) {
            throw new IllegalStateException("Items without a .tooltip lang key: " + missing);
        }
    }

    public ENUSProvider(PackOutput packOutput, LanguageProviderCache langCache) {
        super(packOutput, PrincipiaMagica.MODID, "en_us");
        this.langCache = langCache;
    }

    protected String f(String pattern, Object... arguments) {
        return MessageFormat.format(pattern, arguments);
    }

    protected String green(String text) {
        return ChatFormatting.GREEN + text + ChatFormatting.RESET + ChatFormatting.GRAY;
    }

    private void addMisc() {
        this.add(PrincipiaMagicaConstants.I18n.Tooltip.SHOW_EXTENDED, ChatFormatting.GOLD + "[" +
                ChatFormatting.LIGHT_PURPLE + "shift " +
                ChatFormatting.GRAY + "show more" +
                ChatFormatting.GOLD + "]");
        this.add(PrincipiaMagicaConstants.I18n.Tooltip.EXTENDED_HEADING, ChatFormatting.GOLD + "[" +
                ChatFormatting.GRAY + "more" +
                ChatFormatting.GOLD + "]");

        this.add(PrincipiaMagicaConstants.I18n.Tooltip.SHOW_USAGE, ChatFormatting.GOLD + "[" +
                ChatFormatting.LIGHT_PURPLE + "ctrl " +
                ChatFormatting.GRAY + "show usage" +
                ChatFormatting.GOLD + "]");
        this.add(PrincipiaMagicaConstants.I18n.Tooltip.USAGE_HEADING, ChatFormatting.GOLD + "[" +
                ChatFormatting.GRAY + "usage" +
                ChatFormatting.GOLD + "]");
    }

    private void addLibationTooltips() {
        this.addTooltip(ItemRegistry.LIBATION_SLAB,
                "Dissolves offerings into a libation.",
                "Fill with water (1000 mB) and place items on it: it queues up to 8 stacks and dissolves one item every 40 ticks.\nEach dissolved item adds its chain and Ka to the tank, drinking water equal to its volume.",
                this.f("{0} with items to place offerings, {1} with an empty hand to take the last queued stack back.", this.green("Right-Click"), this.green("Right-Click")));
        this.addTooltip(ItemRegistry.LIBATION_SPOUT,
                "Drains a slab, trough or vessel downward.",
                "Set into the side of a libation block above a receiver: while open it drains 25 mB every 10 ticks.\nIt only pours into an empty tank or one already holding the identical chain.",
                this.f("{0} to open or close the spout. Redstone also works it.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.VESSEL_TAP,
                "A brass tap that drains a vessel downward.",
                "Set against a vessel, it drains its libation into the receiver below, 25 mB every 10 ticks.\nA vessel running a pass holds its contents back until the result is ready, like a spout.",
                this.f("{0} to open or close the tap.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.IMBUING_TROUGH,
                "Lays an exact libation chain into an item.",
                "Pour a libation in and place one item: after 200 ticks it imbues only if the chain matches its recipe exactly, link by link.\nCrystallisation also runs here, in the light, taking 400 ticks at full light.",
                this.f("{0} with a clay phial to pour, {0} with an item to put it in, {0} empty-handed to take the result.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.LIBATION_CHANNEL,
                "Carries libation along channels of stone.",
                "Each channel holds a buffer of 4 portions (100 mB) and flows toward its nearest exit; a channel above a receiver drains 25 mB every 10 ticks.\nDifferent chains never mix, and a refused portion stays in the channel.",
                this.f("{0} on a side, empty-handed, to seal or unseal it and cut that connection.", this.green("Sneak-Right-Click")));
        this.addTooltip(ItemRegistry.LIBATION_LIFT,
                "Pumps libation up a column of risers.",
                "Its tank holds 500 mB and the sides of the risers stacked on it are its outlets (up to 8 risers are served).\nWhile fueled it moves 25 mB every 10 ticks to the next outlet that accepts it; redstone pauses it.",
                this.f("{0} with furnace fuel to feed the firebox (pitch cakes burn longest), {0} empty-handed to take fuel back.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.LIBATION_RISER,
                "Passes pumped libation to its sides.",
                "Stack risers on a Fire Lift: the sides of each served riser are outlets the lift pumps to, up to 8 risers high.\nA riser above the served height receives nothing.",
                "Place risers stacked directly on the lift, then set receivers beside the riser heights you need.");
        this.addTooltip(ItemRegistry.PRINCIPLE_GAUGE,
                "Reads a vessel by comparator: fill, or one principle.",
                "Set against a vessel, a comparator reads it: with no filter by fill level (0 to 15), filtered by one principle's share of the chain weight.\nFiltered, the signal is 0 if the chain lacks that principle, else 1 plus 14 times its share.",
                this.f("{0} with a filled clay phial to filter it, {1} empty-handed to clear the filter.", this.green("Right-Click"), this.green("Sneak-Right-Click")));
        this.addTooltip(ItemRegistry.WABET_BASIN,
                "Unites primal pairs into light compounds.",
                "Needs light 9 or more above it and runs at light/15 speed (full at 15). The first neighbouring primal pair unites: Silt+Sap to Loam, Gleam+Ash to Glaze.\n20% of the Ka dissipates in the pass.",
                this.f("{0} with a clay phial to pour libation in or draw it out.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.STEEPING_JAR,
                "Unites primal pairs into dark compounds.",
                "Dark union without light, at twice the base pass time (200%): the first neighbouring primal pair unites: Silt+Sap to Mire, Gleam+Ash to Kohl.\n20% of the Ka dissipates, and its lid closes while a pass runs.",
                this.f("{0} with a clay phial to pour libation in or draw it out.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.ALEMBIC,
                "Distils a chain: first link moves to the end.",
                "Runs at half the base pass time (50%): the first link moves to the end of the chain and settles there, so a chain needs at least two links.\n5% of the Ka dissipates.",
                this.f("{0} with a clay phial to pour libation in or draw it out.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.NATRON_BED,
                "Splits the last link off a chain.",
                "Purification: one unit splits from the last link as a byproduct (Silt, Ash becomes Silt with Ash split off); both parts lose 10% Ka.\nThe byproduct settles into a dregs jar set directly below, or is lost if there is none.",
                this.f("{0} with a clay phial to pour libation in or draw it out.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.STORAGE_JAR,
                "Plain storage for one libation.",
                "Holds up to 2000 mB within the usual vessel limits (4 links, multiplicity 3) and runs no pass.\nAn empty storage jar is also the input a seep jar is imbued from.",
                this.f("{0} with a clay phial to pour libation in or draw it out.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.NEMSET_JAR,
                "A pool that holds one chain only.",
                "Up to 2000 mB of one identical libation and no other chain, within the vessel limits; it runs no pass.\nIts libation drains out through an open spout, a tap or a phial like any vessel.",
                this.f("{0} with a clay phial to pour libation in or draw it out.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.LOTUS_VASE,
                "Base vase of the Sema Table: holds 1000 mB.",
                "Stands beside the table as its base libation: the Sema Table takes 100 mB from it every 40 ticks to join with the addition vase.\nExactly one Lotus Vase may stand beside a table.",
                this.f("Place it beside a {0}, level with the table, and {1} with a clay phial to fill it.", this.green("Sema Table"), this.green("Right-Click")));
        this.addTooltip(ItemRegistry.PAPYRUS_VASE,
                "Addition vase of the Sema Table: holds 1000 mB.",
                "Stands beside the table as its addition libation: the Sema Table takes 100 mB from it every 40 ticks to join with the base vase.\nExactly one Papyrus Vase may stand beside a table.",
                this.f("Place it beside a {0}, level with the table, and {1} with a clay phial to fill it.", this.green("Sema Table"), this.green("Right-Click")));
        this.addTooltip(ItemRegistry.SEMA_TABLE,
                "Joins two libations into one chain.",
                "A Lotus Vase (base) and a Papyrus Vase (addition) must stand as its horizontal neighbours, exactly one of each.\nEvery 40 ticks unpowered it takes 100 mB from each, joins them at the contact point and stores the result (up to 500 mB). No Ka is lost.",
                this.f("{0} with a clay phial to draw the joined libation out. A comparator reads the ready measures of the weaker vase.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.DREGS_JAR,
                "Catches the byproduct a Natron Bed splits off.",
                "Set directly below a Natron Bed, the split-off byproduct settles into this jar instead of being lost.\nIt holds the byproduct chain until it is drawn out like any vessel.",
                this.f("{0} with a clay phial to draw the byproduct out.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.DRYING_SLAB,
                "Dries wet items in the light.",
                "Full speed at light 12 (most drying takes 400 ticks; an encrusted relic takes 1200), slower in dimmer light and not at all in darkness.\nDrying keeps an item imbuement. A kiln light within 4 blocks dries 25% faster per Ash, up to twice as fast.",
                this.f("{0} with an item to place it, {0} empty-handed to take the result.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.GLAZED_LAMP,
                "A lamp that lights at level 12 or more.",
                "Burns without oil at light 12, enough for a drying slab, wabet basin or crystallisation.\nExtra Gleam brightens it (13 with one link, 14 with two); extra Ash makes it a kiln light for Drying Slabs within 4 blocks.",
                "Place it to light the area. Broken and picked up, it keeps its extra principles.");
        this.addTooltip(ItemRegistry.CENSER,
                "Burns incense: crops grow, players heal.",
                "Burns one cone for 2400 ticks (2 minutes) over radius 4: nearby crops grow faster and nearby players regenerate.\nA comparator reads 15 while burning, 0 otherwise.",
                this.f("{0} with an incense cone to light it, {0} empty-handed to douse it and take the cone back.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.SEEP_JAR,
                "Seeps water to every receiver within five blocks.",
                "Seeps 50 mB of water every 20 ticks into a 1000 mB tank and streams it to every water-accepting block within five blocks — a Libation Slab's water slot, a cauldron or a foreign tank, the block below included, never another seep jar.\nReceivers share the water, and a stream of water arcs to each. The water lands only once its stream has flown there, a batch still in flight lands after the stream stops, and water whose receiver is gone or full by then comes back to the tank. Run dry, the jar gathers 100 mB again before it streams, so it sends in batches instead of a trickle. Sap seeps 50% faster per link (75 mB, then 100 mB a cycle); Silt adds 1000 mB capacity per link (2000 mB, then 3000 mB). The tank can only be drawn from, never poured into.",
                this.f("{0} with an empty bucket to draw a full bucket (1000 mB) out of the tank.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.BLACK_EARTH,
                "Dirt imbued with Loam. Till it to farmland.",
                "Dirt imbued with the exact Loam chain (50 Ka) becomes black earth. Loam is the light union of Silt and Sap, made in a wabet basin.\nTilled with a hoe it becomes farmland that never dries out.",
                this.f("{0} with a hoe to till it into farmland.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.BLACK_EARTH_FARMLAND,
                "Farmland that never dries out.",
                "Never dries out, never reverts from trampling, and keeps the moist crop bonus.\nEach random tick has a 1-in-3 chance to grow the crop above one more stage. Broken, it drops black earth.",
                "Till black earth with a hoe to make it, or place it directly. Breaking it drops black earth, not farmland.");
        this.addTooltip(ItemRegistry.BRASS_BLOCK,
                "A storage block of nine brass ingots.",
                "Nine brass ingots craft into this block, and it crafts back into ingots.\nBrass is copper crystallised with Gleam, Loam and Ash in the Imbuing Trough.",
                "Place it as a dense block of brass, or craft it back into nine ingots.");
    }

    private void addPhialAndMaterialTooltips() {
        this.addTooltip(ItemRegistry.CLAY_PHIAL,
                "Carries 250 mB of one libation.",
                "A fired phial. Craft unfired phials from clay balls, then smelt, campfire-cook or sun-dry one to fire it.\nStacks to 16 when empty or identically filled.",
                this.f("{0} a slab, trough or vessel to fill from it or pour into it. {1} tops the phial up instead.", this.green("Right-Click"), this.green("Sneak-Right-Click")));
        this.addTooltip(ItemRegistry.UNFIRED_CLAY_PHIAL,
                "Unfired clay phial. Fire it to use it.",
                "Crafted from clay balls. Smelt it, cook it on a campfire, or dry it on a Drying Slab in the light: all three fire it into a clay phial.\nAn unfired phial imbued with the Kohl chain becomes kohl makeup instead.",
                "Smelt it, campfire-cook it, or dry it on a Drying Slab in the light to fire it.");
        this.addTooltip(ItemRegistry.NATRON_SPONGE,
                "Blots a vessel libation away and discards it.",
                "A reusable sponge: its whole libation is blotted out and discarded, and the sponge is kept.\nIt refuses while a vessel pass is in progress, but still clears raw input and other libations.",
                this.f("{0} a vessel to blot out its libation.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.NATRON,
                "Salt of purification, crystallised from sand.",
                "Sand crystallises in the Imbuing Trough in the light with Silt, Ash, Gleam (100 Ka): each sand gives 1 natron.\nUsed to press natron pellets, to salt flesh and meat, and to craft natron sponges and seeking scarabs.",
                "Press pellets, salt flesh and meat, or craft sponges and scarabs with it.");
        this.addTooltip(ItemRegistry.NATRON_PELLETS,
                "Eating washes out every harmful effect.",
                "Two natron and a sugar press into 3 natron pellets.\nEating one (always edible, quick to eat, no nutrition) washes out every harmful effect and leaves helpful ones untouched.",
                this.f("Hold {0} to eat: every harmful effect washes out.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.PITCH,
                "Black sealing pitch, imbued from charcoal.",
                "Charcoal imbued with the exact Bitumen chain (50 Ka) becomes pitch.\nPressed with charcoal into pitch cakes, and used in crafting nemset jars, fire lifts and risers.",
                "Press two pitch with charcoal into a pitch cake.");
        this.addTooltip(ItemRegistry.PITCH_CAKE,
                "Furnace fuel: burns four times as long as coal.",
                "Two pitch pressed with charcoal craft a pitch cake: furnace fuel burning 6400 ticks, four times as long as coal.\nIt leaves no crafting remainder, so a Fire Lift accepts it as fuel too.",
                "Burn it in a furnace, or feed it to a Fire Lift.");
        this.addTooltip(ItemRegistry.SALTED_FLESH,
                "Rotten flesh stiffened with natron.",
                "Rotten flesh crafted with natron becomes salted flesh.\nOn a Drying Slab it dries into leather.",
                "Lay it on a Drying Slab in the light: it dries into leather.");
        this.addTooltip(ItemRegistry.SALTED_MEAT,
                "Raw meat stiffened with natron, not yet cured.",
                "Any raw meat or fish crafted with natron becomes salted meat; it is not edible.\nDried on a Drying Slab it becomes cured meat.",
                "Lay it on a Drying Slab in the light: it dries into cured meat.");
        this.addTooltip(ItemRegistry.CURED_MEAT,
                "Cured meat: a filling food that keeps well.",
                "Salted meat dried on a Drying Slab becomes cured meat (nutrition 6).\nIt keeps well and eats well.",
                "Eat it when hungry.");
        this.addTooltip(ItemRegistry.BRASS_INGOT,
                "Copper crystallised with Gleam, Loam and Ash.",
                "A copper ingot seeded in the trough with the exact Gleam, Loam, Ash chain (250 Ka, in the light) yellows into 1 brass ingot.\nNine ingots make a brass block; one ingot makes nine nuggets.",
                "Craft it into a brass block, or nine nuggets for the small parts.");
        this.addTooltip(ItemRegistry.BRASS_NUGGET,
                "A ninth of a brass ingot, for small parts.",
                "Nine nuggets craft back into a brass ingot.\nBrass is copper crystallised with Gleam, Loam and Ash in the Imbuing Trough.",
                "Craft nine into a brass ingot.");
        this.addTooltip(ItemRegistry.UNFIRED_CLAY_LAMP,
                "A clay oil lamp before firing.",
                "Fired in a furnace or on a campfire it becomes a clay lamp.\nImbued with a Glaze chain at the Imbuing Trough, a fired clay lamp becomes a glazed lamp instead.",
                "Smelt it or campfire-cook it to fire it into a clay lamp.");
        this.addTooltip(ItemRegistry.CLAY_LAMP,
                "A fired clay lamp. Plain, it gives no light.",
                "Imbued in the trough with the exact Glaze chain (100 Ka) it becomes a glazed lamp.\nA plain clay lamp by itself sheds no light at all.",
                "Imbue it with Glaze in the Imbuing Trough to make a glazed lamp.");
        this.addTooltip(ItemRegistry.INCENSE_CONE,
                "A plain incense cone of charcoal and honeycomb.",
                "Charcoal and honeycomb craft 4 plain cones. Burned in a censer (2400 ticks, radius 4) crops nearby grow faster and players nearby regenerate.\nA plain cone carries no extra principles.",
                this.f("{0} a censer with a cone to light it.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.MYRRH_INCENSE_CONE,
                "An incense cone imbued with Myrrh.",
                "A plain cone imbued with the exact Myrrh chain (100 Ka) becomes a myrrh cone.\nMyrrh-chain variants add Sap, Gleam, Silt or Ash effects while the cone burns in a censer.",
                this.f("{0} a censer with a cone to light it.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.QUICKENED_CLAY,
                "Clay quickened with Unguent: the stuff of golems.",
                "A clay ball imbued with the exact Unguent chain (50 Ka) becomes quickened clay.\nIt is the stuff of golem bodies and tablets, and an ingredient of the natron sponge.",
                "Craft golem bodies and tablets from it.");
    }

    private void addWorkAndGolemTooltips() {
        this.addTooltip(ItemRegistry.PRINCIPIA,
                "Your notebook of tablets copied by scribes.",
                "Entries open as you research them: read a parent entry, finish its stages, and the next ones unlock.\nChapters: First Principles, Khemia, Imbued Works, Golems and Lost Knowledge.",
                this.f("{0} to open the book and read its unlocked entries.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.GOLEM,
                "A clay body waiting for a law.",
                "A wooden golem body: 8 health, slowly regenerating 1 health every 10 seconds.\nWithout an axiom it has no purpose: it stays where it stands, or follows if set to follow, and cannot work.",
                this.f("{0} to place it and stand the golem up. {0} a placed golem with an axiom to give it a purpose.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.COPPER_STYLUS,
                "The scribe's tool for golem workplaces.",
                "Marks a workplace between two corners, links supply and deposit containers, and picks a placed golem back up.\nCorners can be picked up, moved, resized and erased. The stylus is a crafting ingredient that recipes return after crafting.",
                this.f("{0} a block for the first corner, then the opposite corner, to carve a footprint.\n{0} containers to cycle their link role: none, supply, deposit, both.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.IMPRINT_TABLET,
                "Copies a golem workplace to another golem.",
                "Crafted from a copper stylus (returned after crafting) and two quickened clay.\nHolds one copied workplace: its footprints and container links.",
                this.f("{0} a golem with the tablet to imprint the copied workplace on it.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.AXIOM_TABLET,
                "A blank law: the tablet axioms are written on.",
                "Crafted from a copper stylus (returned) and quickened clay.\nImbued in the trough with an exact core chain it writes a wet axiom, which dries into an axiom.",
                this.f("{0} it in the Imbuing Trough with Loam, Sap (Harvest) or Shard, Sap (Felling).", this.green("Imbue")));
        this.addTooltip(ItemRegistry.WET_AXIOM_OF_HARVEST,
                "A wet Harvest law, not yet dried.",
                "An axiom tablet imbued with the exact Loam, Sap chain (250 Ka).\nDried on a Drying Slab (400 ticks at full light) it becomes an Axiom of Harvest; extra principles carry through the drying.",
                "Dry it on a Drying Slab in the light, then give the dry axiom to a golem.");
        this.addTooltip(ItemRegistry.WET_AXIOM_OF_FELLING,
                "A wet Felling law, not yet dried.",
                "An axiom tablet imbued with the exact Shard, Sap chain (250 Ka).\nDried on a Drying Slab (400 ticks at full light) it becomes an Axiom of Felling; extra principles carry through the drying.",
                "Dry it on a Drying Slab in the light, then give the dry axiom to a golem.");
        this.addTooltip(ItemRegistry.AXIOM_OF_HARVEST,
                "The law of reaping: tend, harvest, replant.",
                "Given to a placed golem, it tends and harvests crops in its workplace: ripe crops first, then replanting, bone meal where enabled, then tilling, all through linked storage.\nExtra principles add health (Silt), speed (Gleam), yield (Sap) or reach (Ash).",
                this.f("{0} a placed golem with the axiom to give it the Harvest job.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.AXIOM_OF_FELLING,
                "The law of the axe: fell and replant trees.",
                "Given to a placed golem, it fells natural trees in its workplace (only trees whose leaves can still decay, so placed wood is untouched), replants a sapling on each stump, and gathers fallen saplings.\nExtra principles add health (Silt), speed (Gleam), yield (Sap) or reach (Ash).",
                this.f("{0} a placed golem with the axiom to give it the Felling job.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.SANDALS,
                "Leather sandals with a little speed of their own.",
                "Leather boots imbued with the exact Sap chain (100 Ka): leather-like protection and 5% more movement speed while worn.\nExtra Sap, Gleam or Silt links add speed, step height or softer falls.",
                "Wear them on your feet.");
        this.addTooltip(ItemRegistry.UNGUENT_SALVE,
                "A balm that heals you, or whole golems at once.",
                "A honeycomb imbued with the exact Unguent chain (100 Ka), stacking to 16. Using it on yourself (about 1.6 seconds) heals 6 HP and cures Poison.\nVariants heal more, or grant Absorption, on yourself only.",
                this.f("{0} to heal yourself, or {0} a golem to fully heal every golem within 8 blocks.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.CRUDE_KOHL,
                "Crude eye paint: Sight for 1 minute.",
                "Charcoal and bone meal in an empty clay phial; anointing takes about a second and the phial comes back.\nWhile Sight lasts, gaze at things to read what they are made of; suspicious blocks glint through cover.",
                this.f("{0} to apply it: Sight for 1 minute, and the empty phial comes back.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.KOHL_MAKEUP,
                "Imbued kohl: Sight for 3 minutes.",
                "An unfired clay phial imbued with the exact Kohl chain (250 Ka); applying it grants Sight for 3 minutes and returns the empty phial.\nLonger Gleam, Sap or Silt chains add Night Vision, a longer gaze, or sensing nearby ores while Sight lasts.",
                this.f("{0} to apply it: Sight for 3 minutes.", this.green("Right-Click")));
    }

    private void addExcavationAndResearchTooltips() {
        this.addTooltip(ItemRegistry.SCRIBES_BRUSH,
                "A brass brush: excavates about 3x faster.",
                "A stroke every 3 ticks instead of 10 (30 ticks a block instead of 100), and one durability per finished block: 128 blocks.\nBrass, a feather and a stick craft it; the vanilla brush keeps working beside it.",
                this.f("{0} on suspicious sand or gravel to brush out encrusted relics.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.ENCRUSTED_RELIC,
                "A crusty find hiding something inside.",
                "Silt and salt crust it. Dry it on a Drying Slab in the light (1200 ticks at full light, three times a normal drying) and the crust crumbles to reveal what it holds.\nInside waits a teaching ostracon, a formula ostracon, a cylinder seal, or a seshta tablet.",
                "Lay it on a Drying Slab in the light; after 1200 ticks the crust crumbles away.");
        this.addTooltip(ItemRegistry.TEACHING_OSTRACON,
                "Read it to learn an item's principles.",
                "A scribe exercise: read in hand to record a reading of one item you do not know yet, with its whole kin group.\nFound, not crafted, inside encrusted relics. A chain already known refuses it and keeps the ostracon.",
                this.f("{0} it in hand to learn its chain.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.FORMULA_OSTRACON,
                "A carved chain to pour at the Scribe's Desk.",
                "A single-use carved chain from the offerings, leaning toward chains that fit your open gaps.\nFound, not crafted, inside encrusted relics.",
                this.f("Pour it into the offering slot of a {0}, like a filled clay phial.", this.green("Scribe's Desk")));
        this.addTooltip(ItemRegistry.CYLINDER_SEAL,
                "A seal that probes every open gap at once.",
                "Found in encrusted relics, never crafted: 3 charges, attuned to one primal family or one polarity.\nOne charge asks every open gap whether its principle is in the attunement and crosses out every candidate answering wrongly; a question that rules out nothing new keeps its charge.",
                this.f("Set it in the seal slot of a {0}.", this.green("Scribe's Desk")));
        this.addTooltip(ItemRegistry.SEEKING_SCARAB,
                "A beetle that seeks buried ruins.",
                "Crafted from brass, lapis and natron; it holds up to 8 charges. Using it spends one charge and releases a mote toward the nearest unvisited archaeological structure of the chosen kind; sites you have brushed count as visited.\nA failed search spends no charge.",
                this.f("{0} to release it toward the nearest unvisited site of the chosen kind.", this.green("Right-Click")));
        this.addTooltip(ItemRegistry.SESHTA_PAPYRUS,
                "An unfinished seshta text, bound to you.",
                "Solving it at a Scribe's Desk reveals a research fact, a basic maker knowledge such as the Natron seshta.\nWeathered and complete seshta tablets found in relics are this same papyrus under another name: a weathered one starts partly filled, a complete one is already solved.",
                "Place it in a Scribe's Desk to work its gaps. Right-click a solved papyrus in hand to read it and grant its fact.");
        this.addTooltip(ItemRegistry.SCRIBES_DESK,
                "Where seshta papyruses are solved.",
                "Slots for a papyrus, an offering and a seal. Sacrifice items to probe the selected gap, pour filled phials and formula ostraca to fill what fits, and spend readings to fill for good.\nA seal in the seal slot probes every open gap at once instead.",
                this.f("{0} to open the desk, then select a gap before probing or pouring.", this.green("Right-Click")));
    }

    private void addPrinciple(String name, String displayName, String description) {
        this.add("principle." + PrincipiaMagica.MODID + "." + name, displayName);
        this.add("principle." + PrincipiaMagica.MODID + "." + name + ".description", description);
    }

    @Override
    protected void addTranslations() {
        this.add("modmenu.nameTranslation.principiamagica", "Principia Magica");
        this.add("itemGroup.principiamagica", "Principia Magica");
        this.addMisc();

        this.add("block.principiamagica.libation_slab", "Libation Slab");
        this.add("block.principiamagica.libation_spout", "Libation Spout");
        this.add("block.principiamagica.vessel_tap", "Vessel Tap");
        this.add("block.principiamagica.imbuing_trough", "Imbuing Trough");
        this.add("block.principiamagica.wabet_basin", "Wabet Basin");
        this.add("block.principiamagica.steeping_jar", "Steeping Jar");
this.add("block.principiamagica.alembic", "Alembic");
this.add("block.principiamagica.natron_bed", "Natron Bed");
        this.add("block.principiamagica.scribes_desk", "Scribe's Desk");
        this.add("block.principiamagica.dregs_jar", "Dregs Jar");
        this.add("block.principiamagica.nemset_jar", "Nemset Jar");
        this.add("block.principiamagica.lotus_vase", "Lotus Vase");
        this.add("block.principiamagica.papyrus_vase", "Papyrus Vase");
        this.add("block.principiamagica.sema_table", "Sema Table");
        this.add("hud.principiamagica.sema.recipe", "Lotus: %s | Papyrus: %s");
        this.add("hud.principiamagica.sema.vase", "%s %s mB");
        this.add("hud.principiamagica.sema.vase_missing", "no vase");
        this.add("hud.principiamagica.sema.vase_empty", "empty");
        this.add("hud.principiamagica.nothing_to_read", "Nothing to read");
        this.add("hud.principiamagica.sight_preview.none", "Leans to %s");
        this.add("hud.principiamagica.sight_preview.kin", "Leans to %s, kin to an open gap");
        this.add("hud.principiamagica.sight_preview.twin", "Leans to %s, the twin of an open gap");
        this.add("hud.principiamagica.sight_preview.exact", "Leans to %s, the answer to an open gap");
        this.add("hud.principiamagica.sema.progress", "Joining: %s%%");
        this.add("hud.principiamagica.sema.blocked.no_base_vase", "Needs a Lotus Vase beside the table");
        this.add("hud.principiamagica.sema.blocked.too_many_base_vases", "Only one Lotus Vase beside the table");
        this.add("hud.principiamagica.sema.blocked.no_addition_vase", "Needs a Papyrus Vase beside the table");
        this.add("hud.principiamagica.sema.blocked.too_many_addition_vases", "Only one Papyrus Vase beside the table");
        this.add("hud.principiamagica.sema.blocked.measure_both", "Both vases need %s mB");
        this.add("hud.principiamagica.sema.blocked.measure_one", "%s needs %s mB");
        this.add("hud.principiamagica.sema.blocked.too_many_links", "Chains cannot join: too many links");
        this.add("hud.principiamagica.sema.blocked.too_high_multiplicity", "Chains cannot join: a principle repeats too often");
        this.add("hud.principiamagica.sema.blocked.too_much_volume", "Chains cannot join: more than a vessel holds");
        this.add("hud.principiamagica.sema.blocked.output_full", "The output is full");
        this.add("hud.principiamagica.sema.blocked.output_other_chain", "The output holds another chain");
        this.add("hud.principiamagica.sema.blocked.paused_by_redstone", "Paused by redstone");
        this.add("block.principiamagica.libation_channel", "Libation Channel");
        this.add("block.principiamagica.libation_lift", "Fire Lift");
        this.add("block.principiamagica.libation_riser", "Riser");
this.add("block.principiamagica.storage_jar", "Storage Jar");
        this.add("block.principiamagica.drying_slab", "Drying Slab");
        this.add("block.principiamagica.glazed_lamp", "Glazed Lamp");
        this.add("item.principiamagica.unfired_clay_lamp", "Unfired Clay Lamp");
        this.add("item.principiamagica.clay_lamp", "Clay Lamp");
        this.add("block.principiamagica.censer", "Censer");
        this.add("item.principiamagica.incense_cone", "Incense Cone");
        this.add("item.principiamagica.myrrh_incense_cone", "Myrrh Incense Cone");
        this.add("message.principiamagica.censer.occupied", "The censer already burns a cone");
        this.add("block.principiamagica.seep_jar", "Seep Jar");
        this.add("message.principiamagica.seep_jar.not_enough_water", "The seep jar has not seeped a bucket yet");
        this.add("message.principiamagica.seep_jar.extract_only", "The seep jar only gives water, it takes none");
        this.add("block.principiamagica.principle_gauge", "Principle Gauge");
        this.add("message.principiamagica.principle_gauge.filter_set", "Gauge filtered to %s");
        this.add("message.principiamagica.principle_gauge.filter_is", "Gauge filter: %s");
        this.add("message.principiamagica.principle_gauge.filter_cleared", "Gauge filter cleared: it reads the fill level");
        this.add("message.principiamagica.principle_gauge.no_filter", "Gauge filter: none, it reads the fill level");
        this.add("hud.principiamagica.gauge.reading_fill", "Reading: fill level");
        this.add("hud.principiamagica.gauge.reading_filter", "Filter: %s");
        this.add("hud.principiamagica.gauge.signal", "Comparator output: %s");
        this.add("hud.principiamagica.gauge.hint.set_filter", "%s: set filter with a filled clay phial");
        this.add("hud.principiamagica.gauge.hint.set_filter_to", "%s: set filter to %s");
        this.add("hud.principiamagica.gauge.hint.clear_filter", "%s with empty hand: clear filter");
        this.add("block.principiamagica.black_earth", "Black Earth");
        this.add("block.principiamagica.black_earth_farmland", "Black Earth Farmland");

        // Jade's config screen looks up one title per provider UID, every UID in JadeUids.ALL needs one
        this.add(JadeUids.configKey(JadeUids.LIBATION), "Libation");
        this.add("config.principiamagica.block_hud", "Block info in HUD");
        this.add("config.principiamagica.jade_info", "Libation info in Jade");
        this.add("config.principiamagica.sight_eye_scroll_slot", "Scroll to the Sight eye slot");
        this.add("config.principiamagica.eye_slot_anchor", "Sight eye slot position");
        this.add("config.principiamagica.eye_slot_anchor.hotbar_right", "Right of hotbar");
        this.add("config.principiamagica.eye_slot_anchor.hotbar_left", "Left of hotbar");
        this.add("config.principiamagica.eye_slot_anchor.custom", "Custom");
        this.add("config.principiamagica.eye_slot_x", "Sight eye slot X offset");
        this.add("config.principiamagica.eye_slot_y", "Sight eye slot Y offset");
        this.add("config.principiamagica.sight_glint_radius", "Sight glint radius");
        this.add("config.principiamagica.sight_glint_budget", "Sight glint scan budget");
        this.add("config.principiamagica.scarab_line_of_sight_halo", "Seeking Scarab out-of-sight halo");
        this.add("config.principiamagica.show_principle_tooltips", "Principles on item tooltips");
        this.add("config.principiamagica.show_principle_tooltips.always", "Always");
        this.add("config.principiamagica.show_principle_tooltips.when_shift_held", "When Shift is held");
        this.add("config.principiamagica.show_principle_tooltips.never", "Never");

        this.add("key.principiamagica.sight_eye", "Sight Eye");
        this.add("key.category.principiamagica.principia_magica", "Principia Magica");

        this.add("subtitles.principiamagica.libation_slab.pour", "Principles pour");
        this.add("subtitles.principiamagica.libation_slab.dissolve", "Item dissolves");
        this.add("subtitles.principiamagica.libation_slab.place_item", "Item placed");
        this.add("subtitles.principiamagica.libation_slab.take_item", "Item taken");
        this.add("subtitles.principiamagica.libation_spout.open", "Spout opens");
        this.add("subtitles.principiamagica.libation_spout.close", "Spout closes");
        this.add("subtitles.principiamagica.imbuing_trough.imbue", "Item imbues");
        this.add("subtitles.principiamagica.imbuing_trough.place_item", "Item placed");
        this.add("subtitles.principiamagica.imbuing_trough.take_item", "Item taken");
        this.add("subtitles.principiamagica.vessel.tap_open", "Tap opens");
        this.add("subtitles.principiamagica.vessel.tap_close", "Tap closes");
        this.add("subtitles.principiamagica.vessel.cure", "Principles cure");
        this.add("subtitles.principiamagica.sema_table.pour", "Principles pour");
        this.add("subtitles.principiamagica.sema_table.join", "Principles join");
        this.add("subtitles.principiamagica.steeping_jar.lid_close", "Steeping jar closes");
        this.add("subtitles.principiamagica.steeping_jar.lid_open", "Steeping jar opens");
        this.add("subtitles.principiamagica.drying_slab.dried", "Item dries");
        this.add("subtitles.principiamagica.drying_slab.place_item", "Item placed");
        this.add("subtitles.principiamagica.drying_slab.take_item", "Item taken");
        this.add("subtitles.principiamagica.phial.fill", "Phial fills");
        this.add("subtitles.principiamagica.phial.empty", "Phial pours");
        this.add("subtitles.principiamagica.natron_sponge.blot", "Natron sponge blots");
        this.add("subtitles.principiamagica.golem.place", "Golem placed");
        this.add("subtitles.principiamagica.golem.pick_up", "Golem picked up");
        this.add("subtitles.principiamagica.golem.hurt", "Golem hurts");
        this.add("subtitles.principiamagica.golem.death", "Golem shatters");
        this.add("subtitles.principiamagica.golem.heal", "Golem healed");
        this.add("subtitles.principiamagica.golem.axiom_insert", "Axiom inserted");
        this.add("subtitles.principiamagica.golem.axiom_remove", "Axiom removed");
        this.add("subtitles.principiamagica.golem.equip_tool", "Tool equipped");
        this.add("subtitles.principiamagica.golem.pickup_item", "Golem picks up item");
        this.add("subtitles.principiamagica.stylus.select", "Golem selected");
        this.add("subtitles.principiamagica.stylus.deselect", "Golem deselected");
        this.add("subtitles.principiamagica.stylus.carve", "Stylus carves");
        this.add("subtitles.principiamagica.stylus.pick_up_corner", "Corner picked up");
        this.add("subtitles.principiamagica.stylus.adjust_height", "Work area height adjusted");
        this.add("subtitles.principiamagica.stylus.erase", "Work area erased");
        this.add("subtitles.principiamagica.stylus.link_supply", "Supply container linked");
        this.add("subtitles.principiamagica.stylus.link_deposit", "Deposit container linked");
        this.add("subtitles.principiamagica.stylus.link_both", "Container linked");
        this.add("subtitles.principiamagica.stylus.unlink", "Container unlinked");
        this.add("subtitles.principiamagica.stylus.fail", "Stylus fails");
        this.add("subtitles.principiamagica.libation_slab.dissolving", "Item dissolving");
        this.add("subtitles.principiamagica.spout.drip", "Principles drip");
        this.add("subtitles.principiamagica.golem.tool_stow", "Golem stows tool");
        this.add("subtitles.principiamagica.golem.tool_unstow", "Golem draws tool");
        this.add("subtitles.principiamagica.imprint_tablet.copy", "Workplace copied");
        this.add("subtitles.principiamagica.imprint_tablet.paste", "Workplace imprinted");
        this.add("subtitles.principiamagica.imprint_tablet.clear", "Imprint cleared");
        this.add("subtitles.principiamagica.cylinder_seal.impress", "Seal impressed");
        this.add("subtitles.principiamagica.golem.wood.place", "Golem placed");
        this.add("subtitles.principiamagica.golem.wood.pick_up", "Golem picked up");

        this.add("message.principiamagica.libation_slab.not_washable", "Nothing can be washed from this");
        this.add("message.principiamagica.libation_slab.full", "The slab is full");
        this.add("message.principiamagica.libation_slab.water_full", "The slab already holds water");
        this.add("message.principiamagica.libation_slab.water_only", "The slab only takes water");
        this.add("message.principiamagica.libation_slab.no_water", "The slab holds no water");

        this.addPrinciple("silt", "Silt", "Foundation. The weight and permanence of earth, stone and clay.");
        this.addPrinciple("gleam", "Gleam", "Radiance. The clarity of sky, light and polished things.");
        this.addPrinciple("sap", "Sap", "Vitality. The growth and moisture of plants and flesh.");
        this.addPrinciple("ash", "Ash", "Severing. The dryness and edge of things that have ended.");
        this.addPrinciple("loam", "Loam", "Fertile, sun-baked river earth.");
        this.addPrinciple("shard", "Shard", "A kiln-hardened terracotta edge.");
        this.addPrinciple("myrrh", "Myrrh", "A sun-cured golden resin.");
        this.addPrinciple("glaze", "Glaze", "A luminous, glassy coating.");
        this.addPrinciple("mire", "Mire", "Clinging sludge of the bog.");
        this.addPrinciple("bitumen", "Bitumen", "A dark mineral pitch that seals and binds.");
        this.addPrinciple("unguent", "Unguent", "A fermented anointing oil that quickens clay.");
        this.addPrinciple("kohl", "Kohl", "A pigment of soot and minerals.");
        this.addPrinciple("alabaster", "Alabaster", "Translucent stone that holds light in solid mass.");
        this.addPrinciple("marrow", "Marrow", "Living vitality kept in dry bone.");
        this.addPrinciple("faience", "Faience", "A radiant blue-gold ceramic.");
        this.addPrinciple("kyphi", "Kyphi", "Temple incense of great purity.");
        this.addPrinciple("stele", "Stele", "Monumental carved stone.");
        this.addPrinciple("sinew", "Sinew", "Living tissue that binds a body together.");
        this.addPrinciple("brine", "Brine", "Bitter primordial saltwater.");
        this.addPrinciple("veil", "Veil", "Shadowed sight.");

        this.add("item.principiamagica.principia", "Principia");
        this.add("item.principiamagica.axiom_tablet", "Axiom Tablet");
        this.add("item.principiamagica.quickened_clay", "Quickened Clay");
        this.add("item.principiamagica.natron", "Natron");
        this.add("item.principiamagica.natron_pellets", "Natron Pellets");
        this.add("item.principiamagica.salted_flesh", "Salted Flesh");
        this.add("item.principiamagica.salted_meat", "Salted Meat");
        this.add("item.principiamagica.cured_meat", "Cured Meat");
        this.add("item.principiamagica.unguent_salve", "Unguent Salve");
        this.add("item.principiamagica.sandals", "Sandals");
        this.add("item.principiamagica.seshta_papyrus", "Seshta Papyrus");
        this.add("item.principiamagica.weathered_seshta_tablet", "Weathered Seshta Tablet");
        this.add("item.principiamagica.complete_seshta_tablet", "Complete Seshta Tablet");
        this.add("seshta.principiamagica.natron", "Natron");
        this.add("command.principiamagica.readings.add.success", "Read %s and its equivalents for %s");
        this.add("command.principiamagica.readings.add.failure", "Nothing to read: %s has no offering, or was read already");
        this.add("command.principiamagica.readings.remove.success", "Removed the reading of %s for %s");
        this.add("command.principiamagica.readings.remove.failure", "%s was not read");
        this.add("command.principiamagica.readings.clear.success", "Cleared the readings of %s");
        this.add("command.principiamagica.readings.list.success", "Read items of %s: %s");
        this.add("command.principiamagica.readings.list.none", "none");
        this.add("command.principiamagica.readings.fill.success", "Read %s more items for %s");
        this.add("command.principiamagica.readings.reset.success", "Reset the readings and the seshta of %s");
        this.add("command.principiamagica.seshta.unknown", "Unknown seshta: %s");
        this.add("command.principiamagica.seshta.give", "Gave %s a seshta papyrus for %s (seed %s)");
        this.add("command.principiamagica.seshta.random_seed", "random");
        this.add("command.principiamagica.seshta.reset", "Reset %s for %s: its papyrus can be bought again and its book entries are locked");
        this.add("command.principiamagica.seshta.reset_all", "Reset %s seshta for %s");
        this.add("command.principiamagica.relic.give", "Gave %s an encrusted relic, holding %s");
        this.add("command.principiamagica.relic.give_revealed", "Gave %s %s");
        this.add("command.principiamagica.relic.no_candidate", "%s has no candidate of %s right now: seshta tablets need an open seshta");
        this.add("command.principiamagica.relic.unknown_type", "Unknown relic type: %s");
        this.add("command.principiamagica.seal.give", "Gave %s a cylinder seal, %s, with %s of %s charges");
        this.add("command.principiamagica.seal.unknown_attunement", "Unknown attunement: %s");
        this.add("tooltip.principiamagica.seshta_papyrus.subject", "Seshta: %s");
        this.add("tooltip.principiamagica.seshta_papyrus.progress", "Gaps filled: %s of %s");
        this.add("tooltip.principiamagica.seshta_papyrus.solved", "Revealed: right-click to read it");
        this.add("tooltip.principiamagica.seshta_papyrus.unbound", "Not begun: put it in a Scribe's Desk or right-click it to take it up");
        this.add("message.principiamagica.seshta_papyrus.unsolved", "The seshta is not yet revealed");
        this.add("message.principiamagica.seshta_papyrus.unlocked", "Revealed: the Seshta of %s");
        this.add("message.principiamagica.seshta_papyrus.already_known", "Already inscribed in your Principia");
        this.add("message.principiamagica.seshta_papyrus.unknown_seshta", "This seshta is unknown in this world");
        this.add("gui.principiamagica.scribes_desk.no_papyrus", "Put a seshta papyrus or tablet in the seshta slot");
        this.add("gui.principiamagica.scribes_desk.solved", "The seshta is revealed");
        this.add("gui.principiamagica.scribes_desk.solved_hint", "Right-click it in your hand to read it");
        this.add("gui.principiamagica.scribes_desk.readings", "Readings");
        this.add("gui.principiamagica.scribes_desk.probes", "Probes");
        this.add("gui.principiamagica.scribes_desk.candidates", "Candidates");
        this.add("gui.principiamagica.scribes_desk.edge_start", "(start)");
        this.add("gui.principiamagica.scribes_desk.edge_end", "(end)");
        this.add("gui.principiamagica.scribes_desk.no_probes", "No probes on this gap yet: sacrifice an item or pour a phial");
        this.add("gui.principiamagica.scribes_desk.select_gap", "Select a gap");
        this.add("gui.principiamagica.scribes_desk.select_gap_probes", "Select a gap to see its probes");
        this.add("gui.principiamagica.scribes_desk.all_filled", "Every gap is filled");
        this.add("tooltip.principiamagica.scribes_desk.select_gap", "Select a gap to probe");
        this.add("tooltip.principiamagica.scribes_desk.probe.principles", "Principles: %s");
        this.add("tooltip.principiamagica.scribes_desk.probe.principle", "Principle: %s");
        this.add("tooltip.principiamagica.scribes_desk.probe.note", "Marks say nothing about where a chain fits.");
        this.add("tooltip.principiamagica.scribes_desk.probe_mark.exact.one", "This principle is the answer.");
        this.add("tooltip.principiamagica.scribes_desk.probe_mark.exact.many", "One of these is the answer.");
        this.add("tooltip.principiamagica.scribes_desk.probe_mark.twin.one", "This principle is the answer's twin: same primals, other aspect.");
        this.add("tooltip.principiamagica.scribes_desk.probe_mark.twin.many", "One of these is the answer's twin: same primals, other aspect.");
        this.add("tooltip.principiamagica.scribes_desk.probe_mark.kin.one", "This principle shares a primal with the answer.");
        this.add("tooltip.principiamagica.scribes_desk.probe_mark.kin.many", "One of these shares a primal with the answer.");
        this.add("tooltip.principiamagica.scribes_desk.probe_mark.none.one", "This principle does not relate to the answer.");
        this.add("tooltip.principiamagica.scribes_desk.probe_mark.none.many", "None of these relates to the answer.");
        this.add("tooltip.principiamagica.scribes_desk.best_mark", "Best mark: %s");
        this.add("tooltip.principiamagica.scribes_desk.achieved_by", "Best mark from: %s");
        this.add("tooltip.principiamagica.scribes_desk.no_probe_for_gap", "No probe has marked this gap yet");
        this.add("tooltip.principiamagica.scribes_desk.hint", "To fill: inscribe a reading or pour a libation whose chain lines up with the known links: %s.");
        this.add("tooltip.principiamagica.scribes_desk.rule_out", "Click to rule out %s for this gap");
        this.add("tooltip.principiamagica.scribes_desk.restore", "%s: ruled out, click to restore");
        this.add("tooltip.principiamagica.scribes_desk.sacrifice", "Sacrifice %s: the item is consumed and the selected gap is probed by how close its principles come. Never fills a gap. The same principles on this gap again are refused.");
        this.add("tooltip.principiamagica.scribes_desk.pour", "Pour %s: it is used up. If its chain fills the selected gap, those gaps are filled; otherwise it probes the selected gap. Pouring the same chain on this gap again is refused.");
        this.add("tooltip.principiamagica.scribes_desk.already_tried", "%s was already tried on this gap");
        this.add("tooltip.principiamagica.scribes_desk.already_tried_chain", "This chain was already tried on this gap");
        this.add("tooltip.principiamagica.scribes_desk.idle_empty", "Put an item in the offering slot: most items are sacrificed to probe the selected gap, filled phials and formula ostraca are poured, and cylinder seals probe every open gap.");
        this.add("tooltip.principiamagica.scribes_desk.idle_profane", "%s has no principles, so it cannot be offered");
        this.add("tooltip.principiamagica.scribes_desk.idle_empty_phial", "The phial is empty: fill it before pouring");
        this.add("tooltip.principiamagica.scribes_desk.readings", "Readings that fit this seshta. Click a bright one to fill the selected gap; it is used up. Dimmed ones fit other gaps.");
        this.add("gui.principiamagica.scribes_desk.readings_empty", "No fitting readings. Read more items with Sight, by sacrificing, by dissolving, or from teaching ostraca.");
        this.add("tooltip.principiamagica.scribes_desk.fills_one", "Fits at the selected gap: a click fills gap %s");
        this.add("tooltip.principiamagica.scribes_desk.fills_many", "Fits at the selected gap: a click fills gaps %s");
        this.add("tooltip.principiamagica.scribes_desk.fits_elsewhere", "Fits elsewhere: select gap %s");
        this.add("tooltip.principiamagica.scribes_desk.candidates", "Rule out principles the probes exclude. A none probe rules out its related principles for you. This is your scratchpad; it does not fill the gap.");
        this.add("tooltip.principiamagica.scribes_desk.mark.exact", "One of this item's principles is the gap's answer.");
        this.add("tooltip.principiamagica.scribes_desk.mark.twin", "One of this item's principles is the answer's twin: same primals, other aspect.");
        this.add("tooltip.principiamagica.scribes_desk.mark.kin", "One of this item's principles shares a primal with the answer.");
        this.add("tooltip.principiamagica.scribes_desk.mark.none", "None of this item's principles relates to the answer.");
        this.add("tooltip.principiamagica.scribes_desk.mark_shared", "Marks say nothing about where a chain fits. Compare several items to narrow it down.");
        this.add("tooltip.principiamagica.scribes_desk.tutorial", "How this works");
        this.add("tooltip.principiamagica.scribes_desk.tutorial_close", "Close the tutorial");
        this.add("gui.principiamagica.scribes_desk.tutorial.page", "%s/%s");
        this.add("gui.principiamagica.scribes_desk.tutorial.heading.1", "Your goal");
        this.add("gui.principiamagica.scribes_desk.tutorial.body.1", "A seshta is a row of principles. There are some gaps, shown as \"?\". Find out which principle belongs in each gap and fill it in. When every gap is filled, the seshta is revealed: take it out and right-click it in your hand to unlock its entry in the Principia.");
        this.add("gui.principiamagica.scribes_desk.tutorial.heading.2", "The desk");
        this.add("gui.principiamagica.scribes_desk.tutorial.body.2", "Put the papyrus or tablet in the slot at the top left. The row of cartouches is the seshta: an icon is a known principle, a \"?\" is a gap. Click a gap to select it. Tests and fills always apply to the selected gap. Click it again to deselect it.");
        this.add("gui.principiamagica.scribes_desk.tutorial.heading.3", "How to solve a gap");
        this.add("gui.principiamagica.scribes_desk.tutorial.body.3", "Each gap hides one principle. You don't have to guess it. Test things against the gap to collect clues, and cross out the principles the clues rule out in the Candidates grid. Once you know the answer, fill the gap with the right principle. The next pages explain how.");
        this.add("gui.principiamagica.scribes_desk.tutorial.heading.4", "Principles");
        this.add("gui.principiamagica.scribes_desk.tutorial.body.4", "Silt, Gleam, Sap and Ash are the primal principles. Every other principle is made of two primals, joined in light or in darkness: Silt and Sap make Loam in light and Mire in darkness. Loam and Mire are twins: same primals, other side.");
        this.add("gui.principiamagica.scribes_desk.tutorial.heading.5", "Marks");
        this.add("gui.principiamagica.scribes_desk.tutorial.body.5", "Each test gives the gap a mark, a clue about how close you came to its hidden principle:\nExact: the hidden principle itself.\nTwin: the hidden principle's twin.\nKin: a principle that shares a primal with it.\nNone: nothing related.\nAn item usually has several principles. You get the best mark any of them earns, but you are not told which principle earned it.");
        this.add("gui.principiamagica.scribes_desk.tutorial.heading.6", "Probes");
        this.add("gui.principiamagica.scribes_desk.tutorial.body.6", "Every test on a gap is a probe. The Probes column lists the probes of the selected gap, newest first: what was tested and which mark it got. Hover a probe to see its principles. The symbol under each gap is the best mark it has had so far, from Exact down to None, so you can see at a glance how close you are.");
        this.add("gui.principiamagica.scribes_desk.tutorial.heading.7", "Candidates");
        this.add("gui.principiamagica.scribes_desk.tutorial.body.7", "The Candidates grid is your scratchpad for the selected gap. It shows every principle the gap could hide. When the marks rule a principle out, click it to cross it out; click again to bring it back. A None mark crosses out related principles for you: a None on an item with Sap means the answer has no Sap. When only one principle is left, that is your answer.");
        this.add("gui.principiamagica.scribes_desk.tutorial.heading.8", "Sacrificing items");
        this.add("gui.principiamagica.scribes_desk.tutorial.body.8", "Put an item in the offering slot and press the action button. The item is used up, and the selected gap gets a mark for how close the item's principles come to the hidden one. A sacrifice is only a clue: it never fills the gap, however good the mark. Items without principles are refused, and an item already tried on this gap is not used up again.");
        this.add("gui.principiamagica.scribes_desk.tutorial.heading.9", "Cylinder seals");
        this.add("gui.principiamagica.scribes_desk.tutorial.body.9", "A cylinder seal tests every open gap at once; no gap needs to be selected. A Sap seal asks each gap \"does it contain Sap?\", and a Light seal asks \"was it made in light?\". Candidates that give the wrong answer are crossed out. Each use costs a charge, unless nothing gets crossed out. The seal crumbles after its last charge.");
        this.add("gui.principiamagica.scribes_desk.tutorial.heading.10", "Readings");
        this.add("gui.principiamagica.scribes_desk.tutorial.body.10", "A reading is what you have learned about an item's principles. You gain readings with Sight, by sacrificing items here, by dissolving offerings by hand on a Libation Slab, and from teaching ostraca. The Readings column lists your readings that fit this seshta. The bright ones fit the selected gap: click one to fill it in. Each reading can be used only once.");
        this.add("gui.principiamagica.scribes_desk.tutorial.heading.11", "Pouring");
        this.add("gui.principiamagica.scribes_desk.tutorial.body.11", "A filled clay phial or a formula ostracon carries a chain of one or more principles. Put it in the offering slot and press the action button. A single principle fits if it is the gap's answer. A longer chain fits only if the rest of it also matches the principles next to the gap. If it fits, the gap is filled. If not, the gap gets a mark instead, bringing you closer to the solution. Either way, the phial or ostracon is used up.");
        this.add("config.principiamagica.scribes_desk_tutorial_seen", "Scribe's Desk tutorial seen");
        this.add("message.principiamagica.scribes_desk.sacrificed", "%s sacrificed: the selected gap is probed");
        this.add("message.principiamagica.scribes_desk.sacrificed_read", "%s sacrificed and read: %s. The selected gap is probed");
        this.add("message.principiamagica.scribes_desk.sacrificed_read_kin", "%s sacrificed and read, with its kin: %s. The selected gap is probed");
        this.add("message.principiamagica.scribes_desk.poured_fit", "Poured: the place at the selected gap is filled");
        this.add("message.principiamagica.scribes_desk.poured_hint", "Poured %s: the selected gap is probed by its chain");
        this.add("mark.principiamagica.exact", "exact");
        this.add("mark.principiamagica.twin", "twin");
        this.add("mark.principiamagica.kin", "kin");
        this.add("mark.principiamagica.none", "none");
        this.add("message.principiamagica.scribes_desk.no_papyrus", "Put a seshta papyrus or tablet in the desk first");
        this.add("message.principiamagica.scribes_desk.solved", "The seshta is revealed: right-click it to read it");
        this.add("message.principiamagica.scribes_desk.select_gap", "Select an open gap to probe");
        this.add("message.principiamagica.scribes_desk.nothing_to_sacrifice", "Put an item in the sacrifice slot");
        this.add("message.principiamagica.scribes_desk.nothing_to_pour", "Put a filled clay phial in the phial slot");
        this.add("message.principiamagica.scribes_desk.unknown_reading", "You have not read that");
        this.add("message.principiamagica.scribes_desk.no_fit", "That does not fit the seshta");
        this.add("message.principiamagica.scribes_desk.reading_spent", "You have already used that reading");
        this.add("message.principiamagica.scribes_desk.select_gap_reading", "Select a gap this reading fills");
        this.add("message.principiamagica.scribes_desk.already_tried", "%s was already tried on this gap");
        this.add("message.principiamagica.scribes_desk.already_tried_chain", "This chain was already tried on this gap");
        this.add("message.principiamagica.scribes_desk.not_a_candidate", "That principle is not a candidate for this gap");
        this.add("item.principiamagica.pitch", "Pitch");
        this.add("item.principiamagica.pitch_cake", "Pitch Cake");
        this.add("item.principiamagica.crude_kohl", "Crude Kohl");
        this.add("item.principiamagica.kohl_makeup", "Kohl Makeup");
        this.add("effect.principiamagica.sight", "Sight");
        this.add("item.principiamagica.brass_ingot", "Brass Ingot");
        this.add("item.principiamagica.brass_nugget", "Brass Nugget");
        this.add("block.principiamagica.brass_block", "Block of Brass");
        this.add("item.principiamagica.wet_axiom_of_harvest", "Wet Axiom of Harvest");
        this.add("item.principiamagica.wet_axiom_of_felling", "Wet Axiom of Felling");
        this.add("item.principiamagica.axiom_of_harvest", "Axiom of Harvest");
        this.add("item.principiamagica.axiom_of_felling", "Axiom of Felling");
        this.add("item.principiamagica.unfired_clay_phial", "Unfired Clay Phial");
        this.add("item.principiamagica.clay_phial", "Clay Phial");
        this.add("item.principiamagica.clay_phial.filled", "Clay Phial of %s");
        this.add("item.principiamagica.natron_sponge", "Natron Sponge");
        this.add("item.principiamagica.clay_phial_open_icon", "Dummy item for rendering.");
        this.add("item.principiamagica.clay_phial_labeled_icon", "Dummy item for rendering.");

        this.add("tooltip.principiamagica.clay_phial.hint_use", "%s container: draw or pour (up to 250 mB)");
        this.add("tooltip.principiamagica.natron_sponge.hint_pour", "%s container: pour out its libation");
        this.add("tooltip.principiamagica.libation", "Libation: %s (%s mB, %s Ka)");
        this.add("tooltip.principiamagica.offering", "Principles: %s");
        this.add("tooltip.principiamagica.offering.hint", "Hold Shift for principles");
        this.add("tooltip.principiamagica.unknown_principle", "Unknown Principle \u00D7%s");
        this.add("tooltip.principiamagica.slab.water", "Water: %s mB");
        this.add("tooltip.principiamagica.slab.queue", "Queued: %s items");
        this.add("fluid.principiamagica.libation", "Libation");
        this.add("fluid.principiamagica.libation.chain", "Libation (%s)");
        this.add("hud.principiamagica.libation", "%s (%s mB, %s Ka)");
        this.add("hud.principiamagica.water", "Water: %s mB");
        this.add("hud.principiamagica.drying", "Drying: %s%%");
        this.add("hud.principiamagica.drying.input", "Input: %s");
        this.add("hud.principiamagica.drying.result", "Ready: %s");
        this.add("hud.principiamagica.drying.hint.take_result", "%s, empty hand: take result");
        this.add("hud.principiamagica.drying.hint.take_input", "%s, empty hand: take input (cancels)");
        this.add("hud.principiamagica.drying.hint.put_in", "%s with an item to dry: put it in");
        this.add("hud.principiamagica.slab.dissolving", "Dissolving: %s%%");
        this.add("hud.principiamagica.slab.dissolving_item", "Dissolving %s to %s: %s%%");
        this.add("hud.principiamagica.slab.dissolving_unread", "Dissolving %s: %s%%");
        this.add("hud.principiamagica.slab.hint.fill", "%s with a water container: fill up");
        this.add("hud.principiamagica.slab.hint.take_water", "%s with an empty bucket: take the water");
        this.add("hud.principiamagica.slab.hint.pour_out", "%s with an empty bucket: pour out the water");
        this.add("hud.principiamagica.spout", "Spout: %s");
        this.add("hud.principiamagica.spout.open", "Open");
        this.add("hud.principiamagica.spout.closed", "Closed");

        this.add("golem_material.principiamagica.wood", "Wooden");

        this.add("attribute.principiamagica.golem_work_speed", "Golem Work Speed");

        this.add("entity.principiamagica.golem", "Golem");
        this.add("item.principiamagica.golem", "Golem");
        this.add("item.principiamagica.golem.named", "%s Golem");

        this.add("golem_mode.principiamagica.work", "Work");
        this.add("golem_mode.principiamagica.follow", "Follow");
        this.add("golem_mode.principiamagica.stay", "Stay");
        this.add("message.principiamagica.golem.mode", "Golem mode: %s");
        this.add("message.principiamagica.golem.job_already_set", "This golem already has a job");

        this.add("golem_task.principiamagica.idle", "Idle");
        this.add("golem_task.principiamagica.wait", "Waiting for deposit");
        this.add("golem_task.principiamagica.harvest", "Harvest %s");
        this.add("golem_task.principiamagica.plant", "Planting %s");
        this.add("golem_task.principiamagica.till", "Tilling %s");
        this.add("golem_task.principiamagica.bonemeal", "Fertilise %s");
        this.add("golem_task.principiamagica.clear", "Clearing %s");
        this.add("golem_task.principiamagica.fell", "Felling %s");
        this.add("golem_task.principiamagica.pickup", "Pick up %s");
        this.add("golem_task.principiamagica.deposit", "Deposit %s");
        this.add("golem_task.principiamagica.restock", "Restock %s");
        this.add("golem_task.principiamagica.follow", "Following you");
        this.add("golem_task.principiamagica.stay", "Staying");
        this.add("golem_task.principiamagica.work_area", "the work area");
        this.add("message.principiamagica.golem.slots_full", "Both of the golem's slots are full");
        this.add("golem_status.principiamagica.ok", "Working");
        this.add("golem_status.principiamagica.no_purpose", "Purposeless");
        this.add("golem_status.principiamagica.no_zone", "No work zone");
        this.add("golem_status.principiamagica.missing_tool", "Missing tool");
        this.add("golem_status.principiamagica.no_deposit", "No deposit container");
        this.add("golem_status.principiamagica.deposit_full", "Deposit full");
        this.add("golem_status.principiamagica.needs_supplies", "Needs supplies");
        this.add("golem_status.principiamagica.ok.description", "The golem is working on its job.");
        this.add("golem_status.principiamagica.no_purpose.description", "Without an axiom it can only stay or follow you.");
        this.add("golem_status.principiamagica.no_zone.description", "Without a work area the golem has nothing to work on.");
        this.add("golem_status.principiamagica.missing_tool.description", "Without the right tool it cannot harvest, plant or chop.");
        this.add("golem_status.principiamagica.no_deposit.description", "Harvested items go into a container it can reach.");
        this.add("golem_status.principiamagica.deposit_full.description", "The containers it deposits into have no room left.");
        this.add("golem_status.principiamagica.needs_supplies.description", "A needed item is missing and no supply container holds it.");

        this.add("job_option.principiamagica.pickup_items", "Pick up stray items");
        this.add("job_option.principiamagica.pickup_items.description", "Pick up loose items inside the work zone and deposit them.");
        this.add("job_option.principiamagica.replant", "Replant harvested crops");
        this.add("job_option.principiamagica.replant.description", "Plant a seed on empty farmland after harvesting, preferring the seed that grew there before.");
        this.add("job_option.principiamagica.clear_obstructions", "Clear obstructions");

        this.add("job_option.principiamagica.clear_obstructions.description", "Clear grass, flowers and similar plants from the work area so crops can be planted. Seeds dropped by grass go into the golem's inventory.");

        this.add("job_option.principiamagica.till", "Till soil near water");
        this.add("job_option.principiamagica.till.description", "Turn dirt and grass near water into farmland. Needs a hoe in the main hand and uses its durability.");
        this.add("job_option.principiamagica.bonemeal", "Bone meal on crops");
        this.add("job_option.principiamagica.bonemeal.description", "Use bone meal on crops that can still grow. Bone meal is restocked from supply containers.");
        this.add("job_option.principiamagica.replant_saplings", "Replant saplings");
        this.add("job_option.principiamagica.replant_saplings.description", "Plant a matching sapling on the stump of each felled tree. Saplings are restocked from supply containers.");
        this.add("job_option.principiamagica.clear_leaves", "Clear blocking leaves");
        this.add("job_option.principiamagica.clear_leaves.description", "Break natural leaves around a trunk when they stop the golem from reaching it. Player-placed leaves are never broken.");
        this.add("job_option.principiamagica.bonemeal_saplings", "Bone meal on saplings");
        this.add("job_option.principiamagica.bonemeal_saplings.description", "Use bone meal on saplings in the work area so trees grow faster. Bone meal is restocked from supply containers.");

        this.add("golem_job.principiamagica.farming", "Farming");
        this.add("golem_job.principiamagica.lumberjack", "Lumberjack");

        this.add("gui.principiamagica.golem.title", "%s Golem");
        this.add("gui.principiamagica.golem.no_axiom", "No axiom");
        this.add("gui.principiamagica.golem.tab.golem", "Golem");
        this.add("gui.principiamagica.golem.tab.job", "Job");
        this.add("gui.principiamagica.golem.tab.job.disabled", "Give the golem an axiom to unlock its job");
        this.add("gui.principiamagica.golem.axiom.tooltip", "Place an axiom to give the golem a job");
        this.add("gui.principiamagica.golem.hand.tooltip", "Hand: the golem's tool while it works, or an item it carries");
        this.add("gui.principiamagica.golem.back.tooltip", "Back: the golem's tool, stowed while it carries an item");
        this.add("gui.principiamagica.golem.health", "Health: %s / %s");
        this.add("gui.principiamagica.golem.task_at", "at %s");
        this.add("gui.principiamagica.golem.zones.zero", "%s zones");
        this.add("gui.principiamagica.golem.zones.one", "%s zone");
        this.add("gui.principiamagica.golem.zones.other", "%s zones");
        this.add("gui.principiamagica.golem.no_deposit", "No deposit");
        this.add("gui.principiamagica.golem.no_supply", "No supply");
        this.add("gui.principiamagica.golem.workplace.tooltip", "Edit with the Stylus");
        this.add("gui.principiamagica.golem.none_linked", "None linked");
        this.add("gui.principiamagica.golem.missing_container", "Missing container");
        this.add("gui.principiamagica.golem.containers.more", "+%s more");
        this.add("gui.principiamagica.golem.clear_links.title", "Unlink all containers");
        this.add("gui.principiamagica.golem.clear_links.description", "Removes every deposit and supply link of this golem");
        this.add("gui.principiamagica.golem.zones.title.zero", "Work zones: %s");
        this.add("gui.principiamagica.golem.zones.title.one", "Work zone: %s");
        this.add("gui.principiamagica.golem.zones.title.other", "Work zones: %s");
        this.add("gui.principiamagica.golem.zones.description", "Areas carved with the Stylus where this golem works");
        this.add("gui.principiamagica.golem.deposit.title", "Deposit");
        this.add("gui.principiamagica.golem.deposit.description", "Containers where the golem stores its output");
        this.add("gui.principiamagica.golem.supply.title", "Supply");
        this.add("gui.principiamagica.golem.supply.description", "Containers the golem takes seeds, saplings and bone meal from");
        this.add("gui.principiamagica.golem.mode.work.tooltip", "The golem works its job");
        this.add("gui.principiamagica.golem.mode.work.disabled", "Work needs an axiom");
        this.add("gui.principiamagica.golem.mode.follow.tooltip", "The golem follows you");
        this.add("gui.principiamagica.golem.mode.stay.tooltip", "The golem stays where it is");
        this.add("hud.principiamagica.stylus.role.supply", "Supply");
        this.add("hud.principiamagica.stylus.role.deposit", "Deposit");
        this.add("hud.principiamagica.stylus.role.both", "Both");
        this.add("hud.principiamagica.stylus.not_linked", "Not linked");
        this.add("hud.principiamagica.stylus.pending_corner", "Corner pending");
        this.add("hud.principiamagica.stylus.moving_corner", "Moving corner");
        this.add("hud.principiamagica.stylus.corner_locked", "Corner locked (look away to release)");
        this.add("key_combo.principiamagica.right_click", "Right Click");
        this.add("key_combo.principiamagica.crouch_right_click", "Crouch + Right Click");
        this.add("key_combo.principiamagica.crouch_left_click", "Crouch + Left Click");
        this.add("key_combo.principiamagica.crouch_scroll", "Crouch + Scroll");

        this.add("hud.principiamagica.stylus.hint.lift_next", "%s: adjust corner height");
        this.add("hud.principiamagica.stylus.hint.carve_opposite", "%s a block: set the opposite corner");
        this.add("hud.principiamagica.stylus.hint.place_moved_corner", "%s a block: place corner");
        this.add("hud.principiamagica.stylus.hint.cancel", "%s air: cancel");
        this.add("hud.principiamagica.stylus.hint.move_closer", "Move closer to the golem to cancel the move");
        this.add("hud.principiamagica.stylus.hint.discard_move", "%s air: discard the moved work area");
        this.add("hud.principiamagica.stylus.hint.lift_corner", "%s: raise or lower corner");
        this.add("hud.principiamagica.stylus.hint.move_corner", "%s: pick up and move corner");
        this.add("hud.principiamagica.stylus.hint.erase", "%s: erase work area");
        this.add("hud.principiamagica.stylus.hint.corner_options", "Aim at a corner glyph for more options");
        this.add("hud.principiamagica.lift.fuel", "Fuel: %s x%s");
        this.add("hud.principiamagica.lift.burning", "Burning: %s s");
        this.add("hud.principiamagica.lift.status", "Status: %s");
        this.add("hud.principiamagica.lift.status.empty", "Empty");
        this.add("hud.principiamagica.lift.status.paused", "Idle: paused by redstone");
        this.add("hud.principiamagica.lift.status.no_fuel", "Idle: no fuel");
        this.add("hud.principiamagica.lift.status.no_outlet", "Idle: no outlet accepts");
        this.add("hud.principiamagica.lift.status.lifting", "Lifting");
        this.add("hud.principiamagica.lift.column", "Column: %s/%s, outlets: %s");
        this.add("hud.principiamagica.lift.hint.add_fuel", "%s with fuel: add it");
        this.add("hud.principiamagica.lift.hint.add_and_take_fuel", "%s with fuel: add it, empty hand: take fuel");
        this.add("hud.principiamagica.lift.hint.take_fuel", "%s, empty hand: take fuel");
        this.add("hud.principiamagica.riser.served", "Lift: %s, riser %s/%s");
        this.add("hud.principiamagica.riser.over_limit", "Not served: above the lift's %s risers");
        this.add("hud.principiamagica.riser.no_lift", "Not served: no lift below");
        this.add("hud.principiamagica.other_libation.spout_open", "Holds other libation: the open spout drains it");
        this.add("hud.principiamagica.other_libation.spout_closed", "Holds other libation: open the spout, or empty with a phial or natron sponge");
        this.add("hud.principiamagica.other_libation.no_spout", "Holds other libation: a spout drains it, or empty with a phial or natron sponge");
        this.add("message.principiamagica.phial.refused", "Refused: %s");
        this.add("hud.principiamagica.refused_below", "%s below: %s");
        this.add("hud.principiamagica.refusal.too_few_links", "needs at least 2 links");
        this.add("hud.principiamagica.refusal.no_unitable_pair", "no pair it can unite");
        this.add("hud.principiamagica.refusal.too_many_links", "more links than it takes");
        this.add("hud.principiamagica.refusal.too_high_multiplicity", "a link repeated more than it takes");
        this.add("hud.principiamagica.refusal.main_would_empty", "a single link cannot be purified");
        this.add("message.principiamagica.phial.pass_in_progress", "Pass in progress: wait for the result");
        this.add("message.principiamagica.phial.awaiting_result", "Not finished yet: a phial takes only the result");
        this.add("message.principiamagica.natron_sponge.pass_in_progress", "Pass in progress: wait for it to finish");
        this.add("hud.principiamagica.channel.hint.seal", "%s on a side, empty hand: seal");
        this.add("hud.principiamagica.channel.hint.unseal", "%s on a side, empty hand: unseal");

        this.add("hud.principiamagica.imprint_tablet.clipboard_empty", "Clipboard: empty");
        this.add("hud.principiamagica.imprint_tablet.clipboard", "Clipboard: %s, %s");
        this.add("hud.principiamagica.imprint_tablet.hint.copy", "%s: copy workplace");
        this.add("hud.principiamagica.imprint_tablet.hint.paste", "%s: paste clipboard");
        this.add("hud.principiamagica.imprint_tablet.hint.clear", "%s: clear clipboard");
        this.add("hud.principiamagica.stylus.hint.set_role", "%s: set to %s");
        this.add("hud.principiamagica.stylus.hint.link_as", "%s: link as %s");
        this.add("hud.principiamagica.stylus.hint.unlink", "%s: unlink");
        this.add("hud.principiamagica.stylus.hint.select_golem", "%s a golem: select");
        this.add("hud.principiamagica.stylus.hint.select", "%s: select");
        this.add("hud.principiamagica.stylus.hint.deselect", "%s: deselect");
        this.add("hud.principiamagica.libation.empty", "Empty");
this.add("hud.principiamagica.vessel.processing", "Processing: %s%%");
this.add("hud.principiamagica.vessel.processed", "Processed, empties to run again");
this.add("hud.principiamagica.vessel.holds.pass", "Tap holds: pass in progress");
this.add("hud.principiamagica.vessel.holds.result", "Tap holds: waiting for result");
this.add("hud.principiamagica.blocked", "Waiting: %s");
this.add("hud.principiamagica.blocked.too_few_links", "Needs at least two links");
this.add("hud.principiamagica.blocked.no_unitable_pair", "No two primals can unite here");
this.add("hud.principiamagica.blocked.main_would_empty", "Would leave nothing behind");
this.add("hud.principiamagica.blocked.too_many_links", "Too many links for this vessel");
this.add("hud.principiamagica.blocked.too_high_multiplicity", "A principle repeats too often");
this.add("hud.principiamagica.blocked.too_much_volume", "More than this vessel holds");
this.add("hud.principiamagica.blocked.not_enough_water", "Not enough water to dissolve");
        this.add("hud.principiamagica.blocked.different_libation", "Different libation in slab");
this.add("hud.principiamagica.blocked.too_dark", "Too dark, needs light 9 or more");
        this.add("hud.principiamagica.blocked.empty", "Nothing to work on");
        this.add("hud.principiamagica.blocked.no_recipe", "Nothing takes this item");
        this.add("hud.principiamagica.blocked.no_light", "Needs light");
        this.add("hud.principiamagica.blocked.wrong_chain", "The libation is not the chain this takes");
        this.add("hud.principiamagica.blocked.not_enough_ka", "Not enough Ka");
        this.add("hud.principiamagica.blocked.output_full", "The output is full");
        this.add("hud.principiamagica.blocked.no_base_vase", "No Lotus Vase beside the table");
        this.add("hud.principiamagica.blocked.too_many_base_vases", "More than one Lotus Vase beside the table");
        this.add("hud.principiamagica.blocked.no_addition_vase", "No Papyrus Vase beside the table");
        this.add("hud.principiamagica.blocked.too_many_addition_vases", "More than one Papyrus Vase beside the table");
        this.add("hud.principiamagica.blocked.no_measure", "A vase holds less than a measure");
        this.add("hud.principiamagica.blocked.output_other_chain", "The output holds another libation");
        this.add("hud.principiamagica.blocked.paused_by_redstone", "Paused by redstone");
        this.add("hud.principiamagica.imbuing.progress", "Imbuing: %s%%");
        this.add("hud.principiamagica.trough.input", "Input: %s");
        this.add("hud.principiamagica.trough.result", "Ready: %s");
        this.add("hud.principiamagica.trough.hint.take_result", "%s, empty hand: take result");
        this.add("hud.principiamagica.trough.hint.take_input", "%s, empty hand: take input (cancels)");
        this.add("hud.principiamagica.trough.hint.put_in", "%s with an item: put it in");
        this.add("hud.principiamagica.crystallising", "Crystallising: %s%%");
        this.add("tooltip.principiamagica.imbuement.extra_principles", "Extra principles: %s");
        this.add("tooltip.principiamagica.axiom.effect", "%s — %s");
        this.add("tooltip.principiamagica.axiom.effect.silt", "+%s Max Health");
        this.add("tooltip.principiamagica.axiom.effect.gleam", "+%s%% movement speed, +%s%% work speed");
        this.add("tooltip.principiamagica.axiom.effect.sap", "+%s%% chance of a duplicate drop");
        this.add("tooltip.principiamagica.axiom.effect.ash", "+%s blocks interaction reach");
        this.add("tooltip.principiamagica.kohl_makeup.gleam", "Night Vision while the Sight lasts");
        this.add("tooltip.principiamagica.kohl_makeup.sap", "Longer gaze reach while the Sight lasts");
        this.add("tooltip.principiamagica.kohl_makeup.silt", "Sense nearby ores while the Sight lasts");
        this.add("tooltip.principiamagica.sandals.sap", "More movement speed");
        this.add("tooltip.principiamagica.sandals.gleam", "Step up higher ledges");
        this.add("tooltip.principiamagica.sandals.silt", "Softer landings from greater falls");
        this.add("tooltip.principiamagica.unguent_salve.sap", "Heals more");
        this.add("tooltip.principiamagica.unguent_salve.silt", "Grants Absorption");
        this.add("tooltip.principiamagica.glazed_lamp.gleam", "Burns brighter");
        this.add("tooltip.principiamagica.glazed_lamp.ash", "A kiln light that speeds nearby Drying Slabs");
        this.add("tooltip.principiamagica.myrrh_incense_cone.sap", "Grows crops faster");
        this.add("tooltip.principiamagica.myrrh_incense_cone.gleam", "Effects reach farther");
        this.add("tooltip.principiamagica.myrrh_incense_cone.silt", "Burns longer");
        this.add("tooltip.principiamagica.myrrh_incense_cone.ash", "Stronger regeneration nearby");
        this.add("tooltip.principiamagica.seep_jar.sap", "Seeps 50% more per Sap link");
        this.add("tooltip.principiamagica.seep_jar.silt", "Holds 1000 mB more per Silt link");
        this.add("principle.principiamagica.amount", "%s mB");
        this.add(Principle.PREFIXED_NAME_KEY, "Principle: %s");
        this.add("jei.principiamagica.principle.amount", "Amount: %s");
        this.add("jei.principiamagica.principle.grade", "%s, weight %s");
        this.add("jei.principiamagica.principle.grade.primal", "Primal");
        this.add("jei.principiamagica.principle.grade.compound", "Compound");
        this.add("jei.principiamagica.principle.grade.exalted", "Exalted");
        this.add("jei.principiamagica.principle.polarity", "Polarity: %s");
        this.add("jei.principiamagica.principle.polarity.light", "Light");
        this.add("jei.principiamagica.principle.polarity.dark", "Dark");
        this.add("jei.principiamagica.principle.opposite", "Opposite: %s");
        this.add("jei.principiamagica.principle.union", "Union: %s");
        this.add("jei.principiamagica.principle.multiplicity", "Repeated %s times");
        this.add("jei.principiamagica.libation", "Libation");
        this.add("jei.principiamagica.libation.no_yield", "No yield: the libation is beyond the vessel limits");
        this.add("jei.principiamagica.libation.ka", "%s Ka, %s mB");
        this.add("jei.principiamagica.drying", "Drying");
        this.add("jei.principiamagica.imbuing", "Imbuing");
        this.add("jei.principiamagica.imbuing.cost_per_item", "%s Ka per item");
        this.add("jei.principiamagica.crystallisation", "Crystallisation");
        this.add("jei.principiamagica.crystallisation.ka", "%s Ka");
        this.add("jei.principiamagica.time_at_full_light", "%s s at full light");
        this.add("jei.principiamagica.time", "%s s");
        this.add("gui.principiamagica.golem.status_hint.no_purpose", "Give it an axiom");
        this.add("gui.principiamagica.golem.status_hint.no_zone", "Carve a work area with the Stylus");
        this.add("gui.principiamagica.golem.status_hint.missing_tool", "Put a matching tool in its hand");
        this.add("gui.principiamagica.golem.status_hint.no_deposit", "Link a chest with the Stylus");
        this.add("gui.principiamagica.golem.status_hint.deposit_full", "Empty it or link another one");
        this.add("gui.principiamagica.golem.status_hint.needs_supplies", "Stock a chest with supplies");

        this.add("tooltip.principiamagica.golem.material", "Material: %s");
        this.add("message.principiamagica.golem.destroyed", "Your %s was destroyed at %s, %s, %s.");
        this.add("item.principiamagica.copper_stylus", "Copper Stylus");
        this.add("item.principiamagica.scribes_brush", "Scribe's Brush");
        this.add("item.principiamagica.encrusted_relic", "Encrusted Relic");

        this.add("item.principiamagica.teaching_ostracon", "Teaching Ostracon");

        this.add("item.principiamagica.formula_ostracon", "Formula Ostracon");
        this.add("tooltip.principiamagica.scribes_desk.seal", "Probe every open gap with the seal, and cross out the candidates it rules out. Costs one charge.");
        this.add("tooltip.principiamagica.scribes_desk.idle_spent_seal", "The seal has crumbled. It can no longer be impressed.");
        this.add("message.principiamagica.scribes_desk.sealed", "The seal crossed out %s candidates for the %s.");
        this.add("message.principiamagica.scribes_desk.sealed_crumbled", "The seal crossed out %s candidates for the %s, and crumbled to dust.");
        this.add("message.principiamagica.scribes_desk.seal_nothing_to_cross", "The seal rules out no candidate of the open gaps. Its charge is kept.");
        this.add("message.principiamagica.scribes_desk.seal_spent", "The seal has no charges left.");
        this.add("item.principiamagica.cylinder_seal", "Cylinder Seal");
        this.add("tooltip.principiamagica.cylinder_seal.attunement", "Attuned to %s");
        this.add("tooltip.principiamagica.cylinder_seal.charges", "Charges: %s / %s");
        this.add("tooltip.principiamagica.cylinder_seal.probe", "Set it in the offering slot of a Scribe's Desk: one charge probes every open gap at once.");
        this.add("tooltip.principiamagica.cylinder_seal.crumble", "Crumbles after its last impression. It cannot be recharged.");
        this.add("attunement.principiamagica.silt", "Silt family");
        this.add("attunement.principiamagica.gleam", "Gleam family");
        this.add("attunement.principiamagica.sap", "Sap family");
        this.add("attunement.principiamagica.ash", "Ash family");
        this.add("attunement.principiamagica.light", "Light polarity");
        this.add("attunement.principiamagica.dark", "Dark polarity");
        this.add("message.principiamagica.ostracon.teaches", "The ostracon teaches %s: %s");
        this.add("message.principiamagica.ostracon.teaches_kin", "The ostracon teaches %s and its kin: %s");
        this.add("message.principiamagica.ostracon.already_read", "I have read this before. The ostracon teaches nothing new.");
        this.add("message.principiamagica.readings.read", "Read %s: %s");
        this.add("message.principiamagica.readings.read_kin", "Read %s and its kin: %s");
        this.add("item.principiamagica.imprint_tablet", "Imprint Tablet");
        this.add("golem_role.principiamagica.supply", "Supply");
        this.add("golem_role.principiamagica.deposit", "Deposit");
        this.add("golem_role.principiamagica.both", "Supply and deposit");

        this.add("message.principiamagica.golem.job_removed", "Axiom removed");
        this.add("message.principiamagica.golem.job_swapped", "Axiom swapped, previous axiom returned");
        this.add("message.principiamagica.golem.no_job", "This golem has no job");
        this.add("message.principiamagica.golem.not_owner", "You do not own this golem");

        this.add("message.principiamagica.stylus.not_owner", "You do not own this golem");
        this.add("message.principiamagica.stylus.no_golem_selected", "Select a golem first by right-clicking it");
        this.add("message.principiamagica.stylus.golem_not_found", "The selected golem is not nearby");
        this.add("message.principiamagica.stylus.selected", "Golem selected");
        this.add("message.principiamagica.stylus.deselected", "Golem deselected");
        this.add("message.principiamagica.stylus.cleared", "Cleared selection");
        this.add("message.principiamagica.stylus.corner_set", "First corner set, right-click a block for the opposite corner");
        this.add("message.principiamagica.stylus.corner_cancelled", "Pending corner cancelled");
        this.add("message.principiamagica.stylus.corner_picked_up", "Corner picked up, right-click a block to place it");
        this.add("message.principiamagica.stylus.corner_moved", "Work area corner moved");
        this.add("message.principiamagica.stylus.corner_move_cancelled", "Corner move cancelled");
        this.add("message.principiamagica.stylus.corner_move_golem_not_found", "Move closer to the golem to cancel the corner move, or crouch to discard it");
        this.add("message.principiamagica.stylus.corner_move_discarded", "Moved work area discarded, it is lost");
        this.add("message.principiamagica.stylus.corner_occupied", "Another corner is already at that block");
        this.add("message.principiamagica.stylus.corner_out_of_reach", "Move closer to that corner");
        this.add("message.principiamagica.stylus.pick_up_blocked", "Finish or cancel the corner you are moving first");
        this.add("message.principiamagica.stylus.out_of_bounds", "Reached the world height limit");
        this.add("message.principiamagica.stylus.footprint_carved", "Footprint carved");
        this.add("message.principiamagica.stylus.footprint_erased", "Work area erased");
        this.add("message.principiamagica.stylus.footprint_too_large", "Footprint too large, maximum is %s x %s");
        this.add("message.principiamagica.stylus.corner_lifted", "Corner lifted %s");
        this.add("message.principiamagica.stylus.nothing_to_remove", "Nothing to remove here");
        this.add("message.principiamagica.stylus.link_set", "Container link: %s");
        this.add("message.principiamagica.stylus.link_set_pruned", "Container link: %s, removed %s");
        this.add("counts.principiamagica.unavailable_links.zero", "%s unavailable container links");
        this.add("counts.principiamagica.unavailable_links.one", "%s unavailable container link");
        this.add("counts.principiamagica.unavailable_links.other", "%s unavailable container links");
        this.add("message.principiamagica.stylus.link_removed", "Container link removed");
        this.add("message.principiamagica.stylus.picked_up", "Golem picked up, its workplace is kept");

        this.add("tooltip.principiamagica.copper_stylus.selected", "Selected golem: %s");
        this.add("tooltip.principiamagica.copper_stylus.yes", "yes");
        this.add("tooltip.principiamagica.copper_stylus.none", "none");
        this.add("tooltip.principiamagica.copper_stylus.pending_corner", "Pending glyph: %s, %s, %s");
        this.add("tooltip.principiamagica.copper_stylus.hint_select", "%s golem: select / deselect");
        this.add("tooltip.principiamagica.copper_stylus.hint_pickup", "%s own golem: pick up (keeps workplace)");

        this.add("tooltip.principiamagica.imprint_tablet.clipboard_empty", "Clipboard: empty");
        this.add("tooltip.principiamagica.imprint_tablet.clipboard", "Clipboard: %s, %s");
        this.add("tooltip.principiamagica.imprint_tablet.hint_copy_paste", "%s golem: copy workplace / paste clipboard");
        this.add("tooltip.principiamagica.imprint_tablet.hint_clear", "%s: clear clipboard");
        this.add("message.principiamagica.imprint_tablet.copied", "Copied workplace: %s, %s");
        this.add("counts.principiamagica.footprints.zero", "%s footprints");
        this.add("counts.principiamagica.footprints.one", "%s footprint");
        this.add("counts.principiamagica.footprints.other", "%s footprints");
        this.add("counts.principiamagica.container_links.zero", "%s container links");
        this.add("counts.principiamagica.container_links.one", "%s container link");
        this.add("counts.principiamagica.container_links.other", "%s container links");
        this.add("message.principiamagica.imprint_tablet.pasted", "Pasted workplace");
        this.add("message.principiamagica.imprint_tablet.cleared", "Cleared clipboard");

        this.add("item.principiamagica.seeking_scarab", "Seeking Scarab");
        this.add("entity.principiamagica.seeking_scarab", "Seeking Scarab");
        this.add("scarab_target.principiamagica.desert", "Desert Ruins");
        this.add("scarab_target.principiamagica.ocean", "Ocean Ruins");
        this.add("scarab_target.principiamagica.trail", "Trail Ruins");
        this.add("hud.principiamagica.seeking_scarab.charges", "Gleam: %s / %s");
        this.add("hud.principiamagica.seeking_scarab.hint.release", "%s: release scarab");
        this.add("hud.principiamagica.seeking_scarab.hint.recharge", "Recharge with pure Gleam in an Imbuing Trough");
        this.add("hud.principiamagica.seeking_scarab.hint.cycle", "%s: cycle target");
        this.add("tooltip.principiamagica.seeking_scarab.target", "Attuned: %s");
        this.add("tooltip.principiamagica.seeking_scarab.charges", "Charges: %s / %s");
        this.add("tooltip.principiamagica.seeking_scarab.cycle", "%s: cycle target");
        this.add("tooltip.principiamagica.seeking_scarab.recharge", "Recharge with pure Gleam in an Imbuing Trough");
        this.add("message.principiamagica.seeking_scarab.empty", "The scarab is out of Gleam charges");
        this.add("message.principiamagica.seeking_scarab.none_in_range", "No unvisited %s found nearby");
        this.add("jei.principiamagica.imbuing.cost_per_charge", "%s Ka / charge");
        this.add("subtitles.principiamagica.seeking_scarab.switch", "Scarab clicks");
        this.add("subtitles.principiamagica.seeking_scarab.launch", "Scarab launches");
        this.add("subtitles.principiamagica.seeking_scarab.dissolve", "Scarab chimes");
        this.add("subtitles.principiamagica.seeking_scarab.fail", "Scarab twitches");

        this.addLibationTooltips();
        this.addPhialAndMaterialTooltips();
        this.addWorkAndGolemTooltips();
        this.addExcavationAndResearchTooltips();
        this.verifyEveryItemHasTooltip();

        this.langCache.data().forEach(this::add);
    }
}
