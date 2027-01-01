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

public class ElectrumSanctuaryEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "electrum_sanctuary";

    public ElectrumSanctuaryEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "mirrors and pillars tuned for zero waste");
        this.notebookPage("notebook", "Mirrored Electrum Obelisks add +4.0 Ma'at, +10% step speed (up to +75%), and -5% Ka cost (floor 55%) per pair, and satisfy the obelisk requirements of Great Work rites.");
        this.notebookPage("optics", "Electrum Relay Mirrors lose far less light per bounce (1% Solar, 2% Lunar). Electrum Libation Prisms hold T3 chains: up to 8 links, x8 multiplicity, and 32000 mB.");
    }

    @Override
    protected String entryName() {
        return "Electrum Sanctuary";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.ELECTRUM_OBELISK.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
