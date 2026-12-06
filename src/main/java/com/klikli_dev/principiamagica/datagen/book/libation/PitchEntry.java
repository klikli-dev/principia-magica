// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.libation;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class PitchEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "pitch";

    public PitchEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                Pitch is what the dark leaves in charcoal. Imbue charcoal in the trough with 50 Ka of Bitumen for each piece, and it comes out as pitch. The Libation Lift, the Riser and the Nemset Jar all need it.""");

        this.notebookPage("bitumen", """
                Bitumen cannot be drawn from nothing. It is a dark compound, and the trough can only take it once it has been steeped. Steep Silt · Ash in the steeping jar, and what comes out is bitumen, ready for the trough.""");

        this.scribePage("scribe",
                "What is charred is soaked in the dark, and comes out black. It holds where the water would run.");
    }

    @Override
    protected String entryName() {
        return "Pitch";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.PITCH.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
