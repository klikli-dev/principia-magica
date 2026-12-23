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

public class WabetBasinEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "wabet_basin";

    public WabetBasinEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "union under the sun");
        this.notebookPage("notebook", "The wabet basin runs light union in bright light: it needs light 9 or more above it and runs at light/15 speed (full at 15). The first neighbouring pair of primal links from the front unites into its light compound (Silt and Sap to Loam, Silt and Ash to Shard, Gleam and Sap to Myrrh, Gleam and Ash to Glaze), and 20% of the Ka dissipates. Loam and Glaze for imbued works come from here.");
        this.notebookPage("kiln", "A lit Kiln Lamp (a Glazed Lamp with Ash) within 4 blocks speeds up the pass by 25% per Ash, up to twice as fast. The basin still needs light 9 or more: the lamp does not replace it.");
        this.craftingTab("recipe", "Wabet Basin", "wabet_basin");
    }

    @Override
    protected String entryName() {
        return "Wabet Basin";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.WABET_BASIN.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
