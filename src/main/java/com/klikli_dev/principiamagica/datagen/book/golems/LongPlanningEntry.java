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

public class LongPlanningEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "long_planning";

    public LongPlanningEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the long account");
        this.notebookPage("notebook", "Some things take many steps to make, from the raw material to the finished piece. Further study lets a planning desk carry such plans.");
        this.stage("long_planning", s -> s
                .fact(PrincipiaResearch.GOLEM_LONG_PLANNING)
                .title("Learn long plans")
                .icon(ItemRegistry.RECIPE_TABLET.get()));
        this.notebookPage("learned", "Golems of your workshops that have a planning desk now follow plans of up to eight steps.");
    }

    @Override
    protected String entryName() {
        return "Long Plans";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.RECIPE_TABLET.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
