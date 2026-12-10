// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.works;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class SeepJarEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "seep_jar";

    public SeepJarEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a jar that weeps water");
        this.plannedNotebookPage("notebook", "a Mire-imbued jar that slowly gives water to a libation slab");
    }

    @Override
    protected String entryName() {
        return "Seep Jar";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GRAY;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.ptexIcon("mire");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
