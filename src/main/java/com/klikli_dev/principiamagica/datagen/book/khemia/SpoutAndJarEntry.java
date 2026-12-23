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

public class SpoutAndJarEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "spout_and_jar";

    public SpoutAndJarEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the slab must be emptied");
        this.notebookPage("notebook", "Set a spout into the side of a slab (or trough or vessel) above a storage jar: while open it drains 25 mB every 10 ticks into the receiver below, but only into an empty tank or one already holding the identical chain.");
        this.craftingTab("recipe_spout", "Libation Spout", "libation_spout");
        this.craftingTab("recipe_storage", "Storage Jar", "storage_jar");
    }

    @Override
    protected String entryName() {
        return "Spouts and Jars";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.LIBATION_SPOUT.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
