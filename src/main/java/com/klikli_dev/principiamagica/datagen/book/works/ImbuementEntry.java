// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.works;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class ImbuementEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "imbuement";

    public ImbuementEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a work carries the water that made it");
        this.notebookPage("notebook", "Imbuing in the Imbuing Trough matches the libation chain exactly, link by link with multiplicities: the result depends on the whole chain, and any other chain crafts nothing. An imbuing takes 200 ticks and the Ka of its recipe from the libation.");
        this.notebookPage("variants", "A longer chain, the base chain followed by extra principles, makes a distinct variant of the item with extra effects instead of the base item; the Ka cost grows with the chain weight. Variants keep their extra principles when placed, broken and picked up again.");
    }

    @Override
    protected String entryName() {
        return "Imbuement";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.STAR_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.texIcon("imbuement");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
