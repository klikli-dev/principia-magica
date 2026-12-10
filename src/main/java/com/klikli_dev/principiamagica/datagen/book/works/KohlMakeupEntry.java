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
        this.notebookPage("notebook", "imbued kohl grants longer Sight than crude kohl");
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
