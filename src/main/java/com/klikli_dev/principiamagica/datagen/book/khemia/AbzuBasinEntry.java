// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.khemia;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class AbzuBasinEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "abzu_basin";

    public AbzuBasinEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "deep water answering only the moon");
        this.notebookPage("notebook", "The Abzu Basin is a T2 vessel (6 links, x5 multiplicity, 8000 mB). Open sky alone will not move it: direct a Lunar beam into it from Meridian Optics. Under Lunar light it reconciles Marrow (Sap + Ash) and unites the dark exalted principles: Sinew (Unguent + Sap), Brine (Bitumen + Ash) and Veil (Kohl + Ash).");
        this.notebookPage("forge", "Forged on the Meridian Dais from a Wabet Basin using Kohl+Ash and Sap+Ash rays with Lapis Lazuli, Brass Ingot and Obsidian.");
    }

    @Override
    protected String entryName() {
        return "Abzu Basin";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.ABZU_BASIN.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
