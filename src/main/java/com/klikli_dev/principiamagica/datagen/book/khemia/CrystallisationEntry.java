// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.khemia;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class CrystallisationEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "crystallisation";

    public CrystallisationEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "salt and metal grown out of water");
        this.notebookPage("notebook", "Crystallisation runs in the Imbuing Trough: the libation must be the recipe's exact chain with enough Ka, and a seed item sits in the input slot and is used up (raw metal gives 2 ore kernels, sand gives 1 natron and a copper ingot gives 1 brass ingot, see their entries). A crystallisation may also make a second item, with a chance. Crystallisation needs light and is faster in brighter light; the more Ka a recipe spends, the longer it takes.");
    }

    @Override
    protected String entryName() {
        return "Crystallisation";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.CIRCLE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.texIcon("crystallisation");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
