// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.meridian;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class StackRitesEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "stack_rites";

    public StackRitesEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "to multiply and to transmute whole heaps");
        this.notebookPage("notebook", "Click an idle Dais with the same centerpiece item again to stack it. Stack-capable Great Work rites scale Ka cost by the batch size, return any leftover centerpieces, and drop overflow results and byproducts beside the Dais.");
        this.notebookPage("rites", "Projection converts stacks of Iron into Gold (with Iron Nuggets) or Copper into Electrum. Multiplication doubles Raw Iron per batch with Iron Nugget byproducts.");
    }

    @Override
    protected String entryName() {
        return "Projection & Multiplication";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.AEGIS_OF_MAAT.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
