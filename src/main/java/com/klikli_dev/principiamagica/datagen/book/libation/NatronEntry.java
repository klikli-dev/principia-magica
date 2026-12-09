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
                Natron is an ingredient in the Wabet Basin and the Natron Bed, and in the Natron Sponge. Three of it, pressed into quickened clay, make a sponge.""");

        // The first stage is buying a papyrus of the Seshta of Natron for a sugar cane, the second is solving it, see seshtaStages.
        // The Seshta of Natron is solved at the Scribe's Desk. Until then the natron, and the entries below it, stay closed.
        this.seshtaStages("Natron", PrincipiaResearch.SESHTA_NATRON);

        this.notebookPage("papyrus", """
                The book sells the Seshta of Natron once I have read this entry, a blank papyrus for a sugar cane. The papyrus has no gaps yet. It takes its gaps from me the first time I use it, at the Scribe's Desk or in hand.

                If I lose a papyrus, the book sells me another for a sugar cane. Each papyrus has the seshta's gaps, but the probes and the ruled-out candidates live on the papyrus they were made on.""");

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
