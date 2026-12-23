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

public class ScribesBrushEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "scribes_brush";

    public ScribesBrushEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a brass brush for patient hands");
        this.notebookPage("notebook", "A scribe's brush excavates suspicious blocks about three times as fast as a plain brush: a stroke every 3 ticks instead of 10, 30 ticks a block instead of 100. It takes one durability per finished block (128 blocks), not per stroke. Needs a brass ingot, a feather and a stick (see the tab).");
        this.craftingTab("recipe", "Scribe's Brush", "scribes_brush");
    }

    @Override
    protected String entryName() {
        return "Scribe's Brush";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.SCRIBES_BRUSH.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
