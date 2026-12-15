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

public class MetalRefiningEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "metal_refining";

    public MetalRefiningEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "ore given to water comes back as metal");
        this.notebookPage("notebook", "Each ingot dissolves to a chain whose light union is the crystallisation chain: iron Silt, Ash unions to Shard; copper Sap, Silt, Ash unions to Loam, Ash; gold Gleam, Ash, Gleam unions to Glaze, Gleam. Union the dissolved ingot in a wabet basin, then crystallise the raw ore in the trough in the light (400 ticks at full light, seed consumed, 2 ingots).");
        this.libationTab("recipe_iron_offering", "Iron Ingot Offering", "minecraft:iron_ingot", Items.IRON_INGOT);
        this.crystallisationTab("recipe_iron", "Iron Ingot", "crystallisation/iron_ingot", Items.IRON_INGOT);
        this.libationTab("recipe_copper_offering", "Copper Ingot Offering", "minecraft:copper_ingot", Items.COPPER_INGOT);
        this.crystallisationTab("recipe_copper", "Copper Ingot", "crystallisation/copper_ingot", Items.COPPER_INGOT);
        this.libationTab("recipe_gold_offering", "Gold Ingot Offering", "minecraft:gold_ingot", Items.GOLD_INGOT);
        this.crystallisationTab("recipe_gold", "Gold Ingot", "crystallisation/gold_ingot", Items.GOLD_INGOT);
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
