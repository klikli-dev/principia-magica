// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.lostknowledge;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class SeekingScarabEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "seeking_scarab";

    public SeekingScarabEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the beetle that rolls toward the buried");
        this.notebookPage("notebook", "releasing the scarab toward an unvisited site, and charging it with Ka");
        this.craftingTab("recipe", "Seeking Scarab", "seeking_scarab");
        this.imbuingTab("recipe_imbued", "Seeking Scarab", "imbuing/seeking_scarab", ItemRegistry.SEEKING_SCARAB.get());
    }

    @Override
    protected String entryName() {
        return "Seeking Scarab";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.SEEKING_SCARAB.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
