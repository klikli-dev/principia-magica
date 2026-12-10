// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.khemia;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class WabetBasinEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "wabet_basin";

    public WabetBasinEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "union under the sun");
        this.notebookPage("notebook", "the wabet basin joins links in the light");
        this.craftingTab("recipe", "Wabet Basin", "wabet_basin");
    }

    @Override
    protected String entryName() {
        return "Wabet Basin";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.WABET_BASIN.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
