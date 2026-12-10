// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.golems;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class ImprintTabletEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "imprint_tablet";

    public ImprintTabletEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a copy of a boundary");
        this.notebookPage("notebook", "copying and clearing a golem's workplace");
        this.craftingTab("recipe", "Imprint Tablet", "imprint_tablet");
    }

    @Override
    protected String entryName() {
        return "Imprint Tablet";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.IMPRINT_TABLET.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
