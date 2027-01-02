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

public class ElectrumApertureEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "electrum_aperture";

    public ElectrumApertureEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "gold and silver wedded to open the great work");
        this.notebookPage("notebook", "Forge Electrum Ingots on the Meridian Dais using Alabaster and Marrow rays, then shape an Electrum Aperture from a Block of Brass using Faience, Kyphi, and Sinew rays.");
        this.notebookPage("upgrade", "Apply the Electrum Aperture directly to an idle Meridian Dais to crown it with hovering Electrum and Faience rings. This unlocks T3 Great Work rites, 4-5 step converging Solar+Lunar rituals, and stack-capable Projection and Multiplication.");
    }

    @Override
    protected String entryName() {
        return "Electrum Aperture";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.HEXAGON_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.ELECTRUM_APERTURE.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
