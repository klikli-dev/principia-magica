// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.casting;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class LensPouchEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "lens_pouch";

    public LensPouchEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a leather nest for cut light");
        this.notebookPage("notebook", "The Lens Pouch stores up to 9 Cut Lenses in a single inventory slot; any Casting Stylus you hold can use every lens inside any pouch in your inventory. Right-click the pouch to open its slots and toggle Auto-Slip; while Auto-Slip is on, picked-up lenses go into the first pouch with a free slot.");
        this.craftingTab("recipe", "Lens Pouch", "lens_pouch");
    }

    @Override
    protected String entryName() {
        return "Lens Pouch";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.LENS_POUCH.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
