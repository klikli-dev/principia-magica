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

public class NatronBedEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "natron_bed";

    public NatronBedEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the bed of salt draws out what is foul");
        this.notebookPage("notebook", "Purification: one unit is taken from the last link of the chain and split off as a byproduct (Silt, Ash becomes Silt with Ash split off); both parts lose 10% Ka, and the main chain may not become empty (a single link of one is refused). The byproduct settles into a dregs jar set directly below the bed, or is lost if there is none or it will not fit.");
        this.notebookPage("kiln", "A lit Kiln Lamp (a Glazed Lamp with Ash) within 4 blocks speeds up the pass by 25% per Ash, up to twice as fast.");
        this.craftingTab("recipe", "Natron Bed", "natron_bed");
        this.craftingTab("recipe_dregs", "Dregs Jar", "dregs_jar");
    }

    @Override
    protected String entryName() {
        return "Natron Bed";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.NATRON_BED.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
