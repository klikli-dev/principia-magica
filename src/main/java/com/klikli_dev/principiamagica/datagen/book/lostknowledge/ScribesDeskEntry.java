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

public class ScribesDeskEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "scribes_desk";

    public ScribesDeskEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the desk where the unfinished is finished");
        this.notebookPage("notebook", "the two halves of the desk and what goes where");
        this.craftingTab("recipe", "Scribe's Desk", "scribes_desk");
        this.notebookPage("papyrus", "placing a papyrus on the desk");
    }

    @Override
    protected String entryName() {
        return "Scribe's Desk";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.STAR_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.SCRIBES_DESK.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
