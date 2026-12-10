// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.lostknowledge;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class FitsEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "fits";

    public FitsEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the right word in the right place");
        this.notebookPage("notebook", "spending readings to fill gaps");
        this.notebookPage("spent", "a spent reading is gone for good");
    }

    @Override
    protected String entryName() {
        return "Fits";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.CIRCLE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.texIcon("fits");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
