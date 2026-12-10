// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.firstprinciples;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class KohlSeekingEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "kohl_seeking";

    public KohlSeekingEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the mineral you wear finds its own kind");
        this.plannedNotebookPage("notebook", "tuning kohl to a sample so that Sight picks out matching ores nearby");
    }

    @Override
    protected String entryName() {
        return "Seeking with Kohl";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.CIRCLE_GRAY;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.ptexIcon("veil");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
