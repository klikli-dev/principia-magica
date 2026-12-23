// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.khemia;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.datagen.research.PrincipiaResearch;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.world.item.Items;

public class NatronEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "natron";

    public NatronEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the salt of purification");
        this.notebookPage("notebook", "Natron is a salt of purification whose making is hidden behind a seshta: reveal its seshta at the Scribe's Desk (see the stages below) to learn the chain, then crystallise it.");
        this.seshtaStages("Natron", PrincipiaResearch.SESHTA_NATRON);
        this.notebookPage("making", "Sand is the seed (any sand from the #minecraft:sand tag): with the exact chain Silt, Ash, Gleam in the trough (100 Ka, in the light) each sand crystallises into 1 natron. Sand itself dissolves to that same chain in a libation slab (see the offering tab).");
        this.crystallisationTab("recipe", "Natron", "crystallisation/natron", ItemRegistry.NATRON.get());
        this.libationTab("recipe_sand", "Sand Offering", "minecraft:sand", Items.SAND);
        this.notebookPage("uses", "Natron is used to press natron pellets, to salt flesh and meat for preserving, to craft natron sponges and seeking scarabs, and in a wabet basin.");
    }

    @Override
    protected String entryName() {
        return "Natron";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.NATRON.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
