// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.works;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class UnguentSalveEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "unguent_salve";

    public UnguentSalveEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "balm for the wounded");
        this.plannedNotebookPage("notebook", "a healing salve");
    }

    @Override
    protected String entryName() {
        return "Unguent Salve";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GRAY;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.ptexIcon("unguent");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
