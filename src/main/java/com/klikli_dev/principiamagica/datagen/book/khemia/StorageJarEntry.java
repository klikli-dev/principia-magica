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

public class StorageJarEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "storage_jar";

    public StorageJarEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a jar that keeps and does nothing else");
        this.notebookPage("notebook", "plain storage for libations");
        this.craftingTab("recipe", "Storage Jar", "storage_jar");
    }

    @Override
    protected String entryName() {
        return "Storage Jar";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.STORAGE_JAR.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
