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
        this.notebookPage("notebook", "Marking a golem's workplace with the stylus: pick two opposite corners to span a footprint box where the golem works; corners can be picked up, moved, resized and erased with the stylus.");
        this.notebookPage("storage", "Linking storage to a workplace: cycle a container's link role with the stylus (none, supply, deposit, both). Supply containers give the golem its tools, seeds and bone meal; deposit containers take its harvest and drops; both do both.");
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
