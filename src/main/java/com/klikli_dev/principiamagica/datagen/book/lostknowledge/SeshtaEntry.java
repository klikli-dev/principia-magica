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
        this.notebookPage("notebook", "A seshta is a hidden sequence of principles with gaps in it: solving it at the Scribe's Desk reveals a research fact (a basic maker's knowledge, such as the Natron seshta). At the first tier only primal and compound principles can hide in gaps, some positions stay visible as anchors, and gaps are weighted toward the linking positions where readings join.");
        this.notebookPage("papyrus", "This book sells you a papyrus of each seshta for a sugar cane (repeatable, in the entry's stages); the papyrus is bound to you, so its gaps are picked from your own seed and stay the same, and each papyrus takes its gaps from its owner.");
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
