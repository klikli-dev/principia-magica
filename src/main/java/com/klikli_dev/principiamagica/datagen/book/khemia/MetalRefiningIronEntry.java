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
 * The route of iron: flints make Silt Ash in a slab, the wabet basin unites it into Shard, and the trough crystallises Shard from raw iron.
 */
public class MetalRefiningIronEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "metal_refining_iron";

    public MetalRefiningIronEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "shard holds the iron that the light unites");
        this.notebookPage("notebook", "Iron crystallises from Shard, 500 Ka in the light. Three flints in a "
                + this.entryLink("libation slab", KhemiaCategoryProvider.CATEGORY_ID, "libation_slab") + " stack into Silt Ash at Ka 750 "
                + "(250 Ka each). Spout the slab into a " + this.entryLink("wabet basin", KhemiaCategoryProvider.CATEGORY_ID, "wabet_basin")
                + " in light of 9 or more: the light union unites Silt and Ash into Shard and dissipates 20%, leaving Ka 600. Spout the basin into an "
                + this.entryLink("imbuing trough", KhemiaCategoryProvider.CATEGORY_ID, "imbuing_trough") + " in light and seed it with raw iron: "
                + "the trough takes 500 Ka and keeps 100, and the raw iron gives 2 iron kernels, each smelted or blasted into an iron ingot.");
        this.libationTab("recipe_flint", "Flint Offering", "minecraft:flint", Items.FLINT);
        this.craftingTab("recipe_basin", "Wabet Basin", "wabet_basin");
        this.crystallisationTab("recipe_iron", "Iron Ore Kernel", "crystallisation/ore_kernel_iron_from_raw", MetalRefiningEntry.oreKernel("iron"));
        this.recipesTab("recipe_iron_smelting", "Iron Ingot", Items.IRON_INGOT, "smelting/ore_kernel_iron", "blasting/ore_kernel_iron");
    }

    @Override
    protected String entryName() {
        return "Iron Refining";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(Items.IRON_INGOT);
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
