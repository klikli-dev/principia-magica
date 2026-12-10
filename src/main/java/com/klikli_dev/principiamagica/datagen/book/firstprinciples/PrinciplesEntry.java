// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.firstprinciples;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class PrinciplesEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "principles";

    public PrinciplesEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the four primal substances and their quarrels");
        this.notebookPage("primals", "the primal principles and their opposites");
        this.notebookPage("compounds", "compound principles and light and dark polarity");
        this.notebookPage("chains", "exalted principles and how principles form chains");
    }

    @Override
    protected String entryName() {
        return "Principles";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.CIRCLE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.texIcon("principles");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
