// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.lostknowledge;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class ExcavationSitesEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "excavation_sites";

    public ExcavationSitesEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "where the old scribes worked and fell");
        this.notebookPage("notebook", "desert, ocean and trail ruins hold relics");
        this.notebookPage("profiles", "each kind of site favours different principles and finds");
    }

    @Override
    protected String entryName() {
        return "Excavation Sites";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.STAR_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.texIcon("excavation_sites");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
