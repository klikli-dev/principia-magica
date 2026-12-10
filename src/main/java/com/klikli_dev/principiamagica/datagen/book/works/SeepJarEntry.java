// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.works;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class SeepJarEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "seep_jar";

    public SeepJarEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a jar that weeps water");
        this.notebookPage("notebook", "an empty storage jar imbued with Mire slowly gathers water and pours it into what lies below — set above a libation slab it keeps it filled");
        this.imbuingTab("recipe", "Seep Jar", "imbuing/seep_jar", ItemRegistry.SEEP_JAR.get());
        this.stage("seep", s -> s
                .title("A jar that weeps")
                .description("Obtain a seep jar")
                .obtain(ItemRegistry.SEEP_JAR.get()));
        this.notebookPage("modifiers", "Sap -> faster seeping, Silt -> larger store; buckets can draw from it");
    }

    @Override
    protected String entryName() {
        return "Seep Jar";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.SEEP_JAR.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
