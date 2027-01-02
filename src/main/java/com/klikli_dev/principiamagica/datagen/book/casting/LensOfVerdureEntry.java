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

public class LensOfVerdureEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "verdure";

    public LensOfVerdureEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "sun for growth, moon for harvest");
        this.notebookPage("notebook", "Solar (Sun-Bloom) applies a bone-meal pulse over crops, saplings and plants in an area: 3x3 with a Brass Collet, 5x5 with Glazed and 7x7 with Lapis; nothing is spent if nothing can grow, and Lapis applies it twice per plant. Lunar (Reaping Arc) harvests mature crops in a radius set by the collet, replants them using a seed from the drops or your inventory, and sends the drops straight to your inventory. Both respect build permissions, spawn protection and block protection events.");
        this.imbuingTab("recipe", "Lens of Verdure", "imbuing/lens_of_verdure", ItemRegistry.LENS_OF_VERDURE.get());
    }

    @Override
    protected String entryName() {
        return "Lens of Verdure";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.LENS_OF_VERDURE.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
