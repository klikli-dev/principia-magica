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
        this.notebookPage("notebook", "A formula ostracon is a single-use carved chain (an offering chain from the offerings data map, leaning toward chains fitting your open gaps). At the Scribe's Desk it is poured like a filled phial, filling what its chain fits at the selected gap or probing it otherwise, and the ostracon is used up. It is found, not crafted, inside encrusted relics.");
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
