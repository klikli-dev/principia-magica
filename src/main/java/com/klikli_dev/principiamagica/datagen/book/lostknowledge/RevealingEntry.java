// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.lostknowledge;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class RevealingEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "revealing";

    public RevealingEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the finished text speaks");
        this.notebookPage("notebook", "reading a revealed papyrus opens what it describes");
        this.notebookPage("record", "the papyrus is kept as a record");
    }

    @Override
    protected String entryName() {
        return "Revealing";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.CIRCLE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.texIcon("revealing");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
