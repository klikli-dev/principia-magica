// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.lostknowledge;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class MarksEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "marks";

    public MarksEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "every probe leaves a mark");
        this.notebookPage("notebook", "probing a papyrus by sacrificing items or pouring phials");
        this.notebookPage("kinds", "exact, twin, kin and none");
    }

    @Override
    protected String entryName() {
        return "Marks";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.CIRCLE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.texIcon("marks");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
