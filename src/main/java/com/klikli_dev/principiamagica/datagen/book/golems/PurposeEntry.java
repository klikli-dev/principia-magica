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
        this.notebookPage("notebook", "Give a placed golem an axiom (right-click it with one) to give it a purpose: its job from the axiom, and by default a 9x9 workplace centred on the golem with any container touching it linked for both supply and deposit. Giving a different axiom swaps them: the previous axiom is returned to you. An empty hand with shift-right-click removes the job and returns its axiom.");
        this.stage("purpose", s -> s
                .fact(PrincipiaResearch.GOLEM_GIVEN_AXIOM)
                .title("A law given")
                .icon(ItemRegistry.AXIOM_OF_HARVEST.get()));
        this.notebookPage("working", "A golem with a purpose works in its workplace: it takes tools and supplies from linked supply containers, works, and puts results away in linked deposit containers. Its mode (stay, follow, work) and axioms are managed in its screen; without an axiom it can never work.");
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
