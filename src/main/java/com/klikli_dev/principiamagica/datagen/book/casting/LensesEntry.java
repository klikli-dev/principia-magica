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

public class LensesEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "lenses";

    public LensesEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "shards of cut sky");
        this.notebookPage("notebook", "A Blank Lens is crafted from brass nuggets and quartz; imbuing it in the Imbuing Trough with an exact chain, or cutting it on the Meridian Dais with rays and items, turns it into a Cut Lens. A Casting Stylus can use any Cut Lens carried loose in your inventory or stored in a Lens Pouch.");
        this.notebookPage("cycling", "Hold the Lens Key (default R) and scroll to cycle the available lenses in a fixed order; the active lens is shown on the stylus tooltip. A lens is available whenever it is loose in your inventory or inside any carried Lens Pouch.");
        this.craftingTab("recipe", "Blank Lens", "blank_lens");
    }

    @Override
    protected String entryName() {
        return "Lenses";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.BLANK_LENS.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
