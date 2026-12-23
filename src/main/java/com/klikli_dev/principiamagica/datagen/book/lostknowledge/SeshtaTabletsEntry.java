// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.lostknowledge;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class SeshtaTabletsEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "seshta_tablets";

    public SeshtaTabletsEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the scribes' own copies, broken and whole");
        this.notebookPage("notebook", "Weathered seshta tablets are found in encrusted relics, bound to you like your own papyrus: for a seshta you have taken up with at least two open gaps, about a third of its gaps (at least one, never all) come already filled, and you finish it at the desk as usual. A complete tablet is the rare find with every gap filled: read it in hand to grant its seshta's fact at once. Neither can be crafted.");
    }

    @Override
    protected String entryName() {
        return "Seshta Tablets";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.texIcon("seshta_tablets");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
