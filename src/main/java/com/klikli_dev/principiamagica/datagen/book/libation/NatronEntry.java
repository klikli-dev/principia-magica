// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.libation;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.datagen.research.PrincipiaResearch;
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

        // The first stage is buying a note of the natron decree for a clay ball, the second is solving it, see decreeStages.
        // The natron decree is solved at the Scribe's Desk. Until then the natron, and the entries below it, stay closed.
        this.decreeStages("natron", PrincipiaResearch.DECREE_NATRON);

        this.notebookPage("note", """
                The book sells the desk's decree of natron once I have read this entry, a blank note for a clay ball. The note has no gaps yet. It takes its gaps from me the first time I use it, at the Scribe's Desk or in hand.

                If I lose a note, the book sells me another for a clay ball. Each note has the decree's gaps, but the probes and the ruled-out candidates live on the note they were made on.""");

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
