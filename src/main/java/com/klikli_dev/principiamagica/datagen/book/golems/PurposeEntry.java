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

public class PurposeEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "purpose";

    public PurposeEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a body without a law stands idle");
        this.notebookPage("notebook", "giving a golem an axiom");
        this.stage("purpose", s -> s
                .fact(PrincipiaResearch.GOLEM_GIVEN_AXIOM)
                .title("A law given")
                .icon(ItemRegistry.AXIOM_OF_HARVEST.get()));
        this.notebookPage("working", "how a golem with a purpose works");
    }

    @Override
    protected String entryName() {
        return "Purpose";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.CIRCLE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.texIcon("purpose");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
