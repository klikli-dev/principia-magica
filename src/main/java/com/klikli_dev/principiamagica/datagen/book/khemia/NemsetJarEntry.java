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

public class NemsetJarEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "nemset_jar";

    public NemsetJarEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the vessel of one water");
        this.notebookPage("notebook", "A pool that holds a single chain: up to 2000 mB of one identical libation and no other chain, within the vessel limits. It runs no pass; its libation drains out through an open spout, a tap or a phial like any vessel's.");
        this.craftingTab("recipe", "Nemset Jar", "nemset_jar");
    }

    @Override
    protected String entryName() {
        return "Nemset Jar";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.NEMSET_JAR.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
