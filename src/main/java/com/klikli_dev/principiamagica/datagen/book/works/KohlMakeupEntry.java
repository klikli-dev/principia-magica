// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.works;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class KohlMakeupEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "kohl_makeup";

    public KohlMakeupEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the painted eye sees longer");
        this.notebookPage("notebook", "An unfired clay phial imbued with the exact Kohl chain (250 Ka) becomes kohl makeup: applying it grants Sight for 3 minutes, three times crude kohl, and gives the empty clay phial back. Longer Gleam, Sap or Silt chains make the variants of Kohl Variants.");
        this.imbuingTab("recipe", "Kohl Makeup", "imbuing/kohl_makeup", ItemRegistry.KOHL_MAKEUP.get());
    }

    @Override
    protected String entryName() {
        return "Kohl Makeup";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.KOHL_MAKEUP.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
