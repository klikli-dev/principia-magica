// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.works;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class IncenseEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "incense";

    public IncenseEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "sweet smoke for the living and the growing");
        this.plannedNotebookPage("notebook", "incense cones and a censer: faster crop growth and slow healing nearby");
    }

    @Override
    protected String entryName() {
        return "Myrrh Incense";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GRAY;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.ptexIcon("myrrh");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
