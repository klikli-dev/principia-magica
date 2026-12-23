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
        this.notebookPage("notebook", "An offering is an item with an entry in the offerings data map: dissolved in water it becomes a libation of its chain, worth Ka by its tier (trace 50, common 100, basic 250, refined 500, precious 1000, rare 2000). Items with no entry are profane and never dissolve.");
        this.notebookPage("kin", "Items with the same offering (same chain and tier) are kin: reading one records its whole kin group at once, tag-wide, so one log reads every log.");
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
