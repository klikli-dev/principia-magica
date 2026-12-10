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
        this.notebookPage("notebook", "shaping a golem body from quickened clay");
        this.craftingTab("recipe", "Wooden Golem", "golem/wood");
        this.stage("clay_that_stands", s -> s
                .fact(PrincipiaResearch.GOLEM_PLACED)
                .title("Clay that stands")
                .icon(ItemRegistry.GOLEM.get()));
        this.notebookPage("placed", "what a placed golem does without a purpose");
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
