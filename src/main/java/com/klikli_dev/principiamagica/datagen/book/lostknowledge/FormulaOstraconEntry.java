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

public class FormulaOstraconEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "formula_ostracon";

    public FormulaOstraconEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a recipe carved on a shard");
        this.notebookPage("notebook", "a formula ostracon is poured at the Scribe's Desk like a phial");
    }

    @Override
    protected String entryName() {
        return "Formula Ostraca";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.FORMULA_OSTRACON.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
