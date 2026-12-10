// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.lostknowledge;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class SeshtaTabletsEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "seshta_tablets";

    public SeshtaTabletsEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the scribes' own copies, broken and whole");
        this.notebookPage("notebook", "weathered tablets come partly filled, complete tablets reveal their seshta at once");
    }

    @Override
    protected String entryName() {
        return "Seshta Tablets";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.texIcon("seshta_tablets");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
