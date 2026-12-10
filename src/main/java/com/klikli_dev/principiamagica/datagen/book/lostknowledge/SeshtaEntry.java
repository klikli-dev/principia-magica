// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.lostknowledge;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class SeshtaEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "seshta";

    public SeshtaEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the hidden writings");
        this.notebookPage("notebook", "a seshta is a hidden chain with gaps");
        this.notebookPage("papyrus", "the book sells papyri for a sugar cane, and each papyrus takes its gaps from its owner");
    }

    @Override
    protected String entryName() {
        return "Seshta";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.CIRCLE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.SESHTA_PAPYRUS.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
