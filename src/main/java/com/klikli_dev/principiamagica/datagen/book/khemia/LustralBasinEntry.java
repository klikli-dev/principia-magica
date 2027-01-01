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

public class LustralBasinEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "lustral_basin";

    public LustralBasinEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a basin cut to catch the midday beam");
        this.notebookPage("notebook", "The Lustral Basin is a T2 vessel (6 links, x5 multiplicity, 8000 mB). Open sky alone will not move it: direct a Solar beam into it from Meridian Optics. Under Solar light it reconciles Alabaster (Silt + Gleam) and unites the light exalted principles: Faience (Glaze + Gleam), Kyphi (Myrrh + Gleam) and Stele (Shard + Silt).");
        this.notebookPage("forge", "Forged on the Meridian Dais from a Wabet Basin using Glaze+Gleam and Silt+Gleam rays with Quartz, Brass Ingot and Gold Ingot.");
    }

    @Override
    protected String entryName() {
        return "Lustral Basin";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.LUSTRAL_BASIN.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
