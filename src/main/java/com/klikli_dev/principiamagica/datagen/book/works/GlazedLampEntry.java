// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.works;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class GlazedLampEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "glazed_lamp";

    public GlazedLampEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a small sun for the workshop");
        this.plannedNotebookPage("notebook", "a lamp glazed with a Glaze libation that lights a workshop underground");
    }

    @Override
    protected String entryName() {
        return "Glazed Lamp";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GRAY;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.ptexIcon("glaze");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
