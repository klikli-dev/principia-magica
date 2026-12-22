// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.khemia;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.content.kernel.OreKernelItem;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

/**
 * The general entry of metal refining. The routes of the metals are in their sub-entries, see {@link MetalRefiningIronEntry},
 * {@link MetalRefiningCopperEntry} and {@link MetalRefiningGoldEntry}.
 */
public class MetalRefiningEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "metal_refining";

    public MetalRefiningEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "ore given to water comes back as metal");
        this.notebookPage("notebook", "A metal refines in three steps. First its chain is built from other matter: offerings dissolved in a libation slab, "
                + "united in a " + this.khemiaLink("Wabet Basin", "wabet_basin") + ", joined in a " + this.khemiaLink("Sema Table", "sema_table")
                + " or purified in a " + this.khemiaLink("Natron Bed", "natron_bed") + ". Then the chain is "
                + this.khemiaLink("crystallised", "crystallisation") + " in an " + this.khemiaLink("Imbuing Trough", "imbuing_trough")
                + ", in the light, seeded with raw metal or ore of that metal. Then each kernel smelts or blasts into one ingot. "
                + "The raw metal is only the seed, so no ingot is ever dissolved.");
        this.notebookPage("chains", "The chain of each vanilla metal is that of its kernel: iron crystallises from Shard, copper from Loam and Ash, "
                + "gold from Glaze and Gleam. Each has its route in " + this.khemiaLink("Iron Refining", MetalRefiningIronEntry.ENTRY_ID) + ", "
                + this.khemiaLink("Copper Refining", MetalRefiningCopperEntry.ENTRY_ID) + " and "
                + this.khemiaLink("Gold Refining", MetalRefiningGoldEntry.ENTRY_ID) + ", built from ingredients that are not the metal. "
                + "The vessels that build chains are described in " + this.khemiaLink("Separation", "separation") + ".");
        this.notebookPage("other", "Metals from other mods refine the same way when their mod is installed. Their ingots have no offering, so read "
                + "the chain on the kernel's crystallisation recipe, which JEI shows. Tin, lead, nickel, zinc, osmium, uranium and aluminum crystallise "
                + "from Shard: build it with the " + this.khemiaLink("Iron Refining", MetalRefiningIronEntry.ENTRY_ID) + " route, which gives more Ka "
                + "than their raw recipes take. Silver and platinum crystallise from Glaze and Gleam at Ka 1000 from raw metal: build it with the "
                + this.khemiaLink("Gold Refining", MetalRefiningGoldEntry.ENTRY_ID) + " route with five torches instead of three, which gives exactly that Ka.");
        this.notebookPage("kernels", "Raw metal and ore give 2 kernels each, dense ore 7 and sparse ore 1. Each kernel smelts or blasts into one ingot. "
                + "A crystallisation may also make a kernel of another metal, with its chance on the recipe.");
    }

    /**
     * A link to an entry of the khemia category, which holds metal refining and its sub-entries. Uses the book's entryLink helper.
     */
    private String khemiaLink(String text, String entry) {
        return this.entryLink(text, KhemiaCategoryProvider.CATEGORY_ID, entry);
    }

    /**
     * @return the ore kernel of the metal, the icon of its tab.
     */
    static OreKernelItem oreKernel(String metal) {
        return ItemRegistry.ORE_KERNELS.stream()
                .map(kernel -> kernel.get())
                .filter(kernel -> kernel.metal().name().equals(metal))
                .findFirst()
                .orElseThrow();
    }

    @Override
    protected String entryName() {
        return "Metal Refining";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.CIRCLE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.texIcon("metal_refining");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
