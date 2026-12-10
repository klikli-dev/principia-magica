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

public class VesselTapEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "vessel_tap";

    public VesselTapEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a brass tap for a vessel");
        this.notebookPage("notebook", "draining vessels with a tap");
        this.craftingTab("recipe", "Vessel Tap", "vessel_tap");
    }

    @Override
    protected String entryName() {
        return "Vessel Tap";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.VESSEL_TAP.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
