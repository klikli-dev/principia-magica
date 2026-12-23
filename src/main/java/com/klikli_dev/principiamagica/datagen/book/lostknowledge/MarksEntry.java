// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.lostknowledge;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class MarksEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "marks";

    public MarksEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "every probe leaves a mark");
        this.notebookPage("notebook", "Probing a papyrus (sacrificing an item, pouring a phial or formula ostracon) is spent on the selected gap alone and leaves a mark on it: the best mark any of the probe's principles gives against the gap's hidden principle, without revealing it. Repeating the same probe on the same gap is refused and consumes nothing.");
        this.notebookPage("kinds", "Exact: the probe principle is the gap principle. Twin: the light and dark pair with the same primals (Loam and Mire). Kin: they share at least one primal. None: they share none, which also crosses out every kin candidate of that probe for the gap.");
    }

    @Override
    protected String entryName() {
        return "Marks";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.CIRCLE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.texIcon("marks");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
