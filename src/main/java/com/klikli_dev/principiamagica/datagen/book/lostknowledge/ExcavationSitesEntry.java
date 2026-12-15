// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.lostknowledge;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class ExcavationSitesEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "excavation_sites";

    public ExcavationSitesEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "where the old scribes worked and fell");
        this.notebookPage("notebook", "Desert ruins (wells and pyramids), warm and cold ocean ruins, and trail ruins hold relics in their suspicious sand and gravel: brush them (a scribe's brush is faster) to draw encrusted finds from the sand.");
        this.notebookPage("profiles", "Each kind of site favours different principles and finds: desert leans Silt, Ash and Gleam toward libation and light-union readings; ocean ruins lean Sap, Silt, Mire and Bitumen toward dissolution and dark union; trail ruins lean Loam, Sap and Silt toward golems and craft. Finds lean the same way, so dig where your gaps are.");
    }

    @Override
    protected String entryName() {
        return "Excavation Sites";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.STAR_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.texIcon("excavation_sites");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
