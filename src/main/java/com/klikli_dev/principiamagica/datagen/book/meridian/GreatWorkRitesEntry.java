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

public class GreatWorkRitesEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "great_work_rites";

    public GreatWorkRitesEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "sun and moon brought to one point");
        this.notebookPage("notebook", "Great Work rites require an upgraded Electrum Aperture Dais, mirrored Electrum Obelisk pairs, and both Solar and Lunar rays converging simultaneously on distinct Splitter/Combiner paths.");
        this.notebookPage("artifacts", "Through these rites you forge the Electrum Nib and Electrum Stylus (double range: 128 blocks), the Aegis of Ma'at (calms Isfet and clears slipped optics on a Dais, or cleanses and wards you), and the Tablet of Destinies (grants extended Sight and counts your Readings).");
    }

    @Override
    protected String entryName() {
        return "Great Work Rites";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.HEXAGON_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.TABLET_OF_DESTINIES.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
