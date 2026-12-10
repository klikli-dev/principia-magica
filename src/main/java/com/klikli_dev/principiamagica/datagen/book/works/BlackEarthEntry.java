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

public class BlackEarthEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "black_earth";

    public BlackEarthEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the black land the river leaves behind");
        this.notebookPage("notebook", "dirt imbued with Loam becomes black earth");
        this.imbuingTab("recipe", "Black Earth", "imbuing/black_earth", ItemRegistry.BLACK_EARTH.get());
        this.stage("earth", s -> s
                .title("The black land")
                .description("Obtain black earth")
                .obtain(ItemRegistry.BLACK_EARTH.get()));
        this.notebookPage("farmland", "till it with a hoe; black earth farmland never dries and crops on it grow faster");
    }

    @Override
    protected String entryName() {
        return "Black Earth";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.BLACK_EARTH.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
