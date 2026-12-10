// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.golems;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class AxiomOfGatheringEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "axiom_of_gathering";

    public AxiomOfGatheringEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the law of the gleaner");
        this.plannedNotebookPage("notebook", "a Mire axiom: the golem collects items");
    }

    @Override
    protected String entryName() {
        return "Axiom of Gathering";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GRAY;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.ptexIcon("loam");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
