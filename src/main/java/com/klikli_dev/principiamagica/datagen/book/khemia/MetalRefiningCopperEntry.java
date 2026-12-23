// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.khemia;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import net.minecraft.world.item.Items;

/**
 * The route of copper: logs make Sap, Silt and Ash in a slab, the wabet basin unites Sap and Silt into Loam, and the trough crystallises
 * Loam and Ash from raw copper.
 */
public class MetalRefiningCopperEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "metal_refining_copper";

    public MetalRefiningCopperEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "sap, silt and ash make the red metal");
        this.notebookPage("notebook", "Copper crystallises from Loam and Ash, 500 Ka in the light. Three logs in a "
                + this.entryLink("libation slab", KhemiaCategoryProvider.CATEGORY_ID, "libation_slab") + " stack into Sap, Silt and Ash "
                + "at Ka 750 (250 Ka each). Spout the slab into a " + this.entryLink("wabet basin", KhemiaCategoryProvider.CATEGORY_ID, "wabet_basin")
                + " in light of 9 or more: the light union unites the first Sap and Silt into Loam, the Ash stays behind, and 20% dissipates, "
                + "leaving Loam and Ash at Ka 600. Spout the basin into an "
                + this.entryLink("imbuing trough", KhemiaCategoryProvider.CATEGORY_ID, "imbuing_trough") + " in light and seed it with raw copper: "
                + "the trough takes 500 Ka and keeps 100, and the raw copper gives 2 copper kernels, each smelted or blasted into a copper ingot.");
        this.libationTab("recipe_log", "Log Offering", "minecraft:oak_log", Items.OAK_LOG);
        this.craftingTab("recipe_basin", "Wabet Basin", "wabet_basin");
        this.crystallisationTab("recipe_copper", "Copper Ore Kernel", "crystallisation/ore_kernel_copper_from_raw", MetalRefiningEntry.oreKernel("copper"));
        this.recipesTab("recipe_copper_smelting", "Copper Ingot", Items.COPPER_INGOT, "smelting/ore_kernel_copper", "blasting/ore_kernel_copper");
    }

    @Override
    protected String entryName() {
        return "Copper Refining";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(Items.COPPER_INGOT);
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
