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

public class NatronEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "natron";

    public NatronEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                Natron is the salt of purification, the one the embalmers counted by the measure. The river's sand gives it up in the trough: sand in a libation of Silt · Ash · Gleam, under the light, makes one natron.""");

        this.notebookPage("uses", """
                Natron is an ingredient in the Wabet Basin and the Natron Bed, and in the Natron Sponge. Three of it, pressed into quickened clay, make eight sponges.""");

        this.scribePage("scribe",
                "Natron dries what is wet and keeps what is dry. It was counted out by the measure for the house of the dead.");
    }

    @Override
    protected String entryName() {
        return "Natron";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.NATRON.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
