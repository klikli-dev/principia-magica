// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.firstprinciples;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class SightEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "sight";

    public SightEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "eye paint that lets the wearer see what things are made of");
        this.notebookPage("kohl", "Crude kohl (charcoal and bone meal in an empty clay phial, which comes back) grants Sight for 1 minute. While Sight lasts you can read what things are made of; kohl makeup grants 3 minutes (see Imbued Works).");
        this.craftingTab("recipe", "Crude Kohl", "crude_kohl");
        this.notebookPage("gazing", "Gazing at a block, entity or menu item with the Eye slot records a reading for whatever you hold your gaze on: known things show their chain at once, unknown ones fill the ring and are then read, profane things show a hint. One reading records the item's whole kin group.");
        this.notebookPage("dissolving", "Dissolving an offering by hand in a libation slab also records a reading of it; hopper-fed offerings do not.");
    }

    @Override
    protected String entryName() {
        return "Sight";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.CIRCLE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.texIcon("sight");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
