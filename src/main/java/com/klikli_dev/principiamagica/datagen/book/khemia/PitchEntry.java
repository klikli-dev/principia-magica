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

public class PitchEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "pitch";

    public PitchEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "black and sealing");
        this.notebookPage("notebook", "Charcoal imbued with the exact Bitumen chain (50 Ka) becomes pitch. Pitch seals: it is pressed with charcoal into pitch cakes (next entry) and used in crafting nemset jars, fire lifts and risers.");
        this.imbuingTab("recipe", "Pitch", "imbuing/pitch", ItemRegistry.PITCH.get());
    }

    @Override
    protected String entryName() {
        return "Pitch";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.PITCH.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
