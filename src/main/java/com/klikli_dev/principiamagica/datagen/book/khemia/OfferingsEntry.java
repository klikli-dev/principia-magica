// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.khemia;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class OfferingsEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "offerings";

    public OfferingsEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "not every gift is accepted");
        this.notebookPage("notebook", "what can be offered, offering tiers, and profane items that do not dissolve");
        this.notebookPage("kin", "items with the same offering share a reading");
    }

    @Override
    protected String entryName() {
        return "Offerings";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.CIRCLE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.texIcon("offerings");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
