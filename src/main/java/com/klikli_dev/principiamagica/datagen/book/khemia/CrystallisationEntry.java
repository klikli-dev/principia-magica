// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.khemia;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class CrystallisationEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "crystallisation";

    public CrystallisationEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "salt and metal grown out of water");
        this.notebookPage("notebook", "under light, the trough grows crystals and metals out of a libation");
    }

    @Override
    protected String entryName() {
        return "Crystallisation";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.CIRCLE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.texIcon("crystallisation");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
