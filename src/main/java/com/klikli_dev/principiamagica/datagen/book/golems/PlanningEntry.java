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

public class PlanningEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "planning";

    public PlanningEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "one step after another");
        this.notebookPage("notebook", "Golems craft what an order is missing, step by step. Without a planning desk they follow two steps: the missing ingredients, then the item. A linked planning desk lets them follow three. Each further desk lets one more such order run at a time. Studying the matter lets a desk carry longer plans.");
        this.stage("planning", s -> s
                .fact(PrincipiaResearch.GOLEM_PLANNING)
                .title("Learn to plan in steps")
                .icon(ItemRegistry.PLANNING_DESK.get()));
        this.notebookPage("learned", "Golems of your workshops that have a planning desk now follow plans of up to five steps. The workshop remembers this while you are away.");
    }

    @Override
    protected String entryName() {
        return "Planning in Steps";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.PLANNING_DESK.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
