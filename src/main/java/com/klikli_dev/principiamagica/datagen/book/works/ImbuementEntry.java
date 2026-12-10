// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.works;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class ImbuementEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "imbuement";

    public ImbuementEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a work carries the water that made it");
        this.notebookPage("notebook", "modifiers: what a chain gives an object");
        this.notebookPage("modifiers", "what each principle does as a modifier");
    }

    @Override
    protected String entryName() {
        return "Imbuement";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.STAR_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.texIcon("imbuement");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
