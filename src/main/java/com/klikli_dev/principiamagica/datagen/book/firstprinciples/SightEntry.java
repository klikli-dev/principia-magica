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
        this.notebookPage("kohl", "Crude Kohl grants Sight for a short time");
        this.craftingTab("recipe", "Crude Kohl", "crude_kohl");
        this.notebookPage("gazing", "gazing at things with the Eye slot records readings");
        this.notebookPage("dissolving", "dissolving an offering by hand also records a reading");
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
