// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.works;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class SandalsEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "sandals";

    public SandalsEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the messenger's sandals");
        this.plannedNotebookPage("notebook", "leather sandals: Sap for speed, Gleam for step-up, Silt for softer falls");
    }

    @Override
    protected String entryName() {
        return "Sandals";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GRAY;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.ptexIcon("sap");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
