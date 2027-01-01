// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.khemia;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class AlabasterVesselsEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "alabaster_vessels";

    public AlabasterVesselsEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "pale stone for heavier works");
        this.notebookPage("notebook", "Alabaster Amphorae, Alabaster Lotus Vases, and Alabaster Papyrus Vases hold T2 libations: up to 6 links, x5 multiplicity, and 8000 mB. Both Alabaster vases attach directly beside the uncapped Sema Table just like their clay counterparts.");
        this.notebookPage("forge", "Each vessel is upgraded on the Meridian Dais from its clay counterpart using T1 Compound rays, Quartz, and Brass or Natron.");
    }

    @Override
    protected String entryName() {
        return "Alabaster Vessels";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.ALABASTER_AMPHORA.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
