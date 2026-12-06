// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.firstprinciples;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class PrincipiaEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "principia";

    public PrincipiaEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                The clay by the river is marked with wedges, in rows too regular to be chance. An older scribe copied them into this book and wrote beside them what they meant. Its last leaves are blank. I am the next scribe, and this is my copying.""");

        this.notebookPage("reading", """
                The lines in my hand are what I have seen and tried. The passages in italics are the old scribe's, copied from the tablets. Where the two disagree, I trust my hands. Where my hands have not yet tried, I should go and try.""");

        this.scribePage("scribe",
                "The old scribe copied each tablet twice and buried the second copy, so that a copy would outlast the copier. I have done my part. Take up the reed.");
    }

    @Override
    protected String entryName() {
        return "Principia";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.CATEGORY_START;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.PRINCIPIA.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
