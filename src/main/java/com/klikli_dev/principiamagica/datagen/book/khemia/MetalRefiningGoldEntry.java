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
 * The route of gold: torches make Gleam Ash Gleam in a slab, the wabet basin unites that into Glaze Gleam, and the trough crystallises it from raw gold.
 */
public class MetalRefiningGoldEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "metal_refining_gold";

    public MetalRefiningGoldEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "glaze and gleam, poured in order, make the sun's metal");
        this.notebookPage("notebook", "Gold crystallises from Glaze and Gleam, 500 Ka in the light. Three torches in a "
                + this.entryLink("libation slab", KhemiaCategoryProvider.CATEGORY_ID, "libation_slab") + " stack into Gleam Ash Gleam "
                + "at Ka 750 (250 Ka each). Spout the slab into a " + this.entryLink("wabet basin", KhemiaCategoryProvider.CATEGORY_ID, "wabet_basin")
                + " in light of 9 or more: the light union unites Gleam and Ash into Glaze and dissipates 20%, leaving Glaze and Gleam at Ka 600. "
                + "Spout the basin into an " + this.entryLink("imbuing trough", KhemiaCategoryProvider.CATEGORY_ID, "imbuing_trough")
                + " in light and seed it with raw gold: the trough takes 500 Ka and keeps 100, and the raw gold gives 2 gold kernels, "
                + "each smelted or blasted into a gold ingot.");
        this.libationTab("recipe_torch", "Torch Offering", "minecraft:torch", Items.TORCH);
        this.craftingTab("recipe_basin", "Wabet Basin", "wabet_basin");
        this.crystallisationTab("recipe_gold", "Gold Ore Kernel", "crystallisation/ore_kernel_gold_from_raw", MetalRefiningEntry.oreKernel("gold"));
        this.recipesTab("recipe_gold_smelting", "Gold Ingot", Items.GOLD_INGOT, "smelting/ore_kernel_gold", "blasting/ore_kernel_gold");
    }

    @Override
    protected String entryName() {
        return "Gold Refining";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(Items.GOLD_INGOT);
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
