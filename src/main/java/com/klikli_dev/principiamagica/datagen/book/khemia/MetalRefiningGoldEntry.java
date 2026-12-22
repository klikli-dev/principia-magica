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
 * The route of gold: feathers make Gleam Ash in a slab, a sema table joins it with glowstone dust into Gleam Ash Gleam, the wabet basin
 * unites that into Glaze Gleam, and the trough crystallises it from raw gold.
 */
public class MetalRefiningGoldEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "metal_refining_gold";

    public MetalRefiningGoldEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "glaze and gleam, poured in order, make the sun's metal");
        this.notebookPage("notebook", "Gold crystallises from Glaze and Gleam, 1000 Ka in the light. Twenty feathers in a "
                + this.entryLink("libation slab", KhemiaCategoryProvider.CATEGORY_ID, "libation_slab") + " stack into Gleam Ash "
                + "at Ka 1000 (50 Ka each): spout them into a lotus vase, the base of a " + this.entryLink("sema table", KhemiaCategoryProvider.CATEGORY_ID, "sema_table")
                + ". One glowstone dust dissolves into Gleam at Ka 500: spout it into a papyrus vase, the addition. Every 40 ticks the sema table joins "
                + "a measure of 100 mB from each vase, so five measures make Gleam Ash Gleam at Ka 1500 and fill its output. Spout the output into a "
                + this.entryLink("wabet basin", KhemiaCategoryProvider.CATEGORY_ID, "wabet_basin") + " in light of 9 or more: the light union unites "
                + "Gleam and Ash into Glaze and dissipates 20%, leaving Glaze and Gleam at Ka 1200. Spout the basin into an "
                + this.entryLink("imbuing trough", KhemiaCategoryProvider.CATEGORY_ID, "imbuing_trough") + " in light and seed it with raw gold: "
                + "the trough takes 1000 Ka and keeps 200, and the raw gold gives 2 gold kernels, each smelted or blasted into a gold ingot.");
        this.libationTab("recipe_feather", "Feather Offering", "minecraft:feather", Items.FEATHER);
        this.libationTab("recipe_glowstone", "Glowstone Dust Offering", "minecraft:glowstone_dust", Items.GLOWSTONE_DUST);
        this.craftingTab("recipe_sema", "Sema Table", "sema_table");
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
