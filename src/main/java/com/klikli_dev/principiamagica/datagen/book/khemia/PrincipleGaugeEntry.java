// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.khemia;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class PrincipleGaugeEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "principle_gauge";

    public PrincipleGaugeEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a needle that reads the water");
        this.plannedNotebookPage("notebook", "a brass gauge that reads a vessel's chain and gives a redstone signal");
    }

    @Override
    protected String entryName() {
        return "Principle Gauge";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GRAY;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.ptexIcon("stele");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
