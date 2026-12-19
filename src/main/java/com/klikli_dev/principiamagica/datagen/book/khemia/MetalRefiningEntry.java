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
import net.minecraft.world.item.Items;

public class MetalRefiningEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "metal_refining";

    public MetalRefiningEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "ore given to water comes back as metal");
        this.notebookPage("notebook", "Iron dissolves as Silt and Ash; its kernels crystallise from Shard, the light union of those. Copper dissolves as Sap, Silt and Ash; its kernels crystallise from Loam and Ash, the light union of those. Gold dissolves as Gleam, Ash and Gleam; its kernels crystallise from Glaze and Gleam, the light union of those. Crystallise raw metal or ore in the Imbuing Trough, in the light: raw metal and ore give 2 kernels each, dense ore 7 and sparse ore 1. Each kernel smelts or blasts into one ingot. A crystallisation may also make a kernel of another metal, with its chance on the recipe.");
        this.libationTab("recipe_iron_offering", "Iron Ingot Offering", "minecraft:iron_ingot", Items.IRON_INGOT);
        this.crystallisationTab("recipe_iron", "Iron Ore Kernel", "crystallisation/ore_kernel_iron_from_raw", oreKernel("iron"));
        this.recipesTab("recipe_iron_smelting", "Iron Ingot", Items.IRON_INGOT, "smelting/ore_kernel_iron", "blasting/ore_kernel_iron");
        this.libationTab("recipe_copper_offering", "Copper Ingot Offering", "minecraft:copper_ingot", Items.COPPER_INGOT);
        this.crystallisationTab("recipe_copper", "Copper Ore Kernel", "crystallisation/ore_kernel_copper_from_raw", oreKernel("copper"));
        this.recipesTab("recipe_copper_smelting", "Copper Ingot", Items.COPPER_INGOT, "smelting/ore_kernel_copper", "blasting/ore_kernel_copper");
        this.libationTab("recipe_gold_offering", "Gold Ingot Offering", "minecraft:gold_ingot", Items.GOLD_INGOT);
        this.crystallisationTab("recipe_gold", "Gold Ore Kernel", "crystallisation/ore_kernel_gold_from_raw", oreKernel("gold"));
        this.recipesTab("recipe_gold_smelting", "Gold Ingot", Items.GOLD_INGOT, "smelting/ore_kernel_gold", "blasting/ore_kernel_gold");
    }

    /**
     * @return the ore kernel of the metal, the icon of its tab.
     */
    private static OreKernelItem oreKernel(String metal) {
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
