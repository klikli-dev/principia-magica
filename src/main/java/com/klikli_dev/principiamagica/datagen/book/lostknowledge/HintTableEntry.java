// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.lostknowledge;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class HintTableEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "hint_table";

    public HintTableEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a table that remembers the routes");
        this.plannedNotebookPage("notebook", "a table that shows routes from inputs you have read and operations you have researched; blanks show what to look for with Sight");
    }

    @Override
    protected String entryName() {
        return "Hint Table";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GRAY;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.ptexIcon("faience");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
