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
        this.notebookPage("notebook", "purification, and the dregs that settle into a jar below");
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
