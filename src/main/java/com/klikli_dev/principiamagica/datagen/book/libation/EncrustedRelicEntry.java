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

/**
 * The encrusted relics: the finds of the brush, their drying on the Drying Slab, the inscribed ostraca and the seshta tablets.
 * <p>
 * The entry hangs from the Drying Slab entry, so the book requires that entry to be viewed once. A newcomer who finds a relic gets that
 * fact at once, see {@code RelicFind#discover}, so the entry opens for them without the earlier entries.
 */
public class EncrustedRelicEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "encrusted_relic";

    public EncrustedRelicEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                The brush brings up more than sherds. Some finds are crusted with silt and salt, and the crust hides what was kept in the house of the scribes: an ostracon with a reading on it, or a tablet of a seshta. In the field the crust is unreadable, so it is carried home as it is.""");

        this.notebookPage("drying", """
                Lay the encrusted relic on the drying slab. In the light the crust dries and crumbles off, and what was inside is left in the output. It takes a full minute in full light: daylight, or a torch set beside the slab, which gives the same light. A hopper or a pipe can feed the slab too, since the slab needs no one to know what it holds.""");

        this.notebookPage("ostraca", """
                A teaching ostracon is a scribe's exercise, read in the hand: I learn the principles of the thing it teaches, and they are mine for good. A formula ostracon is a carved chain. Pour it into the offering slot of the Scribe's Desk, like a clay phial: it fills the gaps its chain fits, and otherwise probes the selected gap.""");

        this.notebookPage("tablets", """
                A Weathered Seshta Tablet holds a seshta with some of its gaps already filled; it goes into the Scribe's Desk like a papyrus. A Complete Seshta Tablet is revealed: read it in the hand, and the seshta is granted, as if I had revealed it at the desk. The finds favour the unrevealed seshta I have taken up.""");

        this.scribePage("scribe",
                "The crust is the field's, and the clay under it is the house's. What the house kept is read in the light.");
    }

    @Override
    protected String entryName() {
        return "Encrusted Relics";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.ENCRUSTED_RELIC.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
