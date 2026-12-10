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

public class LibationSlabEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "libation_slab";

    public LibationSlabEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the first offering table");
        this.notebookPage("notebook", "filling the slab with water and placing offerings on it");
        this.craftingTab("recipe", "Libation Slab", "libation_slab");
        this.notebookPage("dissolving", "offerings dissolve one after another into a libation");
    }

    @Override
    protected String entryName() {
        return "Libation Slab";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.STAR_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.LIBATION_SLAB.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
