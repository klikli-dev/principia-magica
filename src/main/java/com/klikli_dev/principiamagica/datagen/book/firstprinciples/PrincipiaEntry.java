// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.firstprinciples;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class PrincipiaEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "principia";

    public PrincipiaEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the book as a notebook of tablets copied by those who came before");
        this.notebookPage("notebook", "what this book is and that its entries open as you read them");
        this.notebookPage("how_to_read", "the map, the tabs on page edges, and stages that keep pages closed until a task is done");
        this.craftingTab("recipe", "Principia", "principia");
    }

    @Override
    protected String entryName() {
        return "Principia";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.STAR_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.PRINCIPIA.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
