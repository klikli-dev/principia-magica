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

public class ImbuingTroughEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "imbuing_trough";

    public ImbuingTroughEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "pouring a libation over a thing");
        this.notebookPage("notebook", "items in the trough take on the poured libation");
        this.craftingTab("recipe", "Imbuing Trough", "imbuing_trough");
        this.notebookPage("cost", "what an imbuing costs in Ka, and the modifiers it leaves");
    }

    @Override
    protected String entryName() {
        return "Imbuing Trough";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.IMBUING_TROUGH.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
