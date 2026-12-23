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
        this.notebookPage("notebook", "Fill the slab with water (1000 mB holds) and place offerings on it: it queues up to 8 stacks and dissolves the front item one at a time, every 40 ticks, each item drinking water equal to its dissolved volume (at least 1 mB).");
        this.notebookPage("kiln", "A lit Kiln Lamp (a Glazed Lamp with Ash) within 4 blocks speeds up the dissolving by 25% per Ash, up to twice as fast.");
        this.craftingTab("recipe", "Libation Slab", "libation_slab");
        this.notebookPage("dissolving", "A dissolved offering joins the slab's libation only if the tank is empty or already holds the identical chain; chains are built in the Nemset Jar, not here. An open spout set into the slab drains 25 mB every 10 ticks into the vessel below; empty-hand use takes the last queued stack back.");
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
