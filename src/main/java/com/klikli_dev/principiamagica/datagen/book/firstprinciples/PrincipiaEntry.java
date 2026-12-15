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
        this.notebookPage("notebook", "What this book is: a notebook of tablets copied by those who came before, organized in chapters (First Principles, Khemia, Imbued Works, Golems, Lost Knowledge). Entries open as you research them: read a parent entry, finish its stages, and the next ones unlock.");
        this.notebookPage("how_to_read", "The map, the tabs on page edges, and stages that keep pages closed until a task is done: recipe tabs hold the crafting, smelting, drying, imbuing, crystallisation and offering recipes of the entry's items, and a stage completes on its task (crafting, obtaining, or a fact such as revealing a seshta).");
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
