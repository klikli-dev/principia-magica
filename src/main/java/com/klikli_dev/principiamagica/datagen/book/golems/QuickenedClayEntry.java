// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.golems;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class QuickenedClayEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "quickened_clay";

    public QuickenedClayEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "clay that remembers the breath");
        this.notebookPage("notebook", "A clay ball imbued with the exact Unguent chain (50 Ka) becomes quickened clay, the stuff of golem bodies and tablets and an ingredient of the natron sponge.");
        this.imbuingTab("recipe", "Quickened Clay", "imbuing/quickened_clay", ItemRegistry.QUICKENED_CLAY.get());
    }

    @Override
    protected String entryName() {
        return "Quickened Clay";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.STAR_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.QUICKENED_CLAY.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
