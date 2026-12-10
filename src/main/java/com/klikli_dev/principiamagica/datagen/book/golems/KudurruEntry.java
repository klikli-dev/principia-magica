// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.golems;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class KudurruEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "kudurru";

    public KudurruEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "boundary stones of the field");
        this.notebookPage("notebook", "marking a golem's workplace with the stylus");
        this.notebookPage("storage", "linking storage to a workplace");
    }

    @Override
    protected String entryName() {
        return "Kudurru";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.CIRCLE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.texIcon("kudurru");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
