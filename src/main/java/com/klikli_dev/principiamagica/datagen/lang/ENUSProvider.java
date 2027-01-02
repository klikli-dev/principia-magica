// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.lang;

import com.klikli_dev.principiamagica.content.kernel.OreKernels;
import com.klikli_dev.principiamagica.content.libation.lamp.LampType;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.modonomicon.api.datagen.LanguageProviderCache;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.compat.jade.JadeUids;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.common.data.LanguageProvider;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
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

    private void addLibationTooltips() {
        this.addTooltip(ItemRegistry.LIBATION_SLAB,
                "Holds water and dissolves the items placed in it into a libation.");
        this.addTooltip(ItemRegistry.LIBATION_SPOUT,
                "Drains the block it is set into down into the receiver below. Right-click to open or close it.");
        this.addTooltip(ItemRegistry.VESSEL_TAP,
                "Drains a vessel into the receiver below. Right-click to open or close it.");
        this.addTooltip(ItemRegistry.IMBUING_TROUGH,
                "Imbues an item with the exact libation chain poured into it.");
        this.addTooltip(ItemRegistry.LIBATION_CHANNEL,
                "Carries libation along a line of channels. Sneak-right-click a side to seal or unseal it.");
        this.addTooltip(ItemRegistry.LIBATION_LIFT,
                "Burns furnace fuel to pump libation up a column of risers.");
        this.addTooltip(ItemRegistry.LIBATION_RISER,
                "Stacked on a Fire Lift, passes pumped libation out to its sides.");
        this.addTooltip(ItemRegistry.PRINCIPLE_GAUGE,
                "Gives a comparator signal for a vessel's fill level, one principle's share, or an exact chain. Right-click empty-handed or with a filled clay phial to configure.");
        this.addTooltip(ItemRegistry.WABET_BASIN,
                "Unites a neighbouring primal pair into a light compound. Needs light level 9 or more.");
        this.addTooltip(ItemRegistry.STEEPING_JAR,
                "Unites a neighbouring primal pair into a dark compound.");
        this.addTooltip(ItemRegistry.ALEMBIC,
                "Moves the first link of a libation chain to its end.");
        this.addTooltip(ItemRegistry.NATRON_BED,
                "Splits the last link off a libation chain into a Dregs Jar below it.");
        this.addTooltip(ItemRegistry.STORAGE_JAR,
                "Stores up to 2000 mB of libation without changing it.");
        this.addTooltip(ItemRegistry.NEMSET_JAR,
                "Stores up to 2000 mB of a single libation and accepts no other.");
        this.addTooltip(ItemRegistry.LOTUS_VASE,
                "Holds the base libation for a Sema Table beside it.");
        this.addTooltip(ItemRegistry.PAPYRUS_VASE,
                "Holds the libation a Sema Table adds to its base.");
        this.addTooltip(ItemRegistry.SEMA_TABLE,
                "Joins the libations of a Lotus Vase and a Papyrus Vase beside it into one chain.");
        this.addTooltip(ItemRegistry.DREGS_JAR,
                "Collects the byproduct a Natron Bed above it splits off.");
        this.addTooltip(ItemRegistry.DRYING_SLAB,
                "Dries the item placed on it while it is in the light.");
        // The base key of the item, which the Glazed Lamp type uses, see LampType#tooltipKey
        this.addTooltip(ItemRegistry.GLAZED_LAMP, "Lights up the area.");
        this.add(LampType.WARDING.tooltipKey(), "Repels hostile mobs within 8 blocks.");
        this.add(LampType.GREATER_WARDING.tooltipKey(), "Repels hostile mobs within 10 blocks.");
        this.add(LampType.KILN.tooltipKey(), "Speeds up alchemy within 4 blocks.");
        this.add(LampType.GREATER_KILN.tooltipKey(), "Greatly speeds up alchemy within 4 blocks.");
        this.add(LampType.WARDING_KILN.tooltipKey(), "Repels hostile mobs within 8 blocks and speeds up alchemy within 4.");
        this.addTooltip(ItemRegistry.CENSER,
                "Burns incense cones so nearby crops grow faster and nearby players regenerate.");
        this.addTooltip(ItemRegistry.SEEP_JAR,
                "Streams its water to water-accepting blocks within five blocks.");
        this.addTooltip(ItemRegistry.BLACK_EARTH,
                "Fertile dirt that tills into farmland that never dries out.");
        this.addTooltip(ItemRegistry.BLACK_EARTH_FARMLAND,
                "Farmland that never dries out and never reverts when trampled.");
        this.addTooltip(ItemRegistry.BRASS_BLOCK,
                "A storage block of nine brass ingots.");
    }

    private void addPhialAndMaterialTooltips() {
        this.addTooltip(ItemRegistry.CLAY_PHIAL,
                "Carries up to 250 mB of one libation.");
        this.addTooltip(ItemRegistry.UNFIRED_CLAY_PHIAL,
                "An unfired phial. Fire it in a furnace, on a campfire or on a Drying Slab before use.");
        this.addTooltip(ItemRegistry.NATRON_SPONGE,
                "A reusable sponge that removes a vessel's libation.");
        this.addTooltip(ItemRegistry.NATRON,
                "A purifying salt used to preserve food and in many recipes.");
        this.addTooltip(ItemRegistry.NATRON_PELLETS,
                "Eating them removes all harmful effects.");
        this.addTooltip(ItemRegistry.PITCH,
                "A black sealing material used to craft pitch cakes, Nemset Jars and Fire Lifts.");
        this.addTooltip(ItemRegistry.PITCH_CAKE,
                "Furnace fuel that burns four times as long as coal.");
        this.addTooltip(ItemRegistry.SALTED_FLESH,
                "Rotten flesh salted with natron. Dry it on a Drying Slab to get leather.");
        this.addTooltip(ItemRegistry.SALTED_MEAT,
                "Raw meat salted with natron. Dry it on a Drying Slab to cure it.");
        this.addTooltip(ItemRegistry.CURED_MEAT,
                "A filling food made by drying salted meat.");
        this.addTooltip(ItemRegistry.BRASS_INGOT,
                "A metal made by crystallising copper in an Imbuing Trough, used for tools and devices.");
        this.addTooltip(ItemRegistry.BRASS_NUGGET,
                "A small piece of brass. Nine make an ingot.");
        this.addTooltip(ItemRegistry.UNFIRED_CLAY_LAMP,
                "An unfired clay lamp. Fire it in a furnace or on a campfire.");
        this.addTooltip(ItemRegistry.CLAY_LAMP,
                "A plain clay lamp that gives no light. Imbue it with Glaze to make a Glazed Lamp.");
        this.addTooltip(ItemRegistry.INCENSE_CONE,
                "Incense to burn in a Censer.");
        this.addTooltip(ItemRegistry.MYRRH_INCENSE_CONE,
                "Incense for a Censer, with extra effects from its principles.");
        this.addTooltip(ItemRegistry.QUICKENED_CLAY,
                "Living clay used to make golems and tablets.");
    }

    private void addWorkAndGolemTooltips() {
        this.addTooltip(ItemRegistry.PRINCIPIA,
                "Lists the research entries you have unlocked.");
        this.addTooltip(ItemRegistry.GOLEM,
                "A golem that works the area assigned to it. Give it an axiom to set its job.");
        this.addTooltip(ItemRegistry.COPPER_STYLUS,
                "Marks out golem workplaces and links their containers.");
        this.addTooltip(ItemRegistry.IMPRINT_TABLET,
                "Copies a golem's workplace and container links onto other golems.");
        this.addTooltip(ItemRegistry.AXIOM_TABLET,
                "A blank tablet that is imbued into an axiom.");
        this.addTooltip(ItemRegistry.RECIPE_TABLET,
                "Holds one crafting recipe. Write it with a Stylus, or drag a recipe onto it from JEI.");
        this.addTooltip(ItemRegistry.WET_AXIOM_OF_HARVEST,
                "A wet Axiom of Harvest. Dry it on a Drying Slab to finish it.");
        this.addTooltip(ItemRegistry.WET_AXIOM_OF_FELLING,
                "A wet Axiom of Felling. Dry it on a Drying Slab to finish it.");
        this.addTooltip(ItemRegistry.AXIOM_OF_HARVEST,
                "Right-click a golem with it to make it tend, harvest and replant crops.");
        this.addTooltip(ItemRegistry.AXIOM_OF_FELLING,
                "Right-click a golem with it to make it fell trees and replant saplings.");
        this.addTooltip(ItemRegistry.WET_AXIOM_OF_STORAGE,
                "A wet Axiom of Storage. Dry it on a Drying Slab to finish it.");
        this.addTooltip(ItemRegistry.AXIOM_OF_STORAGE,
                "Right-click a golem with it to make it empty intake containers and sort items from catch-all containers into sorted ones.");
        this.addTooltip(ItemRegistry.WET_AXIOM_OF_CRAFTING,
                "A wet Axiom of Crafting. Dry it on a Drying Slab to finish it.");
        this.addTooltip(ItemRegistry.AXIOM_OF_CRAFTING,
                "Right-click a golem with it to make it craft the item of a Recipe Tablet it holds, from the items in its containers.");
        this.addTooltip(ItemRegistry.SANDALS,
                "Leather boots that make you move slightly faster.");
        this.addTooltip(ItemRegistry.UNGUENT_SALVE,
                "Heals you, or every nearby golem when used on a golem.");
        this.addTooltip(ItemRegistry.CRUDE_KOHL,
                "Eye paint that grants Sight for one minute.");
        this.addTooltip(ItemRegistry.KOHL_MAKEUP,
                "Eye paint that grants Sight for three minutes.");
    }

    private void addExcavationAndResearchTooltips() {
        this.addTooltip(ItemRegistry.SCRIBES_BRUSH,
                "A brush that excavates about three times faster than a normal one.");
        this.addTooltip(ItemRegistry.ENCRUSTED_RELIC,
                "A crusted find. Dry it on a Drying Slab to reveal what is inside.");
        this.addTooltip(ItemRegistry.TEACHING_OSTRACON,
                "Right-click to learn the principles of an item you do not know yet.");
        this.addTooltip(ItemRegistry.FORMULA_OSTRACON,
                "A single-use libation chain to pour at a Scribe's Desk.");
        this.addTooltip(ItemRegistry.CYLINDER_SEAL,
                "Tests every open gap at a Scribe's Desk at once.");
        this.addTooltip(ItemRegistry.SEEKING_SCARAB,
                "Right-click to release it toward the nearest unvisited ruin.");
        this.addTooltip(ItemRegistry.SESHTA_PAPYRUS,
                "An unsolved research text. Solve it at a Scribe's Desk.");
        this.addTooltip(ItemRegistry.SCRIBES_DESK,
                "A desk for solving seshta papyruses.");
        this.addTooltip(ItemRegistry.CLAY_SEAL,
                "A thin clay label that sorts by a list of items. Mount it on the side of a container, and clicking it works like clicking the container.");
        this.addTooltip(ItemRegistry.CLAY_ATTRIBUTE_SEAL,
                "A thin clay label that sorts by attribute rules. Mount it on the side of a container, and clicking it works like clicking the container.");
        this.addTooltip(ItemRegistry.CLAY_COFFER,
                "A coffer of fired clay with 36 slots. Golems can sort items into it.");
        this.addTooltip(ItemRegistry.ORDER_BOARD,
                "The workshop's board. Connect a golem to it with the Stylus to start a workshop, then place orders on it.");
        this.addTooltip(ItemRegistry.TABLET_SHELF,
                "Holds up to nine written recipe tablets. The golems of the workshop may craft their recipes.");
        this.addTooltip(ItemRegistry.PITCH_LINED_COFFER,
                "A coffer lined with pitch with 54 slots. Golems can sort items into it.");
        this.addTooltip(ItemRegistry.GLAZED_COFFER,
                "A glazed coffer with 78 slots. Golems can sort items into it.");
        this.addTooltip(ItemRegistry.ARCHIVE_SLATE,
                "A block of the Slate Archive wall. Holds nine slots for the intermediates of an order of several steps while golems craft it.");
        this.addTooltip(ItemRegistry.ARCHIVE_INDEX,
                "The one block of a Slate Archive wall that links to the order board with the Stylus. Has no slots itself.");
        this.addTooltip(ItemRegistry.WORK_MAT,
                "A golem crafts here. Without a mat it crafts beside a chest, and cannot make orders of several steps.");
        this.addTooltip(ItemRegistry.SCRIBAL_ORRERY,
                "Lets a workshop plan orders in more steps and run several at once. Water clocks, astrolabe rings and mirrored pairs around it add capacity; research caps the depth.");
        this.addTooltip(ItemRegistry.WATER_CLOCK,
                "Placed on the floor within four blocks of a scribal orrery: adds one parallel order, and one more for each mirrored pair. Tracks one active order, showing its progress and lighting up while it runs.\nHold it near an orrery to see free ghost spots above a sturdy floor; right-click a ghost to place it facing the orrery. Gold ghosts mirror an unpaired water clock.");
        this.addTooltip(ItemRegistry.ASTROLABE_RING,
                "Placed within four blocks of a scribal orrery: adds one plan depth, and one more for each mirrored pair. Research caps the depth.\nHold it near an orrery to see free ghost spots; right-click a ghost to place it in mid-air. Looking at empty air shows a free spot; sneak and scroll moves it. Gold ghosts mirror an unpaired ring.");
        this.addTooltip(ItemRegistry.SLATE_PILLAR,
                "Decorative slate pillar that connects vertically into a base, shaft and capital.");
        this.addTooltip(ItemRegistry.SLATE_RELIEF,
                "Decorative carved slate block.");
        this.addTooltip(ItemRegistry.SLATE_RELIEF_INLAID,
                "Decorative carved slate block with blue and gold inlay.");
        this.addTooltip(ItemRegistry.SLATE_RELIEF_GILDED,
                "Decorative carved slate block with a gilded inlay.");
    }

    private void addPrinciple(String name, String displayName, String description) {
        this.add("principle." + PrincipiaMagica.MODID + "." + name, displayName);
        this.add("principle." + PrincipiaMagica.MODID + "." + name + ".description", description);
    }

    @Override
    protected void addTranslations() {
        this.add("modmenu.nameTranslation.principiamagica", "Principia Magica");
        this.add("itemGroup.principiamagica", "Principia Magica");

        this.add("block.principiamagica.libation_slab", "Libation Slab");
        this.add("block.principiamagica.libation_spout", "Libation Spout");
        this.add("block.principiamagica.vessel_tap", "Vessel Tap");
        this.add("block.principiamagica.imbuing_trough", "Imbuing Trough");
        this.add("block.principiamagica.wabet_basin", "Wabet Basin");
        this.add("block.principiamagica.steeping_jar", "Steeping Jar");
this.add("block.principiamagica.alembic", "Alembic");
this.add("block.principiamagica.natron_bed", "Natron Bed");
        this.add("block.principiamagica.scribes_desk", "Scribe's Desk");
        this.add("block.principiamagica.clay_seal", "Clay Item Seal");
        this.add("tooltip.principiamagica.clay_seal.contents", "Shows what its container holds");
        this.add("tooltip.principiamagica.clay_seal.contents.held", "Shows what its container holds once placed");
        this.add("tooltip.principiamagica.clay_seal.items", "Sorts by %s items");
        this.add("tooltip.principiamagica.clay_seal.items.deny", "Sorts by all items except the %s listed");
        this.add("tooltip.principiamagica.clay_seal.respect_data", "Items must match the data of their entries, such as enchantments or names");
        this.add("tooltip.principiamagica.clay_seal.hint_held", "%s in the air or on a block no seal can go on: edit the settings of the seal in your hand, for the whole stack.");
        this.add("tooltip.principiamagica.clay_seal.hint_placed", "%s a placed seal with an empty hand: edit its settings.");
        this.add("block.principiamagica.clay_attribute_seal", "Clay Attribute Seal");
        this.add("tooltip.principiamagica.clay_attribute_seal.contents", "Shows what its container holds");
        this.add("tooltip.principiamagica.clay_attribute_seal.contents.held", "Shows what its container holds once placed");
        this.add("tooltip.principiamagica.clay_attribute_seal.attributes", "Sorts by %s attribute rules");
        this.add("tooltip.principiamagica.clay_attribute_seal.hint_held", "%s in the air or on a block no seal can go on: edit the settings of the seal in your hand, for the whole stack.");
        this.add("tooltip.principiamagica.clay_attribute_seal.hint_placed", "%s a placed seal with an empty hand: edit its settings.");
        this.add("gui.principiamagica.seal.display.title", "Display settings");
        this.add("gui.principiamagica.seal.display.shows_container", "Shows what the container holds");
        this.add("gui.principiamagica.seal.display.shows_container.held", "Shows what the container holds once placed");
        this.add("gui.principiamagica.seal.display.choose", "Click to choose an item to show instead.");
        this.add("gui.principiamagica.seal.display.clear", "Click again to show what the container holds instead.");
        this.add("gui.principiamagica.seal.display.clear.held", "Click again to show what the container holds once placed instead.");
        this.add("gui.principiamagica.seal.display.search", "Search items");
        this.add("gui.principiamagica.recipe_tablet.clear", "Clear");
        this.add("gui.principiamagica.recipe_tablet.needs_stylus", "Only a Stylus in your inventory can write this pattern. Bring one to edit the grid.");
        this.add("gui.principiamagica.recipe_tablet.makes_nothing", "This pattern makes nothing. Check the grid against a crafting recipe.");
        this.add("gui.principiamagica.recipe_tablet.nothing_to_clear", "The grid is already empty");
        this.add("tooltip.principiamagica.recipe_tablet.result", "Result: %s x%s");
        this.add("tooltip.principiamagica.recipe_tablet.blank", "Blank: no pattern written yet");
        this.add("tooltip.principiamagica.recipe_tablet.makes_nothing", "Pattern written, but it makes nothing");
        this.add("tooltip.principiamagica.recipe_tablet.makes", "Makes %s x%s");
        this.add("gui.principiamagica.golem.tablet.tooltip", "Recipe Tablet. On an order board, its recipe is shared with the board. Taking it out ends the current run.");
        this.add("gui.principiamagica.golem.tablet.empty", "No recipe tablet");
        this.add("gui.principiamagica.golem.tablet.no_recipe", "No recipe on tablet");
        this.add("gui.principiamagica.golem.tablet.result", "%sx %s");
        this.add("tooltip.principiamagica.recipe_tablet.hint_write", "Right-click to write the recipe");
        this.add("gui.principiamagica.recipe_tablet.tab.crafting", "Crafting");
        this.add("gui.principiamagica.recipe_tablet.tab.machine", "Machine");
        this.add("gui.principiamagica.recipe_tablet.machine.needs_stylus", "Only a Stylus in your inventory can write this form.");
        this.add("gui.principiamagica.recipe_tablet.machine.pick", "Choose a machine");
        this.add("gui.principiamagica.recipe_tablet.machine.any", "Any machine");
        this.add("gui.principiamagica.recipe_tablet.machine.tied", "Tied to %s, %s, %s");
        this.add("gui.principiamagica.recipe_tablet.machine.time", "Time limit: %s");
        this.add("gui.principiamagica.recipe_tablet.machine.time.default", "none");
        this.add("gui.principiamagica.recipe_tablet.machine.time.seconds", "%s s");
        this.add("gui.principiamagica.recipe_tablet.machine.select", "Select a cell");
        this.add("gui.principiamagica.recipe_tablet.machine.input_label", "Input %s");
        this.add("gui.principiamagica.recipe_tablet.machine.output_label", "Output");
        this.add("gui.principiamagica.recipe_tablet.machine.missing", "Still missing: %s");
        this.add("gui.principiamagica.recipe_tablet.machine.hint.mismatch", "The %s makes %s from this input");
        this.add("gui.principiamagica.recipe_tablet.machine.problem.no_machine", "Put a machine block in the machine cell first");
        this.add("gui.principiamagica.recipe_tablet.machine.problem.unknown_block", "This block is not known to the game");
        this.add("gui.principiamagica.recipe_tablet.machine.problem.denied_block", "This block cannot be a machine");
        this.add("gui.principiamagica.recipe_tablet.machine.problem.no_inputs", "Add at least one input");
        this.add("gui.principiamagica.recipe_tablet.machine.problem.too_many_inputs", "A machine takes at most nine inputs");
        this.add("gui.principiamagica.recipe_tablet.machine.problem.bad_input", "Every input needs an item and a count");
        this.add("gui.principiamagica.recipe_tablet.machine.problem.no_output", "Choose the output");
        this.add("gui.principiamagica.recipe_tablet.machine.problem.time_limit", "The time limit is one second to an hour");
        this.add("tooltip.principiamagica.recipe_tablet.machine.cell", "Machine: %s. Click with a block to set it. Right-click clears the machine and its form.");
        this.add("tooltip.principiamagica.recipe_tablet.machine.cell_empty", "Click with a block to set the machine. Right-click clears the machine and its form.");
        this.add("tooltip.principiamagica.recipe_tablet.machine.input", "Input %1$s: %3$s x%2$s. Click with an item to set it, right-click to clear it. Scroll or use + and - to change the amount.");
        this.add("tooltip.principiamagica.recipe_tablet.machine.input_empty", "Input %s: click with an item to add it");
        this.add("tooltip.principiamagica.recipe_tablet.machine.output", "Output: %s x%s. Click with an item to set it, right-click to clear it. Scroll or use + and - to change the amount.");
        this.add("tooltip.principiamagica.recipe_tablet.machine.output_empty", "Output: click with an item to set it");
        this.add("tooltip.principiamagica.recipe_tablet.machine.time", "The batch is interrupted after this many seconds without a new result, and remaining ingredients go back to storage. Click for the next time, right-click for the previous.");
        this.add("tooltip.principiamagica.recipe_tablet.machine.untie", "Untie: any machine of this block will do");
        this.add("tooltip.principiamagica.recipe_tablet.jei.libation", "A Libation is not written on a tablet: supply it yourself at the libation slab");
        this.add("tooltip.principiamagica.recipe_tablet.jei.not_written", "This recipe cannot be written on a tablet");
        this.add("tooltip.principiamagica.recipe_tablet.machine.makes", "Machine %s makes %s x%s");
        this.add("tooltip.principiamagica.recipe_tablet.machine.incomplete", "Machine %s: %s");
        this.add("gui.principiamagica.seal.display.search.hint", "Search items");
        this.add("gui.principiamagica.seal.display.hint.no_rules", "No attribute rules added yet.");
        this.add("gui.principiamagica.seal.display.hint.matching", "Checking items...");
        this.add("gui.principiamagica.seal.display.hint.no_match", "No item passes the rules.");
        this.add("gui.principiamagica.seal.items.exclude", "Invert Filter");
        this.add("gui.principiamagica.seal.items.exclude.tooltip.off", "Off: the seal accepts the items in the slots.");
        this.add("gui.principiamagica.seal.items.exclude.tooltip.on", "On: it accepts everything except them.");
        this.add("gui.principiamagica.seal.items.match_data", "Match item data");
        this.add("gui.principiamagica.seal.items.match_data.tooltip.off", "Off: only the kind of item counts.");
        this.add("gui.principiamagica.seal.items.match_data.tooltip.on", "On: enchantments, names, damage and other data must be the same.");
        this.add("gui.principiamagica.seal.items.remove", "Remove");
        this.add("gui.principiamagica.seal.remove.tooltip", "Remove this rule.");
        this.add("gui.principiamagica.seal.attributes.hint", "Drop a reference item in the slot.");
        this.add("gui.principiamagica.seal.attributes.reference_empty", "Drop an item here");
        this.add("gui.principiamagica.seal.attributes.count", "%s / %s rules");
        this.add("gui.principiamagica.seal.attributes.count.tooltip", "The rules of this seal, out of the most it can hold.");
        this.add("gui.principiamagica.seal.attributes.match_any", "Match any");
        this.add("gui.principiamagica.seal.attributes.match_any.tooltip", "An item passes if it matches any of the rules.");
        this.add("gui.principiamagica.seal.attributes.match_all", "Match all");
        this.add("gui.principiamagica.seal.attributes.match_all.tooltip", "An item passes only if it matches all of the rules.");
        this.add("gui.principiamagica.seal.attributes.deny", "Deny");
        this.add("gui.principiamagica.seal.attributes.deny.tooltip", "An item passes only if it matches none of the rules.");
        this.add("gui.principiamagica.seal.attributes.add_rule", "Add");
        this.add("gui.principiamagica.seal.attributes.add_rule.tooltip", "Add the selected candidate as a rule.");
        this.add("gui.principiamagica.seal.attributes.add_not", "Add not");
        this.add("gui.principiamagica.seal.attributes.add_not.tooltip", "Add the selected candidate inverted: items must not have it.");
        this.add("gui.principiamagica.seal.attributes.in_tag", "Tag: %s");
        this.add("gui.principiamagica.seal.attributes.in_tag.tooltip", "Items in the tag %s.");
        this.add("gui.principiamagica.seal.attributes.is", "Is");
        this.add("gui.principiamagica.seal.attributes.is.tooltip", "The rule matches items that have this. Click to make it Is not.");
        this.add("gui.principiamagica.seal.attributes.is_not", "Is not");
        this.add("gui.principiamagica.seal.attributes.is_not.tooltip", "The rule matches items that do not have this. Click to make it Is.");
        this.add("gui.principiamagica.seal.attributes.no_rules", "No rules yet. Add a candidate from the left.");
        this.add("gui.principiamagica.seal.attributes.not_rule", "Not: %s");
        this.add("gui.principiamagica.seal.attributes.clear_rules", "Remove all");
        this.add("gui.principiamagica.seal.attributes.clear_rules.tooltip", "Remove every rule. The reference item and the match mode stay.");
        this.add("gui.principiamagica.seal.nav.back", "Back");
        this.add("gui.principiamagica.seal.nav.back.tooltip", "Back to the page (Esc).");
        this.add("message.principiamagica.stylus.seal_container", "The golem acts on the container behind this seal.");
        this.add("block.principiamagica.clay_coffer", "Clay Coffer");
        this.add("block.principiamagica.pitch_lined_coffer", "Pitch-Lined Coffer");
        this.add("block.principiamagica.glazed_coffer", "Glazed Coffer");
        this.add("block.principiamagica.archive_slate", "Archive Slate");
        this.add("block.principiamagica.archive_index", "Archive Index");
        this.add("block.principiamagica.work_mat", "Work Mat");
        this.add("block.principiamagica.scribal_orrery", "Scribal Orrery");
        this.add("block.principiamagica.water_clock", "Water Clock");
        this.add("block.principiamagica.astrolabe_ring", "Astrolabe Ring");
        this.add("block.principiamagica.slate_pillar", "Slate Pillar");
        this.add("block.principiamagica.slate_relief", "Slate Relief");
        this.add("block.principiamagica.slate_relief_inlaid", "Inlaid Slate Relief");
        this.add("block.principiamagica.slate_relief_gilded", "Gilded Slate Relief");
        this.add("block.principiamagica.courtyard_paving", "Courtyard Paving");
        this.addTooltip(ItemRegistry.COURTYARD_PAVING,
                "Stone paving for the workshop's courtyard. It is decoration, and does nothing in the workshop.");
        this.add("gui.principiamagica.archive.slate.used", "Slate: %s of %s slots used");
        this.add("gui.principiamagica.archive.order", "Order: %s");
        this.add("gui.principiamagica.archive.unowned", "No order owns this slate");
        this.add("gui.principiamagica.archive.order.unknown", "an order that is not known");
        this.add("gui.principiamagica.archive.size", "Wall: %s x %s");
        this.add("gui.principiamagica.archive.used", "Used slots: %s of %s");
        this.add("gui.principiamagica.archive.orders", "Orders using it: %s");
        this.add("gui.principiamagica.archive.no_orders", "No order uses it");
        this.add("gui.principiamagica.archive.unformed.needs_rectangle", "needs a filled rectangle of at least 2 by 2");
        this.add("gui.principiamagica.archive.unformed.only_one_index", "only one index");
        this.add("gui.principiamagica.archive.unformed.too_large", "too large");
        this.add("block.principiamagica.order_board", "Order Board");
        this.add("gui.principiamagica.workshop.board.none", "No workshop is connected to this board yet. Connect a golem with the Stylus.");
        this.add("gui.principiamagica.workshop.board.tab.craft", "Craft");
        this.add("gui.principiamagica.workshop.board.tab.settings", "Settings");
        this.add("gui.principiamagica.workshop.board.queue.row", "%1$s %2$s/%3$s");
        this.add("gui.principiamagica.workshop.board.queue.missing", "Missing: %1$s x%2$s");
        this.add("gui.principiamagica.workshop.board.queue.mark.player.tooltip", "This order's items go to you, not to a chest.");
        this.add("gui.principiamagica.workshop.board.queue.cancel", "Cancel the order");
        this.add("gui.principiamagica.workshop.board.queue.move_top", "Move to the top: the golems take it first");
        this.add("gui.principiamagica.workshop.board.queue.record", "%1$s x%2$s");
        this.add("gui.principiamagica.workshop.board.queue.take.tooltip", "Take the waiting items into your inventory. What does not fit stays waiting.");
        this.add("gui.principiamagica.workshop.board.queue.short.in_progress", "Crafting");
        this.add("gui.principiamagica.workshop.board.queue.short.no_golem", "No golem");
        this.add("gui.principiamagica.workshop.board.queue.short.no_storage", "No storage");
        this.add("gui.principiamagica.workshop.board.queue.short.no_recipe", "No recipe");
        this.add("gui.principiamagica.workshop.board.queue.short.no_target", "No place");
        this.add("gui.principiamagica.workshop.board.queue.short.no_acceptor", "No chest");
        this.add("gui.principiamagica.workshop.board.queue.short.unreachable", "Unloaded");
        this.add("gui.principiamagica.workshop.board.queue.short.no_room", "No room");
        this.add("gui.principiamagica.workshop.board.queue.short.waiting_ingredients", "Waiting");
        this.add("gui.principiamagica.workshop.board.queue.short.queued", "Queued");
        this.add("gui.principiamagica.workshop.board.queue.short.no_machine", "No machine");
        this.add("gui.principiamagica.workshop.board.queue.short.waiting_machine", "Machine busy");
        this.add("gui.principiamagica.workshop.board.queue.short.processing", "Making");
        this.add("gui.principiamagica.workshop.board.queue.short.collecting", "Collecting");
        this.add("gui.principiamagica.workshop.board.queue.short.collecting_of", "Collecting %s/%s");
        this.add("gui.principiamagica.workshop.board.queue.short.waiting_items", "%s missing");
        this.add("gui.principiamagica.workshop.board.queue.short.crafting", "Crafting");
        this.add("gui.principiamagica.workshop.board.queue.short.crafting_of", "Crafting %s/%s");
        this.add("gui.principiamagica.workshop.board.queue.short.waiting_mat", "Waiting for a mat");
        this.add("gui.principiamagica.workshop.board.queue.short.unreachable_mat", "Mat blocked");
        this.add("gui.principiamagica.workshop.board.queue.short.unreachable_machine", "Machine blocked");
        this.add("gui.principiamagica.workshop.board.queue.short.unreachable_archive", "Archive blocked");
        this.add("gui.principiamagica.workshop.board.queue.short.unreachable_container", "Chest blocked");
        this.add("gui.principiamagica.workshop.board.queue.short.returning", "Returning %s");
        this.add("gui.principiamagica.workshop.board.queue.short.returning_full", "Storage full");
        this.add("gui.principiamagica.workshop.board.queue.short.on_the_way", "On the way");
        this.add("gui.principiamagica.workshop.board.queue.short.waiting_pickup", "Pickup");
        this.add("gui.principiamagica.workshop.board.queue.short.asleep", "Asleep");
        this.add("gui.principiamagica.workshop.board.queue.short.needs_mat", "No mat");
        this.add("gui.principiamagica.workshop.board.queue.short.needs_archive", "No archive");
        this.add("gui.principiamagica.workshop.board.queue.short.waiting_place", "Waiting to plan");
        this.add("gui.principiamagica.workshop.board.queue.short.waiting_archive_space", "Archive full");
        this.add("gui.principiamagica.workshop.board.queue.short.plan_too_large", "Too large");
        this.add("gui.principiamagica.workshop.board.queue.short.finished", "Delivered");
        this.add("gui.principiamagica.workshop.board.tab.stock", "Stock");
        this.add("gui.principiamagica.workshop.board.queue.heading", "Open orders: %s");
        this.add("gui.principiamagica.workshop.board.queue.empty", "No open orders.");
        this.add("gui.principiamagica.workshop.board.queue.empty.pick", "Pick an item above to order it.");
        this.add("gui.principiamagica.workshop.board.stock.head", "Kept in stock: %s");
        this.add("gui.principiamagica.workshop.board.stock.head.tooltip", "The keep-in-stock targets for the whole workshop. Edit a target's amount in its row; 0 removes it.");
        this.add("gui.principiamagica.workshop.board.stock.info", "Golems keep these totals across all linked containers. Crafting uses available items, including stocked ones.");
        this.add("gui.principiamagica.workshop.board.stock.add.tooltip", "Add a keep-in-stock target.");
        this.add("gui.principiamagica.workshop.board.stock.empty.1", "No items are kept in stock yet.");
        this.add("gui.principiamagica.workshop.board.stock.empty.2", "Click the button above to pick an item and set an amount.");
        this.add("gui.principiamagica.workshop.board.stock.picker.back.tooltip", "Back to Stock");
        this.add("gui.principiamagica.workshop.board.stock.picker.hint", "Pick an item the workshop can make.");
        this.add("gui.principiamagica.workshop.board.stock.picker.new", "New stock target");
        this.add("gui.principiamagica.workshop.board.stock.picker.existing", "Current target: %s");
        this.add("gui.principiamagica.workshop.board.stock.picker.add", "Add");
        this.add("gui.principiamagica.workshop.board.stock.picker.update", "Update");
        this.add("gui.principiamagica.workshop.board.stock.picker.add.tooltip", "Keep this total amount in stock across the workshop.");
        this.add("gui.principiamagica.workshop.board.stock.picker.amount.tooltip", "Type an amount, or scroll the wheel; hold Shift for bigger steps.");
        this.add("gui.principiamagica.workshop.board.stock.remove.tooltip", "Remove this stock target.");
        this.add("gui.principiamagica.workshop.board.stock.status.enough", "%1$s/%2$s OK");
        this.add("gui.principiamagica.workshop.board.stock.status.crafting", "%1$s/%2$s Making");
        this.add("gui.principiamagica.workshop.board.stock.status.missing", "%2$s/%3$s -%1$s");
        this.add("gui.principiamagica.workshop.board.stock.status.paused", "Paused");
        this.add("gui.principiamagica.workshop.board.stock.status.paused.tooltip", "Part of the workshop's storage is unloaded. Targets pause until all linked containers load.");
        this.add("gui.principiamagica.workshop.board.stock.status.no_recipe", "No recipe");
        this.add("gui.principiamagica.workshop.board.stock.status.no_recipe.tooltip", "No tablet in the workshop makes this item anymore, so it does nothing.");
        this.add("gui.principiamagica.workshop.board.stock.status.no_destination", "No drop-off");
        this.add("gui.principiamagica.workshop.board.stock.status.no_destination.tooltip", "The delivery place is not a linked container. Link it or reset the delivery place in Settings.");
        this.add("gui.principiamagica.workshop.board.stock.status.full", "%1$s/%2$s Full");
        this.add("gui.principiamagica.workshop.board.stock.status.full.tooltip", "The destination container is full. Golems will resume once there is room.");
        this.add("gui.principiamagica.workshop.board.stock.status.conflict", "! %s");
        this.add("gui.principiamagica.workshop.board.stock.conflict", "Conflict (%s): golems will convert them back and forth.");
        this.add("gui.principiamagica.workshop.board.stock.on_way", "On the way: %s");
        this.add("gui.principiamagica.workshop.board.settings.delivery.label", "Deliver to");
        this.add("gui.principiamagica.workshop.board.settings.pickup.short_label", "Pickup");
        this.add("gui.principiamagica.workshop.board.settings.priority.label", "Priority");
        this.add("gui.principiamagica.workshop.board.settings.priority.orders_first", "Orders first");
        this.add("gui.principiamagica.workshop.board.settings.priority.stock_first", "Stock first");
        this.add("gui.principiamagica.workshop.board.settings.priority.orders_first.tooltip", "Orders first. Click to do keep-in-stock targets first.");
        this.add("gui.principiamagica.workshop.board.settings.priority.stock_first.tooltip", "Stock first. Click to do orders first.");
        this.add("hud.principiamagica.workshop.pick.delivery", "Deliver to: choose a chest");
        this.add("hud.principiamagica.workshop.pick.pickup", "Pickup: choose a chest");
        this.add("hud.principiamagica.workshop.pick.aimed", "%1$s, %2$s m");
        this.add("hud.principiamagica.workshop.pick.choose", "%1$s: choose");
        this.add("hud.principiamagica.workshop.pick.automatic", "%1$s: automatic");
        this.add("hud.principiamagica.workshop.pick.same_chest", "%1$s: same chest as delivery");
        this.add("hud.principiamagica.workshop.pick.cancel", "%1$s: cancel");
        this.add("message.principiamagica.workshop.pick.only_linked", "Only linked chests can be chosen");
        this.add("message.principiamagica.workshop.pick.set_delivery", "Deliver to: %1$s, %2$s m");
        this.add("message.principiamagica.workshop.pick.set_pickup", "Pickup: %1$s, %2$s m");
        this.add("message.principiamagica.workshop.pick.set_delivery_auto", "Deliver to: Automatic");
        this.add("message.principiamagica.workshop.pick.set_pickup_same", "Pickup: Same chest");
        this.add("gui.principiamagica.workshop.board.craft.search", "Search what the workshop makes");
        this.add("gui.principiamagica.workshop.board.craft.search.tooltip", "Type to filter the grid. Favourites stay first.");
        this.add("gui.principiamagica.workshop.board.craft.search.hint", "Search...");
        this.add("gui.principiamagica.workshop.board.preview.kept", "%s in storage, kept for the stock target");
        this.add("gui.principiamagica.workshop.board.preview.in_deposit",
                "%s in Deposit chests. Golems do not take from there: link the chest as Supply and deposit to use them.");
        this.add("gui.principiamagica.workshop.board.craft.cell", "%1$s: %2$s in stock");
        this.add("gui.principiamagica.workshop.board.craft.cell.partial", "%1$s: at least %2$s in stock");
        this.add("gui.principiamagica.workshop.board.craft.cell.counting", "%s: counting the stock...");
        this.add("gui.principiamagica.workshop.board.craft.counting", "Counting...");
        this.add("gui.principiamagica.workshop.board.craft.stock.at_least", "At least %s in stock");
        this.add("gui.principiamagica.workshop.board.craft.cut", "Showing %1$s of %2$s items.");
        this.add("gui.principiamagica.workshop.board.craft.stock", "In stock: %s");
        this.add("gui.principiamagica.workshop.board.craft.unreachable", "Not reachable: %s");
        this.add("gui.principiamagica.workshop.board.craft.close.tooltip", "Close the selected item.");
        this.add("gui.principiamagica.workshop.board.craft.amount", "Amount");
        this.add("gui.principiamagica.workshop.board.craft.amount.tooltip", "How many to order.");
        this.add("gui.principiamagica.workshop.board.craft.order", "Order");
        this.add("gui.principiamagica.workshop.board.craft.order.tooltip", "Places the order. Missing ingredients do not stop it: it waits for them.");
        this.add("gui.principiamagica.workshop.board.craft.favourite", "Pin to the top of the grid");
        this.add("gui.principiamagica.workshop.board.craft.unfavourite", "Unpin from the top of the grid");
        this.add("gui.principiamagica.workshop.board.craft.no_recipes", "The workshop makes nothing yet. Add recipe tablets to a golem or to a shelf.");
        this.add("gui.principiamagica.workshop.board.craft.asleep", "The workshop is asleep. Its recipes show when you come near it.");
        this.add("gui.principiamagica.workshop.board.craft.no_match", "Nothing matches the search.");
        this.add("gui.principiamagica.workshop.board.refused.not_owner", "Only the workshop's owner can change this.");
        this.add("gui.principiamagica.workshop.board.refused.not_found", "That order is gone.");
        this.add("gui.principiamagica.workshop.board.refused.no_room", "Your inventory has no room for these items.");
        this.add("gui.principiamagica.workshop.board.refused.not_yours", "Only its player or the owner takes these.");
        this.add("gui.principiamagica.workshop.board.refused.full", "Too many orders. Finish one first.");
        this.add("gui.principiamagica.workshop.board.refused.no_recipe", "No recipe tablet of this workshop makes that item.");
        this.add("gui.principiamagica.workshop.board.refused.asleep", "The workshop is asleep and does not know yet what it makes. Go near it, then order.");
        this.add("gui.principiamagica.workshop.board.refused.unloaded", "The machine or container is not loaded.");
        this.add("gui.principiamagica.workshop.board.refused.bad_target", "That container is not linked to this workshop.");
        this.add("gui.principiamagica.workshop.board.refused.no_board", "The board is gone or out of reach.");
        this.add("gui.principiamagica.workshop.board.refused.not_carried", "The portable board is no longer in your inventory, or is not bound to this board.");
        this.add("gui.principiamagica.workshop.board.refused.other_dimension", "The board is in another dimension.");
        this.add("gui.principiamagica.workshop.board.jei.cannot_make", "Cannot make %s.");
        this.add("gui.principiamagica.workshop.board.jei.open", "Show %s on the order board");
        this.add("gui.principiamagica.workshop.board.asleep", "Asleep: go near it to wake it.");
        this.add("gui.principiamagica.workshop.board.status.no_golem", "No crafting golem is loaded.");
        this.add("gui.principiamagica.workshop.board.refused.no_workshop", "This board has no workshop.");
        this.add("gui.principiamagica.workshop.board.refused.refused", "The server refused that change.");

        this.add("gui.principiamagica.workshop.board.refused.spectator", "Spectators cannot take items.");
        this.add("gui.principiamagica.workshop.board.settings.machines", "Machines: %1$s");
        this.add("gui.principiamagica.workshop.board.machines.empty", "No machine is marked yet. Click one with the Stylus to mark it.");
        this.add("gui.principiamagica.workshop.board.machines.line", "%1$s at %2$s %3$s %4$s");
        this.add("gui.principiamagica.workshop.board.machine.name", "%1$s at %2$s %3$s %4$s");
        this.add("gui.principiamagica.workshop.board.machine.state", "State: %1$s");
        this.add("gui.principiamagica.workshop.board.machine.state.unloaded", "not loaded");
        this.add("gui.principiamagica.workshop.board.machine.state.making", "making");
        this.add("gui.principiamagica.workshop.board.machine.state.idle", "idle");
        this.add("gui.principiamagica.workshop.board.machine.batch.none", "No batch runs in it.");
        this.add("gui.principiamagica.workshop.board.machine.batch", "Batch: %1$s, %2$s of %3$s done");
        this.add("gui.principiamagica.workshop.board.machine.row.batch", "Making %1$s, %2$s of %3$s");
        this.add("gui.principiamagica.workshop.board.machine.row.batch.none", "No batch");
        this.add("gui.principiamagica.workshop.board.machines.row.tooltip", "%1$s\n%2$s\n%3$s");
        this.add("gui.principiamagica.workshop.board.machine.side", "%1$s: %2$s");
        this.add("gui.principiamagica.workshop.board.machine.clear", "Clear batch");
        this.add("gui.principiamagica.workshop.board.machine.clear.tooltip", "Ends the batch in this machine. Anyone who may cancel an order may clear it. Inputs and owed results go to you; sides stay.");
        this.add("gui.principiamagica.workshop.board.machine.clear.confirm", "Really clear?");
        this.add("gui.principiamagica.workshop.board.machine.clear.confirm.tooltip", "Ends the batch now. Inputs and owed results go to you; sides stay.");
        this.add("gui.principiamagica.workshop.board.machine.clear.confirm_short", "Items go to you. Click again to clear.");
        this.add("gui.principiamagica.workshop.board.machine.clear.keep", "Keep");
        this.add("gui.principiamagica.workshop.board.machine.clear.keep.tooltip", "Keeps the batch running.");
        this.add("gui.principiamagica.workshop.board.machine.back.tooltip", "Return to the list of machines without a change.");

        this.add("gui.principiamagica.workshop.board.plan.steps_crafts", "Steps: %1$s, crafts: %2$s");
        this.add("gui.principiamagica.workshop.board.plan.button.tooltip", "Show every step of the plan.");
        this.add("gui.principiamagica.workshop.board.plan.back.tooltip", "Back to the grid.");
        this.add("gui.principiamagica.workshop.board.plan.title", "%1$s x %2$s");
        this.add("gui.principiamagica.workshop.board.plan.archive", "Archive: needs %1$s, free %2$s");
        this.add("gui.principiamagica.workshop.board.plan.archive.tooltip", "Golems keep intermediates, surplus and waiting targets in archive walls while they craft. Raw items stay in storage and are fetched directly. Only empty slates count as free.");
        this.add("gui.principiamagica.workshop.board.plan.cut", "More rows are not shown.");
        this.add("gui.principiamagica.workshop.board.plan.cell.stock", "%1$s: %2$s from stock");
        this.add("gui.principiamagica.workshop.board.plan.cell.hand", "%1$s: golems craft %2$s first");
        this.add("gui.principiamagica.workshop.board.plan.cell.machine", "%1$s: a machine makes %2$s first");
        this.add("gui.principiamagica.workshop.board.plan.cell.missing", "%1$s: %2$s missing");
        this.add("gui.principiamagica.workshop.board.plan.row", "%1$s x %2$s");
        this.add("gui.principiamagica.workshop.board.plan.how.hand", "by hand");
        this.add("gui.principiamagica.workshop.board.plan.how.hand.tooltip", "A golem crafts it at a work mat.");
        this.add("gui.principiamagica.workshop.board.plan.how.machine", "machine");
        this.add("gui.principiamagica.workshop.board.plan.how.machine.tooltip", "A marked machine makes it.");
        this.add("gui.principiamagica.workshop.board.plan.how.stock", "from stock");
        this.add("gui.principiamagica.workshop.board.plan.how.stock.tooltip", "The storage holds it.");
        this.add("gui.principiamagica.workshop.board.plan.how.missing", "missing");
        this.add("gui.principiamagica.workshop.board.plan.how.missing.tooltip", "Not in storage in this amount. Add it to the storage.");
        this.add("gui.principiamagica.workshop.board.plan.blocker.no_archive", "Waits: no archive wall is loaded.");
        this.add("gui.principiamagica.workshop.board.plan.blocker.no_archive.tooltip", "Golems need a linked archive wall to store intermediate items in. Come near it.");
        this.add("gui.principiamagica.workshop.board.plan.blocker.no_mat", "Waits: no work mat is loaded.");
        this.add("gui.principiamagica.workshop.board.plan.blocker.no_mat.tooltip", "Golems need a linked work mat to craft on. Come near it.");
        this.add("gui.principiamagica.workshop.board.plan.blocker.no_place", "Waits for a free parallel order.");
        this.add("gui.principiamagica.workshop.board.plan.blocker.no_place.tooltip", "Every parallel order is running. Wait for one to finish, or place more water clocks around a scribal orrery.");
        this.add("gui.principiamagica.workshop.board.plan.blocker.archive_space", "Waits: the archive lacks room.");
        this.add("gui.principiamagica.workshop.board.plan.blocker.archive_space.tooltip", "Not enough empty archive slots. Link another wall, or order fewer.");
        this.add("gui.principiamagica.workshop.board.plan.blocker.too_large", "Too large to plan. Order fewer.");
        this.add("gui.principiamagica.workshop.board.plan.blocker.too_large.tooltip", "This order takes too many crafts for one plan. Order fewer at a time.");
        this.add("gui.principiamagica.workshop.board.plan.blocker.no_machine", "Waits: a step has no marked machine.");
        this.add("gui.principiamagica.workshop.board.plan.blocker.no_machine.tooltip", "A step needs a machine. Link one, and mark it for this work.");
        this.add("gui.principiamagica.workshop.board.plan.blocker.missing", "Missing items: the order waits for them.");
        this.add("gui.principiamagica.workshop.board.plan.blocker.missing.tooltip", "Put the missing items in the storage, then the golems start.");
        this.add("gui.principiamagica.workshop.board.plan.blocker.needs_parts", "Golems could craft it: add archive and mat.");
        this.add("gui.principiamagica.workshop.board.plan.blocker.needs_parts.tooltip", "Golems could craft the missing items: needs an archive and a work mat.");
        this.add("gui.principiamagica.workshop.board.preview.waiting", "Counting the ingredients...");
        this.add("gui.principiamagica.workshop.board.preview.crafts.zero", "%1$s crafts make %2$s");
        this.add("gui.principiamagica.workshop.board.preview.crafts.one", "%1$s craft makes %2$s");
        this.add("gui.principiamagica.workshop.board.preview.crafts.other", "%1$s crafts make %2$s");
        this.add("gui.principiamagica.workshop.board.preview.tooltip", "The ingredients the crafts need, with the workshop's stock. A red number is missing.");
        this.add("gui.principiamagica.workshop.board.preview.no_crafter", "No crafting golem is loaded.");
        this.add("gui.principiamagica.workshop.board.preview.no_recipe", "No tablet makes this item.");
        this.add("gui.principiamagica.workshop.board.preview.limited", "Too many asks. Wait a moment.");
        this.add("gui.principiamagica.workshop.board.preview.refused", "The amount or the item is not valid.");
        this.add("gui.principiamagica.workshop.board.preview.unavailable", "The preview is not available here.");
        this.add("gui.principiamagica.workshop.board.preview.missing_wait", "Missing items: waits for them.");
        this.add("gui.principiamagica.workshop.board.preview.machine_unmarked", "Needs a %1$s: none is marked, so it waits.");
        this.add("gui.principiamagica.workshop.board.preview.ingredient", "%1$s: %2$s in stock, %3$s needed");
        this.add("gui.principiamagica.workshop.board.preview.ingredient.missing", "%1$s: %2$s free, %3$s needed, %4$s missing");
        this.add("gui.principiamagica.workshop.board.stock.amount.tooltip", "%1$s / %2$s across linked containers");
        this.add("gui.principiamagica.workshop.board.stock.field", "Target");
        this.add("gui.principiamagica.workshop.board.stock.field.tooltip", "Total amount to keep across the workshop. Sent on Enter or when you leave the field. 0 removes the target.");
        this.add("gui.principiamagica.workshop.board.settings.delivery.automatic", "Automatic");
        this.add("gui.principiamagica.workshop.board.settings.place.short", "%1$s, %2$s m");
        this.add("gui.principiamagica.workshop.board.settings.place.missing", "Missing, %1$s m");
        this.add("gui.principiamagica.workshop.board.settings.place.tooltip", "%1$s\nAt %2$s %3$s %4$s (%5$s m, loaded)");
        this.add("gui.principiamagica.workshop.board.settings.place.tooltip.unloaded", "%1$s\nAt %2$s %3$s %4$s (%5$s m, not loaded)");
        this.add("gui.principiamagica.workshop.board.settings.place.tooltip.missing", "Gone or no longer linked\nAt %1$s %2$s %3$s (%4$s m)");
        this.add("gui.principiamagica.workshop.board.settings.delivery.tooltip", "Where the orders are delivered. Automatic picks a deposit container that accepts the item.");
        this.add("gui.principiamagica.workshop.board.settings.delivery.pick.tooltip", "Choose the delivery chest.");
        this.add("gui.principiamagica.workshop.board.settings.delivery.reset.tooltip", "Reset delivery to automatic.");
        this.add("gui.principiamagica.workshop.board.settings.delivery.none", "No containers are linked to the workshop yet.");
        this.add("gui.principiamagica.workshop.board.settings.pickup.short_same", "Same chest");
        this.add("gui.principiamagica.workshop.board.settings.pickup.tooltip", "The chest the waiting items are emptied into, so the player takes them from there. Automatic uses the delivery place.");
        this.add("gui.principiamagica.workshop.board.settings.pickup.pick.tooltip", "Choose the pickup chest.");
        this.add("gui.principiamagica.workshop.board.settings.pickup.reset.tooltip", "Reset pickup to same as delivery.");
        this.add("gui.principiamagica.workshop.board.settings.move_recipes", "Move recipes to shelf");
        this.add("gui.principiamagica.workshop.board.settings.move_recipes.tooltip", "Move recipe tablets from crafting golems to linked tablet shelves. Duplicates and unloaded golems are skipped.");
        this.add("gui.principiamagica.workshop.board.settings.move_recipes.no_shelf", "No tablet shelf is linked to this workshop.");
        this.add("gui.principiamagica.workshop.board.settings.move_recipes.none", "No loaded golem holds a recipe tablet.");
        this.add("gui.principiamagica.workshop.board.settings.move_recipes.result.moved", "Moved %1$s of %2$s recipes.");
        this.add("gui.principiamagica.workshop.board.settings.move_recipes.result.full", "The shelves are full.");
        this.add("gui.principiamagica.workshop.board.settings.move_recipes.result.skipped", "%1$s skipped because already on a shelf.");
        this.add("gui.principiamagica.workshop.board.settings.move_recipes.result.unloaded.one", "%1$s golem not loaded.");
        this.add("gui.principiamagica.workshop.board.settings.move_recipes.result.unloaded.other", "%1$s golems not loaded.");
        this.add("gui.principiamagica.workshop.board.settings.move_recipes.result.unloaded_shelves.one", "%1$s shelf not loaded.");
        this.add("gui.principiamagica.workshop.board.settings.move_recipes.result.unloaded_shelves.other", "%1$s shelves not loaded.");
        this.add("gui.principiamagica.workshop.board.settings.move_recipes.result.no_shelf", "No tablet shelf is linked to this workshop.");
        this.add("gui.principiamagica.workshop.board.settings.move_recipes.result.none", "No golem has a tablet.");
        this.add("gui.principiamagica.workshop.board.craft.to_player.on.tooltip", "Bring it to me: on. Click to send the order to the delivery chest.");
        this.add("gui.principiamagica.workshop.board.craft.to_player.off.tooltip", "Deliver to chest: on. Click to bring the order to you.");
        this.add("gui.principiamagica.workshop.board.craft.to_player.narration", "Delivery destination");
        this.add("block.principiamagica.tablet_shelf", "Tablet Shelf");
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
        this.add("block.principiamagica.glazed_lamp.warding", "Warding Lamp");
        this.add("block.principiamagica.glazed_lamp.greater_warding", "Greater Warding Lamp");
        this.add("block.principiamagica.glazed_lamp.kiln", "Kiln Lamp");
        this.add("block.principiamagica.glazed_lamp.greater_kiln", "Greater Kiln Lamp");
        this.add("block.principiamagica.glazed_lamp.warding_kiln", "Warding Kiln Lamp");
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
        this.add("hud.principiamagica.gauge.hint.set_filter", "%s empty-handed: configure filter (or use a filled phial)");
        this.add("hud.principiamagica.gauge.hint.set_filter_to", "%s: set filter to %s");
        this.add("hud.principiamagica.gauge.hint.clear_filter", "%s with empty hand: clear filter");
        this.add("gui.principiamagica.gauge.reading_fill", "Reading: Fill Level");
        this.add("gui.principiamagica.gauge.any_principle", "Any principle");
        this.add("gui.principiamagica.gauge.fill_level_hint", "Reads the vessel's fill level regardless of the principles in it");
        this.add("gui.principiamagica.gauge.clear", "Clear");
        this.add("gui.principiamagica.gauge.clear_tooltip", "Clears the filter so the gauge reads the vessel's fill level regardless of the principles in it");
        this.add("gui.principiamagica.gauge.signal", "Signal: %s");
        this.add("gui.principiamagica.gauge.held", "Held gauge");
        this.add("gui.principiamagica.gauge.search_hint", "Search principles...");
        this.add("gui.principiamagica.gauge.no_match", "No matching principles");
        this.add("gui.principiamagica.gauge.grade.primal", "Primal");
        this.add("gui.principiamagica.gauge.grade.exalted", "Exalted");
        this.add("gui.principiamagica.gauge.grade.compound_light", "Compound (Light)");
        this.add("gui.principiamagica.gauge.grade.compound_dark", "Compound (Dark)");
        this.add("gui.principiamagica.gauge.components", "From %s + %s");
        this.add("gui.principiamagica.gauge.click_add", "Click to add to chain");
        this.add("gui.principiamagica.gauge.chain_full", "Chain limit reached");
        this.add("gui.principiamagica.gauge.chain_click_remove", "Left-click: remove one · Right-click: remove link");
        this.add("tooltip.principiamagica.principle_gauge.filter", "Filter: %s");
        this.add("tooltip.principiamagica.principle_gauge.hint_held", "%s to configure before placing");
        this.add("hud.principiamagica.censer.empty", "Out: no incense cone");
        this.add("hud.principiamagica.censer.hint.light", "%s with an incense cone: light it");
        this.add("hud.principiamagica.censer.burning", "Burning: %s s left");
        this.add("hud.principiamagica.censer.unlit", "Not burning");
        this.add("hud.principiamagica.censer.radius", "Range: %s blocks");
        this.add("hud.principiamagica.censer.hint.douse", "%s empty-handed: douse it and take the cone back");
        this.add("hud.principiamagica.censer.hint.range", "%s: show the range");
        this.add("hud.principiamagica.censer.regen", "Regeneration %s nearby");
        this.add("hud.principiamagica.censer.regen_off", "Regeneration off");
        this.add("hud.principiamagica.censer.crops", "Crops: %s growth tries every 2 s");
        this.add("hud.principiamagica.censer.crops_off", "Crops: no growth");
        this.add("hud.principiamagica.censer.ash", "Harmful effects nearby run out %s times as fast");
        this.add("hud.principiamagica.censer.ash_off", "Ailments run out normally");
        this.add("hud.principiamagica.lamp.lit", "On");
        this.add("hud.principiamagica.lamp.unlit", "Off");
        this.add("hud.principiamagica.lamp.repel", "Repels hostile mobs within %s blocks");
        this.add("hud.principiamagica.lamp.repel_off", "Repel off");
        this.add("hud.principiamagica.lamp.kiln", "Alchemy +%s%% speed within %s blocks");
        this.add("hud.principiamagica.lamp.kiln_off", "Alchemy boost off");
        this.add("hud.principiamagica.lamp.hint.switch_off", "%s: switch off");
        this.add("hud.principiamagica.lamp.hint.switch_on", "%s: switch on");
        this.add("block.principiamagica.black_earth", "Black Earth");
        this.add("block.principiamagica.black_earth_farmland", "Black Earth Farmland");

        // Jade's config screen looks up one title per provider UID, every UID in JadeUids.ALL needs one
        this.add(JadeUids.configKey(JadeUids.LIBATION), "Libation");
        this.add(JadeUids.configKey(JadeUids.WORKSHOP), "Golem workshop");
        this.add(JadeUids.configKey(JadeUids.WORKSHOP_MACHINE), "Golem workshop machines");
        this.add("hud.principiamagica.workshop.not_linked", "Not linked to a workshop");
        this.add("hud.principiamagica.workshop.link_hint", "Link it with the Stylus");
        this.add("hud.principiamagica.workshop.board.first_order", "%s: %s/%s");
        this.add("hud.principiamagica.workshop.board.open", "Open orders: %s");
        this.add("hud.principiamagica.workshop.board.golems", "Golems: %s");
        this.add("hud.principiamagica.workshop.board.hint.open", "%s: open");
        this.add("hud.principiamagica.workshop.board.machines", "Machines: %s");
        this.add("hud.principiamagica.workshop.board.machines.making", "%1$s making");
        this.add("hud.principiamagica.workshop.orrery.orders", "Parallel orders in use: %s/%s");
        this.add("hud.principiamagica.workshop.orrery.depth", "Plan depth: %s");
        this.add("hud.principiamagica.workshop.orrery.depth_capped", "Depth capped by research at %s");
        this.add("hud.principiamagica.workshop.orrery.clocks", "Water clocks: %s");
        this.add("hud.principiamagica.workshop.orrery.rings", "Astrolabe rings: %s");
        this.add("hud.principiamagica.workshop.orrery.pairs", "Mirrored pairs: %s");
        this.add("hud.principiamagica.orrery.placement.orders", "Parallel orders %s -> %s");
        this.add("hud.principiamagica.orrery.placement.depth", "Plan depth %s -> %s");
        this.add("hud.principiamagica.orrery.placement.mirrored_pair", " (mirrored pair)");
        this.add("hud.principiamagica.orrery.placement.outside_range", "Outside the orrery's range");
        this.add("hud.principiamagica.orrery.placement.clock_cap", "Already at %s water clocks");
        this.add("hud.principiamagica.orrery.placement.depth_capped", "Depth capped by research");
        this.add("hud.principiamagica.workshop.mat.free", "Free");
        this.add("hud.principiamagica.workshop.mat.crafts", "%s crafts %s");
        this.add("hud.principiamagica.workshop.mat.works", "%s works here");
        this.add("hud.principiamagica.workshop.shelf.tablets", "Tablets: %s of %s");
        this.add("hud.principiamagica.workshop.shelf.makes", "Makes %s");
        this.add("hud.principiamagica.workshop.shelf.hint.add", "%s with a recipe tablet: add it");
        this.add("hud.principiamagica.workshop.archive.size", "Wall: %s x %s");
        this.add("hud.principiamagica.workshop.archive.used", "%s of %s slots");
        this.add("hud.principiamagica.workshop.archive.orders", "Orders using it: %s");
        this.add("hud.principiamagica.workshop.archive.no_order", "No order uses it");
        this.add("hud.principiamagica.workshop.archive.reason.needs_rectangle", "needs a filled rectangle of at least 2 by 2");
        this.add("hud.principiamagica.workshop.archive.reason.only_one_index", "only one index");
        this.add("hud.principiamagica.workshop.archive.reason.too_large", "too large");
        this.add("hud.principiamagica.workshop.machine.idle", "Idle");
        this.add("hud.principiamagica.workshop.machine.making", "Making %s, %s of %s");
        this.add("hud.principiamagica.workshop.water_clock.no_orrery", "No orrery in range");
        this.add("hud.principiamagica.workshop.water_clock.idle", "Idle");
        this.add("hud.principiamagica.workshop.water_clock.tracking", "Tracking %s: %s%%");
        // Client config: interface
        this.add("config.principiamagica.interface", "HUD & Tooltips");
        this.add("config.principiamagica.interface.tooltip", "HUD overlays and item tooltip settings.");
        this.add("config.principiamagica.interface.button", "Edit");
        this.add("config.principiamagica.interface.block_info", "Block info");
        this.add("config.principiamagica.interface.block_info.tooltip", "Block information overlays for libation and golem workshop blocks.");
        this.add("config.principiamagica.interface.block_info.button", "Edit");
        this.add("config.principiamagica.interface.block_info.hud", "In HUD");
        this.add("config.principiamagica.interface.block_info.hud.tooltip", "Show the information of a block under the crosshair in the HUD.");
        this.add("config.principiamagica.interface.block_info.jade", "In Jade");
        this.add("config.principiamagica.interface.block_info.jade.tooltip", "Show the information of a block in the Jade tooltip, the same rows as the HUD.");
        this.add("config.principiamagica.interface.showPrincipleTooltips", "Principles on item tooltips");
        this.add("config.principiamagica.interface.showPrincipleTooltips.tooltip", "Whether item tooltips list the principles an item dissolves into. Always shows them, When Shift is held shows them only while Shift is held (with a hint line otherwise), and Never hides them entirely.");
        this.add("config.principiamagica.show_principle_tooltips.always", "Always");
        this.add("config.principiamagica.show_principle_tooltips.when_shift_held", "When Shift is held");
        this.add("config.principiamagica.show_principle_tooltips.never", "Never");

        // Client config: eye_of_sight
        this.add("config.principiamagica.eye_of_sight", "Eye of Sight");
        this.add("config.principiamagica.eye_of_sight.tooltip", "Eye of Sight slot and glint scanning settings.");
        this.add("config.principiamagica.eye_of_sight.button", "Edit");
        this.add("config.principiamagica.eye_of_sight.slot", "Eye slot");
        this.add("config.principiamagica.eye_of_sight.slot.tooltip", "Behavior and screen placement of the Sight eye slot.");
        this.add("config.principiamagica.eye_of_sight.slot.button", "Edit");
        this.add("config.principiamagica.eye_of_sight.slot.scroll", "Scroll to reach slot");
        this.add("config.principiamagica.eye_of_sight.slot.scroll.tooltip", "Scroll past the last hotbar slot to reach the eye slot of the Sight. Off, the eye is only reached with its key.");
        this.add("config.principiamagica.eye_of_sight.slot.anchor", "Position");
        this.add("config.principiamagica.eye_of_sight.slot.anchor.tooltip", "Where the Sight eye slot sits on container screens: beside the hotbar on the right or the left, or at a custom position.");
        this.add("config.principiamagica.eye_slot_anchor.hotbar_right", "Right of hotbar");
        this.add("config.principiamagica.eye_slot_anchor.hotbar_left", "Left of hotbar");
        this.add("config.principiamagica.eye_slot_anchor.custom", "Custom");
        this.add("config.principiamagica.eye_of_sight.slot.x", "Horizontal offset");
        this.add("config.principiamagica.eye_of_sight.slot.x.tooltip", "Custom Sight eye slot position: pixels from the left edge of the container screen. Only used with the custom anchor.");
        this.add("config.principiamagica.eye_of_sight.slot.y", "Vertical offset");
        this.add("config.principiamagica.eye_of_sight.slot.y.tooltip", "Custom Sight eye slot position: pixels from the top edge of the container screen. Only used with the custom anchor.");
        this.add("config.principiamagica.eye_of_sight.glint", "Glints");
        this.add("config.principiamagica.eye_of_sight.glint.tooltip", "Range and per-tick budget for the Sight's glint scan.");
        this.add("config.principiamagica.eye_of_sight.glint.button", "Edit");
        this.add("config.principiamagica.eye_of_sight.glint.radius", "Scan radius");
        this.add("config.principiamagica.eye_of_sight.glint.radius.tooltip", "Blocks around the player that the Sight scans for suspicious blocks to glint through cover. Zero turns the glint off.");
        this.add("config.principiamagica.eye_of_sight.glint.budget", "Scan budget per tick");
        this.add("config.principiamagica.eye_of_sight.glint.budget.tooltip", "Blocks the Sight checks each tick when it scans for glints. A higher budget finds them sooner, and costs more each tick.");

        // Client config: stylus
        this.add("config.principiamagica.stylus", "Stylus");
        this.add("config.principiamagica.stylus.tooltip", "Stylus HUD and hint settings.");
        this.add("config.principiamagica.stylus.button", "Edit");
        this.add("config.principiamagica.stylus.casting_stylus", "Casting Stylus");
        this.add("config.principiamagica.stylus.casting_stylus.tooltip", "Casting Stylus HUD and usage hint settings.");
        this.add("config.principiamagica.stylus.casting_stylus.button", "Edit");
        this.add("config.principiamagica.stylus.casting_stylus.hud", "HUD");
        this.add("config.principiamagica.stylus.casting_stylus.hud.tooltip", "Position of the main Casting Stylus HUD.");
        this.add("config.principiamagica.stylus.casting_stylus.hud.button", "Edit");
        this.add("config.principiamagica.stylus.casting_stylus.hud.anchor", "Anchor");
        this.add("config.principiamagica.stylus.casting_stylus.hud.anchor.tooltip", "Screen corner or edge where the Casting Stylus HUD is anchored.");
        this.add("config.principiamagica.stylus.casting_stylus.hud.x", "Horizontal offset");
        this.add("config.principiamagica.stylus.casting_stylus.hud.x.tooltip", "Horizontal offset in GUI pixels. Positive values move right; negative values move left.");
        this.add("config.principiamagica.stylus.casting_stylus.hud.y", "Vertical offset");
        this.add("config.principiamagica.stylus.casting_stylus.hud.y.tooltip", "Vertical offset in GUI pixels. Positive values move down; negative values move up.");
        this.add("config.principiamagica.stylus.casting_stylus.usage_hints", "Usage hints");
        this.add("config.principiamagica.stylus.casting_stylus.usage_hints.tooltip", "Visibility, layout, and position of the Casting Stylus usage hints.");
        this.add("config.principiamagica.stylus.casting_stylus.usage_hints.button", "Edit");
        this.add("config.principiamagica.stylus.casting_stylus.usage_hints.enabled", "Show action hints");
        this.add("config.principiamagica.stylus.casting_stylus.usage_hints.enabled.tooltip", "Show the action hints panel while holding a Casting Stylus.");
        this.add("config.principiamagica.stylus.casting_stylus.usage_hints.merged", "Merge into HUD");
        this.add("config.principiamagica.stylus.casting_stylus.usage_hints.merged.tooltip", "Show the action hints inside the main Casting Stylus HUD, below the selected lens. When enabled, anchor, horizontal offset and vertical offset in this section are ignored.");
        this.add("config.principiamagica.stylus.casting_stylus.usage_hints.anchor", "Anchor");
        this.add("config.principiamagica.stylus.casting_stylus.usage_hints.anchor.tooltip", "Screen corner or edge where the separate action hints panel is anchored. Ignored when merged into the HUD.");
        this.add("config.principiamagica.stylus.casting_stylus.usage_hints.x", "Horizontal offset");
        this.add("config.principiamagica.stylus.casting_stylus.usage_hints.x.tooltip", "Horizontal offset of the separate action hints panel in GUI pixels. Positive values move right; negative values move left. Ignored when merged into the HUD.");
        this.add("config.principiamagica.stylus.casting_stylus.usage_hints.y", "Vertical offset");
        this.add("config.principiamagica.stylus.casting_stylus.usage_hints.y.tooltip", "Vertical offset of the separate action hints panel in GUI pixels. Positive values move down; negative values move up. Ignored when merged into the HUD.");
        this.add("config.principiamagica.stylus_hud_anchor.top_left", "Top left");
        this.add("config.principiamagica.stylus_hud_anchor.top_center", "Top center");
        this.add("config.principiamagica.stylus_hud_anchor.top_right", "Top right");
        this.add("config.principiamagica.stylus_hud_anchor.middle_left", "Middle left");
        this.add("config.principiamagica.stylus_hud_anchor.middle_right", "Middle right");
        this.add("config.principiamagica.stylus_hud_anchor.bottom_left", "Bottom left");
        this.add("config.principiamagica.stylus_hud_anchor.bottom_center", "Bottom center");
        this.add("config.principiamagica.stylus_hud_anchor.bottom_right", "Bottom right");

        // Client config: world_display
        this.add("config.principiamagica.world_display", "World display");
        this.add("config.principiamagica.world_display.tooltip", "In-world visual cues and placement previews.");
        this.add("config.principiamagica.world_display.button", "Edit");
        this.add("config.principiamagica.world_display.scarabLineOfSightHalo", "Seeking Scarab out-of-sight halo");
        this.add("config.principiamagica.world_display.scarabLineOfSightHalo.tooltip", "Show a brief ring of glints around the Seeking Scarab while you cannot see it, for example behind a wall. Only its owner sees it.");
        this.add("config.principiamagica.world_display.orreryPlacementGhosts", "Orrery placement ghosts");
        this.add("config.principiamagica.world_display.orreryPlacementGhosts.tooltip", "Show translucent placement ghosts and capacity preview lines while holding a water clock or astrolabe ring.");

        // Client config: other
        this.add("config.principiamagica.other", "Other");
        this.add("config.principiamagica.other.tooltip", "Miscellaneous client state and preferences.");
        this.add("config.principiamagica.other.button", "Edit");
        this.add("config.principiamagica.other.scribesDeskTutorialSeen", "Scribe's Desk tutorial seen");
        this.add("config.principiamagica.other.scribesDeskTutorialSeen.tooltip", "Set once the Scribe's Desk tutorial has been shown. It opens automatically the first time a desk is opened.");

        // Common config: golems
        this.add("config.principiamagica.golems", "Golems");
        this.add("config.principiamagica.golems.tooltip", "Golem workshop and protection settings.");
        this.add("config.principiamagica.golems.button", "Edit");
        this.add("config.principiamagica.golems.workshopPartRange", "Workshop part range");
        this.add("config.principiamagica.golems.workshopPartRange.tooltip", "The most blocks a workshop part (such as a tablet shelf) may be from its order board to be linked to it.");
        this.add("config.principiamagica.golems.couriers", "Courier delivery");
        this.add("config.principiamagica.golems.couriers.tooltip", "Whether a golem carries a complete order to its player. Off: the order waits for pickup at the workshop's pickup chest.");
        this.add("config.principiamagica.golems.multiStepCrafting", "Multi-step crafting");
        this.add("config.principiamagica.golems.multiStepCrafting.tooltip", "Whether golems of a workshop with an archive and a work mat craft the missing items of an order in several steps. Off: orders are crafted in one step, and running multi-step orders return their items to storage.");
        this.add("config.principiamagica.golems.protectGolemsFromWipes", "Protect golems from entity wipes");
        this.add("config.principiamagica.golems.protectGolemsFromWipes.tooltip", "Whether golems are spared from untargeted entity wipes (such as /kill @e[type=!player] or lag-clearing kill() calls). Golems can still be removed when specifically targeted or by normal damage.");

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
        this.add("subtitles.principiamagica.coffer.open", "Coffer opens");
        this.add("subtitles.principiamagica.coffer.close", "Coffer closes");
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
        this.add("subtitles.principiamagica.stylus.link_sorted", "Sorted container linked");
        this.add("subtitles.principiamagica.stylus.link_catch_all", "Catch-all container linked");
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
        this.add("item.principiamagica.recipe_tablet", "Recipe Tablet");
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
        for (int i = 0; i < OreKernels.METALS.size(); i++) {
            String metal = OreKernels.METALS.get(i).name();
            String title = Character.toUpperCase(metal.charAt(0)) + metal.substring(1);
            this.add("item." + PrincipiaMagica.MODID + "." + OreKernels.itemName(OreKernels.METALS.get(i)), title + " Ore Kernel");
            this.addTooltip(ItemRegistry.ORE_KERNELS.get(i), "Crystallised from metal or ore in the Imbuing Trough. Smelts or blasts into one " + metal + " ingot.");
        }
        this.add("item.principiamagica.brass_nugget", "Brass Nugget");
        this.add("block.principiamagica.brass_block", "Block of Brass");
        this.add("item.principiamagica.wet_axiom_of_harvest", "Wet Axiom of Harvest");
        this.add("item.principiamagica.wet_axiom_of_felling", "Wet Axiom of Felling");
        this.add("item.principiamagica.axiom_of_harvest", "Axiom of Harvest");
        this.add("item.principiamagica.axiom_of_felling", "Axiom of Felling");
        this.add("item.principiamagica.wet_axiom_of_storage", "Wet Axiom of Storage");
        this.add("item.principiamagica.axiom_of_storage", "Axiom of Storage");
        this.add("item.principiamagica.wet_axiom_of_crafting", "Wet Axiom of Crafting");
        this.add("item.principiamagica.axiom_of_crafting", "Axiom of Crafting");
        this.add("item.principiamagica.unfired_clay_phial", "Unfired Clay Phial");
        this.add("item.principiamagica.clay_phial", "Clay Phial");
        this.add("item.principiamagica.clay_phial.filled", "Clay Phial of %s");
        this.add("item.principiamagica.natron_sponge", "Natron Sponge");
        this.add("item.principiamagica.clay_phial_open_icon", "Dummy item for rendering.");
        this.add("item.principiamagica.clay_phial_labeled_icon", "Dummy item for rendering.");

        this.add("tooltip.principiamagica.clay_phial.hint_use", "%s a slab, trough or vessel to draw or pour (up to 250 mB).");
        this.add("tooltip.principiamagica.clay_phial.hint_stylus", "Click onto a Casting Stylus in an inventory to recharge it with a pure phial.");
        this.add("tooltip.principiamagica.natron_sponge.hint_pour", "%s a vessel to remove its libation.");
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
        this.add("entity.principiamagica.courier_double", "Courier Double");
        this.add("entity.principiamagica.lunar_crescent", "Lunar Crescent");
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
        this.add("golem_task.principiamagica.collect", "Collecting %s");
        this.add("golem_task.principiamagica.deliver", "Delivering %s");
        this.add("golem_task.principiamagica.follow", "Following you");
        this.add("golem_task.principiamagica.stay", "Staying");
        this.add("golem_task.principiamagica.craft", "Crafting %s");
        this.add("golem_task.principiamagica.gather", "Gathering %s");
        this.add("golem_task.principiamagica.work_area", "the work area");
        this.add("message.principiamagica.golem.slots_full", "Both of the golem's slots are full");
        this.add("message.principiamagica.golem.tablet_given", "The golem has the recipe tablet");
        this.add("golem_status.principiamagica.ok", "Working");
        this.add("golem_status.principiamagica.no_purpose", "Purposeless");
        this.add("golem_status.principiamagica.no_zone", "No work zone");
        this.add("golem_status.principiamagica.missing_tool", "Missing tool");
        this.add("golem_status.principiamagica.no_deposit", "No deposit container");
        this.add("golem_status.principiamagica.no_supply", "No supply container");
        this.add("golem_status.principiamagica.deposit_full", "Deposit full");
        this.add("golem_status.principiamagica.needs_supplies", "Needs supplies");
        this.add("golem_status.principiamagica.no_storage", "No storage containers");
        this.add("golem_status.principiamagica.storage_full", "Storage full");
        this.add("golem_status.principiamagica.no_storage.description", "Link a sorted container and a catch-all or intake container for it to sort items between.");
        this.add("golem_status.principiamagica.storage_full.description", "No container it may put its items into has room for them.");
        this.add("golem_status.principiamagica.container_unreachable", "Container unreachable");
        this.add("golem_status.principiamagica.container_unreachable.description", "A container with items has no free side the golem can reach.");
        this.add("message.principiamagica.stylus.no_work_area", "The storage golem works from its containers, it has no work area");
        this.add("golem_status.principiamagica.intake_stuck", "Intake stuck");
        this.add("golem_status.principiamagica.intake_stuck.description", "An item in an intake has no sorted container or catch-all with room.");
        this.add("golem_status.principiamagica.no_recipe", "Blank recipe tablet");
        this.add("golem_status.principiamagica.no_recipe.description", "Write a recipe on the Recipe Tablet with a Stylus in your inventory.");
        this.add("golem_status.principiamagica.recipe_gone", "Recipe gone");
        this.add("golem_status.principiamagica.recipe_gone.description", "The recipe on the Recipe Tablet no longer exists. Write a new one.");
        this.add("golem_status.principiamagica.no_target", "Nothing kept in stock");
        this.add("golem_status.principiamagica.no_target.description", "The workshop keeps no stock target for this item. Add one on the Order Board's Stock tab.");
        this.add("golem_status.principiamagica.missing_ingredient", "Missing ingredient");
        this.add("golem_status.principiamagica.missing_ingredient.description", "No linked container holds an ingredient it may take.");
        this.add("golem_status.principiamagica.missing_ingredient.named", "Short of %s.");
        this.add("golem_status.principiamagica.missing_ingredient.named_for", "Short of %s to craft %s.");
        this.add("golem_status.principiamagica.missing_ingredient.needs", "Needs %1$s more %2$s");
        this.add("golem_status.principiamagica.no_room", "No room");
        this.add("golem_status.principiamagica.no_room.description", "The container that keeps the item in stock is full.");
        this.add("golem_status.principiamagica.no_machine", "No machine");
        this.add("golem_status.principiamagica.no_machine.description", "No machine of this kind is marked in the workshop. Mark a machine that makes it.");
        this.add("golem_status.principiamagica.no_free_machine", "Machine busy");
        this.add("golem_status.principiamagica.no_free_machine.description", "Every marked machine of this kind is busy. The golem waits for one to be free.");
        this.add("golem_status.principiamagica.waiting_machine", "Waiting for machine");
        this.add("golem_status.principiamagica.waiting_machine.title", "Waiting for %s");
        this.add("golem_status.principiamagica.waiting_machine.description", "The golem waits for the machine to finish.");
        this.add("golem_status.principiamagica.no_mat", "No work mat linked");
        this.add("golem_status.principiamagica.no_mat.description", "Link a Work Mat with the Stylus before crafting without an order board.");
        this.add("golem_status.principiamagica.mat_busy", "Work mat busy");
        this.add("golem_status.principiamagica.mat_busy.description", "The linked Work Mat is in use by another golem. It waits for it to be free.");
        this.add("golem_status.principiamagica.idle_zero", "Amount is 0");
        this.add("golem_status.principiamagica.idle_zero.description", "Set an amount or enable Unlimited on the golem's Job tab to start crafting.");
        this.add("golem_status.principiamagica.other_dimension", "Links in another dimension");
        this.add("golem_status.principiamagica.other_dimension.description", "Its container links belong to another dimension. They are kept, but not used here.");
        this.add("golem_status.principiamagica.ok.description", "The golem is working on its job.");
        this.add("golem_status.principiamagica.no_purpose.description", "Without an axiom it can only stay or follow you.");
        this.add("golem_status.principiamagica.no_zone.description", "Without a work area the golem has nothing to work on.");
        this.add("golem_status.principiamagica.missing_tool.description", "Without the right tool it cannot harvest, plant or chop.");
        this.add("golem_status.principiamagica.no_deposit.description", "What it makes or harvests goes into a deposit container. Link one with the Stylus.");
        this.add("golem_status.principiamagica.no_supply.description", "It takes what it needs from a supply container. Link one with the Stylus.");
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
        this.add("golem_job.principiamagica.storage", "Storage");
        this.add("golem_job.principiamagica.crafting", "Crafting");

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
        this.add("gui.principiamagica.golem.sorted.title", "Sorted");
        this.add("gui.principiamagica.golem.sorted.description", "Containers that hold a kind of item and take more of it while they have room");
        this.add("gui.principiamagica.golem.catch_all.title", "Catch-all");
        this.add("gui.principiamagica.golem.catch_all.description", "Containers the golem takes items from to sort into the sorted containers");
        this.add("gui.principiamagica.golem.both.title", "Supply and deposit");
        this.add("gui.principiamagica.golem.crafting.supply.description", "Containers the golem takes ingredients from");
        this.add("gui.principiamagica.golem.crafting.deposit.description", "Containers the golem stores what it crafts in");
        this.add("gui.principiamagica.golem.crafting.both.description", "Containers the golem takes ingredients from and stores what it crafts in");
        this.add("gui.principiamagica.golem.intake.title", "Intake");
        this.add("gui.principiamagica.golem.intake.description", "Containers the golem empties first: into a sorted container, else a catch-all with room");
        this.add("gui.principiamagica.golem.mode.work.tooltip", "The golem works its job");
        this.add("gui.principiamagica.golem.mode.work.disabled", "Work needs an axiom");
        this.add("gui.principiamagica.golem.mode.follow.tooltip", "The golem follows you");
        this.add("gui.principiamagica.golem.mode.stay.tooltip", "The golem stays where it is");
        this.add("hud.principiamagica.stylus.role.supply", "Supply");
        this.add("hud.principiamagica.stylus.role.deposit", "Deposit");
        this.add("hud.principiamagica.stylus.role.both", "Both");
        this.add("hud.principiamagica.stylus.role.sorted", "Sorted");
        this.add("hud.principiamagica.stylus.role.catch_all", "Catch-all");
        this.add("hud.principiamagica.stylus.role.intake", "Intake");
        this.add("hud.principiamagica.stylus.not_linked", "Not linked");
        this.add("hud.principiamagica.stylus.pending_corner", "Corner pending");
        this.add("hud.principiamagica.stylus.moving_corner", "Moving corner");
        this.add("hud.principiamagica.stylus.corner_locked", "Corner locked (look away to release)");
        this.add("key_combo.principiamagica.right_click", "Right Click");
        this.add("key_combo.principiamagica.hold_right_click", "Hold Right Click");
        this.add("key_combo.principiamagica.crouch_right_click", "Crouch + Right Click");
        this.add("key_combo.principiamagica.crouch_left_click", "Crouch + Left Click");
        this.add("key_combo.principiamagica.crouch_scroll", "Crouch + Scroll");
        this.add("key_combo.principiamagica.escape", "Escape");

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
        this.add("hud.principiamagica.stylus.hint.select_golem", "%s: select a golem");
        this.add("hud.principiamagica.stylus.aiming_optic", "Aiming optic");
        this.add("hud.principiamagica.stylus.hint.meridian_aim", "%s: select to aim");
        this.add("hud.principiamagica.stylus.hint.meridian_aim_here", "%s: aim here");
        this.add("hud.principiamagica.stylus.hint.meridian_pitch", "%s: adjust pitch");
        this.add("hud.principiamagica.stylus.hint.meridian_cancel", "%s: cancel");
        this.add("hud.principiamagica.stylus.hint.meridian_pick_target", "%s on another optic or Dais: aim");
        this.add("hud.principiamagica.stylus.hint.meridian_lock", "%s: lock");
        this.add("hud.principiamagica.stylus.hint.meridian_unlock", "%s: unlock");
        this.add("hud.principiamagica.stylus.hint.meridian_start", "%s: start the ritual");
        this.add("hud.principiamagica.stylus.hint.select", "%s: select");
        this.add("hud.principiamagica.stylus.hint.deselect", "%s: deselect");
        this.add("hud.principiamagica.stylus.hint.select_workshop", "%s: select this board's workshop");
        this.add("hud.principiamagica.stylus.hint.clear_workshop", "%s: clear the workshop selection");
        this.add("hud.principiamagica.stylus.hint.connect_board", "%s: connect or disconnect the golem to this board");
        this.add("hud.principiamagica.stylus.hint.toggle_part", "%s: link or unlink this part to the golem's workshop");
        this.add("hud.principiamagica.stylus.hint.toggle_part_of_workshop", "%s: link or unlink this part to the selected workshop");
        this.add("hud.principiamagica.stylus.hint.toggle_machine", "%1$s: link or unlink. %2$s on a linked face cycles its role");
        this.add("hud.principiamagica.stylus.hint.link_machine", "%1$s: link this machine");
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
        this.add("hud.principiamagica.blocked.no_opposite", "First link has no opposite");
        this.add("hud.principiamagica.blocked.no_solar_beam", "Needs a directed Solar beam");
        this.add("hud.principiamagica.blocked.no_lunar_beam", "Needs a directed Lunar beam");
        this.add("hud.principiamagica.vessel.beam_powered", "%s Beam: %s%%");
        this.add("hud.principiamagica.vessel.beam_missing", "Awaiting directed %s beam");
        this.add("hud.principiamagica.vessel.isfet_residue", "Emitting Isfet");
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
        this.add("tooltip.principiamagica.axiom.effect.sap_carry", "+%s extra carried stacks");
        this.add("tooltip.principiamagica.axiom.effect.sap_none", "No effect for this job yet");
        this.add("tooltip.principiamagica.axiom.effect.ash", "+%s blocks interaction reach");
        this.add("tooltip.principiamagica.kohl_makeup.gleam", "Night Vision while the Sight lasts");
        this.add("tooltip.principiamagica.kohl_makeup.sap", "Longer gaze reach while the Sight lasts");
        this.add("tooltip.principiamagica.kohl_makeup.silt", "Sense nearby ores while the Sight lasts");
        this.add("tooltip.principiamagica.sandals.sap", "More movement speed");
        this.add("tooltip.principiamagica.sandals.gleam", "Step up higher ledges");
        this.add("tooltip.principiamagica.sandals.silt", "Softer landings from greater falls");
        this.add("tooltip.principiamagica.unguent_salve.sap", "Heals more");
        this.add("tooltip.principiamagica.unguent_salve.silt", "Grants Absorption");
        this.add("tooltip.principiamagica.myrrh_incense_cone.sap", "Grows crops faster, heals more nearby");
        this.add("tooltip.principiamagica.myrrh_incense_cone.gleam", "Effects reach farther");
        this.add("tooltip.principiamagica.myrrh_incense_cone.silt", "Burns longer");
        this.add("tooltip.principiamagica.myrrh_incense_cone.ash", "Harmful effects nearby run out faster");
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
        this.add("jei.principiamagica.crystallisation.chance", "%s%%");
        this.add("jei.principiamagica.crystallisation.byproduct", "%s%% chance of also making %s");
        this.add("jei.principiamagica.time_at_full_light", "%s s at full light");
        this.add("jei.principiamagica.time", "%s s");
        this.add("gui.principiamagica.golem.status_hint.no_purpose", "Give it an axiom");
        this.add("gui.principiamagica.golem.status_hint.other_dimension", "Link containers in this dimension");
        this.add("gui.principiamagica.golem.status_hint.no_zone", "Carve a work area with the Stylus");
        this.add("gui.principiamagica.golem.status_hint.no_storage", "Link containers with the Stylus");
        this.add("gui.principiamagica.golem.status_hint.missing_tool", "Put a matching tool in its hand");
        this.add("gui.principiamagica.golem.status_hint.no_deposit", "Link a chest with the Stylus");
        this.add("gui.principiamagica.golem.status_hint.no_supply", "Link a chest with the Stylus");
        this.add("gui.principiamagica.golem.status_hint.deposit_full", "Empty it or link another one");
        this.add("gui.principiamagica.golem.status_hint.storage_full", "Make room or link another one");
        this.add("gui.principiamagica.golem.status_hint.container_unreachable", "Free a side of it");
        this.add("gui.principiamagica.golem.status_hint.intake_stuck", "Give its items a place");
        this.add("gui.principiamagica.golem.status_hint.needs_supplies", "Stock a chest with supplies");
        this.add("gui.principiamagica.golem.status_hint.no_recipe", "Write one with the Stylus");
        this.add("gui.principiamagica.golem.status_hint.recipe_gone", "Write a new recipe");
        this.add("gui.principiamagica.golem.status_hint.no_target", "Set a target on the Order Board");
        this.add("gui.principiamagica.golem.status_hint.missing_ingredient", "Stock a supply chest");
        this.add("gui.principiamagica.golem.status_hint.no_room", "Empty the container");
        this.add("gui.principiamagica.golem.status_hint.no_machine", "Link one with the Stylus");
        this.add("gui.principiamagica.golem.status_hint.no_free_machine", "It waits for a free one");
        this.add("gui.principiamagica.golem.status_hint.waiting_machine", "It waits for it to finish");
        this.add("gui.principiamagica.golem.status_hint.no_mat", "Link a Work Mat with the Stylus");
        this.add("gui.principiamagica.golem.status_hint.mat_busy", "It waits for the mat");
        this.add("gui.principiamagica.golem.status_hint.idle_zero", "Set an amount or Unlimited");
        this.add("gui.principiamagica.golem.craft_amount", "Amount");
        this.add("gui.principiamagica.golem.craft_amount.tooltip", "Items to craft (steps of the recipe output). Counts down as items reach the chest; 0 is idle.");
        this.add("gui.principiamagica.golem.craft_unlimited.tooltip", "Unlimited: OFF. Click to craft as long as ingredients exist.");
        this.add("gui.principiamagica.golem.craft_unlimited.tooltip.on", "Unlimited: ON. Click to stop continuous crafting.");

        this.add("tooltip.principiamagica.golem.material", "Material: %s");
        this.add("message.principiamagica.golem.destroyed", "Your %s was destroyed at %s, %s, %s.");
        this.add("item.principiamagica.copper_stylus", "Copper Stylus");
        this.add("item.principiamagica.portable_order_board", "Portable Order Board");
        this.addTooltip(ItemRegistry.PORTABLE_ORDER_BOARD, "Holds the orders of one order board. Use it in the air to open that board from anywhere in its dimension.");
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
        this.add("tooltip.principiamagica.cylinder_seal.probe", "Place it in the offering slot of a Scribe's Desk.");
        this.add("tooltip.principiamagica.cylinder_seal.crumble", "Crumbles after its last charge and cannot be recharged.");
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
        this.add("golem_role.principiamagica.sorted", "Sorted: holds the items it already contains");
        this.add("golem_role.principiamagica.catch_all", "Catch-all: takes any item");
        this.add("golem_role.principiamagica.intake", "Intake: the golem empties it into sorted or catch-all containers");

        this.add("message.principiamagica.golem.job_removed", "Axiom removed");
        this.add("message.principiamagica.golem.job_swapped", "Axiom swapped, previous axiom returned");
        this.add("message.principiamagica.golem.no_job", "This golem has no job");
        this.add("message.principiamagica.golem.not_owner", "You do not own this golem");

        this.add("message.principiamagica.stylus.not_owner", "You do not own this golem");
        this.add("message.principiamagica.stylus.shared_joined", "Golem joined the shared storage");
        this.add("message.principiamagica.stylus.shared_left", "Golem left the shared storage");
        this.add("message.principiamagica.stylus.shared_not_storage", "Only storage golems can share storage");
        this.add("message.principiamagica.stylus.shared_other_kind", "Storage golems and crafting golems cannot share containers");
        this.add("message.principiamagica.stylus.shared_other_dimension", "That golem is in another dimension");
        this.add("message.principiamagica.stylus.links_other_dimension", "Its container links belong to another dimension");
        this.add("gui.principiamagica.golem.shared.count", "Shared by %d");
        this.add("gui.principiamagica.golem.shared.title", "Shared storage");
        this.add("gui.principiamagica.golem.shared.description", "The golems listed here share one storage: its container links are the same for all of them.");
        this.add("gui.principiamagica.golem.shared.leave.title", "Leave the shared storage");
        this.add("gui.principiamagica.golem.shared.leave.description", "The golem keeps the links it had and works on its own from now on.");
        this.add("gui.principiamagica.golem.board_managed", "Works for the order board. Link containers and parts on the board with the Stylus. Its recipe tablet is shared with the board.");
        this.add("gui.principiamagica.golem.checklist.recipe.done", "Recipe ready.");
        this.add("gui.principiamagica.golem.checklist.recipe.done.short", "Recipe ready");
        this.add("gui.principiamagica.golem.checklist.recipe.missing", "No recipe: insert a written Recipe Tablet.");
        this.add("gui.principiamagica.golem.checklist.recipe.missing.short", "No recipe tablet");
        this.add("gui.principiamagica.golem.checklist.recipe.gone", "Recipe gone: write a new one with the Stylus.");
        this.add("gui.principiamagica.golem.checklist.recipe.gone.short", "Recipe gone");
        this.add("gui.principiamagica.golem.checklist.recipe.unloaded", "Recipe shelf not loaded.");
        this.add("gui.principiamagica.golem.checklist.recipe.unloaded.short", "Recipe shelf not loaded");
        this.add("gui.principiamagica.golem.checklist.supply.done", "Supply chest linked.");
        this.add("gui.principiamagica.golem.checklist.supply.done.short", "Supply chest linked");
        this.add("gui.principiamagica.golem.checklist.supply.missing", "No supply chest: link one with your Stylus.");
        this.add("gui.principiamagica.golem.checklist.supply.missing.short", "No supply chest");
        this.add("gui.principiamagica.golem.checklist.supply.unloaded", "Supply chest not loaded or unreachable.");
        this.add("gui.principiamagica.golem.checklist.supply.unloaded.short", "Supply chest not loaded");
        this.add("gui.principiamagica.golem.checklist.deposit.done", "Output chest linked.");
        this.add("gui.principiamagica.golem.checklist.deposit.done.short", "Output chest linked");
        this.add("gui.principiamagica.golem.checklist.deposit.missing", "No output chest: link one with your Stylus.");
        this.add("gui.principiamagica.golem.checklist.deposit.missing.short", "No output chest");
        this.add("gui.principiamagica.golem.checklist.deposit.unloaded", "Output chest not loaded or unreachable.");
        this.add("gui.principiamagica.golem.checklist.deposit.unloaded.short", "Output chest not loaded");
        this.add("gui.principiamagica.golem.checklist.workstation.done", "Station linked.");
        this.add("gui.principiamagica.golem.checklist.workstation.done.short", "Station linked");
        this.add("gui.principiamagica.golem.checklist.workstation.missing", "Work mat or machine missing: link one with your Stylus.");
        this.add("gui.principiamagica.golem.checklist.workstation.missing.short", "No work mat or machine");
        this.add("gui.principiamagica.golem.checklist.workstation.missing_mat", "Work mat missing: use your Stylus to link one.");
        this.add("gui.principiamagica.golem.checklist.workstation.missing_mat.short", "No work mat");
        this.add("gui.principiamagica.golem.checklist.workstation.missing_machine", "%1$s missing: use your Stylus to link one.");
        this.add("gui.principiamagica.golem.checklist.workstation.missing_machine.short", "No %1$s");
        this.add("gui.principiamagica.golem.checklist.workstation.wrong_mat", "Wrong station: link a Work Mat with your Stylus.");
        this.add("gui.principiamagica.golem.checklist.workstation.wrong_mat.short", "Wrong station");
        this.add("gui.principiamagica.golem.checklist.workstation.wrong_machine", "Wrong station: link a %1$s with your Stylus.");
        this.add("gui.principiamagica.golem.checklist.workstation.wrong_machine.short", "Wrong station");
        this.add("gui.principiamagica.golem.checklist.workstation.wrong_generic", "Wrong station: link a Work Mat or machine with your Stylus.");
        this.add("gui.principiamagica.golem.checklist.workstation.wrong_generic.short", "Wrong station");
        this.add("gui.principiamagica.golem.checklist.workstation.unloaded", "Linked station not loaded.");
        this.add("gui.principiamagica.golem.checklist.workstation.unloaded.short", "Station not loaded");
        this.add("gui.principiamagica.golem.checklist.board.recipe.done", "Workshop recipes ready.");
        this.add("gui.principiamagica.golem.checklist.board.recipe.done.short", "Recipes ready");
        this.add("gui.principiamagica.golem.checklist.board.recipe.missing", "No recipe: link a shelf or give a golem a tablet.");
        this.add("gui.principiamagica.golem.checklist.board.recipe.missing.short", "No recipe");
        this.add("gui.principiamagica.golem.checklist.board.recipe.gone", "Recipe gone: replace the tablet with the Stylus.");
        this.add("gui.principiamagica.golem.checklist.board.recipe.gone.short", "Recipe gone");
        this.add("gui.principiamagica.golem.checklist.board.recipe.unloaded", "A recipe shelf is not loaded.");
        this.add("gui.principiamagica.golem.checklist.board.recipe.unloaded.short", "Recipe shelf not loaded");
        this.add("gui.principiamagica.golem.checklist.board.supply.done", "Board supply storage linked.");
        this.add("gui.principiamagica.golem.checklist.board.supply.done.short", "Supply linked");
        this.add("gui.principiamagica.golem.checklist.board.supply.missing", "Board lacks supply storage: link one with your Stylus.");
        this.add("gui.principiamagica.golem.checklist.board.supply.missing.short", "No supply storage");
        this.add("gui.principiamagica.golem.checklist.board.supply.unloaded", "Board supply storage not loaded.");
        this.add("gui.principiamagica.golem.checklist.board.supply.unloaded.short", "Supply storage not loaded");
        this.add("gui.principiamagica.golem.checklist.board.deposit.done", "Board output storage linked.");
        this.add("gui.principiamagica.golem.checklist.board.deposit.done.short", "Output linked");
        this.add("gui.principiamagica.golem.checklist.board.deposit.missing", "Board lacks output storage: link one with your Stylus.");
        this.add("gui.principiamagica.golem.checklist.board.deposit.missing.short", "No output storage");
        this.add("gui.principiamagica.golem.checklist.board.deposit.unloaded", "Board output storage not loaded.");
        this.add("gui.principiamagica.golem.checklist.board.deposit.unloaded.short", "Output storage not loaded");
        this.add("gui.principiamagica.golem.checklist.board.workstation.done", "Board stations ready.");
        this.add("gui.principiamagica.golem.checklist.board.workstation.done.short", "Stations ready");
        this.add("gui.principiamagica.golem.checklist.board.workstation.missing", "Board lacks a station: link one with your Stylus.");
        this.add("gui.principiamagica.golem.checklist.board.workstation.missing.short", "No station");
        this.add("gui.principiamagica.golem.checklist.board.workstation.missing_mat", "Board lacks a Work Mat: link one with your Stylus.");
        this.add("gui.principiamagica.golem.checklist.board.workstation.missing_mat.short", "No work mat");
        this.add("gui.principiamagica.golem.checklist.board.workstation.missing_machine", "Board lacks a %1$s: link one with your Stylus.");
        this.add("gui.principiamagica.golem.checklist.board.workstation.missing_machine.short", "No %1$s");
        this.add("gui.principiamagica.golem.checklist.board.workstation.wrong_mat", "Wrong station: link a Work Mat to the board with your Stylus.");
        this.add("gui.principiamagica.golem.checklist.board.workstation.wrong_mat.short", "Wrong station");
        this.add("gui.principiamagica.golem.checklist.board.workstation.wrong_machine", "Wrong machine: link a %1$s to the board with your Stylus.");
        this.add("gui.principiamagica.golem.checklist.board.workstation.wrong_machine.short", "Wrong station");
        this.add("gui.principiamagica.golem.checklist.board.workstation.wrong_generic", "Wrong station: link one to the board with your Stylus.");
        this.add("gui.principiamagica.golem.checklist.board.workstation.wrong_generic.short", "Wrong station");
        this.add("gui.principiamagica.golem.checklist.board.workstation.unloaded", "A linked station is not loaded.");
        this.add("gui.principiamagica.golem.checklist.board.workstation.unloaded.short", "Station not loaded");
        this.add("message.principiamagica.workshop.connected", "Golem joined the workshop");
        this.add("message.principiamagica.workshop.connected_discarded", "Golem joined the workshop; its own links were discarded");
        this.add("message.principiamagica.workshop.disconnected", "Golem left the workshop");
        this.add("message.principiamagica.workshop.not_owner", "Only the owner can change this workshop");
        this.add("message.principiamagica.workshop.side_set", "%1$s side: now %2$s, next %3$s");
        this.add("message.principiamagica.workshop.side_unchanged", "That side of the machine did not change");
        this.add("hud.principiamagica.machine_side.hint", "%1$s side: %2$s. %3$s makes it %4$s");
        this.add("gui.principiamagica.machine_side.any", "Any");
        this.add("gui.principiamagica.machine_side.input", "Input");
        this.add("gui.principiamagica.machine_side.output", "Output");
        this.add("gui.principiamagica.machine_side.face.up", "Top");
        this.add("gui.principiamagica.machine_side.face.down", "Bottom");
        this.add("gui.principiamagica.machine_side.face.north", "North");
        this.add("gui.principiamagica.machine_side.face.south", "South");
        this.add("gui.principiamagica.machine_side.face.east", "East");
        this.add("gui.principiamagica.machine_side.face.west", "West");
        this.add("message.principiamagica.workshop.not_crafter", "Only crafting golems can join a workshop");
        this.add("message.principiamagica.workshop.part.not_linked", "Not linked to a workshop. Link it with the Stylus.");
        this.add("message.principiamagica.workshop.part.mat", "A golem of this workshop crafts here");
        this.add("message.principiamagica.workshop.part.orrery", "Plans up to %s steps deep and allows %s parallel orders. Water clocks: %s, astrolabe rings: %s, mirrored pairs: %s.");
        this.add("message.principiamagica.workshop.part.orrery.depth_capped", "Research caps the depth at %s.");
        this.add("message.principiamagica.workshop.two_boards", "Golem already belongs to another board");
        this.add("message.principiamagica.workshop.members_full", "This workshop already has the maximum of %d golems");
        this.add("message.principiamagica.workshop.board_restored", "Restored %d links (%d skipped)");
        this.add("message.principiamagica.workshop.board_restore_other_owner", "This board's links belong to another player");
        this.add("message.principiamagica.workshop.board_restore_still_exists", "The original board still exists; break it first");
        this.add("message.principiamagica.workshop.board_restore_already_used", "These saved links were already restored");
        this.add("message.principiamagica.workshop.board_restore_other_dimension", "These links belong to another dimension; none restored (%d skipped)");
        this.add("message.principiamagica.workshop.board_restore_none_in_range", "No saved links are valid or in range here (%d skipped); move closer to place");
        this.add("tooltip.principiamagica.order_board.saved_links", "Saved: %d containers, %d parts");
        this.add("message.principiamagica.workshop.order.finished", "Delivered");
        this.add("message.principiamagica.workshop.order.in_progress", "A golem is making it");
        this.add("message.principiamagica.workshop.order.no_golem", "No golem of the workshop is loaded");
        this.add("message.principiamagica.workshop.order.no_storage", "The golems have no containers linked");
        this.add("message.principiamagica.workshop.order.no_recipe", "No tablet of the workshop makes it");
        this.add("message.principiamagica.workshop.order.no_target", "The chosen delivery container is not linked to a golem that makes it. Link it to one, or choose another place in Settings.");
        this.add("message.principiamagica.workshop.order.no_acceptor", "No deposit container takes it. Link a chest as Deposit that accepts the item, or choose a delivery place in Settings.");
        this.add("message.principiamagica.workshop.order.crafting", "The golems craft the steps of the production.");
        this.add("message.principiamagica.workshop.order.crafting_of", "The golems have made %s of %s crafts.");
        this.add("message.principiamagica.workshop.order.waiting_mat", "Waiting for a free work mat. Link another to go faster.");
        this.add("message.principiamagica.workshop.order.unreachable_mat", "No golem can reach the work mat. Clear a way to it.");
        this.add("message.principiamagica.workshop.order.unreachable_machine", "No golem can reach the machine. Clear a way to it.");
        this.add("message.principiamagica.workshop.order.unreachable_archive", "No golem can reach an archive wall. Clear a way to it.");
        this.add("message.principiamagica.workshop.order.unreachable_container", "No golem can reach the container. Clear a way to it.");
        this.add("message.principiamagica.workshop.order.needs_mat", "Golems need a work mat to craft the missing items. Link one with the Stylus.");
        this.add("message.principiamagica.workshop.order.needs_archive", "Golems need an archive wall to craft the missing items. Link one with the Stylus.");
        this.add("message.principiamagica.workshop.order.waiting_place", "Waiting for a free parallel order. Add water clocks around a scribal orrery, or wait for one to finish.");
        this.add("message.principiamagica.workshop.order.waiting_archive_space", "The archive lacks slots for the plan. Link another wall, or order fewer.");
        this.add("message.principiamagica.workshop.order.plan_too_large", "Too large to plan. Cancel it and order fewer at a time.");
        this.add("message.principiamagica.workshop.order.queued", "Waiting for a golem");
        this.add("message.principiamagica.workshop.order.unreachable", "The delivery container is in an unloaded area");
        this.add("message.principiamagica.workshop.order.no_room", "The delivery container has no room for the item");
        this.add("message.principiamagica.workshop.order.waiting_ingredients", "Waiting for ingredients. Add them to the storage.");
        this.add("message.principiamagica.workshop.order.no_machine", "No machine of this kind is marked in the workshop. Mark a machine that makes it, or order it anyway and wait.");
        this.add("message.principiamagica.workshop.order.waiting_machine", "Waiting for a free machine: the marked ones are busy");
        this.add("message.principiamagica.workshop.order.processing", "A machine is making it");
        this.add("message.principiamagica.workshop.order.asleep", "Asleep: part of the workshop is not loaded. It goes on when it loads.");
        this.add("message.principiamagica.workshop.order.collecting", "The golems collect the items in the order's delivery record.");
        this.add("message.principiamagica.workshop.order.collecting_of", "The golems collect the items: %s of %s are in the delivery record.");
        this.add("message.principiamagica.workshop.order.returning", "The golems return %s items to the storage.");
        this.add("message.principiamagica.workshop.order.returning_full", "The storage is full: %s items stay in the archive slates until it has room.");
        this.add("message.principiamagica.workshop.order.waiting_items.zero", "Waiting for %s more items. Add them to the storage.");
        this.add("message.principiamagica.workshop.order.waiting_items.one", "Waiting for %s more item. Add it to the storage.");
        this.add("message.principiamagica.workshop.order.waiting_items.other", "Waiting for %s more items. Add them to the storage.");
        this.add("message.principiamagica.workshop.order.on_the_way", "A courier is carrying the items to you.");
        this.add("message.principiamagica.workshop.order.waiting_pickup", "The items wait for you: take them at an order board, or in the pickup chest.");
        this.add("message.principiamagica.portable_order_board.bound", "Bound to the order board at %1$s, %2$s, %3$s");
        this.add("message.principiamagica.portable_order_board.unbound", "Not bound: right-click an order board with it first");
        this.add("message.principiamagica.portable_order_board.no_workshop", "This board has no workshop yet. Connect a golem to it with the Stylus first.");
        this.add("message.principiamagica.portable_order_board.other_dimension", "The bound board is in another dimension");
        this.add("message.principiamagica.portable_order_board.board_gone", "The bound board is gone. The portable board is unbound.");
        this.add("message.principiamagica.portable_order_board.workshop_gone", "The bound board has no workshop any more. The portable board is unbound.");
        this.add("tooltip.principiamagica.portable_order_board.unbound", "Not bound to a board. Right-click an order board with it.");
        this.add("tooltip.principiamagica.portable_order_board.bound", "Board: %1$s, %2$s, %3$s in %4$s");
        this.add("message.principiamagica.workshop.not_in_workshop", "Not part of a workshop");
        this.add("message.principiamagica.workshop.other_dimension", "The board is in another dimension");
        this.add("message.principiamagica.workshop.part_linked", "Part linked to the workshop");
        this.add("message.principiamagica.workshop.part_linked_replaced_link", "Machine linked to the workshop, its container link is removed");
        this.add("message.principiamagica.workshop.part_linked_elsewhere", "That machine is linked to another workshop");
        this.add("message.principiamagica.workshop.archive.needs_rectangle", "needs a filled rectangle of at least 2 by 2");
        this.add("message.principiamagica.workshop.archive.only_one_index", "only one index");
        this.add("message.principiamagica.workshop.archive.too_large", "too large");
        this.add("message.principiamagica.stylus.workstation_linked", "Workstation linked");
        this.add("message.principiamagica.stylus.workstation_replaced", "Workstation replaced");
        this.add("message.principiamagica.stylus.workstation_unlinked", "Workstation unlinked");
        this.add("message.principiamagica.stylus.workstation_out_of_range", "Too far from the golem, the range is %d blocks");
        this.add("message.principiamagica.workshop.part_unlinked", "Part unlinked from the workshop");
        this.add("message.principiamagica.workshop.out_of_range", "Too far from the board, the range is %d blocks");
        this.add("message.principiamagica.workshop.not_a_part", "That block is not a workshop part");
        this.add("message.principiamagica.workshop.full", "The workshop has the maximum of %d parts");
        this.add("message.principiamagica.stylus.no_golem_selected", "Select a golem first by right-clicking it");
        this.add("message.principiamagica.stylus.golem_not_found", "The selected golem is not nearby");
        this.add("message.principiamagica.stylus.workshop_gone", "The selected workshop is gone");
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
        this.add("tooltip.principiamagica.copper_stylus.selected_optic", "Selected optic: %s, %s, %s");
        this.add("tooltip.principiamagica.copper_stylus.hint_select", "%s a golem to select or deselect it.");
        this.add("tooltip.principiamagica.copper_stylus.hint_pickup", "%s your own golem to pick it up, keeping its workplace.");
        this.add("tooltip.principiamagica.copper_stylus.hint_share", "%s another storage golem while one is selected to share its storage, or to leave it.");

        this.add("tooltip.principiamagica.imprint_tablet.clipboard_empty", "Clipboard: empty");
        this.add("tooltip.principiamagica.imprint_tablet.clipboard", "Clipboard: %s, %s");
        this.add("tooltip.principiamagica.imprint_tablet.hint_copy_paste", "%s a golem to copy its workplace, or to paste the clipboard onto it.");
        this.add("tooltip.principiamagica.imprint_tablet.hint_clear", "%s to clear the clipboard.");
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

        this.addMeridianEntries();

        this.addLibationTooltips();
        this.addPhialAndMaterialTooltips();
        this.addWorkAndGolemTooltips();
        this.addExcavationAndResearchTooltips();
        this.verifyEveryItemHasTooltip();

        this.langCache.data().forEach(this::add);
    }

    private void addMeridianEntries() {
        this.add("block.principiamagica.meridian_dais", "Meridian Dais");
        this.add("block.principiamagica.celestial_collector", "Celestial Collector");
        this.add("block.principiamagica.relay_mirror", "Relay Mirror");
        this.add("block.principiamagica.lens_stand", "Lens Stand");
        this.add("block.principiamagica.libation_prism", "Libation Prism");
        this.add("block.principiamagica.splitter_prism", "Splitter Prism");
        this.add("block.principiamagica.alabaster_obelisk", "Alabaster Obelisk");
        this.add("block.principiamagica.brass_obelisk", "Brass Obelisk");
        this.add("block.principiamagica.lapis_obelisk", "Lapis Obelisk");
        this.add("block.principiamagica.electrum_obelisk", "Electrum Obelisk");
        this.add("block.principiamagica.electrum_relay_mirror", "Electrum Relay Mirror");
        this.add("block.principiamagica.electrum_libation_prism", "Electrum Libation Prism");
        this.add("block.principiamagica.sunfire_lamp", "Sunfire Lamp");
        this.add("block.principiamagica.sun_mote", "Sun-Mote");
        this.add("block.principiamagica.sun_mote.tooltip", "A permanent mote of sunlight that lights its cell at level 15. It cannot be replaced or washed away; break it with a single left-click.");
        this.add("block.principiamagica.moonveil_lamp", "Moonveil Lamp");
        this.add("block.principiamagica.travel_anchor", "Travel Anchor");
        this.add("block.principiamagica.lustral_basin", "Lustral Basin");
        this.add("block.principiamagica.abzu_basin", "Abzu Basin");
        this.add("block.principiamagica.fermenting_vat", "Fermenting Vat");
        this.add("block.principiamagica.alabaster_amphora", "Alabaster Amphora");
        this.add("block.principiamagica.alabaster_lotus_vase", "Alabaster Lotus Vase");
        this.add("block.principiamagica.alabaster_papyrus_vase", "Alabaster Papyrus Vase");

        this.add("item.principiamagica.electrum_ingot", "Electrum Ingot");
        this.add("item.principiamagica.electrum_aperture", "Electrum Aperture");
        this.add("item.principiamagica.electrum_nib", "Electrum Nib");
        this.add("item.principiamagica.electrum_stylus", "Electrum Stylus");
        this.add("item.principiamagica.aegis_of_maat", "Aegis of Ma'at");

        this.addTooltip(ItemRegistry.MERIDIAN_DAIS, "Focuses converging celestial rays to perform ordered Meridian rituals.");
        this.addTooltip(ItemRegistry.CELESTIAL_COLLECTOR, "Gathers Sunlight or Moonlight into an aimable beam. Right-click with the Stylus to aim.");
        this.addTooltip(ItemRegistry.RELAY_MIRROR, "Redirects a celestial beam toward your look direction.");
        this.addTooltip(ItemRegistry.LENS_STAND, "Holds a reagent item in the path of a charged beam in exact step order.");
        this.addTooltip(ItemRegistry.LIBATION_PRISM, "Holds a libation (T2 capacity) and charges passing beams with its Principle Chain.");
        this.addTooltip(ItemRegistry.SPLITTER_PRISM, "Splits a beam into twin rays, or sneak-click to combine converging beams.");
        this.addTooltip(ItemRegistry.ALABASTER_OBELISK, "Stack 3 high to form an obelisk. A complete mirrored pair of equal height around a Meridian Dais raises Ma'at.");
        this.addTooltip(ItemRegistry.BRASS_OBELISK, "Stack 3 high to form an obelisk. A complete mirrored pair of equal height around a Meridian Dais hastens ritual step speed.");
        this.addTooltip(ItemRegistry.LAPIS_OBELISK, "Stack 3 high to form an obelisk. A complete mirrored pair of equal height around a Meridian Dais lowers Ka cost.");
        this.addTooltip(ItemRegistry.ELECTRUM_OBELISK, "Stack 3 high to form an obelisk. Mirrored pairs greatly raise Ma'at, speed, and Ka efficiency for Great Work rites.");
        this.addTooltip(ItemRegistry.ELECTRUM_RELAY_MIRROR, "A low-loss electrum mirror that redirects celestial rays with minimal attenuation.");
        this.addTooltip(ItemRegistry.ELECTRUM_LIBATION_PRISM, "A T3 prism vessel (8 links, x8, 32000 mB) that imbues passing celestial rays with a chain.");
        this.addTooltip(ItemRegistry.SUNFIRE_LAMP, "Casts a Solar ray for a nearby Celestial Collector (overriding sky light) and burns nearby undead.");
        this.addTooltip(ItemRegistry.MOONVEIL_LAMP, "Casts a Lunar ray for a nearby Celestial Collector, overriding sky light.");
        this.addTooltip(ItemRegistry.LUSTRAL_BASIN, "A T2 basin (6 links, x5, 8000 mB). Reconciles Alabaster and unites light exalted principles under a directed Solar beam.");
        this.addTooltip(ItemRegistry.ABZU_BASIN, "A T2 basin (6 links, x5, 8000 mB). Reconciles Marrow and unites dark exalted principles under a directed Lunar beam.");
        this.addTooltip(ItemRegistry.FERMENTING_VAT, "A T2 vat (6 links, x5, 8000 mB) that flips the first link into its opposite and emits Isfet.");
        this.addTooltip(ItemRegistry.ALABASTER_AMPHORA, "A T2 storage vessel holding up to 6 links, x5 multiplicity, and 8000 mB.");
        this.addTooltip(ItemRegistry.ALABASTER_LOTUS_VASE, "A T2 base vase (6 links, x5, 8000 mB) for the uncapped Sema Table.");
        this.addTooltip(ItemRegistry.ALABASTER_PAPYRUS_VASE, "A T2 addition vase (6 links, x5, 8000 mB) for the uncapped Sema Table.");
        this.addTooltip(ItemRegistry.ELECTRUM_INGOT, "A sacred alloy of gold and silver forged on the Meridian Dais.");
        this.addTooltip(ItemRegistry.ELECTRUM_APERTURE, "Apply to an idle Meridian Dais to upgrade it for T3 Great Work rites.");
        this.addTooltip(ItemRegistry.ELECTRUM_NIB, "A precision electrum nib used to forge the Electrum Stylus.");
        this.addTooltip(ItemRegistry.ELECTRUM_STYLUS, "An upgraded stylus with double golem selection range (128 blocks).");
        this.addTooltip(ItemRegistry.AEGIS_OF_MAAT, "Use on a Meridian Dais to calm Isfet and restore slipped optics, or use in air to cleanse and ward yourself.");

        this.add("tooltip.principiamagica.electrum_stylus.range", "Range: %s blocks");

        this.add("meridian.principiamagica.sky.none", "None");
        this.add("meridian.principiamagica.sky.solar", "Sunlight");
        this.add("meridian.principiamagica.sky.lunar", "Moonlight");
        this.add("meridian.principiamagica.sky_req.any", "Any Sky");
        this.add("meridian.principiamagica.sky_req.solar_only", "Sunlight Only");
        this.add("meridian.principiamagica.sky_req.lunar_only", "Moonlight Only");
        this.add("meridian.principiamagica.sky_req.solar_and_lunar", "Sunlight + Moonlight");

        this.add("message.principiamagica.meridian.aim_updated", "Aimed: %s");
        this.add("message.principiamagica.meridian.aim_out_of_range", "Aimed: %s (target out of range)");
        this.add("message.principiamagica.meridian.aim_off_axis", "Aimed: %s (off-axis)");
        this.add("message.principiamagica.meridian.optic_selected", "Optic selected — right-click a target optic or Dais to aim");
        this.add("message.principiamagica.meridian.optic_deselected", "Optic selection cleared");
        this.add("message.principiamagica.meridian.optic_select_target", "Right-click another optic or the Dais to aim, or right-click air to cancel");
        this.add("message.principiamagica.meridian.aim_locked", "This optic is locked. Sneak-click to unlock.");
        this.add("message.principiamagica.meridian.already_running", "A Meridian ritual is already running.");
        this.add("message.principiamagica.meridian.no_centerpiece", "Place a centerpiece item on the Meridian Dais first.");
        this.add("message.principiamagica.meridian.no_beams", "No celestial rays are reaching the Meridian Dais.");
        this.add("message.principiamagica.meridian.no_recipe", "The converging rays and centerpiece match no Meridian ritual.");
        this.add("message.principiamagica.meridian.not_enough_ka", "Needs %s Ka in the Libation Prism.");
        this.add("message.principiamagica.meridian.started", "Meridian ritual begun: %s");
        this.add("message.principiamagica.meridian.splitter.split", "Prism mode: Split");
        this.add("message.principiamagica.meridian.splitter.combine", "Prism mode: Combine");

        this.add("hud.principiamagica.meridian.sky", "Light: %s");
        this.add("hud.principiamagica.meridian.balance", "Ma'at %s · Isfet %s");
        this.add("hud.principiamagica.meridian.status.idle", "Idle");
        this.add("hud.principiamagica.meridian.status.running", "Running (Step %s)");
        this.add("hud.principiamagica.meridian.status.stalled_misaligned", "Stalled: Misaligned (Step %s)");
        this.add("hud.principiamagica.meridian.status.stalled_low_ka", "Stalled: Low Ka (Step %s)");
        this.add("hud.principiamagica.meridian.isfet", "Isfet: %s%%");
        this.add("hud.principiamagica.meridian.collector", "Collector: %s (%s%%)");
        this.add("hud.principiamagica.meridian.aim", "Aim: %s");
        this.add("hud.principiamagica.meridian.slipped", "Misaligned (re-aim with Stylus)");
        this.add("hud.principiamagica.meridian.fault.too_close", "Too close: leave one block between optics");
        this.add("hud.principiamagica.meridian.fault.not_bent_after_ingredient", "Bend the ray after each ingredient");
        this.add("hud.principiamagica.meridian.fault.each_phase_needs_own_ray", "Each phase needs its own ray");
        this.add("hud.principiamagica.meridian.fault.requires_electrum_aperture", "Requires an Electrum Aperture on the Dais");
        this.add("hud.principiamagica.meridian.fault.requires_electrum_obelisk_pairs", "Requires more mirrored Electrum Obelisk pairs");
        this.add("hud.principiamagica.meridian.input_stack", "Input: %sx %s");
        this.add("hud.principiamagica.meridian.great_work", "Electrum Aperture Installed");
        this.add("message.principiamagica.meridian.aperture_installed", "Electrum Aperture installed — Great Work rites unlocked");
        this.add("message.principiamagica.meridian.aperture_already_installed", "This Dais already bears an Electrum Aperture");
        this.add("message.principiamagica.meridian.isfet_calmed", "Isfet calmed and slipped optics restored");

        this.add("jei.principiamagica.meridian", "Meridian Dais");
        this.add("jei.principiamagica.meridian.meta", "%s · Base Isfet %s");
        this.add("jei.principiamagica.meridian.each_step_own_ray", "Each phase needs its own ray");
        this.add("jei.principiamagica.meridian.great_work_req", "Electrum Aperture · %s Electrum Obelisk pairs");
        this.add("jei.principiamagica.meridian.scales_with_stack", "Scales with centerpiece stack");

        this.addCastingStylusLang();
    }

    private void addCastingStylusLang() {
        // Items
        this.add("item.principiamagica.casting_stylus", "Casting Stylus");
        this.add("item.principiamagica.brass_collet", "Brass Collet");
        this.add("item.principiamagica.pitch_wrapped_grip", "Pitch-Wrapped Grip");
        this.add("item.principiamagica.sun_inlaid_brass_shaft", "Sun-Inlaid Brass Shaft");
        this.add("item.principiamagica.moon_inlaid_brass_shaft", "Moon-Inlaid Brass Shaft");
        this.add("item.principiamagica.glazed_collet", "Glazed Collet");
        this.add("item.principiamagica.quickened_grip", "Quickened Grip");
        this.add("item.principiamagica.alabaster_shaft", "Alabaster Shaft");
        this.add("item.principiamagica.lapis_collet", "Lapis Collet");
        this.add("item.principiamagica.gilded_grip", "Gilded Grip");
        this.add("item.principiamagica.blank_lens", "Blank Lens");
        this.add("item.principiamagica.lens_of_cleaving", "Lens of Cleaving");
        this.add("item.principiamagica.lens_of_searing", "Lens of Searing");
        this.add("item.principiamagica.lens_of_illumination", "Lens of Illumination");
        this.add("item.principiamagica.lens_of_verdure", "Lens of Verdure");
        this.add("item.principiamagica.lens_of_passage", "Lens of Passage");
        this.add("item.principiamagica.lens_of_warding", "Lens of Warding");
        this.add("item.principiamagica.lens_of_mending", "Lens of Mending");
        this.add("item.principiamagica.lens_pouch", "Lens Pouch");

        // Mandatory .tooltip entries for every new item
        this.addTooltip(ItemRegistry.CASTING_STYLUS, "Upgradeable casting stylus powered by Solar and Lunar light.");
        this.addTooltip(ItemRegistry.BRASS_COLLET, "Tier 1 lens collet: 100% cost, baseline range and potency.");
        this.addTooltip(ItemRegistry.PITCH_WRAPPED_GRIP, "Tier 1 stylus handle: baseline cast rate and phial recharge.");
        this.addTooltip(ItemRegistry.SUN_INLAID_BRASS_SHAFT, "Tier 2 shaft inlaid with Gleam: holds 3,000 Solar and 1,200 Lunar light, and recharges faster in daylight.");
        this.addTooltip(ItemRegistry.MOON_INLAID_BRASS_SHAFT, "Tier 2 shaft inlaid with Kohl: holds 1,200 Solar and 3,000 Lunar light, and recharges faster at night.");
        this.addTooltip(ItemRegistry.GLAZED_COLLET, "Tier 2 lens collet: 85% light cost, +25% cast range and potency.");
        this.addTooltip(ItemRegistry.QUICKENED_GRIP, "Tier 2 stylus handle: faster cast rate and +25% light from pure phials and libation.");
        this.addTooltip(ItemRegistry.ALABASTER_SHAFT, "Tier 3 shaft: holds 6,000 Solar and 6,000 Lunar light with 3x sky recharge.");
        this.addTooltip(ItemRegistry.LAPIS_COLLET, "Tier 3 lens collet: 70% light cost, +50% cast range and potency.");
        this.addTooltip(ItemRegistry.GILDED_GRIP, "Tier 3 stylus handle: faster cast rate and remote-charges from nearby Sunfire/Moonveil Lamps.");
        this.addTooltip(ItemRegistry.BLANK_LENS, "Unattuned crystal lens ready to be imbued or ritually cut.");
        this.addTooltip(ItemRegistry.LENS_OF_CLEAVING, "Channels a mining beam that auto-smelts (Solar) or applies Silk Touch directly to inventory (Lunar).");
        this.addTooltip(ItemRegistry.LENS_OF_SEARING, "Fires an igniting Solar Lance (Solar) or a piercing Lunar Crescent (Lunar).");
        this.addTooltip(ItemRegistry.LENS_OF_ILLUMINATION, "Places a permanent floating Sun-Mote light that only breaks by hand (Solar) or reveals nearby ores, containers and suspicious blocks (Lunar).");
        this.addTooltip(ItemRegistry.LENS_OF_VERDURE, "Applies an area bone-meal pulse to crops and saplings (Solar) or harvests and replants mature crops (Lunar).");
        this.addTooltip(ItemRegistry.LENS_OF_PASSAGE, "Anchor Step teleports to Travel Anchors (Solar): right-click an aimed anchor or Shift+Right-Click to choose one. Moon-Step blinks through thin walls (Lunar).");
        this.addTooltip(ItemRegistry.TRAVEL_ANCHOR, "Right-click to name it and choose an icon. Stand on it to travel to other anchors by aiming and jumping or right-clicking, or Shift+Right-Click with empty hands to choose one. Name Tags also rename it.");
        this.addTooltip(ItemRegistry.LENS_OF_WARDING, "Emits a blinding knockback flare (Solar) or seals blocks against breaking, mob griefing and right-click changes for 2 Lunar light per block (Lunar). Only creative mode can force a break, which clears the seal.");
        this.addTooltip(ItemRegistry.LENS_OF_MENDING, "Channels a healing Vital Ray (Solar) or a draining Withering Ray (Lunar).");
        this.addTooltip(ItemRegistry.LENS_POUCH, "Stores up to 9 Cut Lenses in one slot. Picked-up lenses slip in automatically while Auto-Slip is on.");

        // Stylus part, mode, and lens names
        this.add("stylus.principiamagica.shaft.copper", "Copper");
        this.add("stylus.principiamagica.shaft.sun_brass", "Sun-Inlaid Brass");
        this.add("stylus.principiamagica.shaft.moon_brass", "Moon-Inlaid Brass");
        this.add("stylus.principiamagica.shaft.alabaster", "Alabaster");
        this.add("stylus.principiamagica.collet.brass", "Brass");
        this.add("stylus.principiamagica.collet.glazed", "Glazed");
        this.add("stylus.principiamagica.collet.lapis", "Lapis");
        this.add("stylus.principiamagica.handle.pitch", "Pitch-Wrapped");
        this.add("stylus.principiamagica.handle.quickened", "Quickened");
        this.add("stylus.principiamagica.handle.gilded", "Gilded");
        this.add("stylus.principiamagica.mode.solar", "Solar");
        this.add("stylus.principiamagica.mode.lunar", "Lunar");
        this.add("stylus.principiamagica.no_lens", "No Lens");

        this.add("stylus.principiamagica.lens.cleaving.solar", "Smelting Beam");
        this.add("stylus.principiamagica.lens.cleaving.lunar", "Silk Beam");
        this.add("stylus.principiamagica.lens.searing.solar", "Solar Lance");
        this.add("stylus.principiamagica.lens.searing.lunar", "Lunar Crescent");
        this.add("stylus.principiamagica.lens.illumination.solar", "Sun-Mote");
        this.add("stylus.principiamagica.lens.illumination.lunar", "Revealing Pulse");
        this.add("stylus.principiamagica.lens.verdure.solar", "Sun-Bloom");
        this.add("stylus.principiamagica.lens.verdure.lunar", "Reaping Arc");
        this.add("stylus.principiamagica.lens.passage.solar", "Anchor Step");
        this.add("stylus.principiamagica.lens.passage.lunar", "Moon-Step");
        this.add("stylus.principiamagica.lens.warding.solar", "Blinding Flare");
        this.add("stylus.principiamagica.lens.warding.lunar", "Seal of Ma'at");
        this.add("stylus.principiamagica.lens.mending.solar", "Vital Ray");
        this.add("stylus.principiamagica.lens.mending.lunar", "Withering Ray");

        // Dynamic tooltips
        this.add("tooltip.principiamagica.stylus_part.slot_shaft", "Combine with a Casting Stylus to upgrade its Shaft.");
        this.add("tooltip.principiamagica.stylus_part.slot_collet", "Combine with a Casting Stylus to upgrade its Collet.");
        this.add("tooltip.principiamagica.stylus_part.slot_handle", "Combine with a Casting Stylus to upgrade its Handle.");
        this.add("tooltip.principiamagica.lens.solar_mode", "Solar: %s");
        this.add("tooltip.principiamagica.lens.lunar_mode", "Lunar: %s");
        this.add("tooltip.principiamagica.lens_pouch.count", "Lenses: %s / %s");
        this.add("tooltip.principiamagica.lens_pouch.auto_slip_on", "Auto-Slip: On");
        this.add("tooltip.principiamagica.lens_pouch.auto_slip_off", "Auto-Slip: Off");
        this.add("tooltip.principiamagica.casting_stylus.parts", "%s Shaft - %s Collet - %s Grip");
        this.add("tooltip.principiamagica.casting_stylus.solar", "Solar: %s / %s");
        this.add("tooltip.principiamagica.casting_stylus.lunar", "Lunar: %s / %s");
        this.add("tooltip.principiamagica.casting_stylus.mode", "Active Mode: %s");
        this.add("tooltip.principiamagica.casting_stylus.lens", "Lens: %s");
        this.add("tooltip.principiamagica.casting_stylus.phial", "Click a filled Clay Phial onto this in your inventory to recharge it.");

        // Messages & HUD
        this.add("hud.principiamagica.stylus.lamp_buffer", "%s Light: %s / %s");
        this.add("hud.principiamagica.casting_stylus.hint.no_lens", "No lens: hold %s to choose one");
        this.add("hud.principiamagica.casting_stylus.hint.mine_smelt", "%s: mine (smelts)");
        this.add("hud.principiamagica.casting_stylus.hint.mine_silk", "%s: mine (silk)");
        this.add("hud.principiamagica.casting_stylus.hint.fire_lance", "%s: fire lance");
        this.add("hud.principiamagica.casting_stylus.hint.fire_crescents", "%s: fire crescents");
        this.add("hud.principiamagica.casting_stylus.hint.mend", "%s: mend");
        this.add("hud.principiamagica.casting_stylus.hint.heal_self", "%s: heal self");
        this.add("hud.principiamagica.casting_stylus.hint.wither", "%s: drain target");
        this.add("hud.principiamagica.casting_stylus.hint.grow_plants", "%s: grow plants");
        this.add("hud.principiamagica.casting_stylus.hint.harvest_crops", "%s: harvest crops");
        this.add("hud.principiamagica.casting_stylus.hint.place_mote", "%s: place sun mote");
        this.add("hud.principiamagica.casting_stylus.hint.place_mote_air", "%s: place mid-air");
        this.add("hud.principiamagica.casting_stylus.hint.reveal_pulse", "%s: reveal pulse");
        this.add("hud.principiamagica.casting_stylus.hint.anchor_step", "%s: step to anchor");
        this.add("hud.principiamagica.casting_stylus.hint.anchor_choose", "%s: choose anchor");
        this.add("hud.principiamagica.casting_stylus.hint.blink", "%s: blink");
        this.add("hud.principiamagica.casting_stylus.hint.blinding_flare", "%s: blinding flare");
        this.add("hud.principiamagica.casting_stylus.hint.seal_block", "%s: seal block");
        this.add("hud.principiamagica.casting_stylus.hint.unseal_block", "%s: unseal block");
        this.add("hud.principiamagica.casting_stylus.hint.sip_light", "%s: sip light");
        this.add("hud.principiamagica.casting_stylus.hint.controls", "%1$s: mode | %2$s: lens");
        this.add("hud.principiamagica.casting_stylus.hint.controls_mode", "%s: mode");
        this.add("hud.principiamagica.casting_stylus.hint.controls_lens", "%s: lens");
        this.add("message.principiamagica.stylus.phial_not_pure", "Only pure single-principle libations can recharge a Casting Stylus.");
        this.add("message.principiamagica.stylus.tank_full", "%s tank is already full.");
        this.add("message.principiamagica.stylus.recharged", "+%s %s Light");
        this.add("message.principiamagica.stylus.lamp_empty", "This lamp holds no %s Light.");
        this.add("message.principiamagica.stylus.mode_switched", "Mode: %s");
        this.add("message.principiamagica.stylus.not_enough_light", "Not enough %s Light.");
        this.add("message.principiamagica.stylus.sealed", "Sealed with the Seal of Ma'at.");
        this.add("message.principiamagica.stylus.unsealed", "Seal of Ma'at removed.");
        this.add("message.principiamagica.stylus.warded_other", "This block is sealed by another caster.");
        this.add("message.principiamagica.stylus.nothing_to_grow", "Nothing here can grow.");
        this.add("message.principiamagica.stylus.nothing_to_reap", "No ripe crops here to reap.");
        this.add("message.principiamagica.passage.no_target", "No Travel Anchor in sight. Shift+Right-Click to choose one.");
        this.add("message.principiamagica.passage.out_of_range", "That Travel Anchor is out of range.");
        this.add("message.principiamagica.passage.stale", "That Travel Anchor no longer exists.");
        this.add("message.principiamagica.passage.blocked", "That Travel Anchor is blocked above.");
        this.add("message.principiamagica.passage.border", "That Travel Anchor is outside the world border.");

        this.add("anchor.principiamagica.unnamed", "Anchor (%s, %s, %s)");
        this.add("hud.principiamagica.passage.aimed_label", "%1$s (%2$sm)");
        this.add("gui.principiamagica.passage.title", "Travel Anchors");
        this.add("gui.principiamagica.passage.search", "Search anchors...");
        this.add("gui.principiamagica.passage.empty", "No other Travel Anchors in this dimension.");
        this.add("gui.principiamagica.passage.no_matches", "No matching anchors.");
        this.add("gui.principiamagica.passage.cost", "%s Ka");
        this.add("gui.principiamagica.passage.tooltip.out_of_range", "Out of range");
        this.add("gui.principiamagica.passage.tooltip.too_expensive", "Not enough Solar Light (need %s Ka)");
        this.add("hud.principiamagica.passage.distance", "%sm");
        this.add("hud.principiamagica.passage.direction.north", "N");
        this.add("hud.principiamagica.passage.direction.northeast", "NE");
        this.add("hud.principiamagica.passage.direction.east", "E");
        this.add("hud.principiamagica.passage.direction.southeast", "SE");
        this.add("hud.principiamagica.passage.direction.south", "S");
        this.add("hud.principiamagica.passage.direction.southwest", "SW");
        this.add("hud.principiamagica.passage.direction.west", "W");
        this.add("hud.principiamagica.passage.direction.northwest", "NW");
        this.add("hud.principiamagica.travel_anchor.edit", "Right-Click: name, icon and colour");
        this.add("tooltip.principiamagica.travel_anchor.icon", "Icon: %s");
        this.add("tooltip.principiamagica.travel_anchor.color", "Colour: %s");

        // Travel Anchor edit screen
        this.add("gui.principiamagica.anchor_edit.title", "Edit Travel Anchor");
        this.add("gui.principiamagica.anchor_edit.name", "Anchor name");
        this.add("gui.principiamagica.anchor_edit.color", "Hex colour");
        this.add("gui.principiamagica.anchor_edit.color.invalid", "Enter a 6-digit hex colour (#RRGGBB)");
        this.add("gui.principiamagica.anchor_edit.color.default", "Default");
        this.add("gui.principiamagica.anchor_edit.color.default_tooltip", "Reset to the default Solar colour");

        // Travel Anchor icons
        this.add("anchor_icon.principiamagica.anchor", "Anchor");
        this.add("anchor_icon.principiamagica.home", "Home");
        this.add("anchor_icon.principiamagica.bed", "Bed");
        this.add("anchor_icon.principiamagica.mine", "Mine");
        this.add("anchor_icon.principiamagica.farm", "Farm");
        this.add("anchor_icon.principiamagica.forest", "Forest");
        this.add("anchor_icon.principiamagica.mountain", "Mountain");
        this.add("anchor_icon.principiamagica.water", "Water");
        this.add("anchor_icon.principiamagica.cave", "Cave");
        this.add("anchor_icon.principiamagica.village", "Village");
        this.add("anchor_icon.principiamagica.castle", "Castle");
        this.add("anchor_icon.principiamagica.storage", "Storage");
        this.add("anchor_icon.principiamagica.workshop", "Workshop");
        this.add("anchor_icon.principiamagica.portal", "Portal");
        this.add("anchor_icon.principiamagica.nether", "Nether");
        this.add("anchor_icon.principiamagica.end", "End");
        this.add("anchor_icon.principiamagica.danger", "Danger");
        this.add("anchor_icon.principiamagica.combat", "Combat");
        this.add("anchor_icon.principiamagica.treasure", "Treasure");
        this.add("anchor_icon.principiamagica.star", "Star");
        this.add("anchor_icon.principiamagica.heart", "Heart");
        this.add("anchor_icon.principiamagica.flag", "Flag");
        this.add("anchor_icon.principiamagica.library", "Library");
        this.add("anchor_icon.principiamagica.lab", "Lab");

        // Keybinds
        this.add("key.principiamagica.stylus_lens_key", "Casting Stylus Lens Key");
        this.add("key.principiamagica.stylus_mode_key", "Casting Stylus Mode Key");
    }
}