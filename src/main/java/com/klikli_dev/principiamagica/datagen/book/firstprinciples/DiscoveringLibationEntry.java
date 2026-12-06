// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.firstprinciples;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class DiscoveringLibationEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "discovering_libation";

    public DiscoveringLibationEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        // TODO requires libation/libation_slab: this gate opens the Libation category, whose root is the Libation Slab.
        this.notebookPage("notebook", """
                Water loosens. Set an offering in water and it gives up its Ka into the water. What it carries there is a libation, and a libation can be poured, kept and measured.""");

        this.notebookPage("slab", """
                A Libation Slab holds water and a queue of offerings. Set an offering on it and it dissolves, one item at a time. Its Ka goes into the water, and the slab takes one mB of water for each mB of libation. The libation waits on the slab until it is drawn off.""");

        this.notebookPage("chapter", """
                How a libation is drawn, carried and worked is for the Libation chapter. I will read it before I build any vessel.""");

        this.scribePage("scribe",
                "The offering is set upon the table and the water is poured over it. What the bread held is no longer in the bread.");
    }

    @Override
    protected String entryName() {
        return "Libation";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.LIBATION_SLAB.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
