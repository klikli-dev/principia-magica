// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.golems;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.datagen.research.PrincipiaResearch;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class TheBodyEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "the_body";

    public TheBodyEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a body shaped for work");
        this.notebookPage("notebook", "Shape a wooden golem body from logs, planks, quickened clay and a copper stylus (returned after crafting), then place the golem item to stand it up. A wooden golem has 8 health and slowly regenerates 1 health every 10 seconds; unguent salve repairs it faster (see Unguent Salve).");
        this.craftingTab("recipe", "Wooden Golem", "golem/wood");
        this.stage("clay_that_stands", s -> s
                .fact(PrincipiaResearch.GOLEM_PLACED)
                .title("Clay that stands")
                .icon(ItemRegistry.GOLEM.get()));
        this.notebookPage("placed", "A placed golem without an axiom has no purpose: it stays where it stands (or follows, if set to follow) and cannot work until it is given one.");
    }

    @Override
    protected String entryName() {
        return "The Body";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.GOLEM.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
