// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.khemia;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class NatronPreservingEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "natron_preserving";

    public NatronPreservingEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "what natron dries, it keeps");
        this.plannedNotebookPage("notebook", "more drying recipes: mud bricks, natron and rotten flesh into leather, dried kelp, preserved food");
    }

    @Override
    protected String entryName() {
        return "Natron Preserving";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.CIRCLE_GRAY;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.ptexIcon("brine");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
