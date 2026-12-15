// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.lostknowledge;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class SeekingScarabEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "seeking_scarab";

    public SeekingScarabEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the beetle that rolls toward the buried");
        this.notebookPage("notebook", "Craft a seeking scarab from brass, lapis and natron; it holds up to 8 charges. Using it spends one charge and releases a scarab mote toward the nearest unvisited archaeological structure of the chosen kind (cycle the target kind with the scarab in hand); sites you have brushed count as visited. A failed search spends nothing.");
        this.craftingTab("recipe", "Seeking Scarab", "seeking_scarab");
        this.imbuingTab("recipe_imbued", "Seeking Scarab", "imbuing/seeking_scarab", ItemRegistry.SEEKING_SCARAB.get());
        this.notebookPage("charging", "Recharge a spent scarab in the Imbuing Trough with a pure Gleam libation (the exact Gleam chain): 50 Ka restores one charge, up to the full 8.");
    }

    @Override
    protected String entryName() {
        return "Seeking Scarab";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.SEEKING_SCARAB.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
